package com.duoc.cappucare

import android.util.Log
import androidx.room.withTransaction
import com.duoc.cappucare.data.AppDatabase
import com.duoc.cappucare.data.CappucareDao
import com.duoc.cappucare.data.MovementType
import com.duoc.cappucare.data.ProductEntity
import com.duoc.cappucare.data.remote.CappucareApi
import com.duoc.cappucare.data.remote.MovementDto
import com.duoc.cappucare.data.remote.ProductDto
import com.duoc.cappucare.viewmodel.CappucareViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@DisplayName("CappucareViewModel: movimientos, sincronización y borrado")
class CappucareViewModelFlowsTest {

    private val testDispatcher = StandardTestDispatcher()

    private val producto = ProductEntity(
        sku = "CAP-TST-001", name = "Paracetamol Test", category = "Fármacos",
        stock = 20, minStock = 5, location = "Estante A-1", expiryDate = "12/2027", price = 3500
    )

    private val movementDto = MovementDto(1, "CAP-TST-001", 0L, "SALIDA", 3)

    private lateinit var db: AppDatabase
    private lateinit var dao: CappucareDao

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)

        // Log de Android no existe en tests JVM
        mockkStatic(Log::class)
        every { Log.e(any(), any(), any()) } returns 0

        // Hace que db.withTransaction { ... } simplemente ejecute el bloque
        mockkStatic("androidx.room.RoomDatabaseKt")
        dao = mockk(relaxed = true)
        db = mockk(relaxed = true)
        every { db.dao() } returns dao
        every { dao.getAllProducts() } returns flowOf(listOf(producto))
        every { dao.getLowStockProducts() } returns flowOf(emptyList())
        every { dao.getAllMovements() } returns flowOf(emptyList())
        coEvery { dao.countProducts() } returns 1
        val block = slot<suspend () -> Any?>()
        coEvery { db.withTransaction(capture(block)) } coAnswers { block.captured.invoke() }
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
        unmockkAll()
    }

    private fun http(code: Int) =
        HttpException(Response.error<Any>(code, "".toResponseBody()))

    // ---------------- registerMovement (solo local) ----------------

    @Test
    @DisplayName("registerMovement: un ingreso suma stock y registra el movimiento")
    fun ingreso_ok() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-TST-001") } returns producto
        val vm = CappucareViewModel(db)
        advanceUntilIdle()

        vm.registerMovement("CAP-TST-001", MovementType.INGRESO, 5, "Compra", "Laura")
        advanceUntilIdle()

        coVerify { dao.updateStock("CAP-TST-001", 25) }
        coVerify { dao.insertMovement(any()) }
        assertEquals("Movimiento registrado", vm.message.value)
    }

    @Test
    @DisplayName("registerMovement: una salida resta stock")
    fun salida_ok() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-TST-001") } returns producto
        val vm = CappucareViewModel(db)
        advanceUntilIdle()

        vm.registerMovement("CAP-TST-001", MovementType.SALIDA, 8, "Venta", "Pedro")
        advanceUntilIdle()

        coVerify { dao.updateStock("CAP-TST-001", 12) }
        assertEquals("Movimiento registrado", vm.message.value)
    }

    @Test
    @DisplayName("registerMovement: rechaza una salida mayor al stock disponible")
    fun salida_stockInsuficiente() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-TST-001") } returns producto
        val vm = CappucareViewModel(db)
        advanceUntilIdle()

        vm.registerMovement("CAP-TST-001", MovementType.SALIDA, 25, "Venta", "Pedro")
        advanceUntilIdle()

        assertEquals("Stock insuficiente: hay 20 unidades", vm.message.value)
        coVerify(exactly = 0) { dao.updateStock(any(), any()) }
        coVerify(exactly = 0) { dao.insertMovement(any()) }
    }

    @Test
    @DisplayName("registerMovement: error si el producto no existe")
    fun movimiento_productoNoExiste() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("NO-EXISTE") } returns null
        val vm = CappucareViewModel(db)
        advanceUntilIdle()

        vm.registerMovement("NO-EXISTE", MovementType.INGRESO, 1, "x", "y")
        advanceUntilIdle()

        assertEquals("Producto no encontrado", vm.message.value)
    }

    // ---------------- registerMovement + microservicio ----------------

    @Test
    @DisplayName("registerMovement con servidor: informa que quedó sincronizado")
    fun movimiento_sincronizado() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-TST-001") } returns producto
        val api = mockk<CappucareApi>(relaxed = true)
        coEvery { api.registerMovement(any()) } returns movementDto
        val vm = CappucareViewModel(db, api)
        advanceUntilIdle()

        vm.registerMovement("CAP-TST-001", MovementType.SALIDA, 3, "Venta", "Pedro")
        advanceUntilIdle()

        assertEquals("Movimiento registrado y sincronizado", vm.message.value)
        coVerify(exactly = 1) { api.registerMovement(any()) }
    }

    @Test
    @DisplayName("registerMovement con servidor: error HTTP deja el dato solo local")
    fun movimiento_errorHttp() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-TST-001") } returns producto
        val api = mockk<CappucareApi>(relaxed = true)
        coEvery { api.registerMovement(any()) } throws http(500)
        val vm = CappucareViewModel(db, api)
        advanceUntilIdle()

        vm.registerMovement("CAP-TST-001", MovementType.SALIDA, 3, "Venta", "Pedro")
        advanceUntilIdle()

        assertEquals(
            "Movimiento registrado (solo local: el servidor respondió 500)",
            vm.message.value
        )
    }

    @Test
    @DisplayName("registerMovement con servidor: sin conexión deja el dato solo local")
    fun movimiento_sinConexion() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-TST-001") } returns producto
        val api = mockk<CappucareApi>(relaxed = true)
        coEvery { api.registerMovement(any()) } throws IOException("sin red")
        val vm = CappucareViewModel(db, api)
        advanceUntilIdle()

        vm.registerMovement("CAP-TST-001", MovementType.SALIDA, 3, "Venta", "Pedro")
        advanceUntilIdle()

        assertTrue(vm.message.value!!.startsWith("Movimiento registrado (solo local:"))
    }

    @Test
    @DisplayName("registerMovement: si el servidor responde 404 crea el producto y reintenta")
    fun movimiento_recuperacion404() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-TST-001") } returns producto
        val api = mockk<CappucareApi>(relaxed = true)
        coEvery { api.registerMovement(any()) } throws http(404) andThen movementDto
        val vm = CappucareViewModel(db, api)
        advanceUntilIdle()

        vm.registerMovement("CAP-TST-001", MovementType.SALIDA, 3, "Venta", "Pedro")
        advanceUntilIdle()

        coVerify(exactly = 1) { api.createProduct(any()) }
        coVerify(exactly = 2) { api.registerMovement(any()) }
        assertEquals("Movimiento registrado y sincronizado", vm.message.value)
    }

    @Test
    @DisplayName("registerMovement: si el servidor responde 422 actualiza el producto y reintenta")
    fun movimiento_recuperacion422() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-TST-001") } returns producto
        val api = mockk<CappucareApi>(relaxed = true)
        coEvery { api.registerMovement(any()) } throws http(422) andThen movementDto
        val vm = CappucareViewModel(db, api)
        advanceUntilIdle()

        vm.registerMovement("CAP-TST-001", MovementType.SALIDA, 3, "Venta", "Pedro")
        advanceUntilIdle()

        coVerify(exactly = 1) { api.updateProduct("CAP-TST-001", any()) }
        coVerify(exactly = 2) { api.registerMovement(any()) }
        assertEquals("Movimiento registrado y sincronizado", vm.message.value)
    }

    // ---------------- syncFromServer ----------------

    @Test
    @DisplayName("syncFromServer: guarda en Room los productos del servidor")
    fun sync_ok() = runTest(testDispatcher) {
        val api = mockk<CappucareApi>(relaxed = true)
        coEvery { api.getProducts() } returns listOf(
            ProductDto(sku = "SRV-001", name = "Producto servidor", stock = 7)
        )
        coEvery { dao.getProductBySku("SRV-001") } returns null
        val vm = CappucareViewModel(db, api)
        advanceUntilIdle()

        vm.syncFromServer()
        advanceUntilIdle()

        coVerify { dao.upsertProduct(any()) }
        coVerify { dao.insertLot(any()) }
        assertEquals("Sincronizado con el servidor (1 productos)", vm.message.value)
    }

    @Test
    @DisplayName("syncFromServer: si el servidor no responde, usa los datos locales")
    fun sync_falla() = runTest(testDispatcher) {
        val api = mockk<CappucareApi>(relaxed = true)
        coEvery { api.getProducts() } throws IOException("sin red")
        val vm = CappucareViewModel(db, api)
        advanceUntilIdle()

        vm.syncFromServer()
        advanceUntilIdle()

        assertEquals("Sin conexión con el servidor: se usan datos locales", vm.message.value)
    }

    @Test
    @DisplayName("syncFromServer: sin api configurada no hace nada")
    fun sync_sinApi() = runTest(testDispatcher) {
        val vm = CappucareViewModel(db)
        advanceUntilIdle()

        vm.syncFromServer()
        advanceUntilIdle()

        assertNull(vm.message.value)
    }

    // ---------------- deleteProduct / addProduct ----------------

    @Test
    @DisplayName("deleteProduct: borra en Room y en el servidor")
    fun delete_ok() = runTest(testDispatcher) {
        val api = mockk<CappucareApi>(relaxed = true)
        val vm = CappucareViewModel(db, api)
        advanceUntilIdle()

        vm.deleteProduct(producto)
        advanceUntilIdle()

        coVerify { dao.deleteProduct(producto) }
        coVerify { api.deleteProduct("CAP-TST-001") }
    }

    @Test
    @DisplayName("addProduct: guarda producto y lote cuando los datos son válidos")
    fun addProduct_ok() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-TST-001") } returns null
        val vm = CappucareViewModel(db)
        advanceUntilIdle()

        vm.addProduct(producto, lotNumber = "2026A")
        advanceUntilIdle()

        coVerify { dao.insertProduct(producto) }
        coVerify { dao.insertLot(any()) }
        assertEquals("Producto registrado", vm.message.value)
    }
}