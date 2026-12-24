package com.prefixguard.app

import android.app.Application
import com.prefixguard.app.data.db.AppDatabase
import com.prefixguard.app.data.prefs.AppSettingsRepository
import com.prefixguard.app.data.repository.CallBlockerRepository
import com.prefixguard.app.domain.CallDecisionEngine
import com.prefixguard.app.service.BlockedNotificationHelper

class PrefixGuardApp : Application() {

    lateinit var repository: CallBlockerRepository
        private set

    val decisionEngine: CallDecisionEngine by lazy { CallDecisionEngine() }

    override fun onCreate() {
        super.onCreate()
        val database = AppDatabase.getInstance(this)
        val settings = AppSettingsRepository(this)
        repository = CallBlockerRepository(database, settings)
        BlockedNotificationHelper.ensureChannel(this)
    }
}
