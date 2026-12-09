package com.duoc.cappucare.data

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.duoc.cappucare.model.AppUser
import com.duoc.cappucare.model.UserRole

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val email: String,
    val name: String,
    val passwordHash: String,
    val role: String,
    val jobTitle: String,
    val phone: String = ""
)

fun UserEntity.toAppUser() = AppUser(
    name = name,
    email = email,
    role = UserRole.valueOf(role),
    jobTitle = jobTitle,
    phone = phone
)