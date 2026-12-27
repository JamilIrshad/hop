package com.forwarder.smswa.ui

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.os.Build
import android.telephony.TelephonyManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.forwarder.smswa.AppInfo
import com.forwarder.smswa.AppNotificationListener
import com.forwarder.smswa.Apps
import com.forwarder.smswa.BuildConfig
import com.forwarder.smswa.FilterMode
import com.forwarder.smswa.Health
import com.forwarder.smswa.History
import com.forwarder.smswa.Prefs
import com.forwarder.smswa.R
import com.forwarder.smswa.Setup
import com.forwarder.smswa.WhatsApp

/** Full-screen settings, opened from the home screen. */
@Composable
fun SettingsScreen(onBack: () -> Unit, onRunSetup: () -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    AnimatedContent(
        targetState = picking,
        transitionSpec = { fadeIn(tween(220)).togetherWith(fadeOut(tween(120))) },
        label = "settings",
    ) { showPicker ->
        if (showPicker) {
            AppPicker(onBack = { picking = false })
        } else {
            BackHandler(onBack = onBack)
            SettingsList(onBack, onRunSetup, onPickApps = { picking = true })
        }
    }
}

@Composable
private fun ScreenBar(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.back))
        }
        Spacer(Modifier.width(4.dp))
        Text(title, style = MaterialTheme.typography.headlineSmall)
    }
}

