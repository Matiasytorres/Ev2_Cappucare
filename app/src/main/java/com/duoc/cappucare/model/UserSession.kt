package com.duoc.cappucare.model

enum class UserRole {
    ADMINISTRADOR,
    FARMACEUTICO,
    BODEGUERO,
    VISITANTE
}

data class AppUser(
    val name: String,
    val email: String,
    val role: UserRole,
    val jobTitle: String
)

object UserSession {
    var currentUser: AppUser? = null

    private val users = listOf(
        AppUser("Carlos Mendoza",  "admin@cappucare.com",    UserRole.ADMINISTRADOR, "Administrador del sistema"),
        AppUser("Laura Godoy",     "farmacia@cappucare.com", UserRole.FARMACEUTICO,  "Farmacéutica"),
        AppUser("Pedro Rojas",     "bodega@cappucare.com",   UserRole.BODEGUERO,     "Encargado de bodega"),
        AppUser("Ana Soto",        "visita@cappucare.com",   UserRole.VISITANTE,     "Visitante")
    )

    private val passwords = mapOf(
        "admin@cappucare.com"    to "admin123",
        "farmacia@cappucare.com" to "farm123",
        "bodega@cappucare.com"   to "bodega123",
        "visita@cappucare.com"   to "visita123"
    )

    fun login(email: String, password: String): AppUser? {
        val trimmedEmail = email.trim().lowercase()
        val correctPassword = passwords[trimmedEmail] ?: return null
        if (password != correctPassword) return null
        val user = users.find { it.email == trimmedEmail } ?: return null
        currentUser = user
        return user
    }

    fun logout() {
        currentUser = null
    }

    fun canAddProducts(): Boolean {
        val role = currentUser?.role ?: return false
        return role == UserRole.ADMINISTRADOR || role == UserRole.FARMACEUTICO
    }

    fun canRegisterMovements(): Boolean {
        val role = currentUser?.role ?: return false
        return role == UserRole.ADMINISTRADOR || role == UserRole.FARMACEUTICO || role == UserRole.BODEGUERO
    }

    fun canDeleteProducts(): Boolean {
        return currentUser?.role == UserRole.ADMINISTRADOR
    }
}