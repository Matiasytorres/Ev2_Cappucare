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