package com.duoc.cappucare

import androidx.room.withTransaction
import com.duoc.cappucare.data.AppDatabase
import com.duoc.cappucare.data.CappucareDao
import com.duoc.cappucare.data.ProductEntity
import com.duoc.cappucare.viewmodel.CappucareViewModelFactory
import com.duoc.cappucare.viewmodel.HealthViewModel
import com.duoc.cappucare.viewmodel.ProductFormViewModel
import com.duoc.cappucare.viewmodel.ProductFormViewModelFactory
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertThrows
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
@DisplayName("ProductFormViewModel y factories")
class ProductFormViewModelTest {

    private val testDispatcher = StandardTestDispatcher()

    private val producto = ProductEntity(
        sku = "CAP-TST-001", name = "Paracetamol Test", category = "Fármacos",
        stock = 20, minStock = 5, location = "Estante A-1", expiryDate = "12/2027",
        barcode = "7801234500011", price = 3500, brand = "Lab", unit = "Cajas"
    )

    private lateinit var db: AppDatabase
    private lateinit var dao: CappucareDao

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        mockkStatic("androidx.room.RoomDatabaseKt")
        dao = mockk(relaxed = true)
        db = mockk(relaxed = true)
        every { db.dao() } returns dao
        val block = slot<suspend () -> Any?>()
        coEvery { db.withTransaction(capture(block)) } coAnswers { block.captured.invoke() }
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    private fun ProductFormViewModel.llenarFormularioValido() = update {
        it.copy(
            sku = "CAP-NEW-001", name = "Alcohol gel", category = "Desechables",
            price = "4200", location = "Estante C-1", minStock = "5", stock = "30",
            lotNumber = "L1",
            expiryMillis = System.currentTimeMillis() + 90L * 24 * 60 * 60 * 1000
        )
    }

    // ---------------- start ----------------

    @Test
    @DisplayName("start: modo nuevo con código de barras escaneado")
    fun start_nuevoConBarcode() = runTest(testDispatcher) {
        val vm = ProductFormViewModel(db)
        vm.start(sku = null, barcode = "7801234500011")
        advanceUntilIdle()

        assertEquals("7801234500011", vm.state.value.barcode)
        assertFalse(vm.state.value.isEdit)
    }

    @Test
    @DisplayName("start: modo edición carga los datos del producto")
    fun start_edicion() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-TST-001") } returns producto
        val vm = ProductFormViewModel(db)

        vm.start(sku = "CAP-TST-001", barcode = null)
        advanceUntilIdle()

