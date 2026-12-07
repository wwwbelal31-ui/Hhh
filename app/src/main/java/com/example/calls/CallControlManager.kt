package com.example.calls

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.provider.CallLog
import android.provider.ContactsContract
import android.telecom.TelecomManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.example.local.ArabicNormalizer

sealed interface CallActionOutcome {
    data class Success(val message: String) : CallActionOutcome
    data class PermissionRequired(val message: String, val permissions: List<String>) : CallActionOutcome
}

class CallControlManager(private val context: Context) {

    private fun hasPermission(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    @SuppressLint("MissingPermission")
    fun whoIsCalling(): CallActionOutcome {
        if (!hasPermission(Manifest.permission.READ_PHONE_STATE)) {
            return CallActionOutcome.PermissionRequired(
                message = "أحتاج إذن قراءة حالة الهاتف لمعرفة المتصل. يرجى منحه من الشاشة.",
                permissions = listOf(
                    Manifest.permission.READ_PHONE_STATE,
                    Manifest.permission.READ_CALL_LOG,
                    Manifest.permission.READ_CONTACTS
                )
            )
        }

        val snapshot = CallMonitorState.snapshot.value
        if (snapshot.status == LiveCallStatus.RINGING || snapshot.status == LiveCallStatus.ACTIVE) {
            val name = snapshot.callerDisplayName
            val number = snapshot.incomingNumber ?: readLatestIncomingFromCallLog()
            val resolvedName = name ?: number?.let { lookupContactName(it) }
            return when {
                !resolvedName.isNullOrBlank() ->
                    CallActionOutcome.Success("المتصل الآن هو $resolvedName.")
                !number.isNullOrBlank() ->
                    CallActionOutcome.Success("المتصل الآن رقم غير مسجل: ${formatSpokenNumber(number)}.")
                else ->
                    CallActionOutcome.Success("الهاتف يرن الآن، لكن الشبكة لم تظهر رقم المتصل. تأكد من منح إذن سجل المكالمات وجهات الاتصال.")
            }
        }

        val lastName = snapshot.lastCallerName
        val lastNumber = snapshot.lastCallerNumber ?: readLatestIncomingFromCallLog()
        val resolvedLast = lastName ?: lastNumber?.let { lookupContactName(it) }

        return when {
            !resolvedLast.isNullOrBlank() ->
                CallActionOutcome.Success("لا توجد مكالمة جارية حالياً. آخر متصل كان $resolvedLast.")
            !lastNumber.isNullOrBlank() ->
                CallActionOutcome.Success("لا توجد مكالمة جارية حالياً. آخر مكالمة كانت من الرقم ${formatSpokenNumber(lastNumber)}.")
            else ->
                CallActionOutcome.Success("لا توجد مكالمة واردة حالياً.")
        }
    }

    @SuppressLint("MissingPermission")
    fun answerIncomingCall(): CallActionOutcome {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return CallActionOutcome.Success("الرد التلقائي على المكالمات يتطلب أندرويد 8 أو أحدث.")
        }
        if (!hasPermission(Manifest.permission.ANSWER_PHONE_CALLS)) {
            return CallActionOutcome.PermissionRequired(
                message = "أحتاج إذن الرد على المكالمات لتنفيذ الأمر بدون لمس.",
                permissions = listOf(
                    Manifest.permission.ANSWER_PHONE_CALLS,
                    Manifest.permission.READ_PHONE_STATE
                )
            )
        }
        return try {
            val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            val snapshot = CallMonitorState.snapshot.value
            val isRinging = snapshot.status == LiveCallStatus.RINGING || telecomManager.isInCall
            if (!isRinging) {
                return CallActionOutcome.Success("لا توجد مكالمة واردة للرد عليها حالياً.")
            }
            @Suppress("DEPRECATION")
            telecomManager.acceptRingingCall()
            CallActionOutcome.Success("تم الرد على المكالمة.")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to accept ringing call", e)
            CallActionOutcome.Success("تعذر الرد على المكالمة، تأكد من وجود مكالمة واردة ومنح إذن الرد.")
        }
    }

    @SuppressLint("MissingPermission")
    fun rejectOrEndCall(): CallActionOutcome {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            return CallActionOutcome.Success("إنهاء المكالمة صوتياً يتطلب أندرويد 9 أو أحدث.")
        }
        if (!hasPermission(Manifest.permission.ANSWER_PHONE_CALLS)) {
            return CallActionOutcome.PermissionRequired(
                message = "أحتاج إذن إدارة المكالمات لرفض أو إنهاء المكالمة.",
                permissions = listOf(Manifest.permission.ANSWER_PHONE_CALLS)
            )
        }
        return try {
            val telecomManager = context.getSystemService(Context.TELECOM_SERVICE) as TelecomManager
            @Suppress("DEPRECATION")
            val ended = telecomManager.endCall()
            if (ended) {
                CallActionOutcome.Success("تم إنهاء المكالمة.")
            } else {
                CallActionOutcome.Success("لا توجد مكالمة نشطة أو واردة لإنهائها.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to end call", e)
            CallActionOutcome.Success("تعذر إنهاء المكالمة.")
        }
    }

