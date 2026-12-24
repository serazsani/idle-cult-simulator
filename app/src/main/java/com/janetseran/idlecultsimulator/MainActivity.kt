package com.janetseran.idlecultsimulator

import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.activity.result.contract.ActivityResultContracts
import com.janetseran.idlecultsimulator.ui.GameViewModel
import com.janetseran.idlecultsimulator.ui.MainScreen
import com.janetseran.idlecultsimulator.ui.theme.IdleCultSimulatorTheme

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

    private val googleSignInLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        val authResult = viewModel.googleAuthManager.handleSignInResult(data)
        viewModel.onGoogleSignInResult(authResult)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        viewModel.checkGoogleAuthOnStartup(this)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }

        enableEdgeToEdge()
        hideSystemBars()

        setContent {
            IdleCultSimulatorTheme {
                MainScreen(
                    viewModel = viewModel,
                    onLaunchGoogleSignIn = { googleSignInLauncher.launch(viewModel.googleAuthManager.getSignInIntent()) }
                )
            }
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) {
            hideSystemBars()
        }
    }

    private fun hideSystemBars() {
        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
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
