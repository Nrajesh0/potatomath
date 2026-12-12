package com.example

import android.graphics.Color
import android.os.Bundle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import com.example.cloud.authStateFlow
import com.example.data.local.NumSparkDatabase
import com.example.data.repository.NumSparkRepository
import com.example.ui.NumSparkApp
import com.google.firebase.Firebase
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT)
        )

        volumeControlStream = android.media.AudioManager.STREAM_MUSIC
        com.example.audio.SoundEffectEngine.bindContext(applicationContext)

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

            val currentUser by remember { Firebase.auth.authStateFlow() }
                .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)
            val uid = currentUser?.uid
            key(uid) {
                val repository by produceState<NumSparkRepository?>(null) {
                    value = withContext(Dispatchers.IO) {
                        val database = NumSparkDatabase.forAccount(applicationContext, uid)
                        NumSparkRepository(database.numSparkDao(), database)
                    }
                }
                val active = repository
                if (active != null) {
                    val owner = remember {
                        object : ViewModelStoreOwner {
                            override val viewModelStore = ViewModelStore()
                        }
                    }
                    DisposableEffect(owner) {
                        onDispose { owner.viewModelStore.clear() }
                    }
                    CompositionLocalProvider(LocalViewModelStoreOwner provides owner) {
                        NumSparkApp(
                            repository = active,
                            currentUser = currentUser,
                            onDarkThemeChanged = { isDarkTheme = it }
                        )
                    }
                }
            }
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
