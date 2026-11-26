package com.stickbridge.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.stickbridge.domain.model.AppSettings
import com.stickbridge.domain.repository.SettingsRepository
import com.stickbridge.presentation.theme.StickBridgeTheme
import com.stickbridge.presentation.ui.StickBridgeNavHost
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by settingsRepository.observeSettings()
                .collectAsStateWithLifecycle(initialValue = AppSettings())

            StickBridgeTheme(themeMode = settings.themeMode) {
                StickBridgeNavHost()
            }
        }
    }
}
