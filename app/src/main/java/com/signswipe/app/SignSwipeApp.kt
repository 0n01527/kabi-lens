package com.signswipe.app

import android.app.Application
import com.signswipe.app.di.AppContainer

/** Application entry point. Owns the single composition root (DESIGN §3). */
class SignSwipeApp : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
