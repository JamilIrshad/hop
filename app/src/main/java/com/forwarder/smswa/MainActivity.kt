package com.forwarder.smswa

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import com.forwarder.smswa.ui.Dashboard
import com.forwarder.smswa.ui.Onboarding
import com.forwarder.smswa.ui.RelayTheme
import com.forwarder.smswa.ui.SettingsScreen

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Notifier.ensureChannel(this)
        Health.scheduleCheckIn(this)
        setContent {
            RelayTheme {
                var screen by rememberSaveable {
                    mutableStateOf(if (Prefs.isOnboarded(this)) Screen.HOME else Screen.ONBOARDING)
                }
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = { fadeIn(tween(320)).togetherWith(fadeOut(tween(180))) },
                    label = "root",
                ) { s ->
                    when (s) {
                        Screen.ONBOARDING -> Onboarding(onFinish = { screen = Screen.HOME })
                        Screen.HOME -> Dashboard(onOpenSettings = { screen = Screen.SETTINGS })
                        Screen.SETTINGS -> SettingsScreen(
                            onBack = { screen = Screen.HOME },
                            onRunSetup = { screen = Screen.ONBOARDING },
                        )
                    }
                }
            }
        }
    }
}

private enum class Screen { ONBOARDING, HOME, SETTINGS }
