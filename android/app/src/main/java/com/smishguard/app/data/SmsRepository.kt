package com.smishguard.app.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.Telephony
import androidx.core.content.ContextCompat

object SmsRepository {
    fun hasPermission(ctx: Context): Boolean =
        ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_SMS) == PackageManager.PERMISSION_GRANTED

    /** Reads the most recent inbox and sent messages, oldest first. */
    fun readAll(ctx: Context, limit: Int = 400): List<SmsItem> {
        val out = mutableListOf<SmsItem>()
        val projection = arrayOf(
            Telephony.Sms._ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY,
            Telephony.Sms.DATE, Telephony.Sms.TYPE,
        )
        val cursor = ctx.contentResolver.query(
            Telephony.Sms.CONTENT_URI, projection, null, null, "date DESC",
        ) ?: return out

        cursor.use { c ->
            val iId = c.getColumnIndexOrThrow(Telephony.Sms._ID)
            val iAddr = c.getColumnIndexOrThrow(Telephony.Sms.ADDRESS)
            val iBody = c.getColumnIndexOrThrow(Telephony.Sms.BODY)
            val iDate = c.getColumnIndexOrThrow(Telephony.Sms.DATE)
            val iType = c.getColumnIndexOrThrow(Telephony.Sms.TYPE)
            while (c.moveToNext() && out.size < limit) {
                val type = c.getInt(iType)
                if (type != Telephony.Sms.MESSAGE_TYPE_INBOX && type != Telephony.Sms.MESSAGE_TYPE_SENT) continue
                out.add(
                    SmsItem(
                        id = c.getLong(iId),
                        address = c.getString(iAddr) ?: "Unknown",
                        body = c.getString(iBody) ?: "",
                        date = c.getLong(iDate),
                        incoming = type == Telephony.Sms.MESSAGE_TYPE_INBOX,
                    )
                )
            }
        }
        return out.sortedBy { it.date }
    }
}
