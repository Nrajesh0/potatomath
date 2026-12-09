package com.example

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.example.data.local.NumSparkDatabase
import com.example.data.repository.NumSparkRepository
import com.example.ui.NumSparkApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        volumeControlStream = android.media.AudioManager.STREAM_MUSIC
        com.example.audio.SoundEffectEngine.bindContext(applicationContext)
        com.example.notifications.DailyReminderScheduler.ensureChannel(applicationContext)

        val database = NumSparkDatabase.getInstance(applicationContext)
        val repository = NumSparkRepository(database.numSparkDao())

        setContent {
            var isDarkTheme by remember { mutableStateOf(false) }

            LaunchedEffect(isDarkTheme) {
                val barStyle = if (isDarkTheme) {
                    SystemBarStyle.dark(Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
                }
                enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            }

            NumSparkApp(
                repository = repository,
                onDarkThemeChanged = { isDarkTheme = it }
            )
        }
    }

    override fun onResume() {
        super.onResume()
        com.example.audio.SoundEffectEngine.onResume()
    }

    override fun onPause() {
        super.onPause()
        com.example.audio.SoundEffectEngine.onPause()
    }
}
