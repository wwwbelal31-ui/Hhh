package com.example.local

import android.content.Context
import android.content.Intent
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.os.BatteryManager
import android.os.Build
import android.provider.AlarmClock
import android.provider.Settings
import android.util.Log
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class DeviceControlManager(private val context: Context) {

    private var torchEnabled = false

    fun setFlashlight(enable: Boolean): String {
        return try {
            val cameraManager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
            val cameraId = cameraManager.cameraIdList.firstOrNull { id ->
                val chars = cameraManager.getCameraCharacteristics(id)
                chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true
            } ?: return "هذا الجهاز لا يحتوي على كشاف فلاش."

            cameraManager.setTorchMode(cameraId, enable)
            torchEnabled = enable
            if (enable) "تم تشغيل الكشاف." else "تم إطفاء الكشاف."
        } catch (e: Exception) {
            Log.e(TAG, "Failed controlling torch", e)
            "تعذر التحكم في الكشاف على هذا الجهاز."
        }
    }

    fun toggleFlashlight(): String = setFlashlight(!torchEnabled)

    fun adjustVolume(direction: Int): String {
        return try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audioManager.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                direction,
                AudioManager.FLAG_SHOW_UI
            )
            audioManager.adjustStreamVolume(
                AudioManager.STREAM_RING,
                direction,
                0
            )
            if (direction == AudioManager.ADJUST_RAISE) "تم رفع مستوى الصوت." else "تم خفض مستوى الصوت."
        } catch (e: Exception) {
            "تعذر تعديل مستوى الصوت."
        }
    }

    fun setRingerMode(mode: Int, label: String): String {
        return try {
            val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
            audioManager.ringerMode = mode
            "تم تحويل الهاتف إلى وضع $label."
        } catch (e: SecurityException) {
            "لتحويل الهاتف للوضع الصامت قد يلزم السماح بالوصول إلى وضع عدم الإزعاج من الإعدادات."
        } catch (e: Exception) {
            "تعذر تغيير وضع الرنين."
        }
    }

    fun getBatteryStatusArabic(): String {
        val bm = context.getSystemService(Context.BATTERY_SERVICE) as BatteryManager
        val pct = bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)
        val charging = bm.isCharging
        return if (pct in 0..100) {
            if (charging) "نسبة البطارية الآن $pct بالمئة، والهاتف متصل بالشاحن."
            else "نسبة البطارية الآن $pct بالمئة."
        } else {
            "تعذر قراءة نسبة البطارية."
        }
    }

    fun getCurrentTimeArabic(): String {
        val cal = Calendar.getInstance()
        val fmt = SimpleDateFormat("h:mm a", Locale("ar"))
        return "الساعة الآن ${fmt.format(cal.time)}."
    }

    fun getCurrentDateArabic(): String {
        val cal = Calendar.getInstance()
        val fmt = SimpleDateFormat("EEEE d MMMM yyyy", Locale("ar"))
        return "تاريخ اليوم هو ${fmt.format(cal.time)}."
    }

    fun openWifiPanel(): String {
        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            Intent(Settings.Panel.ACTION_WIFI)
        } else {
            Intent(Settings.ACTION_WIFI_SETTINGS)
        }.apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }

        return try {
            context.startActivity(intent)
            "تم فتح إعدادات الواي فاي."
        } catch (_: Exception) {
            "تعذر فتح إعدادات الواي فاي."
        }
    }

    fun openBluetoothSettings(): String {
        val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            "تم فتح إعدادات البلوتوث."
        } catch (_: Exception) {
            "تعذر فتح إعدادات البلوتوث."
        }
    }

    fun openSystemSettings(): String {
        val intent = Intent(Settings.ACTION_SETTINGS).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            "تم فتح إعدادات الهاتف."
        } catch (_: Exception) {
            "تعذر فتح الإعدادات."
        }
    }

    fun setTimerMinutes(minutes: Int): String {
        val safeMinutes = minutes.coerceIn(1, 720)
        val intent = Intent(AlarmClock.ACTION_SET_TIMER).apply {
            putExtra(AlarmClock.EXTRA_LENGTH, safeMinutes * 60)
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            "تم ضبط مؤقت لمدة $safeMinutes دقائق."
        } catch (_: Exception) {
            "تعذر ضبط المؤقت على هذا الجهاز."
        }
    }

    fun setAlarm(hour24: Int, minute: Int): String {
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, hour24.coerceIn(0, 23))
            putExtra(AlarmClock.EXTRA_MINUTES, minute.coerceIn(0, 59))
            putExtra(AlarmClock.EXTRA_SKIP_UI, true)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return try {
            context.startActivity(intent)
            val formattedMin = minute.toString().padStart(2, '0')
            "تم ضبط المنبه على الساعة $hour24:$formattedMin."
        } catch (_: Exception) {
            "تعذر ضبط المنبه."
        }
    }

    companion object {
        private const val TAG = "DeviceControlManager"
    }
}
