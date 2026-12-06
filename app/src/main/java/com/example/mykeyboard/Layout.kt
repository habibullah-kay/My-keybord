package com.example.mykeyboard

import android.content.Context

// একটা কিবোর্ড লেআউটের সব তথ্য
// কী-র ক্রম: প্রথম সারির কী, তারপর দ্বিতীয় সারির কী, তারপর তৃতীয় সারির কী
class KeyboardLayout(
    val id: String,                      // সংরক্ষণের জন্য ছোট নাম
    val name: String,                    // স্পেস বারে যে নাম দেখায়
    val rows: List<Int>,                 // প্রতি সারিতে কয়টা কী (৩টা সংখ্যা)
    val lower: List<String>,             // সাধারণ অক্ষর
    val upper: List<String>,             // শিফটের অক্ষর
    val symbols: List<String>,           // সংখ্যা ও চিহ্ন স্তর
    val extras: Map<Int, String> = emptyMap(),          // কী নম্বর -> অতিরিক্ত অক্ষর (শিফটে কোণে দেখা যায়)
    val longMap: Map<Int, List<String>>? = null,        // থাকলে লং প্রেসের অক্ষর এখান থেকে (নইলে শিফট + অতিরিক্ত)

    // চওড়ার ভাগ (প্রতি সারির যোগফল ১০৫৬)
    val w1: Float,                       // সারি ১: প্রতিটা কী
    val w2: Float,                       // সারি ২: প্রতিটা কী
    val w2Spacer: Float,                 // সারি ২: দুপাশের ফাঁকা
    val w3: Float,                       // সারি ৩: অক্ষরের কী
    val w3Side: Float,                   // সারি ৩: শিফট ও ব্যাকস্পেস

    val periodKey: String,               // নিচের সারির দাড়ি বা ফুলস্টপ
    val symbolsToggle: String,           // সংখ্যা স্তরে যাওয়ার বাটনের লেখা
    val lettersToggle: String,           // অক্ষরে ফেরার বাটনের লেখা
    val hasCapsLock: Boolean = false     // শিফট দুবার চাপলে ক্যাপস লক হবে কি না
) {
    val keyCount: Int = rows.sum()

    init {
        require(rows.size == 3) { "rows-এ ৩টা সংখ্যা লাগবে" }
        require(lower.size == keyCount) { "lower-এ $keyCount টা অক্ষর লাগবে" }
        require(upper.size == keyCount) { "upper-এ $keyCount টা অক্ষর লাগবে" }
        require(symbols.size == keyCount) { "symbols-এ $keyCount টা অক্ষর লাগবে" }
    }

    // সারির প্রথম কী-র নম্বর
    fun rowStart(row: Int): Int = rows.take(row).sum()

    fun extraFor(i: Int): String? = extras[i]

    // সাধারণ অবস্থায় লং প্রেসের অক্ষরগুলো (ক্রম অনুযায়ী)
    fun mainLong(i: Int): List<String> {
        val map = longMap
        if (map != null) return map[i] ?: emptyList()
        val res = ArrayList<String>()
        if (upper[i] != lower[i]) res.add(upper[i])
        extras[i]?.let { res.add(it) }
        return res
    }

    // শিফট চাপা অবস্থায় লং প্রেসের অক্ষর
    fun shiftLong(i: Int): List<String> {
        val e = extras[i] ?: return emptyList()
        return listOf(e)
    }

    // সাধারণ অবস্থায় কী-র কোণে হালকা অক্ষর
    fun mainHint(i: Int): String {
        val map = longMap
        if (map != null) return map[i]?.firstOrNull() ?: ""
        return if (upper[i] != lower[i]) upper[i] else ""
    }

    // শিফট চাপা অবস্থায় কী-র কোণে হালকা অক্ষর
    fun shiftHint(i: Int): String = extras[i] ?: ""
}

// সব লেআউটের তালিকা ও কোনটা চলছে
object Layouts {

    // নতুন লেআউট যোগ করতে চাইলে তার ফাইল বানিয়ে এই তালিকায় এক লাইন জুড়ুন
    val all: List<KeyboardLayout> = listOf(
        probhatLayout,
        englishLayout
    )

    // এখন যে লেআউট চলছে
    var current: KeyboardLayout = probhatLayout

    // ---------- ব্যবহারকারীর বেছে নেওয়া লেআউট ফোনে জমা থাকে ----------

    private const val PREFS = "layout_prefs"
    private const val KEY = "chosen"

    fun byId(id: String?): KeyboardLayout =
        all.firstOrNull { it.id == id } ?: probhatLayout

    // ফোনে জমা থাকা পছন্দের লেআউট
    fun chosen(context: Context): KeyboardLayout {
        val id = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null)
        return byId(id)
    }

    // পছন্দের লেআউট জমা রাখে
    fun saveChosen(context: Context, layout: KeyboardLayout) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, layout.id).apply()
    }

    // এর পরের লেআউট (প্রভাত -> English -> প্রভাত)
    fun after(layout: KeyboardLayout): KeyboardLayout {
        val i = all.indexOf(layout)
        return all[(i + 1) % all.size]
    }
}
