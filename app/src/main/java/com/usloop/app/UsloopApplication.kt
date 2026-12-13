package com.usloop.app

import android.app.Application
import com.usloop.app.data.local.AppDatabase
import com.usloop.app.data.local.AppPreferences
import com.usloop.app.data.local.ClipRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class UsloopApplication : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val database: AppDatabase by lazy { AppDatabase.getInstance(this) }
    val preferences: AppPreferences by lazy { AppPreferences(this) }
    val clipRepository: ClipRepository by lazy {
        ClipRepository(this, database.clipDao(), database.vlogDao())
    }

    override fun onCreate() {
        super.onCreate()
        applicationScope.launch {
            clipRepository.deleteUnsavedAndOrphanedClips()
        }
    }
}
