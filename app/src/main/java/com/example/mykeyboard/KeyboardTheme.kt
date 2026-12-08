package com.example.mykeyboard

// একটা থিমের সব রং
class KeyboardTheme(
    // কিবোর্ড ও প্যানেলের পেছনের রং
    val background: Int,

    // অক্ষরের কী আর তা চাপলে
    val letterKey: Int,
    val letterPressed: Int,

    // শিফট, মোছা, স্পেস, এন্টার ইত্যাদি কী আর তা চাপলে
    val funcKey: Int,
    val funcPressed: Int,

    // লেখা, কোণের হালকা অক্ষর, আইকন, স্পেস বারের ‹ ›
    val text: Int,
    val hint: Int,
    val icon: Int,
    val chevron: Int,

    // ক্যাপস লক চালু থাকলে শিফট কী-র রং
    val capsLock: Int,

    // লং প্রেস, প্রিভিউ আর সোয়াইপের ভাসমান বক্স
    val popupBg: Int,
    val popupStroke: Int,
    val popupHighlight: Int,

    // ওপরের আইকন বার
    val barBg: Int,
    val barIcon: Int,
    val barActive: Int,
    val micCircle: Int,
    val micIcon: Int,

    // প্যানেলের দাগ, বক্সের আউটলাইন, বাছা ট্যাব, টানার সময় ট্যাব
    val line: Int,
    val outline: Int,
    val selected: Int,
    val hover: Int,

    // নীল জোর দেওয়ার রং (যেমন সিলেক্ট বাটন) আর মোছার লাল
    val accent: Int,
    val danger: Int
)

object KeyboardThemes {

    // =====================================================
    //  হালকা থিম (এখন যে রং চলছে)
    // =====================================================
    val light = KeyboardTheme(
        background = 0xFFE5E7EB.toInt(),

        letterKey = 0xFFFFFFFF.toInt(),
        letterPressed = 0xFFD4D8DD.toInt(),

        funcKey = 0xFFD1D5DB.toInt(),
        funcPressed = 0xFFBFC5CE.toInt(),

        text = 0xFF111827.toInt(),
        hint = 0xFF9CA3AF.toInt(),
        icon = 0xFF374151.toInt(),
        chevron = 0xFF6B7280.toInt(),

        capsLock = 0xFF9CA3AF.toInt(),

        popupBg = 0xFFFFFFFF.toInt(),
        popupStroke = 0xFFB0B7C3.toInt(),
        popupHighlight = 0xFFDBEAFE.toInt(),

        barBg = 0xFFE5E7EB.toInt(),
        barIcon = 0xFF475569.toInt(),
        barActive = 0xFF0F9D8A.toInt(),
        micCircle = 0xFFFFFFFF.toInt(),
        micIcon = 0xFF475569.toInt(),

        line = 0xFFFFFFFF.toInt(),
        outline = 0xFF1F2937.toInt(),
        selected = 0xFFD6DAE0.toInt(),
        hover = 0xFFBFC6CF.toInt(),

        accent = 0xFF38BDF8.toInt(),
        danger = 0xFFDC2626.toInt()
    )

    // =====================================================
    //  গাঢ় থিম (কালচে ধূসর পেছন, গাঢ় ধূসর কী, সাদা লেখা)
    // =====================================================
    val dark = KeyboardTheme(
        background = 0xFF1B1F24.toInt(),

        letterKey = 0xFF3B424A.toInt(),
        letterPressed = 0xFF59616B.toInt(),

        funcKey = 0xFF2A2F36.toInt(),
        funcPressed = 0xFF474F59.toInt(),

        text = 0xFFF3F4F6.toInt(),
        hint = 0xFF9AA3AE.toInt(),
        icon = 0xFFE5E7EB.toInt(),
        chevron = 0xFF9AA3AE.toInt(),

        capsLock = 0xFF6B7280.toInt(),

        popupBg = 0xFF3B424A.toInt(),
        popupStroke = 0xFF5B646F.toInt(),
        popupHighlight = 0xFF3D5A80.toInt(),

        barBg = 0xFF1B1F24.toInt(),
        barIcon = 0xFF6B7280.toInt(),
        barActive = 0xFF14B8A6.toInt(),
        micCircle = 0xFF3B424A.toInt(),
        micIcon = 0xFFE5E7EB.toInt(),

        line = 0xFF2F353C.toInt(),
        outline = 0xFFD1D5DB.toInt(),
        selected = 0xFF3B424A.toInt(),
        hover = 0xFF4B535D.toInt(),

        accent = 0xFF38BDF8.toInt(),
        danger = 0xFFF87171.toInt()
    )

    // এখন যে থিম চলছে (সেটিংস থেকে আসে)
    val current: KeyboardTheme
        get() = if (KeyboardSettings.theme == KeyboardSettings.THEME_DARK) dark else light
}
