package com.signswipe.app

import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import com.signswipe.app.ui.navigation.AppRoot

/** Single activity hosting the Compose navigation graph. AppCompat is required for per-app locales (LR-01). */
class MainActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent { AppRoot((application as SignSwipeApp).container) }
    }
}
