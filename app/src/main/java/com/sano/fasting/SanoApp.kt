package com.sano.fasting

import android.app.Application
import com.sano.fasting.notify.NotificationHelper

class SanoApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        NotificationHelper.createChannels(this)
        container.start()
    }
}
