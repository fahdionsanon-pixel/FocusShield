package com.focusshield.app

import android.app.Application
import com.focusshield.app.data.FocusShieldDatabase
import com.focusshield.app.data.FocusShieldRepository
import com.focusshield.app.data.SettingsDataStore

class FocusShieldApp : Application() {

    val database: FocusShieldDatabase by lazy {
        FocusShieldDatabase.getInstance(this)
    }

    val settingsDataStore: SettingsDataStore by lazy {
        SettingsDataStore(this)
    }

    val repository: FocusShieldRepository by lazy {
        FocusShieldRepository(
            interceptionEventDao = database.interceptionEventDao(),
            focusSessionDao = database.focusSessionDao(),
            settingsDataStore = settingsDataStore
        )
    }
}
