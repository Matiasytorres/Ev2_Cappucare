package com.duoc.cappucare.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.duoc.cappucare.data.AppDatabase
import com.duoc.cappucare.data.UserEntity
import com.duoc.cappucare.data.toAppUser
import com.duoc.cappucare.model.AppUser
import com.duoc.cappucare.model.LoginErrors
import com.duoc.cappucare.model.PasswordChangeErrors
import com.duoc.cappucare.model.PasswordHasher
import com.duoc.cappucare.model.ProfileErrors
import com.duoc.cappucare.model.RecoverErrors
import com.duoc.cappucare.model.RegisterErrors
import com.duoc.cappucare.model.UserRole
import com.duoc.cappucare.model.UserSession
import com.duoc.cappucare.model.validateChangePassword
import com.duoc.cappucare.model.validateLogin
import com.duoc.cappucare.model.validateProfile
import com.duoc.cappucare.model.validateRecoverEmail
import com.duoc.cappucare.model.validateRegister
import com.duoc.cappucare.model.validateReset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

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

enum class RecoverStep { EMAIL, RESET }

data class RecoverUiState(
    val step: RecoverStep = RecoverStep.EMAIL,
    val errors: RecoverErrors = RecoverErrors(),
    val authError: String? = null,
    val loading: Boolean = false,
    val demoCode: String? = null
)

data class ProfileUiState(
    val errors: ProfileErrors = ProfileErrors(),
    val authError: String? = null,
    val loading: Boolean = false
)

data class PasswordUiState(
    val errors: PasswordChangeErrors = PasswordChangeErrors(),
    val authError: String? = null,
    val loading: Boolean = false
)

class AuthViewModel(
    database: AppDatabase,
    private val codeGenerator: () -> String = { (100000..999999).random().toString() }
) : ViewModel() {

    private val dao = database.userDao()

    private val _loginState = MutableStateFlow(LoginUiState())
    val loginState: StateFlow<LoginUiState> = _loginState.asStateFlow()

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

    private val _recoverState = MutableStateFlow(RecoverUiState())
    val recoverState: StateFlow<RecoverUiState> = _recoverState.asStateFlow()

    private var pendingEmail: String? = null
    private var pendingCode: String? = null

    fun requestRecoveryCode(email: String) {
        val emailError = validateRecoverEmail(email)
        if (emailError != null) {
            _recoverState.value = RecoverUiState(errors = RecoverErrors(email = emailError))
            return
        }
        viewModelScope.launch {
            _recoverState.value = RecoverUiState(loading = true)
            seedJob.join()
            val cleanEmail = email.trim().lowercase()
            try {
                if (dao.getByEmail(cleanEmail) == null) {
                    _recoverState.value = RecoverUiState(
                        errors = RecoverErrors(email = "No existe una cuenta con este correo")
                    )
                    return@launch
                }
            } catch (e: Exception) {
                _recoverState.value = RecoverUiState(authError = "No se pudo enviar el código. Intenta nuevamente")
                return@launch
            }
            pendingEmail = cleanEmail
            pendingCode = codeGenerator()
            _recoverState.value = RecoverUiState(step = RecoverStep.RESET, demoCode = pendingCode)
        }
    }

    fun resetPassword(code: String, password: String, confirm: String, onSuccess: () -> Unit) {
        val email = pendingEmail
        val expected = pendingCode
        if (email == null || expected == null) {
            _recoverState.value = RecoverUiState(authError = "Solicita un código primero")
            return
        }
        val errors = validateReset(code, expected, password, confirm)
        if (errors.hasErrors) {
            _recoverState.value = _recoverState.value.copy(errors = errors, authError = null)
            return
        }
        viewModelScope.launch {
            _recoverState.value = _recoverState.value.copy(loading = true, errors = RecoverErrors(), authError = null)
            try {
                val user = dao.getByEmail(email) ?: throw IllegalStateException("Usuario no encontrado")
                dao.update(user.copy(passwordHash = PasswordHasher.hash(password)))
            } catch (e: Exception) {
                _recoverState.value = _recoverState.value.copy(
                    loading = false,
                    authError = "No se pudo cambiar la contraseña. Intenta nuevamente"
                )
                return@launch
            }
            pendingEmail = null
            pendingCode = null
            _recoverState.value = RecoverUiState()
            onSuccess()
        }
    }

    fun clearRecoverErrors() {
        _recoverState.value = _recoverState.value.copy(errors = RecoverErrors(), authError = null)
    }

    fun resetRecovery() {
        pendingEmail = null
        pendingCode = null
        _recoverState.value = RecoverUiState()
    }

    private val _profileState = MutableStateFlow(ProfileUiState())
    val profileState: StateFlow<ProfileUiState> = _profileState.asStateFlow()

    private val _passwordState = MutableStateFlow(PasswordUiState())
    val passwordState: StateFlow<PasswordUiState> = _passwordState.asStateFlow()

    fun updateProfile(name: String, phone: String, onSuccess: () -> Unit) {
        val session = UserSession.currentUser
        if (session == null) {
            _profileState.value = ProfileUiState(authError = "No hay una sesión activa")
            return
        }
        val errors = validateProfile(name, phone)
        if (errors.hasErrors) {
            _profileState.value = ProfileUiState(errors = errors)
            return
        }
        viewModelScope.launch {
            _profileState.value = ProfileUiState(loading = true)
            try {
                val entity = dao.getByEmail(session.email) ?: throw IllegalStateException("Usuario no encontrado")
                val updated = entity.copy(name = name.trim(), phone = phone.trim())
                dao.update(updated)
                UserSession.start(updated.toAppUser())
            } catch (e: Exception) {
                _profileState.value = ProfileUiState(authError = "No se pudieron guardar los cambios. Intenta nuevamente")
                return@launch
            }
            _profileState.value = ProfileUiState()
            onSuccess()
        }
    }

    fun changePassword(current: String, newPassword: String, confirm: String, onSuccess: () -> Unit) {
        val session = UserSession.currentUser
        if (session == null) {
            _passwordState.value = PasswordUiState(authError = "No hay una sesión activa")
            return
        }
        val errors = validateChangePassword(current, newPassword, confirm)
        if (errors.hasErrors) {
            _passwordState.value = PasswordUiState(errors = errors)
            return
        }
        viewModelScope.launch {
            _passwordState.value = PasswordUiState(loading = true)
            try {
                val entity = dao.getByEmail(session.email) ?: throw IllegalStateException("Usuario no encontrado")
                if (entity.passwordHash != PasswordHasher.hash(current)) {
                    _passwordState.value = PasswordUiState(
                        errors = PasswordChangeErrors(current = "La contraseña actual es incorrecta")
                    )
                    return@launch
                }
                dao.update(entity.copy(passwordHash = PasswordHasher.hash(newPassword)))
            } catch (e: Exception) {
                _passwordState.value = PasswordUiState(authError = "No se pudo cambiar la contraseña. Intenta nuevamente")
                return@launch
            }
            _passwordState.value = PasswordUiState()
            onSuccess()
        }
    }

    fun clearProfileErrors() {
        _profileState.value = ProfileUiState()
    }

    fun clearPasswordErrors() {
        _passwordState.value = PasswordUiState()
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