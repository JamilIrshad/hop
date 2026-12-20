package com.forwarder.smswa

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    private lateinit var recipient: EditText
    private lateinit var waApp: RadioGroup
    private lateinit var enabled: Switch
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        Notifier.ensureChannel(this)

        recipient = findViewById(R.id.recipient)
        waApp = findViewById(R.id.waApp)
        enabled = findViewById(R.id.enabled)
        status = findViewById(R.id.status)

        recipient.setText(Prefs.recipient(this))
        waApp.check(
            if (Prefs.waPackage(this) == Prefs.PKG_WHATSAPP_BUSINESS) R.id.waBusiness else R.id.waNormal
        )
        enabled.isChecked = Prefs.isEnabled(this)

        findViewById<Button>(R.id.save).setOnClickListener { save(); toast("Saved") }
        findViewById<Button>(R.id.grantPerms).setOnClickListener { requestPerms() }
        findViewById<Button>(R.id.openA11y).setOnClickListener {
            startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))
        }
        findViewById<Button>(R.id.test).setOnClickListener {
            save()
            if (Prefs.recipient(this).isBlank()) {
                toast("Enter the recipient number first"); return@setOnClickListener
            }
            MessageQueue.add(this, "Test message from SMS → WhatsApp forwarder")
            Forwarder.dispatch(this)
        }
    }

    override fun onResume() {
        super.onResume()
        refreshStatus()
    }

    override fun onRequestPermissionsResult(code: Int, perms: Array<out String>, results: IntArray) {
        super.onRequestPermissionsResult(code, perms, results)
        refreshStatus()
    }

    private fun save() {
        Prefs.setRecipient(this, recipient.text.toString())
        Prefs.setWaPackage(
            this,
            if (waApp.checkedRadioButtonId == R.id.waBusiness) Prefs.PKG_WHATSAPP_BUSINESS
            else Prefs.PKG_WHATSAPP
        )
        Prefs.setEnabled(this, enabled.isChecked)
        recipient.setText(Prefs.recipient(this))
        refreshStatus()
    }

    private fun requestPerms() {
        val perms = mutableListOf(Manifest.permission.RECEIVE_SMS)
        if (Build.VERSION.SDK_INT >= 33) perms += Manifest.permission.POST_NOTIFICATIONS
        requestPermissions(perms.toTypedArray(), 1)
    }

    private fun has(perm: String) = checkSelfPermission(perm) == PackageManager.PERMISSION_GRANTED

    private fun a11yEnabled(): Boolean {
        val me = ComponentName(this, ForwarderAccessibilityService::class.java)
        val list = Settings.Secure.getString(
            contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        return list.split(':').any { ComponentName.unflattenFromString(it) == me }
    }

    private fun refreshStatus() {
        fun mark(ok: Boolean) = if (ok) "✅" else "❌"
        val pkg = Prefs.waPackage(this)
        val queued = MessageQueue.all(this).size
        status.text = buildString {
            appendLine("${mark(Prefs.recipient(this@MainActivity).isNotBlank())} Recipient set")
            appendLine("${mark(WhatsApp.isInstalled(this@MainActivity, pkg))} $pkg installed")
            appendLine("${mark(has(Manifest.permission.RECEIVE_SMS))} SMS permission")
            appendLine("${mark(Notifier.canPost(this@MainActivity))} Notification permission")
            appendLine("${mark(a11yEnabled())} Auto-send (Accessibility) on")
            append("Queued messages: $queued")
        }
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
