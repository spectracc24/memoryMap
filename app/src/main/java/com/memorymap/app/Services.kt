package com.memorymap.app

import android.app.Application
import com.memorymap.app.data.Prefs
import com.memorymap.app.data.ProjectRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

object Services {
    lateinit var repo: ProjectRepository
    lateinit var prefs: Prefs

    /** Scope for background saves that must outlive a screen (autosave, thumbnails). */
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
}

class MemoryMapApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Services.repo = ProjectRepository(this)
        Services.prefs = Prefs(this)
        Services.prefs.applyTheme()
    }
}
