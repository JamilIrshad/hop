package com.forwarder.smswa.ui

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.forwarder.smswa.History
import com.forwarder.smswa.Prefs
import com.forwarder.smswa.Setup
import com.forwarder.smswa.SetupItem
import com.forwarder.smswa.Status
import com.forwarder.smswa.WhatsApp
import kotlinx.coroutines.launch

private const val PAGES = 4

@Composable
fun Onboarding(onFinish: () -> Unit) {
    val pager = rememberPagerState { PAGES }
    val scope = rememberCoroutineScope()
    fun go(page: Int) = scope.launch { pager.animateScrollToPage(page) }

    BackHandler(enabled = pager.currentPage > 0) { go(pager.currentPage - 1) }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .imePadding()
    ) {
        Row(
            Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(48.dp)) {
                if (pager.currentPage > 0) {
                    IconButton(onClick = { go(pager.currentPage - 1) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
            }
            Spacer(Modifier.weight(1f))
            StepDots(PAGES, pager.currentPage)
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.size(48.dp))
        }

        HorizontalPager(
            state = pager,
            userScrollEnabled = false,
            modifier = Modifier.weight(1f),
        ) { page ->
            val visible = pager.settledPage == page
            when (page) {
                0 -> WelcomePage(visible) { go(1) }
                1 -> RecipientPage(visible) { go(2) }
                2 -> PermissionsPage(visible) { go(3) }
                else -> TestPage(visible, onFinish)
            }
        }
    }
}

/** Shared page frame: scrollable content, primary action pinned to the bottom. */
@Composable
private fun Page(
    cta: String,
    ctaEnabled: Boolean = true,
    onCta: () -> Unit,
    footnote: String? = null,
    content: @Composable () -> Unit,
) {
    Column(Modifier.fillMaxSize().padding(horizontal = 24.dp)) {
        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(top = 16.dp, bottom = 24.dp)
        ) {
            content()
            if (footnote != null) {
                Spacer(Modifier.height(20.dp))
                Text(footnote, style = MaterialTheme.typography.bodyMedium, color = Relay.colors.muted)
            }
        }
        PrimaryButton(cta, onCta, enabled = ctaEnabled, modifier = Modifier.padding(bottom = 16.dp))
    }
}

@Composable
private fun Headline(text: String) {
    Text(text, style = MaterialTheme.typography.headlineMedium)
}

@Composable
private fun Lede(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = Relay.colors.muted,
        modifier = Modifier.padding(top = 12.dp),
    )
}

@Composable
private fun WelcomePage(visible: Boolean, next: () -> Unit) {
    Page(cta = "Get started", onCta = next) {
        Spacer(Modifier.height(32.dp))
        Reveal(visible, 0) { RelayGraphic(active = true, pulseKey = null, height = 168.dp) }
        Spacer(Modifier.height(48.dp))
        Reveal(visible, 1) {
            Text("Your texts, delivered to WhatsApp", style = MaterialTheme.typography.displaySmall)
        }
        Reveal(visible, 2) {
            Lede(
                "Every SMS this phone receives is sent on to one WhatsApp chat, " +
                    "from your own WhatsApp, without you touching the phone."
            )
        }
        Reveal(visible, 3) {
            Lede("Setup takes about two minutes: a number, a few permissions, and a test.")
        }
    }
}

