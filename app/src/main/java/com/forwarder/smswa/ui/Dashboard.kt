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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.forwarder.smswa.History
import com.forwarder.smswa.R
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import com.forwarder.smswa.HistoryEntry
import com.forwarder.smswa.Kind
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.foundation.border
import com.forwarder.smswa.Prefs
import com.forwarder.smswa.Setup
import com.forwarder.smswa.Status

@Composable
fun Dashboard(onOpenSettings: () -> Unit) {
    val context = LocalContext.current
    val version = rememberDataVersion("settings", History.PREFS)
    val enabled = remember(version) { Prefs.isEnabled(context) }
    val recipients = remember(version) { Prefs.recipients(context) }
    val number = Setup.displayNumber(recipients.firstOrNull() ?: "")
    val state = remember(version) { Setup.read(context) }
    val history = remember(version) { History.all(context) }
    val newestSent = history.firstOrNull { it.status == Status.SENT }?.id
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
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.weight(1f))
                IconButton(onClick = onOpenSettings) {
                    Icon(Icons.Filled.Settings, contentDescription = stringResource(R.string.settings), tint = Relay.colors.muted)
                }
            }
        }

        item(key = "hero") {
            Hero(enabled, number, recipients.size - 1, newestSent) { Prefs.setEnabled(context, it) }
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
                Text(stringResource(R.string.recent), style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                if (history.isNotEmpty()) {
                    Text(
                        history.count { it.status == Status.SENT }.let { pluralStringResource(R.plurals.sent_count, it, it) },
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
                HistoryRow(
                    entry,
                    showRecipient = recipients.size > 1,
                    onSendNow = { Setup.sendNow(context, entry) },
                    modifier = Modifier.animateItem(),
                )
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
}

@Composable
private fun Hero(enabled: Boolean, number: String, others: Int, newestSent: Int?, onToggle: (Boolean) -> Unit) {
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
                    stringResource(if (on) R.string.forwarding_on else R.string.forwarding_paused),
                    style = MaterialTheme.typography.displaySmall,
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    when {
                        !on -> stringResource(R.string.forwarding_paused_detail)
                        others > 0 -> pluralStringResource(R.plurals.forwarding_on_detail_more, others, number, others)
                        else -> stringResource(R.string.forwarding_on_detail, number)
                    },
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
            Text(stringResource(R.string.forward_switch), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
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
            pluralStringResource(R.plurals.things_to_fix, n, n),
            style = MaterialTheme.typography.titleLarge,
            color = r.warn,
        )
        Spacer(Modifier.height(4.dp))
        Text(
            stringResource(R.string.things_to_fix_detail),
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
            stringResource(R.string.empty_history),
            style = MaterialTheme.typography.bodyLarge,
            color = Relay.colors.muted,
        )
        Spacer(Modifier.height(16.dp))
        SecondaryButton(stringResource(R.string.send_test), onTest, enabled = enabled)
    }
}

@Composable
private fun HistoryRow(
    entry: HistoryEntry,
    showRecipient: Boolean,
    onSendNow: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val r = Relay.colors
    val (labelRes, color) = when (entry.status) {
        Status.SENT -> R.string.status_sent to r.wa
        Status.NEEDS_TAP -> R.string.status_needs_tap to r.smsInk
        Status.WAITING_UNLOCK -> R.string.status_waiting to r.muted
        Status.QUEUED -> R.string.status_sending to r.muted
        Status.OPENED -> R.string.status_opened to r.muted
        Status.SKIPPED -> R.string.status_skipped to r.muted
    }
    val status = stringResource(labelRes)
    val label = if (showRecipient && entry.to.isNotEmpty() && entry.status != Status.SKIPPED) {
        stringResource(R.string.status_to, status, Setup.displayNumber(entry.to))
    } else status
    // Isolated so a sender like "+44 7700 900456" keeps its order inside Urdu or Arabic text.
    val from = "\u2068${entry.from}\u2069" // FIRST STRONG ISOLATE ... POP DIRECTIONAL ISOLATE
    val title = when (entry.kind) {
        Kind.CALL -> stringResource(R.string.history_missed_call, from)
        else -> from
    }
    val body = when (entry.kind) {
        Kind.CALL -> stringResource(R.string.history_missed_call_body)
        Kind.APP -> stringResource(R.string.history_app_body, entry.body.replace('\n', ' '))
        else -> entry.body
    }
    Column(modifier.fillMaxWidth().padding(horizontal = 24.dp)) {
        HorizontalDivider(color = r.line)
        Row(Modifier.fillMaxWidth().padding(vertical = 14.dp), verticalAlignment = Alignment.Top) {
            StatusDot(entry.status)
            Spacer(Modifier.width(14.dp))
            Column(Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        title,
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
                // The text keeps its own direction (an English SMS reads left to right even in the
                // Urdu layout) but stays aligned with the rest of the row.
                val rtl = androidx.compose.ui.platform.LocalLayoutDirection.current ==
                    androidx.compose.ui.unit.LayoutDirection.Rtl
                Text(
                    body,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        textDirection = androidx.compose.ui.text.style.TextDirection.Content,
                        textAlign = if (rtl) androidx.compose.ui.text.style.TextAlign.Right
                        else androidx.compose.ui.text.style.TextAlign.Left,
                    ),
                    color = r.muted,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp),
                )
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    AnimatedContent(label to color, label = "status") { (text, tint) ->
                        Text(text, style = MaterialTheme.typography.labelMedium, color = tint)
                    }
                    if (entry.status == Status.NEEDS_TAP) {
                        Spacer(Modifier.weight(1f))
                        QuietButton(stringResource(R.string.send_now), onSendNow, color = r.wa, modifier = Modifier.offset(x = 12.dp))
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
                Status.SKIPPED -> Box(Modifier.size(10.dp).clip(CircleShape).border(1.5.dp, r.line, CircleShape))
                else -> Box(Modifier.size(10.dp).clip(CircleShape).background(r.line))
            }
        }
    }
}
