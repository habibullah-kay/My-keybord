package com.example.mykeyboard

import android.content.Context

// কিবোর্ডের সব সেটিংস এক জায়গায় (ফোনে জমা থাকে)
// কিবোর্ড আর সেটিংস অ্যাপ দুটোই এখান থেকে পড়ে ও লেখে
object KeyboardSettings {

    private const val PREFS = "kbd_settings"

    // ---------- থিম ----------
    const val THEME_LIGHT = 0
    const val THEME_DARK = 1

    // ---------- সীমা ও শুরুর মান ----------
    const val KEY_HEIGHT_MIN = 34        // কী-র উচ্চতা (dp)
    const val KEY_HEIGHT_MAX = 60
    const val KEY_HEIGHT_DEFAULT = 42

    const val KEY_GAP_MIN = 2            // কী-র মাঝের ফাঁক (dp)
    const val KEY_GAP_MAX = 12
    const val KEY_GAP_DEFAULT = 6

    const val TEXT_SIZE_MIN = 14         // কী-র লেখার সাইজ (sp)
    const val TEXT_SIZE_MAX = 26
    const val TEXT_SIZE_DEFAULT = 18

    const val VIBRATION_MIN = 5          // ভাইব্রেশনের সময় (মিলিসেকেন্ড)
    const val VIBRATION_MAX = 40
    const val VIBRATION_DEFAULT = 12

    const val CLIP_MAX_MIN = 10          // ক্লিপবোর্ডে কতগুলো লেখা জমবে
    const val CLIP_MAX_MAX = 200
    const val CLIP_MAX_DEFAULT = 50

    // ---------- এখনকার মান (মেমোরিতে রাখা, যাতে দ্রুত পড়া যায়) ----------
    var theme: Int = THEME_LIGHT
        private set
    var keyHeightDp: Int = KEY_HEIGHT_DEFAULT
        private set
    var keyGapDp: Int = KEY_GAP_DEFAULT
        private set
    var keyTextSp: Int = TEXT_SIZE_DEFAULT
        private set
    var vibrationOn: Boolean = true
        private set
    var vibrationMs: Int = VIBRATION_DEFAULT
        private set
    var soundOn: Boolean = false
        private set
    var clipMax: Int = CLIP_MAX_DEFAULT
        private set

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun clamp(v: Int, min: Int, max: Int) = v.coerceIn(min, max)

    // ফোনে জমা থাকা মান পড়ে মেমোরিতে আনে (কিবোর্ড খোলার সময় আর অ্যাপ খোলার সময় ডাকুন)
    fun load(context: Context) {
        val p = prefs(context)
        theme = if (p.getInt("theme", THEME_LIGHT) == THEME_DARK) THEME_DARK else THEME_LIGHT
        keyHeightDp = clamp(p.getInt("key_height", KEY_HEIGHT_DEFAULT), KEY_HEIGHT_MIN, KEY_HEIGHT_MAX)
        keyGapDp = clamp(p.getInt("key_gap", KEY_GAP_DEFAULT), KEY_GAP_MIN, KEY_GAP_MAX)
        keyTextSp = clamp(p.getInt("key_text", TEXT_SIZE_DEFAULT), TEXT_SIZE_MIN, TEXT_SIZE_MAX)
        vibrationOn = p.getBoolean("vibration_on", true)
        vibrationMs = clamp(p.getInt("vibration_ms", VIBRATION_DEFAULT), VIBRATION_MIN, VIBRATION_MAX)
        soundOn = p.getBoolean("sound_on", false)
        clipMax = clamp(p.getInt("clip_max", CLIP_MAX_DEFAULT), CLIP_MAX_MIN, CLIP_MAX_MAX)
    }

    // ---------- মান বদলানো (মেমোরিতে ও ফোনে জমা রাখে) ----------

    fun setTheme(context: Context, v: Int) {
        theme = if (v == THEME_DARK) THEME_DARK else THEME_LIGHT
        prefs(context).edit().putInt("theme", theme).apply()
    }

    fun setKeyHeight(context: Context, v: Int) {
        keyHeightDp = clamp(v, KEY_HEIGHT_MIN, KEY_HEIGHT_MAX)
        prefs(context).edit().putInt("key_height", keyHeightDp).apply()
    }

    fun setKeyGap(context: Context, v: Int) {
        keyGapDp = clamp(v, KEY_GAP_MIN, KEY_GAP_MAX)
        prefs(context).edit().putInt("key_gap", keyGapDp).apply()
    }

    fun setKeyText(context: Context, v: Int) {
        keyTextSp = clamp(v, TEXT_SIZE_MIN, TEXT_SIZE_MAX)
        prefs(context).edit().putInt("key_text", keyTextSp).apply()
    }

    fun setVibrationOn(context: Context, v: Boolean) {
        vibrationOn = v
        prefs(context).edit().putBoolean("vibration_on", v).apply()
    }

    fun setVibrationMs(context: Context, v: Int) {
        vibrationMs = clamp(v, VIBRATION_MIN, VIBRATION_MAX)
        prefs(context).edit().putInt("vibration_ms", vibrationMs).apply()
    }

    fun setSoundOn(context: Context, v: Boolean) {
        soundOn = v
        prefs(context).edit().putBoolean("sound_on", v).apply()
    }

    fun setClipMax(context: Context, v: Int) {
        clipMax = clamp(v, CLIP_MAX_MIN, CLIP_MAX_MAX)
        prefs(context).edit().putInt("clip_max", clipMax).apply()
    }

    // সব সেটিংস শুরুর মানে ফেরায়
    fun resetAll(context: Context) {
        prefs(context).edit().clear().apply()
        load(context)
    }

    // যে সেটিংস বদলালে কিবোর্ডের চেহারা নতুন করে বানাতে হয় তার সার
    // (কিবোর্ড খোলার সময় আগেরটার সাথে মেলায়, না মিললে নতুন করে বানায়)
    fun viewSignature(): String = "$theme|$keyHeightDp|$keyGapDp|$keyTextSp"
}
