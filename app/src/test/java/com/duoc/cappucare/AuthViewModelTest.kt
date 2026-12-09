package com.duoc.cappucare

import com.duoc.cappucare.data.AppDatabase
import com.duoc.cappucare.data.UserDao
import com.duoc.cappucare.data.UserEntity
import com.duoc.cappucare.model.PasswordHasher
import com.duoc.cappucare.model.UserRole
import com.duoc.cappucare.model.UserSession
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
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
@DisplayName("AuthViewModel: inicio de sesión")
class AuthViewModelTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var dao: UserDao
    private lateinit var db: AppDatabase

    private val admin = UserEntity(
        email = "admin@cappucare.com",
        name = "Carlos Mendoza",
        passwordHash = PasswordHasher.hash("admin123"),
        role = "ADMINISTRADOR",
        jobTitle = "Administrador del sistema"
    )

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        dao = mockk(relaxed = true)
        db = mockk(relaxed = true)
        every { db.userDao() } returns dao
        coEvery { dao.count() } returns 1
        UserSession.logout()
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
        UserSession.logout()
    }

    @Test
    @DisplayName("login correcto inicia la sesión con el rol del usuario")
    fun login_ok() = runTest(testDispatcher) {
        coEvery { dao.getByEmail("admin@cappucare.com") } returns admin
        val vm = AuthViewModel(db)
        var ok = false

        vm.login("  ADMIN@cappucare.com ", "admin123") { ok = true }
        advanceUntilIdle()

        assertTrue(ok)
        assertEquals(UserRole.ADMINISTRADOR, UserSession.currentUser?.role)
    }

    @Test
    @DisplayName("login con contraseña incorrecta muestra error y no inicia sesión")
    fun login_passwordIncorrecta() = runTest(testDispatcher) {
        coEvery { dao.getByEmail("admin@cappucare.com") } returns admin
        val vm = AuthViewModel(db)
        var ok = false

        vm.login("admin@cappucare.com", "mala") { ok = true }
        advanceUntilIdle()

        assertFalse(ok)
        assertEquals("Correo o contraseña incorrectos", vm.loginState.value.authError)
        assertNull(UserSession.currentUser)
    }

    @Test
    @DisplayName("login con correo inexistente muestra error")
    fun login_correoInexistente() = runTest(testDispatcher) {
        coEvery { dao.getByEmail("nadie@cappucare.com") } returns null
        val vm = AuthViewModel(db)

        vm.login("nadie@cappucare.com", "x") { }
        advanceUntilIdle()

        assertEquals("Correo o contraseña incorrectos", vm.loginState.value.authError)
    }

    @Test
    @DisplayName("login con campos vacíos marca errores por campo sin consultar la base")
    fun login_camposVacios() = runTest(testDispatcher) {
        val vm = AuthViewModel(db)

        vm.login("", "") { }
        advanceUntilIdle()

        assertNotNull(vm.loginState.value.errors.email)
        assertNotNull(vm.loginState.value.errors.password)
        coVerify(exactly = 0) { dao.getByEmail(any()) }
    }

    @Test
    @DisplayName("login captura el error si la base de datos falla")
    fun login_errorDeBaseDeDatos() = runTest(testDispatcher) {
        coEvery { dao.getByEmail(any()) } throws RuntimeException("db rota")
        val vm = AuthViewModel(db)
        var ok = false

        vm.login("admin@cappucare.com", "admin123") { ok = true }
        advanceUntilIdle()

        assertFalse(ok)
        assertEquals("No se pudo iniciar sesión. Intenta nuevamente", vm.loginState.value.authError)
    }

    @Test
    @DisplayName("con la tabla vacía se siembran los 4 usuarios iniciales")
    fun seed_usuariosIniciales() = runTest(testDispatcher) {
        coEvery { dao.count() } returns 0

        AuthViewModel(db)
        advanceUntilIdle()

        coVerify(exactly = 4) { dao.insert(any()) }
    }
}