package com.example.mykeyboard

import android.content.Context

// একটা পাতার সব তথ্য (অক্ষরের পাতা অথবা সংখ্যা-চিহ্নের পাতা)
// কী-র ক্রম: প্রথম সারির কী, তারপর দ্বিতীয় সারির কী, তারপর তৃতীয় সারির কী
class KeyPage(
    val rows: List<Int>,                    // প্রতি সারিতে কয়টা কী (৩টা সংখ্যা)
    val base: List<String>,                 // সাধারণ অবস্থার অক্ষর
    val shifted: List<String>? = null,      // শিফট চাপলে যে অক্ষর বসে (না থাকলে শিফট কাজ করে না)
    val autoLong: Boolean = false,          // true হলে শিফটের অক্ষর নিজে থেকে লং প্রেসের প্রথম ঘর হয়
    val long: Map<Int, List<String>> = emptyMap(),       // সাধারণ অবস্থায় লং প্রেস (কী নম্বর -> অক্ষরের তালিকা)
    val shiftLong: Map<Int, List<String>> = emptyMap(),  // শিফট অবস্থায় লং প্রেস

    // চওড়ার ভাগ (প্রতি সারির যোগফল ১০৫৬)
    val w1: Float,                          // সারি ১: প্রতিটা কী
    val w2: Float,                          // সারি ২: প্রতিটা কী
    val w2Spacer: Float,                    // সারি ২: দুপাশের ফাঁকা (০ হলে ফাঁকা থাকে না)
    val w3: Float,                          // সারি ৩: অক্ষরের কী
    val w3Side: Float,                      // সারি ৩: শিফট ও ব্যাকস্পেস

    val periodKey: String,                  // নিচের সারির দাড়ি বা ফুলস্টপ
    val periodLong: List<String> = emptyList()   // সেটার লং প্রেস
) {
    val keyCount: Int = rows.sum()

    init {
        require(rows.size == 3) { "rows-এ ৩টা সংখ্যা লাগবে" }
        require(base.size == keyCount) { "base-এ $keyCount টা অক্ষর লাগবে" }
        require(shifted == null || shifted.size == keyCount) {
            "shifted-এ $keyCount টা অক্ষর লাগবে"
        }
    }

    // সারির প্রথম কী-র নম্বর
    fun rowStart(row: Int): Int = rows.take(row).sum()

    // এই পাতায় শিফট আছে কি না
    val canShift: Boolean get() = shifted != null

    // শিফট বন্ধ থাকলে base, চালু থাকলে shifted
    fun list(shiftOn: Boolean): List<String> {
        val s = shifted
        return if (shiftOn && s != null) s else base
    }

    // কী চেপে ধরলে যে অক্ষরগুলো আসবে (ক্রম অনুযায়ী)
    fun longOptions(i: Int, shiftOn: Boolean): List<String> {
        if (shiftOn) return shiftLong[i] ?: emptyList()
        long[i]?.let { return it }
        if (autoLong) {
            val s = shifted?.getOrNull(i)
            if (!s.isNullOrEmpty() && s != base[i]) return listOf(s)
        }
        return emptyList()
    }

    // কী-র কোণে হালকা অক্ষর = লং প্রেসের প্রথম অক্ষর
    fun hint(i: Int, shiftOn: Boolean): String =
        longOptions(i, shiftOn).firstOrNull() ?: ""
}

// একটা লেআউট: অক্ষরের পাতা আর সংখ্যা-চিহ্নের পাতা
class KeyboardLayout(
    val id: String,                      // সংরক্ষণের জন্য ছোট নাম
    val name: String,                    // স্পেস বারে যে নাম দেখায়
    val letters: KeyPage,                // অক্ষরের পাতা
    val symbols: KeyPage,                // সংখ্যা ও চিহ্নের পাতা
    val symbolsToggle: String,           // সংখ্যা পাতায় যাওয়ার বাটনের লেখা
    val lettersToggle: String,           // অক্ষরে ফেরার বাটনের লেখা
    val hasCapsLock: Boolean = false     // শিফট দুবার চাপলে ক্যাপস লক হবে কি না
)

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
