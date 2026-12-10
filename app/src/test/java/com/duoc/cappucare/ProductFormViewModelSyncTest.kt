package com.duoc.cappucare

import android.util.Log
import androidx.room.withTransaction
import com.duoc.cappucare.data.AppDatabase
import com.duoc.cappucare.data.CappucareDao
import com.duoc.cappucare.data.ProductEntity
import com.duoc.cappucare.data.remote.CappucareApi
import com.duoc.cappucare.viewmodel.ProductFormViewModel
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.mockkStatic
import io.mockk.slot
import io.mockk.unmockkAll
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@DisplayName("ProductFormViewModel: sincronización con el microservicio")
class ProductFormViewModelSyncTest {

    private val testDispatcher = StandardTestDispatcher()

    private val producto = ProductEntity(
        sku = "CAP-TST-001", name = "Paracetamol Test", category = "Fármacos",
        stock = 20, minStock = 5, location = "Estante A-1", expiryDate = "12/2027",
        barcode = "7801234500011", price = 3500, brand = "Lab", unit = "Cajas"
    )

    private lateinit var db: AppDatabase
    private lateinit var dao: CappucareDao
    private lateinit var api: CappucareApi

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        mockkStatic(Log::class)
        every { Log.e(any(), any(), any()) } returns 0
        mockkStatic("androidx.room.RoomDatabaseKt")
        dao = mockk(relaxed = true)
        db = mockk(relaxed = true)
        api = mockk(relaxed = true)
        every { db.dao() } returns dao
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

    private fun ProductFormViewModel.llenarFormularioValido() = update {
        it.copy(
            sku = "CAP-NEW-001", name = "Alcohol gel", category = "Desechables",
            price = "4200", location = "Estante C-1", minStock = "5", stock = "30",
            lotNumber = "L1",
            expiryMillis = System.currentTimeMillis() + 90L * 24 * 60 * 60 * 1000
        )
    }


    @Test
    @DisplayName("crear: envía el producto al servidor y registra el ingreso inicial")
    fun crear_sincronizado() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-NEW-001") } returns null
        val vm = ProductFormViewModel(db, api)
        vm.llenarFormularioValido()
        var mensaje: String? = null

        vm.save { mensaje = it }
        advanceUntilIdle()

        assertEquals("Producto registrado y sincronizado", mensaje)
        coVerify { api.createProduct(match { it.sku == "CAP-NEW-001" && it.stock == 0 }) }
        coVerify { api.registerMovement(match { it.type == "INGRESO" && it.quantity == 30 }) }
    }

    @Test
    @DisplayName("crear con cantidad inicial 0: no registra movimiento en el servidor")
    fun crear_sinStock() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-NEW-001") } returns null
        val vm = ProductFormViewModel(db, api)
        vm.llenarFormularioValido()
        vm.update { it.copy(stock = "0") }

        vm.save { }
        advanceUntilIdle()

        coVerify { api.createProduct(any()) }
        coVerify(exactly = 0) { api.registerMovement(any()) }
    }

    @Test
    @DisplayName("crear: si el servidor responde 409 actualiza el producto existente")
    fun crear_recuperacion409() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-NEW-001") } returns null
        coEvery { api.createProduct(any()) } throws http(409)
        val vm = ProductFormViewModel(db, api)
        vm.llenarFormularioValido()
        var mensaje: String? = null

        vm.save { mensaje = it }
        advanceUntilIdle()

        coVerify { api.updateProduct("CAP-NEW-001", any()) }
        assertEquals("Producto registrado y sincronizado", mensaje)
    }

    @Test
    @DisplayName("crear: sin conexión el producto queda guardado solo en local")
    fun crear_sinConexion() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-NEW-001") } returns null
        coEvery { api.createProduct(any()) } throws IOException("sin red")
        val vm = ProductFormViewModel(db, api)
        vm.llenarFormularioValido()
        var mensaje: String? = null

        vm.save { mensaje = it }
        advanceUntilIdle()

        coVerify { dao.insertProduct(any()) }
        assertTrue(mensaje!!.startsWith("Producto registrado (solo local:"))
    }


    @Test
    @DisplayName("editar: actualiza el producto en el servidor")
    fun editar_sincronizado() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-TST-001") } returns producto
        val vm = ProductFormViewModel(db, api)
        vm.start("CAP-TST-001", null)
        advanceUntilIdle()
        vm.update { it.copy(name = "Nombre editado") }
        var mensaje: String? = null

        vm.save { mensaje = it }
        advanceUntilIdle()

        assertEquals("Producto actualizado y sincronizado", mensaje)
        coVerify { api.updateProduct("CAP-TST-001", match { it.name == "Nombre editado" }) }
    }

    @Test
    @DisplayName("editar: si el servidor responde 404 crea el producto")
    fun editar_recuperacion404() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-TST-001") } returns producto
        coEvery { api.updateProduct(any(), any()) } throws http(404)
        val vm = ProductFormViewModel(db, api)
        vm.start("CAP-TST-001", null)
        advanceUntilIdle()
        vm.update { it.copy(name = "Nombre editado") }
        var mensaje: String? = null

        vm.save { mensaje = it }
        advanceUntilIdle()

        coVerify { api.createProduct(match { it.sku == "CAP-TST-001" }) }
        assertEquals("Producto actualizado y sincronizado", mensaje)
    }

    @Test
    @DisplayName("editar: un error 500 deja el cambio solo en local")
    fun editar_errorHttp() = runTest(testDispatcher) {
        coEvery { dao.getProductBySku("CAP-TST-001") } returns producto
        coEvery { api.updateProduct(any(), any()) } throws http(500)
        val vm = ProductFormViewModel(db, api)
        vm.start("CAP-TST-001", null)
        advanceUntilIdle()
        vm.update { it.copy(name = "Nombre editado") }
        var mensaje: String? = null

        vm.save { mensaje = it }
        advanceUntilIdle()

        coVerify { dao.updateProduct(any()) }
        assertEquals("Producto actualizado (solo local: el servidor respondió 500)", mensaje)
    }
}