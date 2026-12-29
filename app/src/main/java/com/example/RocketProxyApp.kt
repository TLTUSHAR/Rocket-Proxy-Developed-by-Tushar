package com.example

import android.app.Application
import com.example.data.RocketDatabase
import com.example.data.RocketRepository
import com.example.data.SettingsStore

class AppContainer(application: Application) {
    private val database: RocketDatabase by lazy { RocketDatabase.getInstance(application) }
    private val settingsStore: SettingsStore by lazy { SettingsStore(application) }
    val repository: RocketRepository by lazy { RocketRepository(database, settingsStore) }
}

class RocketProxyApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
