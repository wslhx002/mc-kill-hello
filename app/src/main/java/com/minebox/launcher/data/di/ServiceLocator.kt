package com.minebox.launcher.data.di

import android.app.Application
import android.content.Context
import com.minebox.launcher.data.download.DownloadManager
import com.minebox.launcher.data.repo.GameRepository
import com.minebox.launcher.data.repo.ModRepository
import com.minebox.launcher.data.runtime.RuntimeInstaller
import com.minebox.launcher.data.store.SettingsStore

object ServiceLocator {
    lateinit var app: Application
        private set
    lateinit var settingsStore: SettingsStore
        private set
    lateinit var downloadManager: DownloadManager
        private set
    lateinit var runtimeInstaller: RuntimeInstaller
        private set
    lateinit var gameRepository: GameRepository
        private set
    lateinit var modRepository: ModRepository
        private set

    fun init(context: Context) {
        app = context.applicationContext as Application
        downloadManager = DownloadManager()
        settingsStore = SettingsStore(context)
        runtimeInstaller = RuntimeInstaller(context, downloadManager, settingsStore)
        gameRepository = GameRepository(context, settingsStore, downloadManager, runtimeInstaller)
        modRepository = ModRepository(downloadManager, settingsStore)
    }
}
