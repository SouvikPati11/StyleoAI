package com.styleoai.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.styleoai.app.data.remote.FirebaseBootstrap
import com.styleoai.app.data.remote.StyleoMessagingService
import com.styleoai.app.ui.navigation.StyleoNavApp
import com.styleoai.app.ui.theme.StyleoAITheme
import com.styleoai.app.viewmodel.StyleoViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        FirebaseBootstrap.initializeAppCheck(this)
        StyleoMessagingService.ensureChannel(this)
        enableEdgeToEdge()
        setContent {
            val styleoViewModel: StyleoViewModel = viewModel()
            val themeMode by styleoViewModel.themeMode.collectAsStateWithLifecycle()
            StyleoAITheme(themeMode = themeMode) {
                StyleoNavApp(viewModel = styleoViewModel)
            }
        }
    }
}
