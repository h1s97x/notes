package com.zenkit.notes

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkit.notes.domain.ThemeMode
import com.zenkit.notes.ui.NotesApp
import com.zenkit.notes.ui.NotesViewModel
import com.zenkit.notes.ui.theme.NotesTheme

class MainActivity : ComponentActivity() {
    private val viewModel: NotesViewModel by viewModels {
        val container = (application as NotesApplication).container
        NotesViewModel.factory(
            store = container.noteRepository,
            settingsStore = container.settingsStore,
            imageStore = container.imageStore,
            exporter = container.exportRenderer,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            val darkTheme = when (settings.themeMode) {
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
            }
            // Keep status / navigation bar icon contrast in sync with the in-app theme,
            // including when the user forces light or dark against the system setting.
            LaunchedEffect(darkTheme) {
                enableEdgeToEdge(
                    statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                    navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT) { darkTheme },
                )
            }
            NotesTheme(darkTheme = darkTheme, fontScale = settings.fontSize.scale) {
                NotesApp(
                    viewModel = viewModel,
                    imageStore = (application as NotesApplication).container.imageStore,
                )
            }
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.saveNow()
    }
}
