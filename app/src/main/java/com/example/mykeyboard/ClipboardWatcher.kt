package com.example.mykeyboard

import android.content.ClipboardManager
import android.content.Context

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

    // সিস্টেম ক্লিপবোর্ডের যে লেখাটা শেষবার দেখা হয়েছে (মুছে ফেললে যেন আবার ফিরে না আসে)
    private var lastSeen: String? = prefs.getString("last_seen", null)

    private val listener = ClipboardManager.OnPrimaryClipChangedListener {
        readNow()
    }

    private fun readNow() {
        if (isBlocked()) return
        try {
            val clip = manager?.primaryClip
            if (clip != null && clip.itemCount > 0) {
                val text = clip.getItemAt(0).coerceToText(context)?.toString()
                if (!text.isNullOrEmpty() && text != lastSeen) {
                    lastSeen = text
                    prefs.edit().putString("last_seen", text).apply()
                    store.add(text)
                    onChanged()
                }
            }
        } catch (_: Exception) {
        }
    }

    // কপি ধরা শুরু
    fun start() {
        try {
            manager?.addPrimaryClipChangedListener(listener)
        } catch (_: Exception) {
        }
        readNow()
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
        readNow()
    }
}
