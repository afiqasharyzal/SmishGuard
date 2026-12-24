package com.smishguard.app.sms

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.telephony.SmsManager
import androidx.core.content.ContextCompat

object SmsSender {
    fun hasPermission(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.SEND_SMS) == PackageManager.PERMISSION_GRANTED

    /** Sends a real SMS. Throws if the permission is missing or the number is invalid. */
    fun send(ctx: Context, address: String, text: String) {
        val manager = smsManager(ctx)
        val parts = manager.divideMessage(text)
        manager.sendMultipartTextMessage(address, null, parts, null, null)
    }

    @Suppress("DEPRECATION")
    private fun smsManager(ctx: Context): SmsManager =
        if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(SmsManager::class.java) else SmsManager.getDefault()
}
