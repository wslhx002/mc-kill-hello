package com.minebox.launcher.di

import android.content.Context
import com.minebox.launcher.data.download.DownloadManager
import com.minebox.launcher.data.remote.Http
import com.minebox.launcher.data.repo.GameRepository
import com.minebox.launcher.data.repo.ModRepository
import com.minebox.launcher.data.runtime.RuntimeInstaller
import com.minebox.launcher.data.store.SettingsStore

object ServiceLocator {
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
        if (::settingsStore.isInitialized) return
        settingsStore = SettingsStore(context.applicationContext)
        downloadManager = DownloadManager(Http.client)
        runtimeInstaller = RuntimeInstaller(context.applicationContext)
        gameRepository = GameRepository(context.applicationContext, downloadManager, runtimeInstaller)
        modRepository = ModRepository()
    }
}
