package com.example.calls

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import android.telephony.TelephonyManager
import android.util.Log
import androidx.core.content.ContextCompat

class ZakiCallStateReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != TelephonyManager.ACTION_PHONE_STATE_CHANGED) return

        val stateStr = intent.getStringExtra(TelephonyManager.EXTRA_STATE) ?: return
        @Suppress("DEPRECATION")
        val rawNumber = intent.getStringExtra(TelephonyManager.EXTRA_INCOMING_NUMBER)

        when (stateStr) {
            TelephonyManager.EXTRA_STATE_RINGING -> {
                val contactName = rawNumber?.let { resolveContactName(context, it) }
                CallMonitorState.onRinging(rawNumber, contactName)

                val announcement = buildRingAnnouncement(contactName, rawNumber)
                CallMonitorState.emitRingAnnouncement(announcement)
            }

            TelephonyManager.EXTRA_STATE_OFFHOOK -> {
                CallMonitorState.onActive()
            }

            TelephonyManager.EXTRA_STATE_IDLE -> {
                CallMonitorState.onIdle()
            }
        }
    }

    private fun resolveContactName(context: Context, phoneNumber: String): String? {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.READ_CONTACTS)
            != PackageManager.PERMISSION_GRANTED
        ) {
            return null
        }
        return try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(phoneNumber)
            )
            val projection = arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME)
            context.contentResolver.query(uri, projection, null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    cursor.getString(0)
                } else {
                    null
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed resolving contact name offline", e)
            null
        }
    }

    private fun buildRingAnnouncement(name: String?, number: String?): String {
        return when {
            !name.isNullOrBlank() -> "مكالمة واردة من $name. قل يا ذكي رد على المكالمة أو ارفض."
            !number.isNullOrBlank() -> {
                val tail = number.takeLast(4)
                "مكالمة واردة من رقم غير مسجل ينتهي بـ $tail. قل يا ذكي رد على المكالمة أو ارفض."
            }
            else -> "توجد مكالمة واردة الآن. قل يا ذكي رد على المكالمة للرد بدون لمس."
        }
    }

    companion object {
        private const val TAG = "ZakiCallReceiver"
    }
}
