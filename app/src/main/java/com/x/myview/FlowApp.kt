package com.x.myview

import android.app.Application
import com.x.myview.di.AppContainer
import com.x.myview.reminders.Reminders
import com.x.myview.steps.StepWorker

class FlowApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        com.x.myview.watch.WatchStore.init(this)
        com.x.myview.data.ProfileStore.init(this)
        com.x.myview.data.CompeteStore.init(this)
        Reminders.ensureChannels(this)
        Reminders.scheduleAllAsync(this)
        if (container.stepTracker.isSupported) {
            StepWorker.schedule(this)
            com.x.myview.steps.StepService.startIfEnabled(this)
        }
    }
}
