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
import com.forwarder.smswa.AppNotificationListener
import com.forwarder.smswa.History
import com.forwarder.smswa.Maker
import com.forwarder.smswa.R
import androidx.compose.ui.res.stringResource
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
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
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
    Page(cta = stringResource(R.string.get_started), onCta = next) {
        Spacer(Modifier.height(32.dp))
        Reveal(visible, 0) { RelayGraphic(active = true, pulseKey = null, height = 168.dp) }
        Spacer(Modifier.height(48.dp))
        Reveal(visible, 1) {
            Text(stringResource(R.string.welcome_title), style = MaterialTheme.typography.displaySmall)
        }
        Reveal(visible, 2) {
            Lede(stringResource(R.string.welcome_body))
        }
        Reveal(visible, 3) {
            Lede(stringResource(R.string.welcome_setup))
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
    val apps = listOf(
        Prefs.PKG_WHATSAPP to stringResource(R.string.whatsapp),
        Prefs.PKG_WHATSAPP_BUSINESS to stringResource(R.string.whatsapp_business),
    )

    Page(
        cta = stringResource(R.string.continue_),
        ctaEnabled = valid,
        onCta = {
            Prefs.setRecipient(context, digits)
            Prefs.setWaPackage(context, pkg)
            next()
        },
    ) {
        Reveal(visible, 0) { Headline(stringResource(R.string.recipient_title)) }
        Reveal(visible, 1) {
            Lede(stringResource(R.string.recipient_body))
        }
        Spacer(Modifier.height(28.dp))
        Reveal(visible, 2) {
            LeftToRight {
                OutlinedTextField(
                    value = number,
                    onValueChange = { v -> number = v.filter { it.isDigit() || it == ' ' }.take(20) },
                    prefix = { Text("+") },
                    placeholder = { Text(stringResource(R.string.recipient_placeholder)) },
                    label = { AutoDirText(stringResource(R.string.recipient_label)) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    textStyle = MaterialTheme.typography.bodyLarge,
                    shape = RoundedCornerShape(16.dp),
                    supportingText = {
                        if (digits.isNotEmpty() && !valid) AutoDirText(stringResource(R.string.number_invalid))
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Reveal(visible, 3) {
            Column {
                Text(stringResource(R.string.send_with), style = MaterialTheme.typography.titleMedium)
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
        cta = stringResource(R.string.continue_).takeIf { allDone } ?: stringResource(R.string.continue_for_now),
        ctaEnabled = state.smsGranted,
        onCta = next,
        footnote = when {
            !state.smsGranted -> stringResource(R.string.perm_footnote_sms)
            !allDone -> stringResource(R.string.perm_footnote_rest)
            else -> null
        },
    ) {
        Reveal(visible, 0) { Headline(stringResource(R.string.perm_title)) }
        Reveal(visible, 1) {
            Lede(stringResource(R.string.perm_body))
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
    val requestCalls = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}
    val onRequestCalls = { requestCalls.launch(Setup.callPermissions()) }
    val items = only ?: buildList {
        add(SetupItem.SMS)
        add(SetupItem.AUTO_SEND)
        if (state.isXiaomi) add(SetupItem.BACKGROUND_OPEN)
        add(SetupItem.NOTIFICATIONS)
        add(SetupItem.BATTERY)
        if (state.maker != Maker.OTHER) add(SetupItem.MAKER)
    }
    Column {
        items.forEachIndexed { i, item ->
            if (i > 0) HorizontalDivider(color = Relay.colors.line)
            when (item) {
                SetupItem.WHATSAPP -> SetupRow(
                    stringResource(R.string.item_whatsapp),
                    stringResource(R.string.item_whatsapp_detail),
                    done = state.whatsAppInstalled, action = null, onAction = {},
                )
                SetupItem.MAKER -> SetupRow(
                    stringResource(R.string.item_maker),
                    stringResource(makerDetail(state.maker)),
                    done = state.makerSettingDone, action = stringResource(R.string.open_app_info),
                    onAction = { Setup.open(context, Setup.appDetails(context)) },
                    help = stringResource(R.string.item_maker_done) to { Prefs.setMakerSettingDone(context, true) },
                    helpDetail = stringResource(R.string.item_maker_help),
                    optional = true,
                    buttonContainer = buttonContainer,
                )
                SetupItem.APP_NOTIFICATIONS -> SetupRow(
                    stringResource(R.string.item_app_notifs),
                    stringResource(R.string.item_app_notifs_detail),
                    done = state.notificationAccessOn, action = stringResource(R.string.open_settings),
                    onAction = { Setup.open(context, AppNotificationListener.settingsIntent(context)) },
                    help = stringResource(R.string.open_app_info) to { Setup.open(context, Setup.appDetails(context)) },
                    helpDetail = stringResource(R.string.restricted_help),
                    buttonContainer = buttonContainer,
                )
                SetupItem.CALLS -> SetupRow(
                    stringResource(R.string.item_calls),
                    stringResource(R.string.item_calls_detail),
                    done = state.callsGranted, action = stringResource(R.string.allow),
                    onAction = onRequestCalls,
                    buttonContainer = buttonContainer,
                )
                SetupItem.SMS -> SetupRow(
                    stringResource(R.string.item_sms),
                    stringResource(R.string.item_sms_detail),
                    done = state.smsGranted, action = stringResource(R.string.allow), onAction = onRequestPermissions,
                    buttonContainer = buttonContainer,
                )
                SetupItem.AUTO_SEND -> SetupRow(
                    stringResource(R.string.item_auto_send),
                    stringResource(R.string.item_auto_send_detail),
                    done = state.autoSendOn, action = stringResource(R.string.open_accessibility),
                    onAction = { Setup.open(context, Setup.autoSendSettings(context)) },
                    help = stringResource(R.string.open_app_info) to { Setup.open(context, Setup.appDetails(context)) },
                    helpDetail = stringResource(R.string.restricted_help),
                    buttonContainer = buttonContainer,
                )
                SetupItem.BACKGROUND_OPEN -> SetupRow(
                    stringResource(R.string.item_background),
                    stringResource(R.string.item_background_detail),
                    done = state.backgroundOpenOk, action = stringResource(R.string.open_permissions),
                    onAction = { Setup.open(context, Setup.miuiPermissions(context)) },
                    buttonContainer = buttonContainer,
                )
                SetupItem.NOTIFICATIONS -> SetupRow(
                    stringResource(R.string.item_notifications),
                    stringResource(R.string.item_notifications_detail),
                    done = state.notificationsGranted, action = stringResource(R.string.allow), onAction = onRequestPermissions,
                    buttonContainer = buttonContainer,
                )
                SetupItem.BATTERY -> SetupRow(
                    stringResource(R.string.item_battery),
                    stringResource(R.string.item_battery_detail),
                    done = state.batteryUnrestricted, action = stringResource(R.string.allow),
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
        cta = stringResource(R.string.finish),
        onCta = {
            Prefs.setOnboarded(context, true)
            onFinish()
        },
    ) {
        Reveal(visible, 0) { Headline(stringResource(R.string.test_title)) }
        Reveal(visible, 1) {
            Lede(stringResource(R.string.test_body_onboarding, number))
        }
        Spacer(Modifier.height(28.dp))
        Reveal(visible, 2) {
            Column {
                SecondaryButton(
                    if (phase == TestPhase.IDLE) stringResource(R.string.send_test) else stringResource(R.string.send_another),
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
            TestPhase.SENDING -> Triple(stringResource(R.string.test_sending), stringResource(R.string.test_sending_detail), r.muted)
            TestPhase.SENT -> Triple(stringResource(R.string.test_sent), stringResource(R.string.test_sent_detail), r.wa)
            TestPhase.NEEDS_TAP -> Triple(stringResource(R.string.test_needs_tap), stringResource(R.string.test_needs_tap_detail), r.sms)
            TestPhase.WAITING -> Triple(stringResource(R.string.test_waiting), stringResource(R.string.test_waiting_detail), r.sms)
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

private fun makerDetail(m: Maker): Int = when (m) {
    Maker.OPPO -> R.string.maker_oppo
    Maker.SAMSUNG -> R.string.maker_samsung
    Maker.VIVO -> R.string.maker_vivo
    Maker.HUAWEI -> R.string.maker_huawei
    Maker.OTHER -> R.string.maker_other
}
