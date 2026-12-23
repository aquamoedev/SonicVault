package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.SonicVaultRoot
import com.example.ui.theme.SonicVaultTheme
import com.example.ui.viewmodel.SonicViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as SonicVaultApp
        setContent {
            val viewModel: SonicViewModel = viewModel(factory = SonicViewModel.factory(app))
            val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
            SonicVaultTheme(themeMode = themeMode) {
                SonicVaultRoot(viewModel = viewModel)
            }
        }
    }
}
