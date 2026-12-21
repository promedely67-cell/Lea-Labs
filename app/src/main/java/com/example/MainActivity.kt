package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.mutableStateOf
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.app.configureAppCheck
import com.example.data.apps.EXTRA_OPEN_APP_ID
import com.example.ui.VelaApp
import com.example.ui.viewmodel.ChatViewModel

class MainActivity : ComponentActivity() {
    private val pendingOpenAppId = mutableStateOf<Long?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Configure Firebase App Check with launch intent before creating ViewModels or Compose UI.
        configureAppCheck(this, intent)
        readShortcutIntent(intent)

        enableEdgeToEdge()

        setContent {
            val chatViewModel: ChatViewModel = viewModel()
            VelaApp(
                viewModel = chatViewModel,
                launchAppId = pendingOpenAppId.value,
                onConsumeLaunchAppId = { pendingOpenAppId.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readShortcutIntent(intent)
    }

    private fun readShortcutIntent(intent: Intent?) {
        val appId = intent?.getLongExtra(EXTRA_OPEN_APP_ID, -1L) ?: -1L
        if (appId > 0L) {
            pendingOpenAppId.value = appId
            intent?.removeExtra(EXTRA_OPEN_APP_ID)
        }
    }
}
