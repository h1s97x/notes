package com.zenkit.notes.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.zenkit.notes.MainActivity

/** Explicit PendingIntents that open the app, a specific note or a new note from a widget. */
object NoteWidgetIntents {
    const val ACTION_OPEN_NOTE = "com.zenkit.notes.action.OPEN_NOTE"
    const val ACTION_NEW_NOTE = "com.zenkit.notes.action.NEW_NOTE"
    const val EXTRA_NOTE_ID = "com.zenkit.notes.extra.NOTE_ID"

    const val SLOT_NEW = 8
    const val SLOT_APP = 9

    fun openNote(context: Context, widgetId: Int, slot: Int, noteId: Long): PendingIntent {
        val intent = baseIntent(context).apply {
            action = ACTION_OPEN_NOTE
            putExtra(EXTRA_NOTE_ID, noteId)
        }
        return pending(context, requestCode(widgetId, slot), intent)
    }

    fun newNote(context: Context, widgetId: Int, slot: Int = SLOT_NEW): PendingIntent {
        val intent = baseIntent(context).apply { action = ACTION_NEW_NOTE }
        return pending(context, requestCode(widgetId, slot), intent)
    }

    fun openApp(context: Context, widgetId: Int, slot: Int = SLOT_APP): PendingIntent {
        val intent = baseIntent(context)
        return pending(context, requestCode(widgetId, slot), intent)
    }

    private fun baseIntent(context: Context): Intent = Intent(context, MainActivity::class.java).apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
    }

    private fun pending(context: Context, requestCode: Int, intent: Intent): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun requestCode(widgetId: Int, slot: Int): Int = (widgetId shl 4) or slot
}
