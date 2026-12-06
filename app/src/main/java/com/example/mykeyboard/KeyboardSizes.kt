package com.example.mykeyboard

// কিবোর্ডের সব মাপ এক জায়গায়
// এখানের সংখ্যা বদলে সংরক্ষণ করলেই কিবোর্ডের মাপ বদলে যাবে
object KeyboardSizes {

    // ---------- উচ্চতা ও ফাঁক (dp) ----------
    const val keyHeightDp = 42      // কী-র উচ্চতা
    const val rowGapDp = 10         // সারি থেকে সারির ফাঁক
    const val keyGapDp = 6          // কী থেকে কী-র ফাঁক
    const val sidePadDp = 4         // কিবোর্ডের দুপাশের জায়গা
    const val topBottomPadDp = 6    // কিবোর্ডের ওপর-নিচের জায়গা

    // ---------- চওড়া (ভাগ) ----------
    // নিয়ম: প্রতি সারির যোগফল ১০৫৬ হতে হবে

    // সারি ১: ১২টা কী  (১২ × ৮৮ = ১০৫৬)
    const val w1 = 88f

    // সারি ২: ৯টা কী ও দুপাশে ফাঁকা  (৯ × ১০৩ + ২ × ৬৪.৫ = ১০৫৬)
    const val w2 = 103f
    const val w2Spacer = 64.5f

    // সারি ৩: শিফট, ৯টা কী, ব্যাকস্পেস  (৯ × ৮৮ + ২ × ১৩২ = ১০৫৬)
    const val w3 = 88f
    const val w3Side = 132f

    // সারি ৪: ১২৩, কমা, স্পেস, দাড়ি, এন্টার  (২ × ১৮৫ + ২ × ৯৮ + ৪৯০ = ১০৫৬)
    const val w4Big = 185f
    const val w4Small = 98f
    const val w4Space = 490f

    // ---------- প্যানেলের উচ্চতা (dp) ----------
    // কার্সর প্যানেল, নাম্বার প্লেট ও ক্লিপবোর্ড কিবোর্ডের সমান উচ্চতায় খোলে
    val panelHeightDp: Int
        get() = 4 * (keyHeightDp + rowGapDp) + 2 * topBottomPadDp
}
