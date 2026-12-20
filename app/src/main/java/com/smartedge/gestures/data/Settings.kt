package com.smartedge.gestures.data

import android.content.Context
import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

val GESTURE_KEYS = listOf("short", "long", "up", "down", "diagUp", "diagDown")

/** Action ids are the same strings the web prototype uses, so its backup JSON can be imported. */
val ACTION_IDS = listOf(
    "back", "home", "recents", "notifications", "quickSettings", "launcher", "recorder",
    "screenshot", "flashlight", "volume", "openApp", "settings", "lock", "none"
)
val TILE_IDS = listOf(
    "wifi", "data", "bluetooth", "sound", "brightness", "flashlight", "rotate",
    "night", "screenshot", "lock", "settings", "recorder", "close"
)

val TILE_LABEL: Map<String, Pair<String, String>> = mapOf(
    "wifi" to ("Wi-Fi" to "Wi-Fi"),
    "data" to ("بيانات الهاتف" to "Mobile data"),
    "bluetooth" to ("بلوتوث" to "Bluetooth"),
    "sound" to ("الصوت" to "Sound"),
    "brightness" to ("السطوع" to "Brightness"),
    "flashlight" to ("المصباح" to "Flashlight"),
    "rotate" to ("التدوير" to "Rotation"),
    "night" to ("الوضع الليلي" to "Night mode"),
    "screenshot" to ("لقطة شاشة" to "Screenshot"),
    "lock" to ("قفل الشاشة" to "Lock"),
    "settings" to ("الإعدادات" to "Settings"),
    "recorder" to ("مسجل الشاشة" to "Recorder"),
    "close" to ("إغلاق" to "Close"),
)

val ACTION_LABEL: Map<String, Pair<String, String>> = mapOf(
    "back" to ("الرجوع للخلف" to "Back"),
    "home" to ("الشاشة الرئيسية" to "Home"),
    "recents" to ("التطبيقات الأخيرة" to "Recent apps"),
    "notifications" to ("فتح الإشعارات" to "Open notifications"),
    "quickSettings" to ("الإعدادات السريعة" to "Quick settings"),
    "launcher" to ("المشغّل السريع" to "Quick launcher"),
    "recorder" to ("مسجل الشاشة" to "Screen recorder"),
    "screenshot" to ("تصوير الشاشة (Android 9+)" to "Screenshot (Android 9+)"),
    "flashlight" to ("تشغيل المصباح" to "Flashlight"),
    "volume" to ("التحكم بالصوت" to "Volume control"),
    "openApp" to ("فتح تطبيق معين" to "Open a specific app"),
    "settings" to ("فتح الإعدادات" to "Open settings"),
    "lock" to ("قفل الشاشة (Android 9+)" to "Lock screen (Android 9+)"),
    "none" to ("لا شيء" to "Do nothing"),
)

data class HandleCfg(
    val enabled: Boolean = true,
    val width: Int = 18,          // dp
    val length: Int = 32,         // % of screen height
    val position: Int = 55,       // % vertical centre
    val sensitivity: Int = 50,    // 0..100
    val speed: Int = 60,          // 0..100 (kept for backup compatibility)
    val haptic: Int = 1,          // 0..3
    val color: Int = 0xFF2F7BFF.toInt(),
    val opacity: Int = 65,        // 10..100
    val indicator: Boolean = true,
    val longSwipe: Boolean = true,
    val diagonal: Boolean = true,
    val actions: Map<String, String> = defaultActions(),
    val apps: Map<String, String> = emptyMap(), // gesture -> package, for "openApp"
)

fun defaultActions() = mapOf(
    "short" to "back", "long" to "home", "up" to "recents",
    "down" to "notifications", "diagUp" to "launcher", "diagDown" to "recorder",
)

data class LauncherCfg(
    val order: List<String> = TILE_IDS,
    val enabled: List<String> = TILE_IDS,
    val cols: Int = 4,
    val rows: Int = 3,
    val scale: Int = 100,
    val opacity: Int = 100,
)