    fun setSpeakerphone(enabled: Boolean): CallActionOutcome {
        return try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                if (enabled) {
                    val speakerDevice = audioManager.availableCommunicationDevices.firstOrNull {
                        it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER
                    }
                    if (speakerDevice != null) {
                        audioManager.setCommunicationDevice(speakerDevice)
                    }
                } else {
                    audioManager.clearCommunicationDevice()
                }
            } else {
                @Suppress("DEPRECATION")
                audioManager.isSpeakerphoneOn = enabled
            }
            val msg = if (enabled) "تم تشغيل مكبر الصوت." else "تم إيقاف مكبر الصوت."
            CallActionOutcome.Success(msg)
        } catch (e: Exception) {
            Log.e(TAG, "Failed toggling speakerphone", e)
            CallActionOutcome.Success("تعذر تغيير وضع مكبر الصوت.")
        }
    }

    fun callContactByName(rawTarget: String): CallActionOutcome {
        val cleanedTarget = ArabicNormalizer.normalize(rawTarget)
            .removePrefix("ب ")
            .removePrefix("على ")
            .removePrefix("علا ")
            .removePrefix("مع ")
            .trim()

        if (cleanedTarget.isBlank()) {
            return CallActionOutcome.Success("اذكر اسم الشخص أو الرقم الذي تريد الاتصال به.")
        }

        // Direct phone digits check
        val digitsOnly = rawTarget.filter { it.isDigit() || it == '+' }
        if (digitsOnly.length >= 3 && rawTarget.any { it.isDigit() }) {
            return placeCallToNumber(digitsOnly, digitsOnly)
        }

        if (!hasPermission(Manifest.permission.READ_CONTACTS)) {
            return CallActionOutcome.PermissionRequired(
                message = "أحتاج إذن جهات الاتصال للبحث عن $cleanedTarget والاتصال به بدون نت.",
                permissions = listOf(Manifest.permission.READ_CONTACTS, Manifest.permission.CALL_PHONE)
            )
        }

        val match = findContactNumber(cleanedTarget)
            ?: return CallActionOutcome.Success("لم أجد جهة اتصال باسم «$rawTarget» في هاتفك.")

        return placeCallToNumber(match.second, match.first)
    }

    @SuppressLint("MissingPermission")
    private fun placeCallToNumber(number: String, displayName: String): CallActionOutcome {
        val canDirectCall = hasPermission(Manifest.permission.CALL_PHONE)
        val action = if (canDirectCall) Intent.ACTION_CALL else Intent.ACTION_DIAL
        val intent = Intent(action, Uri.parse("tel:${Uri.encode(number)}")).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            if (canDirectCall) {
                CallActionOutcome.Success("جاري الاتصال بـ $displayName.")
            } else {
                CallActionOutcome.Success("فتحت شاشة الاتصال برقم $displayName. امنح إذن الاتصال للاتصال المباشر.")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed launching call intent", e)
            CallActionOutcome.Success("تعذر بدء المكالمة مع $displayName.")
        }
    }

    private fun readLatestIncomingFromCallLog(): String? {
        if (!hasPermission(Manifest.permission.READ_CALL_LOG)) return null
        return try {
            val projection = arrayOf(CallLog.Calls.NUMBER, CallLog.Calls.TYPE)
            context.contentResolver.query(
                CallLog.Calls.CONTENT_URI,
                projection,
                "${CallLog.Calls.TYPE} = ?",
                arrayOf(CallLog.Calls.INCOMING_TYPE.toString()),
                "${CallLog.Calls.DATE} DESC"
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (e: Exception) {
            Log.w(TAG, "Could not query call log", e)
            null
        }
    }

    private fun lookupContactName(number: String): String? {
        if (!hasPermission(Manifest.permission.READ_CONTACTS)) return null
        return try {
            val uri = Uri.withAppendedPath(
                ContactsContract.PhoneLookup.CONTENT_FILTER_URI,
                Uri.encode(number)
            )
            context.contentResolver.query(
                uri,
                arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        } catch (e: Exception) {
            null
        }
    }

    private fun findContactNumber(normalizedQuery: String): Pair<String, String>? {
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        val candidates = mutableListOf<Pair<String, String>>()
        try {
            context.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                projection,
                null,
                null,
                null
            )?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (cursor.moveToNext()) {
                    val name = cursor.getString(nameIdx) ?: continue
                    val number = cursor.getString(numIdx) ?: continue
                    val normName = ArabicNormalizer.normalize(name)
                    if (normName == normalizedQuery) {
                        return name to number
                    }
                    if (normName.contains(normalizedQuery) || normalizedQuery.contains(normName)) {
                        candidates.add(name to number)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "Contact query failed", e)
        }
        return candidates.firstOrNull()
    }

    private fun formatSpokenNumber(number: String): String {
        val clean = number.trim()
        return if (clean.length > 4) "ينتهي بـ ${clean.takeLast(4)}" else clean
    }

    companion object {
        private const val TAG = "CallControlManager"
    }
}
