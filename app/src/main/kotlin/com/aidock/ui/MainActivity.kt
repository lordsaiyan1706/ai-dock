package com.aidock.ui

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aidock.data.ThemeMode
import com.aidock.ui.screens.HomeScreen
import com.aidock.ui.screens.SettingsScreen
import com.aidock.ui.theme.AiDockTheme
import com.aidock.ui.theme.isDark

open class MainActivity : ComponentActivity() {

    protected val viewModel: MainViewModel by viewModels()

    /** Overridden by [WidgetConfigureActivity] to show a "Done" action. */
    protected open val onDone: (() -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContent { App() }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshDeviceState()
    }

    @Composable
    private fun App() {
        val settings by viewModel.settings.collectAsStateWithLifecycle()
        val installed by viewModel.installed.collectAsStateWithLifecycle()
        val placed by viewModel.placedWidgets.collectAsStateWithLifecycle()
        val current = settings
        val dark = current?.let { isDark(it.theme) } ?: isDark(ThemeMode.SYSTEM)

        LaunchedEffect(dark) {
            val style = if (dark) SystemBarStyle.dark(Color.TRANSPARENT)
            else SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
            enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
        }

        AiDockTheme(dark = dark) {
            Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                if (current == null) return@Surface
                var screen by rememberSaveable { mutableStateOf(Screen.Home) }
                BackHandler(enabled = screen == Screen.Settings) { screen = Screen.Home }
                Crossfade(targetState = screen, label = "screen") { s ->
                    when (s) {
                        Screen.Home -> HomeScreen(
                            settings = current,
                            installed = installed,
                            placedWidgets = placed,
                            canPinWidget = viewModel.canPinWidget,
                            vm = viewModel,
                            onOpenSettings = { screen = Screen.Settings },
                            onDone = onDone,
                        )
                        Screen.Settings -> SettingsScreen(
                            settings = current,
                            vm = viewModel,
                            onBack = { screen = Screen.Home },
                        )
                    }
                }
            }
        }
    }

    private enum class Screen { Home, Settings }
}
