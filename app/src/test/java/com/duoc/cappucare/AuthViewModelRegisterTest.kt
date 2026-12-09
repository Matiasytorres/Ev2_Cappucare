package com.duoc.cappucare

import com.duoc.cappucare.data.AppDatabase
import com.duoc.cappucare.data.UserDao
import com.duoc.cappucare.data.UserEntity
import com.duoc.cappucare.model.PasswordHasher
import com.duoc.cappucare.viewmodel.AuthViewModel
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
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
@DisplayName("AuthViewModel: registro de usuarios")
class AuthViewModelRegisterTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var dao: UserDao
    private lateinit var db: AppDatabase

    private val existente = UserEntity(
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

    @Test
    @DisplayName("registro válido guarda el usuario como Visitante con la contraseña hasheada")
    fun register_ok() = runTest(testDispatcher) {
        coEvery { dao.getByEmail("nuevo@cappucare.com") } returns null
        val vm = AuthViewModel(db)
        var ok = false

        vm.register("Nuevo Usuario", " NUEVO@cappucare.com ", "", "clave123", "clave123") { ok = true }
        advanceUntilIdle()

        assertTrue(ok)
        coVerify {
            dao.insert(match {
                it.email == "nuevo@cappucare.com" &&
                        it.role == "VISITANTE" &&
                        it.passwordHash == PasswordHasher.hash("clave123")
            })
        }
    }

    @Test
    @DisplayName("registro con correo ya existente marca el error en el campo")
    fun register_correoDuplicado() = runTest(testDispatcher) {
        coEvery { dao.getByEmail("admin@cappucare.com") } returns existente
        val vm = AuthViewModel(db)
        var ok = false

        vm.register("Otro Usuario", "admin@cappucare.com", "", "clave123", "clave123") { ok = true }
        advanceUntilIdle()

        assertFalse(ok)
        assertEquals("Este correo ya está registrado", vm.registerState.value.errors.email)
        coVerify(exactly = 0) { dao.insert(any()) }
    }

    @Test
    @DisplayName("registro con datos inválidos no consulta la base de datos")
    fun register_invalido() = runTest(testDispatcher) {
        val vm = AuthViewModel(db)

        vm.register("", "", "", "", "") { }
        advanceUntilIdle()

        assertNotNull(vm.registerState.value.errors.name)
        assertNotNull(vm.registerState.value.errors.password)
        coVerify(exactly = 0) { dao.getByEmail(any()) }
    }

    @Test
    @DisplayName("registro captura el error si la base de datos falla")
    fun register_errorDeBaseDeDatos() = runTest(testDispatcher) {
        coEvery { dao.getByEmail(any()) } throws RuntimeException("db rota")
        val vm = AuthViewModel(db)
        var ok = false

        vm.register("Nuevo Usuario", "nuevo@cappucare.com", "", "clave123", "clave123") { ok = true }
        advanceUntilIdle()

        assertFalse(ok)
        assertEquals("No se pudo crear la cuenta. Intenta nuevamente", vm.registerState.value.authError)
    }

    @Test
    @DisplayName("clearRegisterErrors limpia el estado")
    fun clearRegisterErrors_limpia() = runTest(testDispatcher) {
        val vm = AuthViewModel(db)
        vm.register("", "", "", "", "") { }
        vm.clearRegisterErrors()
        assertFalse(vm.registerState.value.errors.hasErrors)
    }
}