        val s = vm.state.value
        assertTrue(s.isEdit)
        assertEquals("Paracetamol Test", s.name)
        assertEquals("3500", s.price)
        assertEquals("5", s.minStock)
        assertFalse(s.loading)
    }

    @Test
    @DisplayName("start: si el producto no existe termina de cargar sin datos")
    fun start_edicionProductoNoExiste() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("NO-EXISTE") } returns null
        val vm = ProductFormViewModel(db)

        vm.start(sku = "NO-EXISTE", barcode = null)
        advanceUntilIdle()

        assertFalse(vm.state.value.loading)
        assertEquals("", vm.state.value.name)
    }

    @Test
    @DisplayName("start: solo se ejecuta una vez aunque se llame de nuevo")
    fun start_unaSolaVez() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-TST-001") } returns producto
        val vm = ProductFormViewModel(db)

        vm.start("CAP-TST-001", null)
        vm.start("CAP-TST-001", null)
        advanceUntilIdle()

        coVerify(exactly = 1) { dao.getProductBySku("CAP-TST-001") }
    }

    @Test
    @DisplayName("update: modifica los campos del estado")
    fun update_modificaEstado() = runTest(testDispatcher) {
        val vm = ProductFormViewModel(db)
        vm.update { it.copy(name = "Nuevo nombre") }
        assertEquals("Nuevo nombre", vm.state.value.name)
    }

    // ---------------- save ----------------

    @Test
    @DisplayName("save: con el formulario vacío no guarda y muestra errores por campo")
    fun save_invalido() = runTest(testDispatcher) {
        val vm = ProductFormViewModel(db)
        backgroundScope.launch { vm.errors.collect { } }
        var llamado = false

        vm.save { llamado = true }
        advanceUntilIdle()

        assertFalse(llamado)
        assertNotNull(vm.errors.value.name)
        assertNotNull(vm.errors.value.sku)
        coVerify(exactly = 0) { dao.insertProduct(any()) }
    }

    @Test
    @DisplayName("save: producto nuevo válido guarda producto, lote y movimiento inicial")
    fun save_nuevoValido() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-NEW-001") } returns null
        val vm = ProductFormViewModel(db)
        vm.llenarFormularioValido()
        var mensaje: String? = null

        vm.save { mensaje = it }
        advanceUntilIdle()

        assertEquals("Producto registrado", mensaje)
        coVerify { dao.insertProduct(any()) }
        coVerify { dao.insertLot(any()) }
        coVerify { dao.insertMovement(any()) }
        assertFalse(vm.state.value.saving)
    }

    @Test
    @DisplayName("save: con cantidad inicial 0 no crea lote ni movimiento")
    fun save_stockCero() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-NEW-001") } returns null
        val vm = ProductFormViewModel(db)
        vm.llenarFormularioValido()
        vm.update { it.copy(stock = "0") }
        var mensaje: String? = null

        vm.save { mensaje = it }
        advanceUntilIdle()

        assertEquals("Producto registrado", mensaje)
        coVerify { dao.insertProduct(any()) }
        coVerify(exactly = 0) { dao.insertLot(any()) }
        coVerify(exactly = 0) { dao.insertMovement(any()) }
    }

    @Test
    @DisplayName("save: SKU duplicado no guarda y marca el error en el campo")
    fun save_skuDuplicado() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-NEW-001") } returns producto
        val vm = ProductFormViewModel(db)
        backgroundScope.launch { vm.errors.collect { } }
        vm.llenarFormularioValido()
        var llamado = false

        vm.save { llamado = true }
        advanceUntilIdle()

        assertFalse(llamado)
        assertEquals("Ya existe un producto con este SKU", vm.errors.value.sku)
        coVerify(exactly = 0) { dao.insertProduct(any()) }
    }

    @Test
    @DisplayName("save: en modo edición actualiza el producto")
    fun save_edicion() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-TST-001") } returns producto
        val vm = ProductFormViewModel(db)
        vm.start("CAP-TST-001", null)
        advanceUntilIdle()
        vm.update { it.copy(name = "Nombre editado") }
        var mensaje: String? = null

        vm.save { mensaje = it }
        advanceUntilIdle()

        assertEquals("Producto actualizado", mensaje)
        coVerify { dao.updateProduct(match { it.name == "Nombre editado" && it.sku == "CAP-TST-001" }) }
        coVerify(exactly = 0) { dao.insertProduct(any()) }
    }

    // ---------------- factories ----------------

    @Test
    @DisplayName("ProductFormViewModelFactory: crea el ViewModel correcto")
    fun factoryForm_ok() {
        val vm = ProductFormViewModelFactory(db).create(ProductFormViewModel::class.java)
        assertNotNull(vm)
    }

    @Test
    @DisplayName("ProductFormViewModelFactory: rechaza un ViewModel desconocido")
    fun factoryForm_desconocido() {
        assertThrows(IllegalArgumentException::class.java) {
            ProductFormViewModelFactory(db).create(HealthViewModel::class.java)
        }
    }

    @Test
    @DisplayName("CappucareViewModelFactory: rechaza un ViewModel desconocido")
    fun factoryApp_desconocido() {
        assertThrows(IllegalArgumentException::class.java) {
            CappucareViewModelFactory(db).create(ProductFormViewModel::class.java)
        }
    }
}