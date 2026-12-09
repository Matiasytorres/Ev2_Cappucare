package com.duoc.cappucare.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.duoc.cappucare.data.AppDatabase
import com.duoc.cappucare.data.UserEntity
import com.duoc.cappucare.data.toAppUser
import com.duoc.cappucare.model.AppUser
import com.duoc.cappucare.model.LoginErrors
import com.duoc.cappucare.model.PasswordHasher
import com.duoc.cappucare.model.UserRole
import com.duoc.cappucare.model.UserSession
import com.duoc.cappucare.model.validateLogin
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import com.duoc.cappucare.model.RegisterErrors
import com.duoc.cappucare.model.validateRegister

data class LoginUiState(
    val errors: LoginErrors = LoginErrors(),
    val authError: String? = null,
    val loading: Boolean = false
)

data class RegisterUiState(
    val errors: RegisterErrors = RegisterErrors(),
    val authError: String? = null,
    val loading: Boolean = false
)

class AuthViewModel(database: AppDatabase) : ViewModel() {

    private val dao = database.userDao()

    private val _loginState = MutableStateFlow(LoginUiState())
    val loginState: StateFlow<LoginUiState> = _loginState.asStateFlow()

    // Carga los 4 usuarios iniciales la primera vez que se abre la app
    private val seedJob = viewModelScope.launch { seedUsersIfEmpty() }

    private suspend fun seedUsersIfEmpty() {
        if (dao.count() > 0) return
        listOf(
            seed("Carlos Mendoza", "admin@cappucare.com", "admin123", UserRole.ADMINISTRADOR, "Administrador del sistema"),
            seed("Laura Godoy", "farmacia@cappucare.com", "farm123", UserRole.FARMACEUTICO, "Farmacéutica"),
            seed("Pedro Rojas", "bodega@cappucare.com", "bodega123", UserRole.BODEGUERO, "Encargado de bodega"),
            seed("Ana Soto", "visita@cappucare.com", "visita123", UserRole.VISITANTE, "Visitante")
        ).forEach { dao.insert(it) }
    }

    private fun seed(name: String, email: String, password: String, role: UserRole, jobTitle: String) =
        UserEntity(
            email = email,
            name = name,
            passwordHash = PasswordHasher.hash(password),
            role = role.name,
            jobTitle = jobTitle
        )

    private suspend fun authenticate(email: String, password: String): AppUser? {
        val entity = dao.getByEmail(email.trim().lowercase()) ?: return null
        if (entity.passwordHash != PasswordHasher.hash(password)) return null
        return entity.toAppUser()
    }

    fun login(email: String, password: String, onSuccess: () -> Unit) {
        val errors = validateLogin(email, password)
        if (errors.hasErrors) {
            _loginState.value = LoginUiState(errors = errors)
            return
        }
        viewModelScope.launch {
            _loginState.value = LoginUiState(loading = true)
            seedJob.join()
            val user = try {
                authenticate(email, password)
            } catch (e: Exception) {
                _loginState.value = LoginUiState(authError = "No se pudo iniciar sesión. Intenta nuevamente")
                return@launch
            }
            if (user == null) {
                _loginState.value = LoginUiState(authError = "Correo o contraseña incorrectos")
            } else {
                UserSession.start(user)
                _loginState.value = LoginUiState()
                onSuccess()
            }
        }
    }

    private val _registerState = MutableStateFlow(RegisterUiState())
    val registerState: StateFlow<RegisterUiState> = _registerState.asStateFlow()

    fun register(
        name: String,
        email: String,
        phone: String,
        password: String,
        confirm: String,
        onSuccess: () -> Unit
    ) {
        val errors = validateRegister(name, email, phone, password, confirm)
        if (errors.hasErrors) {
            _registerState.value = RegisterUiState(errors = errors)
            return
        }
        viewModelScope.launch {
            _registerState.value = RegisterUiState(loading = true)
            seedJob.join()
            val cleanEmail = email.trim().lowercase()
            try {
                if (dao.getByEmail(cleanEmail) != null) {
                    _registerState.value = RegisterUiState(
                        errors = validateRegister(name, email, phone, password, confirm, emailTaken = true)
                    )
                    return@launch
                }
                dao.insert(
                    UserEntity(
                        email = cleanEmail,
                        name = name.trim(),
                        passwordHash = PasswordHasher.hash(password),
                        role = UserRole.VISITANTE.name,
                        jobTitle = "Visitante",
                        phone = phone.trim()
                    )
                )
            } catch (e: Exception) {
                _registerState.value = RegisterUiState(authError = "No se pudo crear la cuenta. Intenta nuevamente")
                return@launch
            }
            _registerState.value = RegisterUiState()
            onSuccess()
        }
    }

    fun clearRegisterErrors() {
        _registerState.value = RegisterUiState()
    }

    fun clearLoginErrors() {
        _loginState.value = LoginUiState()
    }
}

class AuthViewModelFactory(
    private val database: AppDatabase
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(AuthViewModel::class.java)) {
            return AuthViewModel(database) as T
        }
        throw IllegalArgumentException("ViewModel desconocido: ${modelClass.name}")
    }
}