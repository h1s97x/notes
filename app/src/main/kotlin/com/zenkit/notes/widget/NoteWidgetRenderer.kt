package com.zenkit.notes.widget

import android.app.PendingIntent
import android.content.Context
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import com.zenkit.notes.R
import com.zenkit.notes.domain.Note
import com.zenkit.notes.domain.NoteText
import com.zenkit.notes.domain.NoteTime
import com.zenkit.notes.domain.NoteTimeKind
import java.time.ZoneId

/** Builds RemoteViews for one widget without relying on any third-party runtime. */
object NoteWidgetRenderer {
    fun render(
        context: Context,
        widgetId: Int,
        config: NoteWidgetConfig,
        notes: List<Note>,
        loadFailed: Boolean,
        minHeightDp: Int = 0,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): RemoteViews {
        val layout = if (config.transparent) R.layout.widget_note_transparent else R.layout.widget_note
        val views = RemoteViews(context.packageName, layout)
        val appIntent = NoteWidgetIntents.openApp(context, widgetId)
        views.setOnClickPendingIntent(R.id.widget_root, appIntent)
        views.setOnClickPendingIntent(R.id.widget_header_row, appIntent)
        views.setOnClickPendingIntent(R.id.widget_header, appIntent)
        views.setOnClickPendingIntent(R.id.widget_new, NoteWidgetIntents.newNote(context, widgetId, NoteWidgetIntents.SLOT_NEW))
        views.setViewVisibility(R.id.widget_rows, View.GONE)
        views.setViewVisibility(R.id.widget_single, View.GONE)
        views.setViewVisibility(R.id.widget_empty, View.GONE)
        views.setViewVisibility(R.id.widget_single_missing, View.GONE)
        views.setViewVisibility(R.id.widget_load_failed, View.GONE)

        if (loadFailed) {
            views.setViewVisibility(R.id.widget_load_failed, View.VISIBLE)
            views.setOnClickPendingIntent(R.id.widget_load_failed, appIntent)
            return views
        }
        when (config.mode) {
            NoteWidgetMode.SINGLE -> bindSingle(context, views, widgetId, config, notes, now, zone, appIntent)
            NoteWidgetMode.RECENT -> bindRecent(context, views, widgetId, config, notes, minHeightDp, now, zone)
        }
        return views
    }

    private fun bindRecent(
        context: Context,
        views: RemoteViews,
        widgetId: Int,
        config: NoteWidgetConfig,
        notes: List<Note>,
        minHeightDp: Int,
        now: Long,
        zone: ZoneId,
    ) {
        val limit = NoteWidgetContent.rowLimit(minHeightDp)
        val rows = NoteWidgetContent.recentRows(config, notes, limit)
        if (rows.isEmpty()) {
            views.setViewVisibility(R.id.widget_empty, View.VISIBLE)
            views.setOnClickPendingIntent(
                R.id.widget_empty,
                NoteWidgetIntents.newNote(context, widgetId, NoteWidgetIntents.SLOT_NEW),
            )
            return
        }
        val untitled = context.getString(R.string.note_untitled)
        views.setViewVisibility(R.id.widget_rows, View.VISIBLE)
        views.removeAllViews(R.id.widget_rows)
        rows.forEachIndexed { index, row ->
            val item = RemoteViews(context.packageName, R.layout.widget_note_row)
            item.setTextViewText(R.id.widget_row_title, row.title.ifEmpty { untitled })
            item.setTextViewText(R.id.widget_row_meta, rowMeta(context, row.updatedAt, row.preview, now, zone))
            item.setTextViewTextSize(R.id.widget_row_title, TypedValue.COMPLEX_UNIT_SP, config.fontSize.titleSp)
            item.setTextViewTextSize(R.id.widget_row_meta, TypedValue.COMPLEX_UNIT_SP, config.fontSize.metaSp)
            item.setOnClickPendingIntent(
                R.id.widget_row_root,
                NoteWidgetIntents.openNote(context, widgetId, index, row.noteId),
            )
            views.addView(R.id.widget_rows, item)
        }
    }

    private fun bindSingle(
        context: Context,
        views: RemoteViews,
        widgetId: Int,
        config: NoteWidgetConfig,
        notes: List<Note>,
        now: Long,
        zone: ZoneId,
        appIntent: PendingIntent,
    ) {
        val note = NoteWidgetContent.singleNote(config, notes)
        if (note == null) {
            views.setViewVisibility(R.id.widget_single_missing, View.VISIBLE)
            views.setOnClickPendingIntent(R.id.widget_single_missing, appIntent)
            return
        }
        val untitled = context.getString(R.string.note_untitled)
        val title = NoteText.displayTitle(note.title, note.blocks).ifEmpty { untitled }
        val preview = NoteText.preview(note.title, note.blocks, maxCodePoints = SINGLE_PREVIEW_MAX_CODE_POINTS)
        views.setViewVisibility(R.id.widget_single, View.VISIBLE)
        views.setTextViewText(R.id.widget_single_title, title)
        views.setTextViewTextSize(R.id.widget_single_title, TypedValue.COMPLEX_UNIT_SP, config.fontSize.titleSp)
        views.setViewVisibility(R.id.widget_single_preview, if (preview.isEmpty()) View.GONE else View.VISIBLE)
        views.setTextViewText(R.id.widget_single_preview, preview)
        views.setTextViewTextSize(R.id.widget_single_preview, TypedValue.COMPLEX_UNIT_SP, config.fontSize.bodySp)
        views.setTextViewText(R.id.widget_single_meta, relativeTime(context, note.updatedAt, now, zone))
        views.setTextViewTextSize(R.id.widget_single_meta, TypedValue.COMPLEX_UNIT_SP, config.fontSize.metaSp)
        views.setOnClickPendingIntent(
            R.id.widget_single_card,
            NoteWidgetIntents.openNote(context, widgetId, 0, note.id),
        )
    }

    private fun rowMeta(context: Context, updatedAt: Long, preview: String, now: Long, zone: ZoneId): String {
        val time = relativeTime(context, updatedAt, now, zone)
        if (preview.isEmpty()) return time
        return context.getString(R.string.widget_row_meta, time, preview)
    }

    private fun relativeTime(context: Context, timestamp: Long, now: Long, zone: ZoneId): String {
        val label = NoteTime.label(timestamp, now, zone)
        return when (label.kind) {
            NoteTimeKind.TODAY -> context.getString(R.string.time_today, label.time)
            NoteTimeKind.YESTERDAY -> context.getString(R.string.time_yesterday, label.time)
            NoteTimeKind.THIS_YEAR -> context.getString(R.string.time_this_year, label.month, label.day, label.time)
            NoteTimeKind.EARLIER -> context.getString(
                R.string.time_earlier,
                label.year,
                label.month,
                label.day,
                label.time,
            )
        }
    }

    private const val SINGLE_PREVIEW_MAX_CODE_POINTS = 160
}
