package com.example.mykeyboard

import android.view.inputmethod.InputConnection

// লেখার সময় অটো নিয়ম
// নতুন নিয়ম যোগ করতে চাইলে নিচের apply() ফাংশনে যোগ করুন
object TextRules {

    private const val ZWJ = "\u200D"

    private fun isBengaliChar(c: Char): Boolean =
        c in '\u0980'..'\u09FF' || c == '\u200D' || c == '\u200C'

    // কার্সরের ঠিক আগে শব্দের শুরুর "র" আছে কি না
    private fun endsWithWordStartRo(ic: InputConnection): Boolean {
        val before = ic.getTextBeforeCursor(2, 0)?.toString() ?: return false
        if (before.isEmpty() || before.last() != 'র') return false
        return before.length == 1 || !isBengaliChar(before[before.length - 2])
    }

    // কার্সরের ঠিক আগে শব্দের শুরুর "র্" (র + হসন্ত) আছে কি না
    private fun endsWithWordStartRoHasanta(ic: InputConnection): Boolean {
        val before = ic.getTextBeforeCursor(3, 0)?.toString() ?: return false
        if (before.length < 2 || before.last() != '্' || before[before.length - 2] != 'র') {
            return false
        }
        return before.length == 2 || !isBengaliChar(before[before.length - 3])
    }

    // যা লিখতে যাচ্ছি (s) সেটা দেখে ঠিক করে, আসলে কী বসবে তা ফেরত দেয়
    fun apply(ic: InputConnection?, s: String): String {
        if (ic == null) return s
        try {
            // র + ফলা  =>  র + ্ + ZWJ + য   (র‍্যাব)
            if (s == "্য" && endsWithWordStartRo(ic)) {
                return "্" + ZWJ + "য"
            }
            // র + ্ এর পরে য  =>  ZWJ + য
            if (s == "য" && endsWithWordStartRoHasanta(ic)) {
                return ZWJ + "য"
            }
        } catch (_: Exception) {
        }
        return s
    }
}
