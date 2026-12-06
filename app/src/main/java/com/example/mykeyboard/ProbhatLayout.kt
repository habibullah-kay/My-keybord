package com.example.mykeyboard

// প্রভাত লেআউট (বাংলা)
val probhatLayout = KeyboardLayout(
    id = "probhat",
    name = "প্রভাত",
    rows = listOf(12, 9, 9),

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
    ),

    w1 = KeyboardSizes.w1,
    w2 = KeyboardSizes.w2,
    w2Spacer = KeyboardSizes.w2Spacer,
    w3 = KeyboardSizes.w3,
    w3Side = KeyboardSizes.w3Side,

    periodKey = "।",
    symbolsToggle = "১২৩",
    lettersToggle = "অআ",
    hasCapsLock = false
)
