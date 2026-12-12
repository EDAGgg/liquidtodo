package com.liquidtodo.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.core.view.WindowCompat

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        Store.init(this)
        Reminders.createChannel(this)
        try { Reminders.scheduleAll(this) } catch (_: Exception) {}
        setContent { App() }
    }

    override fun onResume() {
        super.onResume()
        Store.reload(this)
    }
}
