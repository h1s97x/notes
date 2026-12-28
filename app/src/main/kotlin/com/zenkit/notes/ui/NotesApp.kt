package com.zenkit.notes.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.zenkit.notes.R

@Composable
fun NotesApp(viewModel: NotesViewModel) {
    val homeState by viewModel.homeState.collectAsStateWithLifecycle()
    val editorState by viewModel.editorState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.events.collect { event ->
            when (event) {
                NotesEvent.NOTE_DELETED -> {
                    snackbarHostState.currentSnackbarData?.dismiss()
                    snackbarHostState.showSnackbar(context.getString(R.string.deleted_snackbar))
                }
            }
        }
    }

    BackHandler(enabled = editorState != null) {
        viewModel.closeEditor()
    }

    val editor = editorState
    if (editor != null) {
        EditorScreen(
            state = editor,
            availableTags = homeState.allTags,
            onBack = viewModel::closeEditor,
            onTitleChange = viewModel::onTitleChange,
            onContentChange = viewModel::onContentChange,
            onTagsInputChange = viewModel::onTagsInputChange,
            onAddTag = viewModel::onAddTag,
            onRemoveTag = viewModel::onRemoveTag,
            onTogglePin = viewModel::togglePinned,
            onDeleteConfirmed = viewModel::deleteCurrentNote,
        )
    } else {
        HomeScreen(
            state = homeState,
            snackbarHostState = snackbarHostState,
            onQueryChange = viewModel::onQueryChange,
            onTagSelected = viewModel::onTagSelected,
            onOpenNote = viewModel::openNote,
            onNewNote = viewModel::openNewNote,
            onTogglePin = viewModel::toggleNotePinned,
            onDeleteNote = viewModel::deleteNote,
        )
    }
}
