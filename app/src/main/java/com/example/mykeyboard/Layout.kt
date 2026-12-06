package com.example.mykeyboard

// একটা কিবোর্ড লেআউটের সব অক্ষর
// কী-র ক্রম (মোট ৩০টা):
//   ০ থেকে ১১  = সারি ১ (১২টা)
//   ১২ থেকে ২০ = সারি ২ (৯টা)
//   ২১ থেকে ২৯ = সারি ৩ (৯টা)
class KeyboardLayout(
    val name: String,
    val lower: List<String>,          // সাধারণ অক্ষর
    val upper: List<String>,          // শিফট বা লং প্রেসের অক্ষর
    val symbols: List<String>,        // সংখ্যা ও চিহ্ন স্তর
    val extras: Map<Int, String>      // কী নম্বর -> অতিরিক্ত অক্ষর (শিফটে কোণে দেখা যায়)
) {
    init {
        require(lower.size == 30) { "lower-এ ৩০টা অক্ষর লাগবে" }
        require(upper.size == 30) { "upper-এ ৩০টা অক্ষর লাগবে" }
        require(symbols.size == 30) { "symbols-এ ৩০টা অক্ষর লাগবে" }
    }

    fun extraFor(i: Int): String? = extras[i]
}

object Layouts {

    // প্রভাত লেআউট
    val probhat = KeyboardLayout(
        name = "প্রভাত",

        lower = listOf(
            "দ", "ূ", "ী", "র", "ট", "এ", "ু", "ি", "ও", "প", "ে", "ো",
            "া", "স", "ড", "ত", "গ", "হ", "জ", "ক", "ল",
            "য়", "শ", "চ", "আ", "ব", "ন", "ম", "ৃ", "্"
        ),

        upper = listOf(
            "ধ", "ঊ", "ঈ", "ড়", "ঠ", "ঐ", "উ", "ই", "ঔ", "ফ", "ৈ", "ৌ",
            "অ", "ষ", "ঢ", "থ", "ঘ", "ঃ", "ঝ", "খ", "ং",
            "য", "ঢ়", "ছ", "ঋ", "ভ", "ণ", "ঙ", "ৃ", "ঁ"
        ),

        symbols = listOf(
            "১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯", "০", "-", "/",
            "@", "#", "৳", "%", "&", "*", "(", ")", "\"",
            "!", "?", ":", ";", "'", "+", "=", "_", "~"
        ),

        extras = mapOf(
            5 to "ঞ",     // এ-এর সাথে
            15 to "ৎ",    // ত-এর সাথে
            21 to "্য"    // য়-এর সাথে
        )
    )

    // এখন যে লেআউট চলছে
    val current: KeyboardLayout get() = probhat
}
