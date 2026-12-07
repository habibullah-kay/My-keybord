package com.example.mykeyboard

// র‍্য = র + হসন্ত + ZWJ + য
private const val RA_JOPHOLA = "\u09B0\u09CD\u200D\u09AF"

// প্রভাত লেআউট (বাংলা)
val probhatLayout = KeyboardLayout(
    id = "probhat",
    name = "প্রভাত",

    // =====================================================
    //  অক্ষরের পাতা (১২ + ৯ + ৯ কী)
    // =====================================================
    letters = KeyPage(
        rows = listOf(12, 9, 9),

        // সাধারণ অবস্থা
        base = listOf(
            "দ", "ূ", "ী", "র", "ট", "এ", "ু", "ি", "ও", "প", "ে", "ো",
            "া", "স", "ড", "ত", "গ", "হ", "জ", "ক", "ল",
            "য়", "শ", "চ", "আ", "ব", "ন", "ম", "ৃ", "্"
        ),

        // শিফট চাপলে
        shifted = listOf(
            "ধ", "ঊ", "ঈ", "ড়", "ঠ", "ঐ", "উ", "ই", "ঔ", "ফ", "ৈ", "ৌ",
            "অ", "ষ", "ঢ", "থ", "ঘ", "ঃ", "ঝ", "খ", "ং",
            "্য", "ঢ়", "ছ", "ঋ", "ভ", "ণ", "ঙ", "ৃ", "ঁ"
        ),

        // যে কী-তে বাড়তি লং প্রেস নেই, সেখানে শিফটের অক্ষরই লং প্রেসে আসে
        autoLong = true,

        // সাধারণ অবস্থায় লং প্রেস (কী নম্বর -> অক্ষরের তালিকা)
        long = mapOf(
            3 to listOf("ড়", "\u09B0\u09CD", "\u09CD\u09B0", "\u09F1", "\u09F0", RA_JOPHOLA), // র
            5 to listOf("ঐ", "ঞ"),                                                              // এ
            15 to listOf("থ", "ৎ"),                                                             // ত
            21 to listOf("\u09CD\u09AF", "য", RA_JOPHOLA),                                      // য়
            29 to listOf("\u0981", "\u09BC")                                                    // ্
        ),

        // শিফট অবস্থায় লং প্রেস
        shiftLong = mapOf(
            5 to listOf("ঞ"),                                      // এ
            21 to listOf("\u09CD\u09AF", RA_JOPHOLA)               // য়
        ),

        w1 = KeyboardSizes.w1,
        w2 = KeyboardSizes.w2,
        w2Spacer = KeyboardSizes.w2Spacer,
        w3 = KeyboardSizes.w3,
        w3Side = KeyboardSizes.w3Side,

        periodKey = "।"
    ),

    // =====================================================
    //  সংখ্যা ও চিহ্নের পাতা (১০ + ১০ + ৭ কী)
    // =====================================================
    symbols = KeyPage(
        rows = listOf(10, 10, 7),

        // সাধারণ অবস্থা
        base = listOf(
            "১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯", "০",
            "@", "#", "৳", "%", "&", "*", "-", "+", "(", ")",
            "!", "\"", "'", ":", ";", "/", "?"
        ),

        // শিফট চাপলে (দ্বিতীয় পাতা)
        shifted = listOf(
            "~", "`", "|", "ঽ", "√", "π", "÷", "×", "{", "}",
            "@", "£", "\$", "℅", "^", "°", "_", "=", "[", "]",
            RA_JOPHOLA, "®", "©", "™", "\\", "<", ">"
        ),

        autoLong = false,

        // সাধারণ অবস্থায় লং প্রেস
        long = mapOf(
            // সংখ্যার কী-তে লং প্রেস করলে ইংরেজি সংখ্যা
            0 to listOf("1"), 1 to listOf("2"), 2 to listOf("3"),
            3 to listOf("4"), 4 to listOf("5"), 5 to listOf("6"),
            6 to listOf("7"), 7 to listOf("8"), 8 to listOf("9"),
            9 to listOf("0"),
            12 to listOf("¢", "\$", "£", "¥", "₹", "€"),    // ৳
            15 to listOf("★"),                               // *
            16 to listOf("—", "_", "–", "·"),                // -
            18 to listOf("[", "{", "<"),                     // (
            19 to listOf("]", "}", ">")                      // )
        ),

        // শিফট অবস্থায় (দ্বিতীয় পাতায়) লং প্রেস
        shiftLong = mapOf(
            3 to listOf("॥", "৺", "ॐ"),                      // ঽ
            5 to listOf("Π"),                                // π
            14 to listOf("←", "↑", "↓", "→"),                // ^
            17 to listOf("∞", "≠", "≈")                      // =
        ),

        // এই পাতায় ১০ + ১০ + ৭ কী, সবগুলো সমান চওড়া
        w1 = 105.6f,
        w2 = 105.6f,
        w2Spacer = 0f,
        w3 = 105.6f,
        w3Side = 158.4f,

        periodKey = ".",
        periodLong = listOf("…")
    ),

    symbolsToggle = "১২৩",
    lettersToggle = "অআ",
    hasCapsLock = false
)
