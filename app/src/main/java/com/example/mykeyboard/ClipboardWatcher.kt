package com.example.mykeyboard

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.text.Html

// কপি করা লেখা ধরে তালিকায় জমায়
class ClipboardWatcher(
    private val context: Context,
    private val store: ClipboardStore,
    private val isBlocked: () -> Boolean,   // true হলে (যেমন পাসওয়ার্ড ঘরে) কিছু জমানো হবে না
    private val onChanged: () -> Unit       // নতুন লেখা জমলে তালিকা নতুন করে সাজাতে
) {

    private val manager: ClipboardManager? =
        context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager

    private val prefs = context.getSharedPreferences("clip_watcher", Context.MODE_PRIVATE)

    // সিস্টেম ক্লিপবোর্ডের যে লেখাটা শেষবার দেখা হয়েছে
    // (নিজে নিজে দেখার সময় মুছে ফেলা লেখা যেন আবার ফিরে না আসে)
    private var lastSeen: String? = prefs.getString("last_seen", null)

    // নতুন কপি হলে সঙ্গে সঙ্গে জানায়
    private val listener = ClipboardManager.OnPrimaryClipChangedListener {
        read(true)
    }

    // ক্লিপবোর্ড থেকে লেখা বের করে (সাধারণ লেখা, না থাকলে HTML থেকে)
    private fun extract(clip: ClipData): String? {
        for (i in 0 until clip.itemCount) {
            val item = clip.getItemAt(i)

            val plain = item.text?.toString()
            if (!plain.isNullOrBlank()) return plain

            val html = item.htmlText
            if (!html.isNullOrBlank()) {
                val fromHtml = Html.fromHtml(html, Html.FROM_HTML_MODE_LEGACY).toString()
                if (fromHtml.isNotBlank()) return fromHtml
            }

            val coerced = item.coerceToText(context)?.toString()
            if (!coerced.isNullOrBlank()) return coerced
        }
        return null
    }

    // fromListener = true হলে নতুন কপি হয়েছে (একই লেখা হলেও জমে),
    // false হলে নিজে নিজে দেখা (আগে দেখা লেখা বাদ যায়)
    private fun read(fromListener: Boolean) {
        if (isBlocked()) return
        try {
            val clip = manager?.primaryClip ?: return
            val text = extract(clip) ?: return
            if (!fromListener && text == lastSeen) return

            lastSeen = text
            prefs.edit().putString("last_seen", text).apply()
            store.add(text)
            onChanged()
        } catch (_: Exception) {
        }
    }

    // কপি ধরা শুরু
    fun start() {
        try {
            manager?.addPrimaryClipChangedListener(listener)
        } catch (_: Exception) {
        }
        read(false)
    }

    // কপি ধরা বন্ধ
    fun stop() {
        try {
            manager?.removePrimaryClipChangedListener(listener)
        } catch (_: Exception) {
        }
    }

    // এখনই ক্লিপবোর্ড দেখে নেয় (কিবোর্ড ঘুমিয়ে থাকার সময়ের কপি ধরতে)
    fun checkNow() {
        read(false)
    }
}
