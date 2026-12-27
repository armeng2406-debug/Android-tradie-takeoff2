package com.tradietakeoff

import android.app.Application
import com.tradietakeoff.data.AppDatabase
import com.tradietakeoff.data.TakeoffRepository

class AppContainer(application: Application) {
    val database: AppDatabase by lazy { AppDatabase.getInstance(application) }
    val repository: TakeoffRepository by lazy { TakeoffRepository(application, database) }
}

class TradieTakeoffApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
