package com.reverie.app

import android.app.Application
import com.reverie.app.core.notifications.TimeCapsuleNotificationScheduler
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class ReverieApplication : Application() {
    @Inject
    lateinit var timeCapsuleNotificationScheduler: TimeCapsuleNotificationScheduler

    override fun onCreate() {
        super.onCreate()
        timeCapsuleNotificationScheduler.ensureMaintenanceScheduled()
    }
}
