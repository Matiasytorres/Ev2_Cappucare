package com.duoc.cappucare

import com.duoc.cappucare.data.model.GlobalHealthStats
import com.duoc.cappucare.data.remote.HealthApiService
import com.duoc.cappucare.repository.HealthRepository
import com.duoc.cappucare.viewmodel.HealthUiState
import com.duoc.cappucare.viewmodel.HealthViewModel
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.DisplayName
import org.junit.jupiter.api.Test

@OptIn(ExperimentalCoroutinesApi::class)
@DisplayName("API externa (HealthRepository + HealthViewModel)")
class HealthTest {

    private val stats = GlobalHealthStats(cases = 100, deaths = 5, recovered = 90, active = 5)

    @BeforeEach fun setUp() { Dispatchers.setMain(UnconfinedTestDispatcher()) }
    @AfterEach fun tearDown() { Dispatchers.resetMain() }

    @Test
    @DisplayName("repository: devuelve success cuando la API responde")
    fun repo_success() = runTest {
        val api = mockk<HealthApiService>()
        coEvery { api.getGlobalStats() } returns stats
        val result = HealthRepository(api).getGlobalStats()
        assertTrue(result.isSuccess)
        assertEquals(stats, result.getOrNull())
    }

    @Test
    @DisplayName("repository: devuelve failure cuando la API lanza excepción")
    fun repo_failure() = runTest {
        val api = mockk<HealthApiService>()
        coEvery { api.getGlobalStats() } throws RuntimeException("sin red")
        val result = HealthRepository(api).getGlobalStats()
        assertTrue(result.isFailure)
    }

    @Test
    @DisplayName("viewModel: expone Success con los datos")
    fun vm_success() = runTest {
        val api = mockk<HealthApiService>()
        coEvery { api.getGlobalStats() } returns stats
        val vm = HealthViewModel(HealthRepository(api))
        assertEquals(HealthUiState.Success(stats), vm.uiState.value)
    }

    @Test
    @DisplayName("viewModel: expone Error con el mensaje cuando falla")
    fun vm_error() = runTest {
        val api = mockk<HealthApiService>()
        coEvery { api.getGlobalStats() } throws RuntimeException("sin red")
        val vm = HealthViewModel(HealthRepository(api))
        assertEquals(HealthUiState.Error("sin red"), vm.uiState.value)
    }
}