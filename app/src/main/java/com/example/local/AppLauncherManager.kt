package com.example.local

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.example.data.CustomShortcutEntity

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val normalizedLabel: String
)

class AppLauncherManager(private val context: Context) {

    // Comprehensive offline Arabic & colloquial dialect alias map to common package names/keywords
    private val packageAliases: Map<String, List<String>> = mapOf(
        "com.whatsapp" to listOf("الواتس", "واتس", "واتساب", "الواتساب", "وتس", "الوتس", "واتس اب", "whatsapp"),
        "com.whatsapp.w4b" to listOf("واتساب الاعمال", "واتس اعمال", "whatsapp business"),
        "com.google.android.youtube" to listOf("يوتيوب", "اليوتيوب", "youtube"),
        "org.telegram.messenger" to listOf("تليجرام", "تيليجرام", "التليجرام", "تلغرام", "telegram"),
        "com.facebook.katana" to listOf("فيسبوك", "الفيس", "الفيسبوك", "فيس", "facebook"),
        "com.facebook.orca" to listOf("ماسنجر", "المسنجر", "messenger"),
        "com.instagram.android" to listOf("انستقرام", "انستغرام", "انستا", "الانستا", "instagram"),
        "com.zhiliaoapp.musically" to listOf("تيك توك", "تيكتوك", "tiktok"),
        "com.snapchat.android" to listOf("سناب", "سناب شات", "السناب", "snapchat"),
        "com.twitter.android" to listOf("تويتر", "اكس", "twitter"),
        "com.google.android.apps.maps" to listOf("خرائط", "الخرائط", "خرائط جوجل", "ماب", "maps"),
        "com.android.chrome" to listOf("كروم", "جوجل كروم", "المتصفح", "chrome", "browser"),
        "com.google.android.gm" to listOf("جيميل", "الايميل", "البريد", "gmail"),
        "com.android.settings" to listOf("الاعدادات", "اعدادات", "الضبط", "settings"),
        "com.google.android.deskclock" to listOf("الساعه", "ساعه", "المنبه", "منبه", "clock"),
        "com.google.android.calculator" to listOf("الحاسبه", "الاله الحاسبه", "حاسبه", "calculator"),
        "com.google.android.calendar" to listOf("التقويم", "تقويم", "calendar"),
        "com.google.android.apps.photos" to listOf("الصور", "المعرض", "الاستوديو", "جاليري", "photos", "gallery"),
        "com.google.android.apps.messaging" to listOf("الرسائل", "رسائل", "المسجات", "messages"),
        "com.google.android.dialer" to listOf("الهاتف", "المكالمات", "الاتصال", "phone")
    )

    private val labelKeywordFallbacks: Map<String, List<String>> = mapOf(
        "الكاميرا" to listOf("camera", "كاميرا", "التصوير"),
        "كاميرا" to listOf("camera", "كاميرا"),
        "المعرض" to listOf("gallery", "photos", "معرض", "الصور", "الاستوديو"),
        "الصور" to listOf("photos", "gallery", "الصور"),
        "الرسائل" to listOf("messages", "messaging", "رسائل", "الرسايل"),
        "الهاتف" to listOf("phone", "dialer", "هاتف", "الهاتف", "الاتصال"),
        "الساعه" to listOf("clock", "alarm", "ساعه", "الساعة"),
        "المنبه" to listOf("clock", "alarm", "منبه", "الساعة"),
        "الحاسبه" to listOf("calculator", "حاسبة", "الآلة الحاسبة"),
        "المتصفح" to listOf("chrome", "browser", "internet", "متصفح"),
        "الاعدادات" to listOf("settings", "إعدادات", "الضبط"),
        "جهات الاتصال" to listOf("contacts", "جهات الاتصال", "الاسماء"),
        "الموسيقى" to listOf("music", "spotify", "yt music", "موسيقى")
    )

    fun listInstalledLauncherApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val mainIntent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(mainIntent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(mainIntent, 0)
        }

        return resolveInfos
            .mapNotNull { info ->
                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = info.loadLabel(pm)?.toString()?.trim().orEmpty()
                if (label.isBlank()) return@mapNotNull null
                InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    normalizedLabel = ArabicNormalizer.normalize(label)
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label }
    }

    fun launchByPackage(packageName: String, displayName: String? = null): String? {
        val pm = context.packageManager
        val launchIntent = pm.getLaunchIntentForPackage(packageName) ?: return null
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(launchIntent)
            val appTitle = displayName ?: run {
                val appInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getApplicationInfo(packageName, 0)
                }
                pm.getApplicationLabel(appInfo).toString()
            }
            "تم فتح $appTitle."
        } catch (_: Exception) {
            null
        }
    }

    fun launchAppFromQuery(
        rawAppQuery: String,
        customShortcuts: List<CustomShortcutEntity> = emptyList()
    ): String {
        val cleaned = ArabicNormalizer.normalize(rawAppQuery)
            .removePrefix("تطبيق ")
            .removePrefix("برنامج ")
            .removePrefix("ال ")
            .trim()
        val fullNorm = ArabicNormalizer.normalize(rawAppQuery)

        if (cleaned.isBlank() && fullNorm.isBlank()) {
            return "اذكر اسم التطبيق الذي تريد فتحه."
        }

        // 1. Check user-defined custom shortcuts first
        val shortcutMatch = customShortcuts.firstOrNull { shortcut ->
            shortcut.normalizedTrigger == fullNorm ||
                shortcut.normalizedTrigger == cleaned ||
                fullNorm.contains(shortcut.normalizedTrigger)
        }
        if (shortcutMatch != null) {
            val result = launchByPackage(shortcutMatch.targetPackage, shortcutMatch.targetAppName)
            if (result != null) return result
        }

        val installed = listInstalledLauncherApps()

        // 2. Check explicit package aliases (e.g., الواتس -> com.whatsapp)
        for ((pkg, aliases) in packageAliases) {
            val matchedAlias = aliases.any { alias ->
                val normAlias = ArabicNormalizer.normalize(alias)
                fullNorm == normAlias || cleaned == normAlias ||
                    fullNorm.contains(normAlias)
            }
            if (matchedAlias) {
                val installedTarget = installed.firstOrNull { it.packageName == pkg }
                if (installedTarget != null) {
                    launchByPackage(installedTarget.packageName, installedTarget.label)?.let { return it }
                } else {
                    // Try direct launch even if filtered, or match label
                    launchByPackage(pkg)?.let { return it }
                }
            }
        }

        // 3. Exact or substring match against installed app labels
        val directMatch = installed.firstOrNull {
            it.normalizedLabel == fullNorm || it.normalizedLabel == cleaned
        } ?: installed.firstOrNull {
            it.normalizedLabel.contains(cleaned) || cleaned.contains(it.normalizedLabel)
        }
        if (directMatch != null) {
            launchByPackage(directMatch.packageName, directMatch.label)?.let { return it }
        }

        // 4. Keyword fallbacks for system apps whose package names vary by OEM
        for ((arabicKey, keywords) in labelKeywordFallbacks) {
            if (fullNorm.contains(arabicKey) || cleaned.contains(arabicKey)) {
                val oemMatch = installed.firstOrNull { app ->
                    keywords.any { kw ->
                        app.normalizedLabel.contains(kw) || app.packageName.lowercase().contains(kw)
                    }
                }
                if (oemMatch != null) {
                    launchByPackage(oemMatch.packageName, oemMatch.label)?.let { return it }
                }
            }
        }

        return "لم أجد تطبيقاً باسم «$rawAppQuery» مثبتاً على هذا الجهاز."
    }
}
