package com.duoc.cappucare.model

internal val EMAIL_REGEX = Regex("^[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")

data class LoginErrors(
    val email: String? = null,
    val password: String? = null
) {
    val hasErrors: Boolean get() = email != null || password != null
}

fun validateLogin(email: String, password: String) = LoginErrors(
    email = when {
        email.isBlank() -> "Ingresa tu correo"
        !EMAIL_REGEX.matches(email.trim()) -> "El correo no es válido"
        else -> null
    },
    password = if (password.isBlank()) "Ingresa tu contraseña" else null
)

private val NAME_REGEX = Regex("^[\\p{L} .'-]+$")
private val PHONE_REGEX = Regex("^\\+?[0-9 ]{8,15}$")

data class RegisterErrors(
    val name: String? = null,
    val email: String? = null,
    val phone: String? = null,
    val password: String? = null,
    val confirm: String? = null
) {
    val hasErrors: Boolean
        get() = listOf(name, email, phone, password, confirm).any { it != null }
}

fun validateRegister(
    name: String,
    email: String,
    phone: String,
    password: String,
    confirm: String,
    emailTaken: Boolean = false
) = RegisterErrors(
    name = nameError(name),
    email = when {
        email.isBlank() -> "El correo es obligatorio"
        !EMAIL_REGEX.matches(email.trim()) -> "El correo no es válido"
        emailTaken -> "Este correo ya está registrado"
        else -> null
    },
    phone = phoneError(phone),
    password = passwordError(password),
    confirm = confirmError(password, confirm)
)

internal fun passwordError(password: String): String? = when {
    password.isBlank() -> "La contraseña es obligatoria"
    password.length < 6 -> "Mínimo 6 caracteres"
    password.none { it.isLetter() } || password.none { it.isDigit() } -> "Debe incluir letras y números"
    else -> null
}

internal fun confirmError(password: String, confirm: String): String? = when {
    confirm.isBlank() -> "Confirma tu contraseña"
    confirm != password -> "Las contraseñas no coinciden"
    else -> null
}

data class RecoverErrors(
    val email: String? = null,
    val code: String? = null,
    val password: String? = null,
    val confirm: String? = null
) {
    val hasErrors: Boolean
        get() = listOf(email, code, password, confirm).any { it != null }
}

fun validateRecoverEmail(email: String): String? = when {
    email.isBlank() -> "Ingresa tu correo"
    !EMAIL_REGEX.matches(email.trim()) -> "El correo no es válido"
    else -> null
}

fun validateReset(code: String, expectedCode: String, password: String, confirm: String) = RecoverErrors(
    code = when {
        code.isBlank() -> "Ingresa el código"
        code.trim().length != 6 || code.trim().any { !it.isDigit() } -> "El código tiene 6 dígitos"
        code.trim() != expectedCode -> "Código incorrecto"
        else -> null
    },
    password = passwordError(password),
    confirm = confirmError(password, confirm)
)

internal fun nameError(name: String): String? = when {
    name.isBlank() -> "El nombre es obligatorio"
    name.trim().length < 3 -> "Escribe al menos 3 caracteres"
    !NAME_REGEX.matches(name.trim()) -> "Usa solo letras y espacios"
    else -> null
}

internal fun phoneError(phone: String): String? =
    if (phone.isNotBlank() && !PHONE_REGEX.matches(phone.trim())) {
        "Teléfono no válido (8 a 15 dígitos)"
    } else null

data class ProfileErrors(
    val name: String? = null,
    val phone: String? = null
) {
    val hasErrors: Boolean get() = name != null || phone != null
}

fun validateProfile(name: String, phone: String) = ProfileErrors(
    name = nameError(name),
    phone = phoneError(phone)
)

data class PasswordChangeErrors(
    val current: String? = null,
    val password: String? = null,
    val confirm: String? = null
) {
    val hasErrors: Boolean get() = current != null || password != null || confirm != null
}

fun validateChangePassword(current: String, newPassword: String, confirm: String) = PasswordChangeErrors(
    current = if (current.isBlank()) "Ingresa tu contraseña actual" else null,
    password = when {
        passwordError(newPassword) != null -> passwordError(newPassword)
        newPassword == current -> "Debe ser distinta a la actual"
        else -> null
    },
    confirm = confirmError(newPassword, confirm)
)