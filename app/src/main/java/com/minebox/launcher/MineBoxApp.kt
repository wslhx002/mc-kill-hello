package com.minebox.launcher

import android.app.Application
import com.minebox.launcher.data.di.ServiceLocator

class MineBoxApp : Application() {
    override fun onCreate() {
        super.onCreate()
        ServiceLocator.init(this)
    }
}
