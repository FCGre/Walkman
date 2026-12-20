package com.example.di

import android.app.Application
import com.example.data.KuroDeckPreferences
import com.example.data.db.WalkmanDatabase
import com.example.data.db.WalkmanLibraryRepository
import com.example.viewmodel.BatchMetadataSyncCoordinator

/**
 * Lightweight manual Dependency Injection container (zero reflection / zero Hilt overhead).
 * Centralizes shared application-scoped repositories, preferences, and coordinators so
 * ViewModels and unit tests can construct or substitute dependencies cleanly.
 */
class WalkmanAppContainer(
    val application: Application
) {
    val database: WalkmanDatabase by lazy {
        WalkmanDatabase.getInstance(application)
    }

    val libraryRepository: WalkmanLibraryRepository by lazy {
        WalkmanLibraryRepository(database.walkmanDao())
    }

    val preferences: KuroDeckPreferences by lazy {
        KuroDeckPreferences(application)
    }

    internal val batchMetadataSyncCoordinator: BatchMetadataSyncCoordinator by lazy {
        BatchMetadataSyncCoordinator(application, libraryRepository)
    }

    internal val replayGainScanCoordinator: com.example.viewmodel.ReplayGainScanCoordinator by lazy {
        com.example.viewmodel.ReplayGainScanCoordinator(application, libraryRepository)
    }
}
