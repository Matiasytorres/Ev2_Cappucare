package com.duoc.cappucare

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.duoc.cappucare.data.AppDatabase
import com.duoc.cappucare.data.remote.ApiClient
import com.duoc.cappucare.ui.navigation.AppNavHost
import com.duoc.cappucare.ui.theme.CappucareTheme
import com.duoc.cappucare.viewmodel.CappucareViewModel
import com.duoc.cappucare.viewmodel.CappucareViewModelFactory
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private val database by lazy { AppDatabase.getDatabase(applicationContext) }
    private val viewModel: CappucareViewModel by viewModels {
        CappucareViewModelFactory(database, ApiClient.api)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Sincroniza al abrir y luego cada 5 segundos mientras la app esté visible
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                var first = true
                while (true) {
                    viewModel.syncFromServer(silent = !first)
                    first = false
                    delay(5_000)
                }
            }
        }

        setContent {
            CappucareTheme {
                AppNavHost(viewModel)
            }
        }
    }
}