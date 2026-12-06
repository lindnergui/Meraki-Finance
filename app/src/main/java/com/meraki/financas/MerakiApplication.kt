package com.meraki.financas

import android.app.Application
import com.meraki.financas.data.diagnostics.LocalCrashLogger
import com.meraki.financas.data.local.DatabaseSeeder
import com.meraki.financas.di.appModule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import org.koin.android.ext.android.inject
import org.koin.android.ext.koin.androidContext
import org.koin.android.ext.koin.androidLogger
import org.koin.core.context.startKoin

class MerakiApplication : Application() {

    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val databaseSeeder: DatabaseSeeder by inject()

    override fun onCreate() {
        super.onCreate()
        LocalCrashLogger(this).install()
        startKoin {
            androidLogger()
            androidContext(this@MerakiApplication)
            modules(appModule)
        }
        applicationScope.launch {
            databaseSeeder.seedIfEmpty()
        }
    }
}