@Composable
private fun SettingsList(onBack: () -> Unit, onRunSetup: () -> Unit, onPickApps: () -> Unit) {
    val context = LocalContext.current
    val version = rememberDataVersion("settings", History.PREFS)
    val insets = WindowInsets.safeDrawing.asPaddingValues()

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = insets.calculateTopPadding())
            .imePadding()
    ) {
        ScreenBar(stringResource(R.string.settings), onBack)
        LazyColumn(
            contentPadding = PaddingValues(bottom = insets.calculateBottomPadding() + 32.dp),
        ) {
            item(key = "send-to") { Section(stringResource(R.string.settings_send_to)) { Recipients() } }
            item(key = "filter") { Section(stringResource(R.string.settings_what)) { FilterSettings(version) } }
            item(key = "format") { Section(stringResource(R.string.settings_message)) { FormatSettings(version) } }
            item(key = "more") { Section(stringResource(R.string.settings_also)) { MoreSources(version, onPickApps) } }
            item(key = "actions") {
                Section(null) {
                    // Pull left by the text buttons' inner padding so labels line up with the headings.
                    Column(Modifier.offset(x = (-12).dp)) {
                        QuietButton(stringResource(R.string.send_test), { Setup.sendTest(context); onBack() })
                        QuietButton(stringResource(R.string.run_setup), onRunSetup)
                        QuietButton(
                            stringResource(R.string.clear_history),
                            { History.clear(context) },
                            color = Relay.colors.warn,
                        )
                        Text(
                            stringResource(R.string.version_label, BuildConfig.VERSION_NAME),
                            style = MaterialTheme.typography.bodySmall,
                            color = Relay.colors.muted,
                            modifier = Modifier.padding(start = 12.dp, top = 12.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Section(title: String?, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 24.dp)) {
        if (title != null) {
            Text(title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(12.dp))
        }
        content()
    }
}

/** The main number plus up to two more chats. */
@Composable
private fun Recipients() {
    val context = LocalContext.current
    val saved = remember { Prefs.recipients(context) }
    val numbers = rememberSaveable(saver = listSaver()) { saved.ifEmpty { listOf("") }.toMutableStateList() }
    var pkg by rememberSaveable { mutableStateOf(Prefs.waPackage(context)) }
    var savedNumbers by remember { mutableStateOf(saved) }
    var savedPkg by remember { mutableStateOf(Prefs.waPackage(context)) }
    val digits = numbers.map { n -> n.filter { it.isDigit() } }
    val valid = digits[0].length in 8..15 && digits.drop(1).all { it.isEmpty() || it.length in 8..15 }
    val changed = digits.filter { it.isNotEmpty() } != savedNumbers || pkg != savedPkg
    val apps = listOf(
        Prefs.PKG_WHATSAPP to stringResource(R.string.whatsapp),
        Prefs.PKG_WHATSAPP_BUSINESS to stringResource(R.string.whatsapp_business),
    )

    Column {
        numbers.forEachIndexed { i, value ->
            val d = digits[i]
            LeftToRight {
                OutlinedTextField(
                    value = value,
                    onValueChange = { v -> numbers[i] = v.filter { it.isDigit() || it == ' ' }.take(20) },
                    prefix = { Text("+") },
                    label = {
                        AutoDirText(stringResource(if (i == 0) R.string.recipient_main else R.string.recipient_extra))
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    shape = RoundedCornerShape(16.dp),
                    supportingText = {
                        if (d.isNotEmpty() && d.length !in 8..15) AutoDirText(stringResource(R.string.number_invalid))
                    },
                    trailingIcon = if (i > 0) {
                        {
                            IconButton(onClick = { numbers.removeAt(i) }) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.remove_recipient))
                            }
                        }
                    } else null,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        if (numbers.size < Prefs.MAX_RECIPIENTS) {
            QuietButton(stringResource(R.string.add_recipient), { numbers.add("") }, modifier = Modifier.offset(x = (-12).dp))
        }
        Text(
            stringResource(R.string.recipients_note),
            style = MaterialTheme.typography.bodyMedium,
            color = Relay.colors.muted,
        )
        Spacer(Modifier.height(16.dp))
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
        AnimatedVisibility(
            visible = changed,
            enter = fadeIn(tween(200)) + expandVertically(tween(260, easing = RelayEase)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(200, easing = RelayEase)),
        ) {
            PrimaryButton(
                stringResource(R.string.save_changes),
                onClick = {
                    Prefs.setRecipients(context, digits)
                    Prefs.setWaPackage(context, pkg)
                    savedNumbers = Prefs.recipients(context)
                    savedPkg = pkg
                    val clean = savedNumbers.ifEmpty { listOf("") }
                    numbers.clear(); numbers.addAll(clean)
                },
                enabled = valid,
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

private fun listSaver() = androidx.compose.runtime.saveable.listSaver<MutableList<String>, String>(
    save = { it.toList() },
    restore = { it.toMutableStateList() },
)

@Composable
private fun FilterSettings(version: Int) {
    val context = LocalContext.current
    val mode = remember(version) { Prefs.filterMode(context) }
    var senders by rememberSaveable { mutableStateOf(Prefs.filterSenders(context).joinToString("\n")) }
    var keywords by rememberSaveable { mutableStateOf(Prefs.filterKeywords(context).joinToString(", ")) }
    val r = Relay.colors
    val modes = listOf(
        FilterMode.ALL to R.string.filter_all,
        FilterMode.CODES to R.string.filter_codes,
        FilterMode.ONLY to R.string.filter_only,
        FilterMode.EXCEPT to R.string.filter_except,
    )

    Column {
        modes.forEach { (m, label) ->
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .selectable(selected = mode == m, role = Role.RadioButton) { Prefs.setFilterMode(context, m) }
                    .heightIn(min = 48.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                RadioButton(
                    selected = mode == m, onClick = null,
                    colors = RadioButtonDefaults.colors(selectedColor = r.wa),
                )
                Spacer(Modifier.width(12.dp))
                Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
            }
        }
        AnimatedVisibility(
            visible = mode == FilterMode.ONLY || mode == FilterMode.EXCEPT,
            enter = fadeIn(tween(200)) + expandVertically(tween(260, easing = RelayEase)),
            exit = fadeOut(tween(120)) + shrinkVertically(tween(200, easing = RelayEase)),
        ) {
            OutlinedTextField(
                value = senders,
                onValueChange = {
                    senders = it
                    Prefs.setFilterSenders(context, it.split('\n', ','))
                },
                label = { Text(stringResource(R.string.filter_senders)) },
                supportingText = { Text(stringResource(R.string.filter_senders_help)) },
                minLines = 2,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
        Spacer(Modifier.height(8.dp))
        OutlinedTextField(
            value = keywords,
            onValueChange = {
                keywords = it
                Prefs.setFilterKeywords(context, it.split(',', '\n'))
            },
            label = { Text(stringResource(R.string.filter_keywords)) },
            supportingText = { Text(stringResource(R.string.filter_keywords_help)) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun FormatSettings(version: Int) {
    val context = LocalContext.current
    val dualSim = remember {
        val tm = context.getSystemService(TelephonyManager::class.java)
        @Suppress("DEPRECATION")
        val n = if (Build.VERSION.SDK_INT >= 30) tm.activeModemCount else tm.phoneCount
        n > 1
    }
    Column {
        SwitchRow(
            stringResource(R.string.code_line),
            stringResource(R.string.code_line_help),
            remember(version) { Prefs.codeLine(context) },
        ) { Prefs.setCodeLine(context, it) }
        if (dualSim) {
            SwitchRow(
                stringResource(R.string.sim_line),
                stringResource(R.string.sim_line_help),
                remember(version) { Prefs.simLabel(context) },
            ) { Prefs.setSimLabel(context, it) }
        }
    }
}

@Composable
private fun MoreSources(version: Int, onPickApps: () -> Unit) {
    val context = LocalContext.current
    val apps = remember(version) { Prefs.notifApps(context) }
    val listenerOn = remember(version) { AppNotificationListener.isEnabled(context) }
    val callsOn = remember(version) { Prefs.missedCalls(context) }
    val callsGranted = remember(version) {
        Setup.callPermissions().all { context.checkSelfPermission(it) == PackageManager.PERMISSION_GRANTED }
    }
    val askCalls = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        if (res.values.all { it }) Prefs.setMissedCalls(context, true)
    }

    Column {
        // Notifications from other apps.
        Row(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable(onClick = onPickApps)
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.app_notifs), style = MaterialTheme.typography.titleMedium)
                Text(
                    if (apps.isEmpty()) stringResource(R.string.app_notifs_none)
                    else pluralStringResource(R.plurals.app_notifs_count, apps.size, apps.size),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Relay.colors.muted,
                )
            }
            Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = Relay.colors.muted)
        }
        AnimatedVisibility(visible = apps.isNotEmpty() && !listenerOn) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(Relay.colors.warnSoft)
                    .padding(16.dp)
            ) {
                Text(stringResource(R.string.app_notifs_access), style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(10.dp))
                SecondaryButton(
                    stringResource(R.string.open_settings),
                    { Setup.open(context, AppNotificationListener.settingsIntent(context)) },
                    container = MaterialTheme.colorScheme.surfaceContainer,
                )
            }
        }
        HorizontalDivider(color = Relay.colors.line)
        SwitchRow(
            stringResource(R.string.missed_calls),
            stringResource(if (callsOn && !callsGranted) R.string.missed_calls_needs else R.string.missed_calls_help),
            callsOn && callsGranted,
        ) { on ->
            if (!on) Prefs.setMissedCalls(context, false)
            else if (callsGranted) Prefs.setMissedCalls(context, true)
            else askCalls.launch(Setup.callPermissions())
        }
        SwitchRow(
            stringResource(R.string.battery_alert),
            stringResource(R.string.battery_alert_help),
            remember(version) { Prefs.batteryAlert(context) },
        ) { Prefs.setBatteryAlert(context, it) }
        SwitchRow(
            stringResource(R.string.check_in),
            stringResource(R.string.check_in_help),
            remember(version) { Prefs.checkIn(context) },
        ) {
            Prefs.setCheckIn(context, it)
            Health.scheduleCheckIn(context)
        }
    }
}

@Composable
private fun SwitchRow(title: String, detail: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(detail, style = MaterialTheme.typography.bodyMedium, color = Relay.colors.muted)
        }
        Spacer(Modifier.width(16.dp))
        Switch(checked = checked, onCheckedChange = null, colors = SwitchDefaults.colors(checkedTrackColor = Relay.colors.wa))
    }
}

/** Pick which apps' notifications are forwarded. */
@Composable
private fun AppPicker(onBack: () -> Unit) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val all = remember { Apps.launchable(context) }
    val chosen = remember { Prefs.notifApps(context).toMutableStateList() }
    var query by rememberSaveable { mutableStateOf("") }
    val shown = remember(query, all) {
        val q = query.trim()
        // Picked apps first, so they're easy to find again.
        all.filter { q.isEmpty() || it.label.contains(q, ignoreCase = true) }
            .sortedByDescending { it.pkg in chosen }
    }
    val insets = WindowInsets.safeDrawing.asPaddingValues()
    fun toggle(a: AppInfo, on: Boolean) {
        if (on) { if (a.pkg !in chosen) chosen.add(a.pkg) } else chosen.remove(a.pkg)
        Prefs.setNotifApps(context, chosen.toSet())
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(top = insets.calculateTopPadding())
            .imePadding()
    ) {
        ScreenBar(stringResource(R.string.app_notifs), onBack)
        Text(
            stringResource(R.string.app_picker_help) + " " + stringResource(R.string.app_picker_limits),
            style = MaterialTheme.typography.bodyMedium,
            color = Relay.colors.muted,
            modifier = Modifier.padding(horizontal = 24.dp),
        )
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text(stringResource(R.string.app_picker_search)) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
        )
        LazyColumn(contentPadding = PaddingValues(bottom = insets.calculateBottomPadding() + 24.dp)) {
            items(shown, key = { it.pkg }) { a ->
                val on = a.pkg in chosen
                Row(
                    Modifier
                        .fillMaxWidth()
                        .toggleable(value = on, role = Role.Checkbox) { toggle(a, it) }
                        .padding(horizontal = 24.dp, vertical = 10.dp)
                        .animateItem(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    AppIcon(a.pkg)
                    Spacer(Modifier.width(16.dp))
                    Text(a.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                    Checkbox(
                        checked = on, onCheckedChange = null,
                        colors = CheckboxDefaults.colors(checkedColor = Relay.colors.wa),
                    )
                }
            }
        }
    }
}

@Composable
private fun AppIcon(pkg: String) {
    val context = LocalContext.current
    val bmp = remember(pkg) {
        Apps.icon(context, pkg)?.let { d ->
            val size = 96
            val b = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
            d.setBounds(0, 0, size, size)
            d.draw(Canvas(b))
            b.asImageBitmap()
        }
    }
    Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp))) {
        if (bmp != null) Image(bmp, contentDescription = null, modifier = Modifier.fillMaxSize())
    }
}
