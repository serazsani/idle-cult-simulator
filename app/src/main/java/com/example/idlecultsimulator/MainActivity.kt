package com.example.idlecultsimulator

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.idlecultsimulator.ui.GameViewModel
import com.example.idlecultsimulator.ui.MainScreen
import com.example.idlecultsimulator.ui.theme.IdleCultSimulatorTheme

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IdleCultSimulatorTheme {
                MainScreen(viewModel = viewModel)
            }
        }
    }

    override fun onPause() {
        super.onPause()
        viewModel.saveGame()
    }

    override fun onStop() {
        super.onStop()
        viewModel.saveGame()
    }
}
