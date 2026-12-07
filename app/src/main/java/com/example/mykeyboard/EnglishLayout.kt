package com.example.mykeyboard

// ইংরেজি লেআউট (QWERTY)
val englishLayout = KeyboardLayout(
    id = "english",
    name = "English",

    // =====================================================
    //  অক্ষরের পাতা (১০ + ৯ + ৭ কী)
    // =====================================================
    letters = KeyPage(
        rows = listOf(10, 9, 7),

        // সাধারণ অবস্থা
        base = listOf(
            "q", "w", "e", "r", "t", "y", "u", "i", "o", "p",
            "a", "s", "d", "f", "g", "h", "j", "k", "l",
            "z", "x", "c", "v", "b", "n", "m"
        ),

        // শিফট চাপলে
        shifted = listOf(
            "Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P",
            "A", "S", "D", "F", "G", "H", "J", "K", "L",
            "Z", "X", "C", "V", "B", "N", "M"
        ),

        // শিফটের অক্ষর লং প্রেসে আসবে না
        autoLong = false,

        // ওপরের সারির কী-তে লং প্রেস করলে সংখ্যা আসে
        long = mapOf(
            0 to listOf("1"), 1 to listOf("2"), 2 to listOf("3"),
            3 to listOf("4"), 4 to listOf("5"), 5 to listOf("6"),
            6 to listOf("7"), 7 to listOf("8"), 8 to listOf("9"),
            9 to listOf("0")
        ),

        // সারি ১: ১০ × ১০৫.৬ = ১০৫৬
        w1 = 105.6f,
        // সারি ২: ৯ × ১০৫.৬ + ২ × ৫২.৮ = ১০৫৬
        w2 = 105.6f,
        w2Spacer = 52.8f,
        // সারি ৩: ৭ × ১০৫.৬ + ২ × ১৫৮.৪ = ১০৫৬
        w3 = 105.6f,
        w3Side = 158.4f,

        periodKey = "."
    ),

    // =====================================================
    //  সংখ্যা ও চিহ্নের পাতা (১০ + ৯ + ৭ কী)
    // =====================================================
    symbols = KeyPage(
        rows = listOf(10, 9, 7),

        base = listOf(
            "1", "2", "3", "4", "5", "6", "7", "8", "9", "0",
            "@", "#", "\$", "_", "&", "-", "+", "(", ")",
            "*", "\"", "'", ":", ";", "!", "?"
        ),

        // এই পাতায় শিফট নেই
        shifted = null,

        w1 = 105.6f,
        w2 = 105.6f,
        w2Spacer = 52.8f,
        w3 = 105.6f,
        w3Side = 158.4f,

        periodKey = "."
    ),

    symbolsToggle = "123",
    lettersToggle = "abc",
    hasCapsLock = true
)