data class RecCfg(
    val countdown: Boolean = true,
    val secs: Int = 3,                 // 3 | 5 | 10
    val quality: String = "high",      // low | medium | high | ultra
    val res: String = "1080",          // 480 | 720 | 1080 | native
    val fps: Int = 30,                 // 15 | 24 | 30 | 60
    val audio: String = "none",        // none | mic | media | media_mic
    val vibStart: Boolean = true,
    val vibStop: Boolean = true,
) {
    val bitrate: Int get() = when (quality) { "low" -> 2_000_000; "medium" -> 5_000_000; "ultra" -> 16_000_000; else -> 8_000_000 }
    val height: Int get() = when (res) { "480" -> 480; "720" -> 720; "1080" -> 1080; else -> 0 }
}

data class GeneralCfg(
    val haptics: Boolean = true,
    val hideFromRecents: Boolean = false,
)

data class Settings(
    val lang: String = if (Locale.getDefault().language == "ar") "ar" else "en",
    val theme: String = "dark",        // dark | light | auto
    val unify: Boolean = false,
    val left: HandleCfg = HandleCfg(color = 0xFF2F7BFF.toInt()),
    val right: HandleCfg = HandleCfg(color = 0xFFE3B341.toInt()),
    val launcher: LauncherCfg = LauncherCfg(),
    val rec: RecCfg = RecCfg(),
    val general: GeneralCfg = GeneralCfg(),
) {
    val ar: Boolean get() = lang == "ar"

    fun toJson(): JSONObject = JSONObject().apply {
        put("lang", lang); put("theme", theme); put("unify", unify)
        put("left", left.toJson()); put("right", right.toJson())
        put("launcher", JSONObject().apply {
            put("order", JSONArray(launcher.order)); put("enabled", JSONArray(launcher.enabled))
            put("cols", launcher.cols); put("rows", launcher.rows)
            put("scale", launcher.scale); put("opacity", launcher.opacity)
        })
        put("rec", JSONObject().apply {
            put("countdown", rec.countdown); put("secs", rec.secs); put("quality", rec.quality)
            put("res", rec.res); put("fps", rec.fps)
            put("audio", if (rec.audio == "media_mic") "mediaMic" else rec.audio)
            put("vibStart", rec.vibStart); put("vibStop", rec.vibStop)
        })
        put("general", JSONObject().apply {
            put("haptics", general.haptics); put("hideFromRecents", general.hideFromRecents)
        })
    }

    companion object {
        fun fromJson(j: JSONObject): Settings {
            val d = Settings()
            val lj = j.optJSONObject("launcher")
            val rj = j.optJSONObject("rec")
            val gj = j.optJSONObject("general")
            return Settings(
                lang = j.optString("lang", d.lang).takeIf { it == "ar" || it == "en" } ?: d.lang,
                theme = j.optString("theme", d.theme).takeIf { it in listOf("dark", "light", "auto") } ?: d.theme,
                unify = j.optBoolean("unify", d.unify),
                left = handleFrom(j.optJSONObject("left"), d.left),
                right = handleFrom(j.optJSONObject("right"), d.right),
                launcher = if (lj == null) d.launcher else LauncherCfg(
                    order = strList(lj.optJSONArray("order")).filter { it in TILE_IDS }.distinct()
                        .let { o -> o + TILE_IDS.filter { it !in o } },
                    enabled = strList(lj.optJSONArray("enabled")).filter { it in TILE_IDS },
                    cols = lj.optInt("cols", 4).coerceIn(2, 5),
                    rows = lj.optInt("rows", 3).coerceIn(1, 5),
                    scale = lj.optInt("scale", 100).coerceIn(70, 130),
                    opacity = lj.optInt("opacity", 100).coerceIn(40, 100),
                ),
                rec = if (rj == null) d.rec else RecCfg(
                    countdown = rj.optBoolean("countdown", true),
                    secs = rj.optInt("secs", 3).takeIf { it in listOf(3, 5, 10) } ?: 3,
                    quality = rj.optString("quality", "high").takeIf { it in listOf("low", "medium", "high", "ultra") } ?: "high",
                    res = rj.optString("res", "1080").takeIf { it in listOf("480", "720", "1080", "native") } ?: "1080",
                    fps = rj.optInt("fps", 30).takeIf { it in listOf(15, 24, 30, 60) } ?: 30,
                    audio = rj.optString("audio", "none").let { if (it == "mediaMic") "media_mic" else it }
                        .takeIf { it in listOf("none", "mic", "media", "media_mic") } ?: "none",
                    vibStart = rj.optBoolean("vibStart", true),
                    vibStop = rj.optBoolean("vibStop", true),
                ),
                general = if (gj == null) d.general else GeneralCfg(
                    haptics = gj.optBoolean("haptics", true),
                    hideFromRecents = gj.optBoolean("hideFromRecents", false),
                ),
            )
        }

        private fun strList(a: JSONArray?): List<String> =
            if (a == null) emptyList() else (0 until a.length()).map { a.optString(it) }

        private fun handleFrom(j: JSONObject?, d: HandleCfg): HandleCfg {
            if (j == null) return d
            val acts = j.optJSONObject("actions")
            val apps = j.optJSONObject("apps")
            return HandleCfg(
                enabled = j.optBoolean("enabled", d.enabled),
                width = j.optInt("width", d.width).coerceIn(8, 40),
                length = j.optInt("length", d.length).coerceIn(10, 80),
                position = j.optInt("position", d.position).coerceIn(10, 90),
                sensitivity = j.optInt("sensitivity", d.sensitivity).coerceIn(0, 100),
                speed = j.optInt("speed", d.speed).coerceIn(0, 100),
                haptic = j.optInt("haptic", d.haptic).coerceIn(0, 3),
                color = parseColor(j.optString("color", ""), d.color),
                opacity = j.optInt("opacity", d.opacity).coerceIn(10, 100),
                indicator = j.optBoolean("indicator", d.indicator),
                longSwipe = j.optBoolean("longSwipe", d.longSwipe),
                diagonal = j.optBoolean("diagonal", d.diagonal),
                actions = GESTURE_KEYS.associateWith { k ->
                    acts?.optString(k, "")?.takeIf { it in ACTION_IDS } ?: d.actions.getValue(k)
                },
                apps = GESTURE_KEYS.mapNotNull { k ->
                    apps?.optString(k, "")?.takeIf { it.isNotBlank() }?.let { k to it }
                }.toMap(),
            )
        }

        private fun parseColor(s: String, d: Int): Int =
            try { Color.parseColor(s) or (0xFF shl 24) } catch (_: Throwable) { d }
    }
}

private fun HandleCfg.toJson() = JSONObject().apply {
    put("enabled", enabled); put("width", width); put("length", length); put("position", position)
    put("sensitivity", sensitivity); put("speed", speed); put("haptic", haptic)
    put("color", String.format("#%06x", color and 0xFFFFFF)); put("opacity", opacity)
    put("indicator", indicator); put("longSwipe", longSwipe); put("diagonal", diagonal)
    put("actions", JSONObject(actions))
    put("apps", JSONObject(apps))
}

object SettingsStore {
    const val PREFS = "seg_settings"
    private const val KEY = "json"

    fun prefs(c: Context) = c.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun load(c: Context): Settings = try {
        prefs(c).getString(KEY, null)?.let { Settings.fromJson(JSONObject(it)) } ?: Settings()
    } catch (_: Throwable) { Settings() }

    fun save(c: Context, s: Settings) {
        prefs(c).edit().putString(KEY, s.toJson().toString()).apply()
    }

    /** Returns null when the text is not valid JSON. Unknown / invalid fields fall back to defaults. */
    fun parse(text: String): Settings? = try { Settings.fromJson(JSONObject(text)) } catch (_: Throwable) { null }
}
