package com.zenkit.notes

import android.app.Application
import com.zenkit.notes.data.AppContainer

class NotesApplication : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        container.startWidgetSync()
    }
}
