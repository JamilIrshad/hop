package com.forwarder.smswa.ui

import android.text.format.DateUtils
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.forwarder.smswa.History
import com.forwarder.smswa.R
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.forwarder.smswa.HistoryEntry
import com.forwarder.smswa.Prefs
import com.forwarder.smswa.Setup
import com.forwarder.smswa.Status
import com.forwarder.smswa.WhatsApp

@Composable
fun Dashboard(onRunSetup: () -> Unit) {
    val context = LocalContext.current
    val version = rememberDataVersion("settings", History.PREFS)
    val enabled = remember(version) { Prefs.isEnabled(context) }
    val number = remember(version) { Setup.displayNumber(Prefs.recipient(context)) }
    val state = remember(version) { Setup.read(context) }
    val history = remember(version) { History.all(context) }
    val newestSent = history.firstOrNull { it.status == Status.SENT }?.id
    var showSettings by rememberSaveable { mutableStateOf(false) }
    val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}
    val insets = WindowInsets.safeDrawing.asPaddingValues()

    Box(Modifier.fillMaxSize()) {
    LazyColumn(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(
            top = insets.calculateTopPadding(),
            bottom = insets.calculateBottomPadding() + 24.dp,
        ),
    ) {
        item(key = "bar") {
            Row(
                Modifier.fillMaxWidth().height(56.dp).padding(start = 24.dp, end = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    painterResource(R.drawable.ic_hop_mark),
                    contentDescription = null,
                    modifier = Modifier.size(width = 32.dp, height = 20.dp),
                )
                Spacer(Modifier.width(10.dp))
                Text("Hop", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = { showSettings = true }) {
                    Icon(Icons.Filled.Settings, contentDescription = "Settings", tint = Relay.colors.muted)
                }
            }
        }

        item(key = "hero") {
            Hero(enabled, number, newestSent) { Prefs.setEnabled(context, it) }
        }

        item(key = "attention") {
            AnimatedVisibility(
                visible = enabled && state.problems.isNotEmpty(),
                enter = fadeIn(tween(240)) + expandVertically(tween(320, easing = RelayEase)),
                exit = fadeOut(tween(160)) + shrinkVertically(tween(240, easing = RelayEase)),
            ) {
                Attention(state, onRequestPermissions = { request.launch(Setup.permissionsToRequest()) })
            }
        }

        item(key = "recent-head") {
            Row(
                Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 32.dp, bottom = 4.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                Text("Recent", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (history.isNotEmpty()) {
                    Text(
                        "${history.count { it.status == Status.SENT }} sent",
                        style = MaterialTheme.typography.labelMedium,
                        color = Relay.colors.muted,
                    )
                }
            }
        }

        if (history.isEmpty()) {
            item(key = "empty") { EmptyHistory(enabled) { Setup.sendTest(context) } }
        } else {
            items(history, key = { it.id }) { entry ->
                HistoryRow(entry, onSendNow = { Setup.sendNow(context, entry) }, modifier = Modifier.animateItem())
            }
        }
    }

    // Keep scrolled content from running under the status bar icons.
    Box(
        Modifier
            .fillMaxWidth()
            .height(insets.calculateTopPadding())
            .background(MaterialTheme.colorScheme.background.copy(alpha = 0.94f))
    )
    }

    if (showSettings) {
        SettingsSheet(
            onDismiss = { showSettings = false },
            onRunSetup = { showSettings = false; onRunSetup() },
        )
    }
}

@Composable
private fun Hero(enabled: Boolean, number: String, newestSent: Int?, onToggle: (Boolean) -> Unit) {
    val r = Relay.colors
    Column(Modifier.padding(horizontal = 24.dp)) {
        Spacer(Modifier.height(8.dp))
        RelayGraphic(active = enabled, pulseKey = newestSent, height = 140.dp)
        Spacer(Modifier.height(20.dp))
        AnimatedContent(
            targetState = enabled,
            transitionSpec = {
                (fadeIn(tween(240)) + slideInVertically(tween(320, easing = RelayEase)) { it / 4 })
                    .togetherWith(fadeOut(tween(120)) + slideOutVertically(tween(160)) { -it / 8 })
            },
            label = "headline",
        ) { on ->
            Column {
                Text(
                    if (on) "Forwarding is on" else "Forwarding is paused",
                    style = MaterialTheme.typography.displaySmall,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    if (on) "New texts go to $number on WhatsApp."
                    else "Texts that arrive now stay on this phone only.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = r.muted,
                )
            }
        }
        Spacer(Modifier.height(20.dp))
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainer)
                .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 12.dp)
                .semantics { role = Role.Switch },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text("Forward new texts", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(checkedTrackColor = r.wa),
            )
        }
    }
}

@Composable
private fun Attention(state: com.forwarder.smswa.SetupState, onRequestPermissions: () -> Unit) {
    val r = Relay.colors
    val n = state.problems.size
    Column(
        Modifier
            .padding(start = 24.dp, end = 24.dp, top = 16.dp)
            .clip(RoundedCornerShape(24.dp))
            .background(r.warnSoft)
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Text(
            if (n == 1) "One thing to fix" else "$n things to fix",
            style = MaterialTheme.typography.titleLarge,
            color = r.warn,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            "Until then, texts wait for your tap in a notification.",
            style = MaterialTheme.typography.bodyMedium,
            color = r.muted,
        )
        SetupChecklist(
            state, onRequestPermissions, only = state.problems,
            buttonContainer = MaterialTheme.colorScheme.surfaceContainer,
        )
    }
}

