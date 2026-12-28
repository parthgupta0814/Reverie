package com.parth.reverie

import android.app.Application
import com.parth.reverie.core.notifications.TimeCapsuleNotificationScheduler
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
