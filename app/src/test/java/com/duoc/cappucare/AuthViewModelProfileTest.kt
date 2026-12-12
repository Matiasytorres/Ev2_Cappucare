package com.duoc.cappucare

import com.duoc.cappucare.data.AppDatabase
import com.duoc.cappucare.data.UserDao
import com.duoc.cappucare.data.UserEntity
import com.duoc.cappucare.model.AppUser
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
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
@DisplayName("AuthViewModel: perfil y cambio de contraseña")
class AuthViewModelProfileTest {

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var dao: UserDao
    private lateinit var db: AppDatabase

    private val entidad = UserEntity(
        "farmacia@cappucare.com", "Laura Godoy", PasswordHasher.hash("farm123"),
        "FARMACEUTICO", "Farmacéutica"
    )

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        dao = mockk(relaxed = true)
        db = mockk(relaxed = true)
        every { db.userDao() } returns dao
        coEvery { dao.count() } returns 1
        coEvery { dao.getByEmail("farmacia@cappucare.com") } returns entidad
        UserSession.start(AppUser("Laura Godoy", "farmacia@cappucare.com", UserRole.FARMACEUTICO, "Farmacéutica"))
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
        UserSession.logout()
    }


    @Test
    @DisplayName("updateProfile: guarda nombre y teléfono y refresca la sesión")
    fun profile_ok() = runTest(testDispatcher) {
        val vm = AuthViewModel(db)
        var ok = false

        vm.updateProfile("  Laura Godoy Díaz ", "+56 9 1234 5678") { ok = true }
        advanceUntilIdle()

        assertTrue(ok)
        coVerify { dao.update(match { it.name == "Laura Godoy Díaz" && it.phone == "+56 9 1234 5678" }) }
        assertEquals("Laura Godoy Díaz", UserSession.currentUser?.name)
        assertEquals("+56 9 1234 5678", UserSession.currentUser?.phone)
    }

    @Test
    @DisplayName("updateProfile: datos inválidos marcan errores sin tocar la base")
    fun profile_invalido() = runTest(testDispatcher) {
        val vm = AuthViewModel(db)

        vm.updateProfile("", "abc") { }
        advanceUntilIdle()

        assertNotNull(vm.profileState.value.errors.name)
        assertNotNull(vm.profileState.value.errors.phone)
        coVerify(exactly = 0) { dao.update(any()) }
    }

    @Test
    @DisplayName("updateProfile: sin sesión activa muestra mensaje")
    fun profile_sinSesion() = runTest(testDispatcher) {
        UserSession.logout()
        val vm = AuthViewModel(db)

        vm.updateProfile("Laura Godoy", "") { }
        advanceUntilIdle()

        assertEquals("No hay una sesión activa", vm.profileState.value.authError)
    }

    @Test
    @DisplayName("updateProfile: captura el error si la base de datos falla")
    fun profile_errorDeBaseDeDatos() = runTest(testDispatcher) {
        coEvery { dao.update(any()) } throws RuntimeException("db rota")
        val vm = AuthViewModel(db)
        var ok = false

        vm.updateProfile("Laura Godoy", "") { ok = true }
        advanceUntilIdle()

        assertFalse(ok)
        assertEquals(
            "No se pudieron guardar los cambios. Intenta nuevamente",
            vm.profileState.value.authError
        )
    }


    @Test
    @DisplayName("changePassword: con la actual correcta guarda el nuevo hash")
    fun password_ok() = runTest(testDispatcher) {
        val vm = AuthViewModel(db)
        var ok = false

        vm.changePassword("farm123", "nueva123", "nueva123") { ok = true }
        advanceUntilIdle()

        assertTrue(ok)
        coVerify { dao.update(match { it.passwordHash == PasswordHasher.hash("nueva123") }) }
    }

    @Test
    @DisplayName("changePassword: contraseña actual incorrecta no cambia nada")
    fun password_actualIncorrecta() = runTest(testDispatcher) {
        val vm = AuthViewModel(db)
        var ok = false

        vm.changePassword("mala123", "nueva123", "nueva123") { ok = true }
        advanceUntilIdle()

        assertFalse(ok)
        assertEquals("La contraseña actual es incorrecta", vm.passwordState.value.errors.current)
        coVerify(exactly = 0) { dao.update(any()) }
    }

    @Test
    @DisplayName("changePassword: nueva igual a la actual muestra error")
    fun password_igualALaActual() = runTest(testDispatcher) {
        val vm = AuthViewModel(db)

        vm.changePassword("farm123", "farm123", "farm123") { }
        advanceUntilIdle()

        assertEquals("Debe ser distinta a la actual", vm.passwordState.value.errors.password)
        coVerify(exactly = 0) { dao.update(any()) }
    }

    @Test
    @DisplayName("changePassword: sin sesión activa muestra mensaje")
    fun password_sinSesion() = runTest(testDispatcher) {
        UserSession.logout()
        val vm = AuthViewModel(db)

        vm.changePassword("farm123", "nueva123", "nueva123") { }
        advanceUntilIdle()

        assertEquals("No hay una sesión activa", vm.passwordState.value.authError)
    }

    @Test
    @DisplayName("changePassword: captura el error si la base de datos falla")
    fun password_errorDeBaseDeDatos() = runTest(testDispatcher) {
        coEvery { dao.update(any()) } throws RuntimeException("db rota")
        val vm = AuthViewModel(db)
        var ok = false

        vm.changePassword("farm123", "nueva123", "nueva123") { ok = true }
        advanceUntilIdle()

        assertFalse(ok)
        assertEquals(
            "No se pudo cambiar la contraseña. Intenta nuevamente",
            vm.passwordState.value.authError
        )
    }
}