@Composable
private fun EmptyHistory(enabled: Boolean, onTest: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 20.dp)) {
        Text(
            "Nothing forwarded yet. Texts that arrive while forwarding is on show up here, " +
                "with what happened to each.",
            style = MaterialTheme.typography.bodyLarge,
            color = Relay.colors.muted,
        )
        Spacer(Modifier.height(16.dp))
        SecondaryButton("Send test message", onTest, enabled = enabled)
    }
}

@Composable
private fun HistoryRow(entry: HistoryEntry, onSendNow: () -> Unit, modifier: Modifier = Modifier) {
    val r = Relay.colors
    val (label, color) = when (entry.status) {
        Status.SENT -> "Sent automatically" to r.wa
        Status.NEEDS_TAP -> "Needs your tap" to r.smsInk
        Status.WAITING_UNLOCK -> "Sends when you unlock" to r.muted
        Status.QUEUED -> "Sending…" to r.muted
        Status.OPENED -> "Opened in WhatsApp" to r.muted
    }
    Column(modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        HorizontalDivider(color = r.line)
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.Top) {
            StatusDot(entry.status)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        entry.from,
                        style = MaterialTheme.typography.titleMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        DateUtils.getRelativeTimeSpanString(
                            entry.time, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS,
                            DateUtils.FORMAT_ABBREV_RELATIVE,
                        ).toString(),
                        style = MaterialTheme.typography.labelMedium,
                        color = r.muted,
                    )
                }
                Text(
                    entry.body,
                    style = MaterialTheme.typography.bodyMedium,
                    color = r.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    AnimatedContent(entry.status, label = "status") { _ ->
                        Text(label, style = MaterialTheme.typography.labelMedium, color = color)
                    }
                    if (entry.status == Status.NEEDS_TAP) {
                        Spacer(Modifier.weight(1f))
                        QuietButton("Send now", onSendNow, color = r.wa, modifier = Modifier.offset(x = 12.dp))
                    }
                }
            }
        }
    }
}

/** Leading marker per status: teal tick when delivered, amber when it needs you. */
@Composable
private fun StatusDot(status: Status) {
    val r = Relay.colors
    AnimatedContent(
        status,
        transitionSpec = {
            (fadeIn(tween(220)) + androidx.compose.animation.scaleIn(initialScale = 0.25f))
                .togetherWith(fadeOut(tween(120)))
        },
        label = "dot",
        modifier = Modifier.padding(top = 2.dp),
    ) { s ->
        Box(Modifier.size(22.dp), contentAlignment = Alignment.Center) {
            when (s) {
                Status.SENT -> Box(
                    Modifier.size(22.dp).clip(CircleShape).background(r.wa),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(14.dp)) }
                Status.NEEDS_TAP -> Box(Modifier.size(12.dp).clip(CircleShape).background(r.sms))
                Status.WAITING_UNLOCK -> Icon(Icons.Filled.Lock, null, tint = r.muted, modifier = Modifier.size(16.dp))
                else -> Box(Modifier.size(10.dp).clip(CircleShape).background(r.line))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsSheet(onDismiss: () -> Unit, onRunSetup: () -> Unit) {
    val context = LocalContext.current
    val sheet = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var number by rememberSaveable { mutableStateOf(Prefs.recipient(context)) }
    var pkg by rememberSaveable { mutableStateOf(Prefs.waPackage(context)) }
    val digits = number.filter { it.isDigit() }
    val valid = digits.length in 8..15
    val changed = digits != Prefs.recipient(context) || pkg != Prefs.waPackage(context)
    val apps = listOf(Prefs.PKG_WHATSAPP to "WhatsApp", Prefs.PKG_WHATSAPP_BUSINESS to "WhatsApp Business")

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheet, containerColor = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.padding(start = 24.dp, end = 24.dp, bottom = 32.dp)) {
            Text("Settings", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(20.dp))
            OutlinedTextField(
                value = number,
                onValueChange = { v -> number = v.filter { it.isDigit() || it == ' ' }.take(20) },
                prefix = { Text("+") },
                label = { Text("Forward to") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                shape = RoundedCornerShape(16.dp),
                supportingText = { if (!valid) Text("Use 8 to 15 digits, country code first.") },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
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
            Spacer(Modifier.height(16.dp))
            PrimaryButton(
                "Save changes",
                onClick = {
                    Prefs.setRecipient(context, digits)
                    Prefs.setWaPackage(context, pkg)
                    onDismiss()
                },
                enabled = valid && changed,
            )
            Spacer(Modifier.height(24.dp))
            HorizontalDivider(color = Relay.colors.line)
            Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(0.dp)) {
                QuietButton("Send test message", { Setup.sendTest(context); onDismiss() })
                QuietButton("Run setup again", onRunSetup)
                QuietButton("Clear history", { History.clear(context); onDismiss() }, color = Relay.colors.warn)
            }
        }
    }
}
