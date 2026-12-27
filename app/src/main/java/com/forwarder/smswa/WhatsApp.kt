package com.forwarder.smswa

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

object WhatsApp {
    fun isInstalled(c: Context, pkg: String): Boolean =
        (BuildConfig.DEBUG && Prefs.isDemo(c)) || isReallyInstalled(c, pkg)

    private fun isReallyInstalled(c: Context, pkg: String): Boolean = try {
        c.packageManager.getPackageInfo(pkg, 0); true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    /** Opens the chat with [to] (digits) in WhatsApp, with [text] typed into the message box. */
    fun chatIntent(c: Context, text: String, to: String): Intent {
        val uri = Uri.parse("https://api.whatsapp.com/send?phone=$to&text=${Uri.encode(text)}")
        return Intent(Intent.ACTION_VIEW, uri)
            .setPackage(Prefs.waPackage(c))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