@Composable
private fun RecipientPage(visible: Boolean, next: () -> Unit) {
    val context = LocalContext.current
    var number by rememberSaveable { mutableStateOf(Prefs.recipient(context)) }
    var pkg by rememberSaveable { mutableStateOf(Prefs.waPackage(context)) }
    val digits = number.filter { it.isDigit() }
    val valid = digits.length in 8..15
    val apps = listOf(Prefs.PKG_WHATSAPP to "WhatsApp", Prefs.PKG_WHATSAPP_BUSINESS to "WhatsApp Business")

    Page(
        cta = "Continue",
        ctaEnabled = valid,
        onCta = {
            Prefs.setRecipient(context, digits)
            Prefs.setWaPackage(context, pkg)
            next()
        },
    ) {
        Reveal(visible, 0) { Headline("Where should texts go?") }
        Reveal(visible, 1) {
            Lede("The WhatsApp number that receives them. Include the country code. It can be your own number.")
        }
        Spacer(Modifier.height(28.dp))
        Reveal(visible, 2) {
            OutlinedTextField(
                value = number,
                onValueChange = { v -> number = v.filter { it.isDigit() || it == ' ' }.take(20) },
                prefix = { Text("+") },
                placeholder = { Text("92 300 1234567") },
                label = { Text("WhatsApp number") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                textStyle = MaterialTheme.typography.bodyLarge,
                shape = RoundedCornerShape(16.dp),
                supportingText = {
                    if (digits.isNotEmpty() && !valid) Text("Use 8 to 15 digits, country code first.")
                },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Spacer(Modifier.height(20.dp))
        Reveal(visible, 3) {
            Column {
                Text("Send with", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
                    apps.forEachIndexed { i, (p, label) ->
                        SegmentedButton(
                            selected = pkg == p,
                            onClick = { pkg = p },
                            shape = SegmentedButtonDefaults.itemShape(i, apps.size),
                            enabled = WhatsApp.isInstalled(context, p),
                        ) { Text(label, maxLines = 1) }
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionsPage(visible: Boolean, next: () -> Unit) {
    val context = LocalContext.current
    val version = rememberDataVersion("settings")
    val state = remember(version) { Setup.read(context) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}
    val allDone = state.problems.isEmpty()

    Page(
        cta = if (allDone) "Continue" else "Continue for now",
        ctaEnabled = state.smsGranted,
        onCta = next,
        footnote = when {
            !state.smsGranted -> "Reading texts is the one thing it can't work without."
            !allDone -> "Without the rest, texts wait for your tap. You can finish later."
            else -> null
        },
    ) {
        Reveal(visible, 0) { Headline("Give it what it needs") }
        Reveal(visible, 1) {
            Lede("Each item opens the right setting. Come back here and it ticks itself off.")
        }
        Spacer(Modifier.height(12.dp))
        Reveal(visible, 2) {
            SetupChecklist(state, onRequestPermissions = { request.launch(Setup.permissionsToRequest()) })
        }
    }
}

/** The full checklist; also used by the dashboard's "needs attention" panel. */
@Composable
fun SetupChecklist(
    state: com.forwarder.smswa.SetupState,
    onRequestPermissions: () -> Unit,
    only: List<SetupItem>? = null,
    buttonContainer: androidx.compose.ui.graphics.Color? = null,
) {
    val context = LocalContext.current
    val items = only ?: buildList {
        add(SetupItem.SMS)
        add(SetupItem.AUTO_SEND)
        if (state.isXiaomi) add(SetupItem.BACKGROUND_OPEN)
        add(SetupItem.NOTIFICATIONS)
        add(SetupItem.BATTERY)
    }
    Column {
        items.forEachIndexed { i, item ->
            if (i > 0) HorizontalDivider(color = Relay.colors.line)
            when (item) {
                SetupItem.WHATSAPP -> SetupRow(
                    "Install WhatsApp",
                    "The app you chose isn't on this phone.",
                    done = state.whatsAppInstalled, action = null, onAction = {},
                )
                SetupItem.SMS -> SetupRow(
                    "Read incoming texts",
                    "So the app knows the moment an SMS arrives.",
                    done = state.smsGranted, action = "Allow", onAction = onRequestPermissions,
                    buttonContainer = buttonContainer,
                )
                SetupItem.AUTO_SEND -> SetupRow(
                    "Tap Send in WhatsApp for you",
                    "Turn on Hop auto-send in Accessibility. It only acts inside WhatsApp, " +
                        "right after it opens a chat.",
                    done = state.autoSendOn, action = "Open Accessibility",
                    onAction = { Setup.open(context, Setup.autoSendSettings(context)) },
                    help = "Open App info" to { Setup.open(context, Setup.appDetails(context)) },
                    helpDetail = "Switch greyed out? In App info, tap ⋮ then Allow restricted " +
                        "settings, and try again.",
                    buttonContainer = buttonContainer,
                )
                SetupItem.BACKGROUND_OPEN -> SetupRow(
                    "Open WhatsApp from the background",
                    "Xiaomi phones block this until you allow \"Display pop-up windows while " +
                        "running in the background\" in Other permissions.",
                    done = state.backgroundOpenOk, action = "Open permissions",
                    onAction = { Setup.open(context, Setup.miuiPermissions(context)) },
                    buttonContainer = buttonContainer,
                )
                SetupItem.NOTIFICATIONS -> SetupRow(
                    "Show a tap-to-send notice",
                    "Used when the phone is locked, or auto-send can't finish.",
                    done = state.notificationsGranted, action = "Allow", onAction = onRequestPermissions,
                    buttonContainer = buttonContainer,
                )
                SetupItem.BATTERY -> SetupRow(
                    "Keep running in the background",
                    "Stops battery saving from putting the app to sleep.",
                    done = state.batteryUnrestricted, action = "Allow",
                    onAction = { Setup.open(context, Setup.batterySettings(context)) },
                    optional = true,
                )
            }
        }
    }
}

private enum class TestPhase { IDLE, SENDING, SENT, NEEDS_TAP, WAITING }

@Composable
private fun TestPage(visible: Boolean, onFinish: () -> Unit) {
    val context = LocalContext.current
    var testId by rememberSaveable { mutableStateOf<Int?>(null) }
    val version = rememberDataVersion("history")
    val phase = remember(version, testId) {
        val id = testId ?: return@remember TestPhase.IDLE
        when (History.all(context).firstOrNull { it.id == id }?.status) {
            Status.SENT -> TestPhase.SENT
            Status.NEEDS_TAP -> TestPhase.NEEDS_TAP
            Status.WAITING_UNLOCK -> TestPhase.WAITING
            else -> TestPhase.SENDING
        }
    }
    val number = Setup.displayNumber(Prefs.recipient(context))

    Page(
        cta = "Finish",
        onCta = {
            Prefs.setOnboarded(context, true)
            onFinish()
        },
    ) {
        Reveal(visible, 0) { Headline("Send a test") }
        Reveal(visible, 1) {
            Lede("WhatsApp opens, the message goes to $number, and you come back here. Hands off the screen while it runs.")
        }
        Spacer(Modifier.height(28.dp))
        Reveal(visible, 2) {
            Column {
                SecondaryButton(
                    if (phase == TestPhase.IDLE) "Send test message" else "Send another",
                    onClick = { testId = Setup.sendTest(context) },
                    enabled = phase != TestPhase.SENDING,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(20.dp))
                TestResult(phase)
            }
        }
    }
}

@Composable
private fun TestResult(phase: TestPhase) {
    val r = Relay.colors
    AnimatedContent(
        targetState = phase,
        transitionSpec = {
            (fadeIn(tween(260)) + slideInVertically(tween(320, easing = RelayEase)) { it / 6 })
                .togetherWith(fadeOut(tween(140)))
        },
        label = "test",
    ) { p ->
        val (title, detail, tint) = when (p) {
            TestPhase.IDLE -> return@AnimatedContent
            TestPhase.SENDING -> Triple("Sending…", "Opening WhatsApp.", r.muted)
            TestPhase.SENT -> Triple("Sent", "Check the chat on the other phone. You're all set.", r.wa)
            TestPhase.NEEDS_TAP -> Triple(
                "Sent to your notifications instead",
                "Auto-send couldn't finish. Tap the notification to send it, then check the setup step.",
                r.sms,
            )
            TestPhase.WAITING -> Triple("Waiting for unlock", "It sends as soon as the phone is unlocked.", r.sms)
        }
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(16.dp),
            verticalAlignment = Alignment.Top,
        ) {
            if (p == TestPhase.SENDING) {
                CircularProgressIndicator(Modifier.size(24.dp).padding(2.dp), strokeWidth = 2.5.dp, color = r.wa)
            } else {
                StatusMark(done = p == TestPhase.SENT, pendingColor = tint)
            }
            Spacer(Modifier.width(14.dp))
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = if (p == TestPhase.SENT) r.wa else MaterialTheme.colorScheme.onSurface)
                Text(detail, style = MaterialTheme.typography.bodyMedium, color = r.muted)
            }
        }
    }
}
