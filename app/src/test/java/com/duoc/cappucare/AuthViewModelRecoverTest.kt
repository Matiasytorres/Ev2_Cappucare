package com.duoc.cappucare

import com.duoc.cappucare.data.AppDatabase
import com.duoc.cappucare.data.UserDao
import com.duoc.cappucare.data.UserEntity
import com.duoc.cappucare.model.PasswordHasher
import com.duoc.cappucare.viewmodel.AuthViewModel
import com.duoc.cappucare.viewmodel.RecoverStep
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
@DisplayName("AuthViewModel: recuperación de contraseña")
class AuthViewModelRecoverTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var dao: UserDao
    private lateinit var db: AppDatabase

    private val usuario = UserEntity(
        "admin@cappucare.com", "Carlos Mendoza", PasswordHasher.hash("admin123"),
        "ADMINISTRADOR", "Administrador del sistema"
    )

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        dao = mockk(relaxed = true)
        db = mockk(relaxed = true)
        every { db.userDao() } returns dao
        coEvery { dao.count() } returns 1
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun crearVm() = AuthViewModel(db, codeGenerator = { "123456" })

    @Test
    @DisplayName("correo existente: pasa al paso 2 y expone el código de demostración")
    fun request_ok() = runTest(testDispatcher) {
        coEvery { dao.getByEmail("admin@cappucare.com") } returns usuario
        val vm = crearVm()

        vm.requestRecoveryCode(" ADMIN@cappucare.com ")
        advanceUntilIdle()

        assertEquals(RecoverStep.RESET, vm.recoverState.value.step)
        assertEquals("123456", vm.recoverState.value.demoCode)
    }

    @Test
    @DisplayName("correo inexistente: marca el error y se queda en el paso 1")
    fun request_correoInexistente() = runTest(testDispatcher) {
        coEvery { dao.getByEmail("nadie@cappucare.com") } returns null
        val vm = crearVm()

        vm.requestRecoveryCode("nadie@cappucare.com")
        advanceUntilIdle()

        assertEquals(RecoverStep.EMAIL, vm.recoverState.value.step)
        assertEquals("No existe una cuenta con este correo", vm.recoverState.value.errors.email)
    }

    @Test
    @DisplayName("correo inválido: no consulta la base de datos")
    fun request_correoInvalido() = runTest(testDispatcher) {
        val vm = crearVm()

        vm.requestRecoveryCode("no-es-correo")
        advanceUntilIdle()

        assertEquals("El correo no es válido", vm.recoverState.value.errors.email)
        coVerify(exactly = 0) { dao.getByEmail(any()) }
    }

    @Test
    @DisplayName("error de base de datos al pedir el código muestra mensaje")
    fun request_errorDeBaseDeDatos() = runTest(testDispatcher) {
        coEvery { dao.getByEmail(any()) } throws RuntimeException("db rota")
        val vm = crearVm()

        vm.requestRecoveryCode("admin@cappucare.com")
        advanceUntilIdle()

        assertEquals("No se pudo enviar el código. Intenta nuevamente", vm.recoverState.value.authError)
    }

    @Test
    @DisplayName("cambio de contraseña correcto actualiza el hash en Room")
    fun reset_ok() = runTest(testDispatcher) {
        coEvery { dao.getByEmail("admin@cappucare.com") } returns usuario
        val vm = crearVm()
        vm.requestRecoveryCode("admin@cappucare.com")
        advanceUntilIdle()
        var ok = false

        vm.resetPassword("123456", "nueva123", "nueva123") { ok = true }
        advanceUntilIdle()

        assertTrue(ok)
        coVerify { dao.update(match { it.passwordHash == PasswordHasher.hash("nueva123") }) }
    }

    @Test
    @DisplayName("código incorrecto no cambia la contraseña")
    fun reset_codigoIncorrecto() = runTest(testDispatcher) {
        coEvery { dao.getByEmail("admin@cappucare.com") } returns usuario
        val vm = crearVm()
        vm.requestRecoveryCode("admin@cappucare.com")
        advanceUntilIdle()
        var ok = false

        vm.resetPassword("000000", "nueva123", "nueva123") { ok = true }
        advanceUntilIdle()

        assertFalse(ok)
        assertEquals("Código incorrecto", vm.recoverState.value.errors.code)
        coVerify(exactly = 0) { dao.update(any()) }
    }

    @Test
    @DisplayName("contraseñas distintas no cambian la contraseña")
    fun reset_confirmacionDistinta() = runTest(testDispatcher) {
        coEvery { dao.getByEmail("admin@cappucare.com") } returns usuario
        val vm = crearVm()
        vm.requestRecoveryCode("admin@cappucare.com")
        advanceUntilIdle()

        vm.resetPassword("123456", "nueva123", "otra123") { }
        advanceUntilIdle()

        assertEquals("Las contraseñas no coinciden", vm.recoverState.value.errors.confirm)
        coVerify(exactly = 0) { dao.update(any()) }
    }

    @Test
    @DisplayName("cambiar la contraseña sin pedir código antes muestra mensaje")
    fun reset_sinCodigo() = runTest(testDispatcher) {
        val vm = crearVm()

        vm.resetPassword("123456", "nueva123", "nueva123") { }
        advanceUntilIdle()

        assertEquals("Solicita un código primero", vm.recoverState.value.authError)
        coVerify(exactly = 0) { dao.update(any()) }
    }

    @Test
    @DisplayName("error de base de datos al cambiar la contraseña muestra mensaje")
    fun reset_errorDeBaseDeDatos() = runTest(testDispatcher) {
        coEvery { dao.getByEmail("admin@cappucare.com") } returns usuario
        val vm = crearVm()
        vm.requestRecoveryCode("admin@cappucare.com")
        advanceUntilIdle()
        coEvery { dao.update(any()) } throws RuntimeException("db rota")
        var ok = false

        vm.resetPassword("123456", "nueva123", "nueva123") { ok = true }
        advanceUntilIdle()

        assertFalse(ok)
        assertEquals("No se pudo cambiar la contraseña. Intenta nuevamente", vm.recoverState.value.authError)
    }

    @Test
    @DisplayName("resetRecovery vuelve al paso 1 y olvida el código")
    fun resetRecovery_vuelveAlPaso1() = runTest(testDispatcher) {
        coEvery { dao.getByEmail("admin@cappucare.com") } returns usuario
        val vm = crearVm()
        vm.requestRecoveryCode("admin@cappucare.com")
        advanceUntilIdle()

        vm.resetRecovery()
        vm.resetPassword("123456", "nueva123", "nueva123") { }
        advanceUntilIdle()

        assertEquals("Solicita un código primero", vm.recoverState.value.authError)
    }
}