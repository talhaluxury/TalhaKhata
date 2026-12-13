package com.talhaluxury.talhakhata

import android.graphics.Color
import android.os.Bundle
import java.time.LocalDate
import kotlinx.coroutines.launch
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.talhaluxury.talhakhata.data.prefs.ThemeMode
import com.talhaluxury.talhakhata.ui.navigation.TalhaKhataNavHost
import com.talhaluxury.talhakhata.ui.splash.SplashScreen
import com.talhaluxury.talhakhata.ui.theme.TalhaKhataTheme

class MainActivity : ComponentActivity() {
    /** Leaving the app is the moment to save the day's work into the backup folder. */
    override fun onStop() {
        super.onStop()
        val app = application as TalhaKhataApp
        app.appScope.launch { app.container.backup.backupIfChanged(LocalDate.now()) }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val container = (application as TalhaKhataApp).container
        setContent {
            val mode by container.theme.mode.collectAsStateWithLifecycle()
            val dark = when (mode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            var splash by rememberSaveable { mutableStateOf(true) }

            // Status bar icons follow the app theme; the splash background is always dark.
            DisposableEffect(dark, splash) {
                val darkBars = dark || splash
                val style = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkBars }
                enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT), navigationBarStyle = style)
                onDispose { }
            }

            TalhaKhataTheme(darkTheme = dark) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    Crossfade(targetState = splash, animationSpec = tween(400), label = "splash") { showSplash ->
                        if (showSplash) {
                            SplashScreen(onFinished = { splash = false })
                        } else {
                            TalhaKhataNavHost(container)
                        }
                    }
                }
            }
        }
    }
}
