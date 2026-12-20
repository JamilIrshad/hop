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

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        Notifier.ensureChannel(this)
        setContent {
            RelayTheme {
                var onboarding by rememberSaveable { mutableStateOf(!Prefs.isOnboarded(this)) }
                AnimatedContent(
                    targetState = onboarding,
                    transitionSpec = { fadeIn(tween(320)).togetherWith(fadeOut(tween(180))) },
                    label = "root",
                ) { showOnboarding ->
                    if (showOnboarding) {
                        Onboarding(onFinish = { onboarding = false })
                    } else {
                        Dashboard(onRunSetup = { onboarding = true })
                    }
                }
            }
        }
    }
}
