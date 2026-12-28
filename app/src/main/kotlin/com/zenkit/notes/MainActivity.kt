package com.zenkit.notes

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.zenkit.notes.ui.NotesApp
import com.zenkit.notes.ui.NotesViewModel
import com.zenkit.notes.ui.theme.NotesTheme

class MainActivity : ComponentActivity() {
    private val viewModel: NotesViewModel by viewModels {
        NotesViewModel.factory((application as NotesApplication).container.noteRepository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NotesTheme {
                NotesApp(viewModel = viewModel)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        viewModel.saveNow()
    }
}
