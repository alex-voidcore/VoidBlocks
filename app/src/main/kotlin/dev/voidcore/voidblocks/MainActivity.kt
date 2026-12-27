package dev.voidcore.voidblocks

import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import dev.voidcore.voidblocks.ui.App

class MainActivity : ComponentActivity() {
    val game: GameViewModel by viewModels {
        viewModelFactory { initializer { GameViewModel(application) } }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Let the background color run behind the navigation buttons instead of a grey strip.
        if (Build.VERSION.SDK_INT >= 29) window.isNavigationBarContrastEnforced = false
        volumeControlStream = AudioManager.STREAM_MUSIC
        setContent { App(game) }
    }

    override fun onStart() {
        super.onStart()
        game.feedback.setVisible(true)
    }

    override fun onStop() {
        game.feedback.setVisible(false)
        super.onStop()
    }
}
