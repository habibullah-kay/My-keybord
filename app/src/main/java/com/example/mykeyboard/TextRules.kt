package com.example.mykeyboard

import android.view.inputmethod.InputConnection

// লেখার সময় অটো নিয়ম, আর মোছার নিয়ম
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

    // =====================================================
    //  মোছার নিয়ম: ইমোজি পুরোটা একসাথে মোছে
    // =====================================================

    // ইমোজির সাথে লেগে থাকা অংশ (রঙ, ফর্ম বদল, কিক্যাপ, ট্যাগ)
    private fun isAttachment(cp: Int): Boolean =
        cp == 0xFE0F || cp == 0xFE0E || cp == 0x20E3 ||
            cp in 0x1F3FB..0x1F3FF ||
            cp in 0xE0020..0xE007F

    // পতাকার জন্য আঞ্চলিক অক্ষর
    private fun isRegional(cp: Int): Boolean = cp in 0x1F1E6..0x1F1FF

    // ইমোজি-ধরনের অক্ষর কি না
    private fun isEmojiLike(cp: Int): Boolean =
        cp in 0x1F000..0x1FAFF ||
            cp in 0x2600..0x27BF ||
            cp in 0x2B00..0x2BFF ||
            cp in 0x2300..0x23FF ||
            cp == 0x00A9 || cp == 0x00AE || cp == 0x203C || cp == 0x2049 ||
            cp == 0x2122 || cp == 0x2139 || cp == 0x3030 || cp == 0x303D ||
            cp == 0x3297 || cp == 0x3299

    // কার্সরের আগের লেখা (s) দেখে ঠিক করে একবারে কতটা (char সংখ্যা) মুছতে হবে
    // সাধারণ অক্ষরে ১, ইমোজিতে তার সব অংশ
    fun backspaceLength(s: CharSequence): Int {
        val n = s.length
        if (n == 0) return 0

        // শেষ code point (ইমোজি হলে দুটো char নেয়)
        var pos = n - Character.charCount(Character.codePointBefore(s, n))

        // পতাকা (দুটো আঞ্চলিক অক্ষর মিলে একটা)
        if (isRegional(Character.codePointAt(s, pos))) {
            var count = 0
            var p = n
            while (p > 0) {
                val cp = Character.codePointBefore(s, p)
                if (!isRegional(cp)) break
                count++
                p -= Character.charCount(cp)
            }
            // জোড়া পূর্ণ থাকলে দুটোই মোছে
            if (count % 2 == 0 && pos > 0) {
                pos -= Character.charCount(Character.codePointBefore(s, pos))
            }
            return n - pos
        }

        // ইমোজির লেগে থাকা অংশ আর জোড়া ইমোজির সব অংশ ধরে পিছিয়ে যায়
        while (pos > 0) {
            val cur = Character.codePointAt(s, pos)
            val prev = Character.codePointBefore(s, pos)
            val prevLen = Character.charCount(prev)

            val extend = when {
                // রঙ, ফর্ম বদল, কিক্যাপ: আগের মূল অক্ষরসহ
                isAttachment(cur) -> true
                // জোড়া ইমোজির জোড়ার চিহ্ন (ZWJ): আগের ইমোজিসহ
                cur == 0x200D && isEmojiLike(prev) -> true
                // ZWJ-এর পরের ইমোজি: ZWJ আর তার আগের ইমোজিসহ
                prev == 0x200D && isEmojiLike(cur) && pos - prevLen > 0 &&
                    isEmojiLike(Character.codePointBefore(s, pos - prevLen)) -> true
                else -> false
            }
            if (!extend) break
            pos -= prevLen
        }
        return n - pos
    }
}
