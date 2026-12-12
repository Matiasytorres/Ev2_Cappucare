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
    val jobTitle: String,
    val phone: String = ""
)

object UserSession {
    var currentUser: AppUser? = null
        private set

    fun start(user: AppUser) {
        currentUser = user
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