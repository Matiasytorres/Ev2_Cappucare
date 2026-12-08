package com.duoc.cappucare.repository

import com.duoc.cappucare.data.model.GlobalHealthStats
import com.duoc.cappucare.data.remote.HealthApiService
import com.duoc.cappucare.data.remote.RetrofitInstance

class HealthRepository(
    private val api: HealthApiService = RetrofitInstance.healthApi
) {
    suspend fun getGlobalStats(): Result<GlobalHealthStats> {
        return try {
            Result.success(api.getGlobalStats())
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}