package com.example.local

import android.media.AudioManager
import com.example.calls.CallActionOutcome
import com.example.calls.CallControlManager
import com.example.data.CustomShortcutEntity

sealed interface LocalCommandResult {
    data object WakeOnly : LocalCommandResult
    data class HandledOffline(
        val reply: String,
        val category: String
    ) : LocalCommandResult

    data class NeedsPermission(
        val reply: String,
        val permissions: List<String>
    ) : LocalCommandResult

    data class RequiresOnlineAi(
        val cleanedPrompt: String
    ) : LocalCommandResult
}

/**
 * 100% Offline natural-language Arabic intent router for local device & call control.
 */
class LocalCommandEngine(
    private val appLauncher: AppLauncherManager,
    private val callControl: CallControlManager,
    private val deviceControl: DeviceControlManager
) {

    fun processCommand(
        rawUtterance: String,
        customWakeWord: String,
        customShortcuts: List<CustomShortcutEntity>
    ): LocalCommandResult {
        val wakeParsed = ArabicNormalizer.extractWakeAndCommand(rawUtterance, customWakeWord)
        if (wakeParsed.wakeDetected && wakeParsed.commandAfterWake.isBlank()) {
            return LocalCommandResult.WakeOnly
        }

        val cmd = if (wakeParsed.wakeDetected) {
            wakeParsed.commandAfterWake
        } else {
            ArabicNormalizer.normalize(rawUtterance)
        }

        if (cmd.isBlank()) return LocalCommandResult.WakeOnly

        // 0. Check exact custom shortcut first even without "افتح"
        val directShortcut = customShortcuts.firstOrNull {
            cmd == it.normalizedTrigger || cmd.contains(it.normalizedTrigger)
        }
        if (directShortcut != null) {
            val reply = appLauncher.launchByPackage(
                directShortcut.targetPackage,
                directShortcut.targetAppName
            ) ?: "تعذر فتح ${directShortcut.targetAppName}."
            return LocalCommandResult.HandledOffline(reply, "تطبيق")
        }

        // 1. Who is calling? ("من المتصل", "مين بيتصل", "مين المتصل", "من يتصل", "من على الخط")
        if (matchesAny(
                cmd,
                listOf(
                    "من المتصل", "مين المتصل", "مين بيتصل", "من يتصل", "من اللي بيتصل",
                    "مين الي بيتصل", "مين على الخط", "من علي الخط", "هويه المتصل",
                    "اسم المتصل", "من المتصل الان", "مين متصل", "who is calling"
                )
            )
        ) {
            return mapCallOutcome(callControl.whoIsCalling(), "المكالمات")
        }

        // 2. Answer incoming call ("رد على المكالمة", "رد علا المكالمه", "اقبل المكالمة", "افتح الخط", "رد")
        if (matchesAny(
                cmd,
                listOf(
                    "رد علي المكالمه", "رد علا المكالمه", "رد على المكالمة",
                    "رد المكالمه", "جاوب المكالمه", "اقبل المكالمه",
                    "فتح الخط", "افتح الخط", "رد ع المكالمه", "رد يا ذكي",
                    "answer call", "accept call"
                )
            ) || cmd == "رد" || cmd == "اجب"
        ) {
            return mapCallOutcome(callControl.answerIncomingCall(), "المكالمات")
        }

        // 3. Reject or end call ("ارفض المكالمة", "اقفل المكالمة", "اسكر الخط", "اغلق المكالمة")
        if (matchesAny(
                cmd,
                listOf(
                    "ارفض المكالمه", "رفض المكالمه", "اقفل المكالمه", "اغلق المكالمه",
                    "انهاء المكالمه", "انهي المكالمه", "سكر المكالمه", "اقفل الخط",
                    "اسكر الخط", "reject call", "end call"
                )
            ) || cmd == "ارفض" || cmd == "اقفل"
        ) {
            return mapCallOutcome(callControl.rejectOrEndCall(), "المكالمات")
        }

        // 4. Speakerphone during call
        if (matchesAny(cmd, listOf("شغل السبيكر", "افتح السبيكر", "شغل مكبر الصوت", "افتح مكبر الصوت", "سبيكر"))) {
            return mapCallOutcome(callControl.setSpeakerphone(true), "الصوت")
        }
        if (matchesAny(cmd, listOf("اقفل السبيكر", "اطفي السبيكر", "اغلق مكبر الصوت", "اطفي مكبر الصوت"))) {
            return mapCallOutcome(callControl.setSpeakerphone(false), "الصوت")
        }

        // 5. Call a contact ("اتصل بـ ...", "كلم ...")
        val callPrefixes = listOf("اتصل ب ", "اتصل علي ", "اتصل علا ", "اتصل مع ", "اتصل ", "كلم ", "دق علي ", "دق علا ")
        for (prefix in callPrefixes) {
            if (cmd.startsWith(prefix)) {
                val target = cmd.removePrefix(prefix).trim()
                return mapCallOutcome(callControl.callContactByName(target), "اتصال")
            }
        }

        // 6. Flashlight ("شغل الكشاف", "اطفي الكشاف", "الفلاش")
        if (matchesAny(cmd, listOf("شغل الكشاف", "افتح الكشاف", "شغل الفلاش", "افتح الفلاش", "شغل النور", "كشاف"))) {
            return LocalCommandResult.HandledOffline(deviceControl.setFlashlight(true), "الكشاف")
        }
        if (matchesAny(cmd, listOf("اطفي الكشاف", "اقفل الكشاف", "اغلق الكشاف", "اطفي الفلاش", "اقفل الفلاش", "اطفئ الكشاف"))) {
            return LocalCommandResult.HandledOffline(deviceControl.setFlashlight(false), "الكشاف")
        }

        // 7. Volume & Ringer modes
        if (matchesAny(cmd, listOf("ارفع الصوت", "علي الصوت", "زود الصوت", "رفع الصوت", "volume up"))) {
            return LocalCommandResult.HandledOffline(deviceControl.adjustVolume(AudioManager.ADJUST_RAISE), "الصوت")
        }
        if (matchesAny(cmd, listOf("وطي الصوت", "اخفض الصوت", "نقص الصوت", "خفض الصوت", "قلل الصوت", "volume down"))) {
            return LocalCommandResult.HandledOffline(deviceControl.adjustVolume(AudioManager.ADJUST_LOWER), "الصوت")
        }
        if (matchesAny(cmd, listOf("وضع صامت", "صامت", "اكتم الصوت", "كتم الصوت"))) {
            return LocalCommandResult.HandledOffline(
                deviceControl.setRingerMode(AudioManager.RINGER_MODE_SILENT, "الصامت"),
                "الصوت"
            )
        }
        if (matchesAny(cmd, listOf("وضع هزاز", "هزاز", "اهتزاز"))) {
            return LocalCommandResult.HandledOffline(
                deviceControl.setRingerMode(AudioManager.RINGER_MODE_VIBRATE, "الاهتزاز"),
                "الصوت"
            )
        }
        if (matchesAny(cmd, listOf("وضع عام", "شغل الصوت", "الغاء الصامت", "الغي الصامت"))) {
            return LocalCommandResult.HandledOffline(
                deviceControl.setRingerMode(AudioManager.RINGER_MODE_NORMAL, "العام"),
                "الصوت"
            )
        }

        // 8. System panels (Wi-Fi / Bluetooth / Settings)
        if (matchesAny(cmd, listOf("افتح الواي فاي", "الواي فاي", "اعدادات الواي فاي", "واي فاي", "wifi"))) {
            return LocalCommandResult.HandledOffline(deviceControl.openWifiPanel(), "الإعدادات")
        }
        if (matchesAny(cmd, listOf("افتح البلوتوث", "البلوتوث", "اعدادات البلوتوث", "بلوتوث", "bluetooth"))) {
            return LocalCommandResult.HandledOffline(deviceControl.openBluetoothSettings(), "الإعدادات")
        }
        if (matchesAny(cmd, listOf("افتح الاعدادات", "الاعدادات", "الضبط", "settings"))) {
            return LocalCommandResult.HandledOffline(deviceControl.openSystemSettings(), "الإعدادات")
        }

        // 9. Battery, Time, Date
        if (matchesAny(cmd, listOf("كم البطاريه", "شحن البطاريه", "نسبه البطاريه", "البطاريه كم", "البطاريه"))) {
            return LocalCommandResult.HandledOffline(deviceControl.getBatteryStatusArabic(), "النظام")
        }
        if (matchesAny(cmd, listOf("كم الساعه", "الساعه كم", "الوقت الان", "كم الوقت", "الساعه"))) {
            return LocalCommandResult.HandledOffline(deviceControl.getCurrentTimeArabic(), "الوقت")
        }
        if (matchesAny(cmd, listOf("تاريخ اليوم", "ما هو التاريخ", "كم التاريخ", "التاريخ"))) {
            return LocalCommandResult.HandledOffline(deviceControl.getCurrentDateArabic(), "الوقت")
        }

        // 10. Timer / Alarm parsing
        if (cmd.contains("مؤقت") || cmd.contains("تايمر")) {
            val number = Regex("\\d+").find(cmd)?.value?.toIntOrNull() ?: 5
            return LocalCommandResult.HandledOffline(deviceControl.setTimerMinutes(number), "المؤقت")
        }
        if (cmd.contains("منبه")) {
            val numbers = Regex("\\d+").findAll(cmd).map { it.value.toInt() }.toList()
            val hour = numbers.getOrNull(0) ?: 7
            val minute = numbers.getOrNull(1) ?: 0
            return LocalCommandResult.HandledOffline(deviceControl.setAlarm(hour, minute), "المنبه")
        }

        // 11. Open installed app ("افتح الواتس", "شغل اليوتيوب", "افتح ...", "open ...")
        val openPrefixes = listOf("افتح لي ", "افتحلي ", "افتح ", "شغل لي ", "شغلي ", "شغل ", "ادخل على ", "ادخل علا ", "open ", "launch ")
        for (prefix in openPrefixes) {
            if (cmd.startsWith(prefix)) {
                val appTarget = cmd.removePrefix(prefix).trim()
                if (appTarget.isNotBlank()) {
                    val reply = appLauncher.launchAppFromQuery(appTarget, customShortcuts)
                    return LocalCommandResult.HandledOffline(reply, "التطبيقات")
                }
            }
        }

        // Not a local phone control command -> route to Gemini AI (when online)
        return LocalCommandResult.RequiresOnlineAi(cleanedPrompt = cmd)
    }

    private fun matchesAny(cmd: String, patterns: List<String>): Boolean {
        return patterns.any { pattern ->
            val normPattern = ArabicNormalizer.normalize(pattern)
            cmd == normPattern || cmd.contains(normPattern)
        }
    }

    private fun mapCallOutcome(outcome: CallActionOutcome, category: String): LocalCommandResult {
        return when (outcome) {
            is CallActionOutcome.Success -> LocalCommandResult.HandledOffline(outcome.message, category)
            is CallActionOutcome.PermissionRequired ->
                LocalCommandResult.NeedsPermission(outcome.message, outcome.permissions)
        }
    }
}
