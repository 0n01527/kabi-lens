package com.signswipe.app

import android.app.Application
import android.os.StrictMode
import com.signswipe.app.di.AppContainer

/** Application entry point. Owns the single composition root (DESIGN §3). */
class SignSwipeApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        if (BuildConfig.DEBUG) enableStrictMode()
        container = AppContainer(this)
    }

    /** Debug builds log disk/network work on the main thread and leaked resources (NFR-01, NFR-03). */
    private fun enableStrictMode() {
        StrictMode.setThreadPolicy(StrictMode.ThreadPolicy.Builder().detectDiskReads().detectDiskWrites().detectNetwork().penaltyLog().build())
        StrictMode.setVmPolicy(StrictMode.VmPolicy.Builder().detectLeakedClosableObjects().detectActivityLeaks().penaltyLog().build())
    }
}
