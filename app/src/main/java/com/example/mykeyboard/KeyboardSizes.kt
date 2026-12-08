package com.example.mykeyboard

// কিবোর্ডের সব মাপ এক জায়গায়
// উচ্চতা আর কী-র ফাঁক আসে সেটিংস অ্যাপ থেকে (KeyboardSettings.kt),
// বাকিগুলো এখানের সংখ্যা বদলে ঠিক করুন
object KeyboardSizes {

    // ---------- সেটিংস থেকে আসা মাপ (dp) ----------
    val keyHeightDp: Int get() = KeyboardSettings.keyHeightDp     // কী-র উচ্চতা
    val keyGapDp: Int get() = KeyboardSettings.keyGapDp           // কী থেকে কী-র ফাঁক
    val rowGapDp: Int get() = KeyboardSettings.keyGapDp + 4       // সারি থেকে সারির ফাঁক (কী-র ফাঁক + ৪)

    // ---------- স্থির মাপ (dp) ----------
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
    // কার্সর প্যানেল, নাম্বার প্লেট, ক্লিপবোর্ড ও ইমোজি কিবোর্ডের সমান উচ্চতায় খোলে
    val panelHeightDp: Int
        get() = 4 * (keyHeightDp + rowGapDp) + 2 * topBottomPadDp
}
