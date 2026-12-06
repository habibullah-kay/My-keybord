package com.example.mykeyboard

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray
import org.json.JSONObject

// তালিকার একটা লেখা
class ClipItem(val text: String, val pinned: Boolean)

// কপি করা লেখার তালিকা (ফোনে জমা থাকে)
class ClipboardStore(context: Context) {

    private class Entry(val text: String, var pinned: Boolean)

    private val prefs = context.getSharedPreferences("clip_history", Context.MODE_PRIVATE)
    private val entries = ArrayList<Entry>()   // নতুনটা আগে

    private val maxUnpinned = 30     // পিন ছাড়া সর্বোচ্চ কয়টা লেখা জমবে
    private val maxPinned = 20       // সর্বোচ্চ কয়টা পিন করা যাবে
    private val maxLength = 5000     // এর চেয়ে লম্বা লেখা জমবে না

    init {
        load()
    }

    // পিন করাগুলো আগে, তারপর বাকিগুলো (নতুন থেকে পুরনো)
    fun all(): List<ClipItem> {
        val pinned = entries.filter { it.pinned }
        val others = entries.filter { !it.pinned }
        return (pinned + others).map { ClipItem(it.text, it.pinned) }
    }

    fun contains(text: String): Boolean {
        val t = text.trim()
        return entries.any { it.text == t }
    }

    // নতুন কপি যোগ করে (আগে থাকলে ওপরে তোলে)
    fun add(text: String) {
        val t = text.trim()
        if (t.isEmpty() || t.length > maxLength) return
        val existing = entries.firstOrNull { it.text == t }
        if (existing != null) {
            entries.remove(existing)
            entries.add(0, existing)
        } else {
            entries.add(0, Entry(t, false))
        }
        trimExtra()
        save()
    }

    fun remove(text: String) {
        entries.removeAll { it.text == text }
        save()
    }

    // পিন করে বা পিন খোলে
    fun togglePin(text: String) {
        val e = entries.firstOrNull { it.text == text } ?: return
        if (!e.pinned && entries.count { it.pinned } >= maxPinned) return
        e.pinned = !e.pinned
        trimExtra()
        save()
    }

    // পিন করা বাদে সব মোছে
    fun clearUnpinned() {
        entries.removeAll { !it.pinned }
        save()
    }

    // পিন ছাড়া লেখা সীমার বেশি হলে সবচেয়ে পুরনোগুলো বাদ দেয়
    private fun trimExtra() {
        while (entries.count { !it.pinned } > maxUnpinned) {
            val idx = entries.indexOfLast { !it.pinned }
            if (idx < 0) break
            entries.removeAt(idx)
        }
    }

    private fun load() {
        try {
            val raw = prefs.getString("items2", null)
            if (raw != null) {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    entries.add(Entry(o.getString("t"), o.optBoolean("p", false)))
                }
            } else {
                // আগের সংস্করণের তালিকা থাকলে সেটা নিয়ে আসে
                val old = JSONArray(prefs.getString("items", "[]"))
                for (i in 0 until old.length()) entries.add(Entry(old.getString(i), false))
            }
        } catch (_: Exception) {
            entries.clear()
        }
    }

    private fun save() {
        val arr = JSONArray()
        entries.forEach {
            arr.put(JSONObject().put("t", it.text).put("p", it.pinned))
        }
        prefs.edit().putString("items2", arr.toString()).apply()
    }
}

class ClipboardPanel(
    private val context: Context,
    private val heightDp: Int,
    private val store: ClipboardStore,
    private val onPaste: (String) -> Unit,
    private val onBack: () -> Unit
) {

    // =====================================================
    //  মাপ ও রং (এখানের সংখ্যা বদলে ঠিক করুন)
    // =====================================================
    private val sidePadDp = 8         // দুপাশের জায়গা
    private val topBottomPadDp = 6    // ওপর-নিচের জায়গা
    private val headerHeightDp = 40   // ওপরের সারির উচ্চতা
    private val itemGapDp = 6         // দুই লেখার মাঝের ফাঁক
    private val cornerDp = 10         // কোণের গোল
    private val itemTextSize = 15f    // লেখার সাইজ
    private val whiteKey = 0xFFFFFFFF.toInt()
    private val pinnedKey = 0xFFFEF9C3.toInt()   // পিন করা লেখার ব্যাকগ্রাউন্ড (হালকা হলুদ)
    private val grayKey = 0xFFD1D5DB.toInt()
    private val textColor = 0xFF111827.toInt()
    private val hintColor = 0xFF6B7280.toInt()
    // =====================================================

    private var listBox: LinearLayout? = null

    private fun dp(v: Int) = (context.resources.displayMetrics.density * v + 0.5f).toInt()

    private fun bg(normal: Int): StateListDrawable {
        fun shape(color: Int) = GradientDrawable().apply {
            cornerRadius = dp(cornerDp).toFloat()
            setColor(color)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), shape(0xFFBFC5CE.toInt()))
            addState(intArrayOf(), shape(normal))
        }
    }

    private fun headerButton(label: String): TextView {
        return TextView(context).apply {
            text = label
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(textColor)
            background = bg(grayKey)
            setPadding(dp(14), 0, dp(14), 0)
            isClickable = true
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.MATCH_PARENT
            ).apply { setMargins(dp(3), dp(2), dp(3), dp(2)) }
        }
    }

    // একটা লেখার সারি: লেখা | পিন | মোছা
    private fun itemRow(item: ClipItem): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = bg(if (item.pinned) pinnedKey else whiteKey)
            isClickable = true
            setOnClickListener { onPaste(item.text) }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp(itemGapDp)) }
            setPadding(dp(12), dp(10), dp(4), dp(10))
        }

        row.addView(
            TextView(context).apply {
                text = item.text
                textSize = itemTextSize
                setTextColor(textColor)
                maxLines = 3
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
        )

        // পিন বাটন: পিন করা থাকলে স্পষ্ট, নইলে ঝাপসা
        row.addView(
            TextView(context).apply {
                text = "📌"
                textSize = 17f
                gravity = Gravity.CENTER
                alpha = if (item.pinned) 1f else 0.3f
                isClickable = true
                setOnClickListener {
                    store.togglePin(item.text)
                    refresh()
                }
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(36))
            }
        )

        row.addView(
            TextView(context).apply {
                text = "✕"
                textSize = 16f
                gravity = Gravity.CENTER
                setTextColor(hintColor)
                isClickable = true
                setOnClickListener {
                    store.remove(item.text)
                    refresh()
                }
                layoutParams = LinearLayout.LayoutParams(dp(40), dp(36))
            }
        )
        return row
    }

    // তালিকা নতুন করে সাজায়
    fun refresh() {
        val box = listBox ?: return
        box.removeAllViews()
        val all = store.all()
        if (all.isEmpty()) {
            box.addView(
                TextView(context).apply {
                    text = "এখনো কিছু কপি করা হয়নি"
                    textSize = 15f
                    gravity = Gravity.CENTER
                    setTextColor(hintColor)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(80)
                    )
                }
            )
        } else {
            all.forEach { box.addView(itemRow(it)) }
        }
    }

    fun build(): View {
        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(sidePadDp), dp(topBottomPadDp), dp(sidePadDp), dp(topBottomPadDp))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(heightDp)
            )
        }

        // ওপরের সারি: নাম | সব মুছুন (পিন করা থাকে) | কখগ
        val header = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(headerHeightDp)
            )
        }
        header.addView(
            TextView(context).apply {
                text = "ক্লিপবোর্ড"
                textSize = 16f
                setTextColor(textColor)
                setPadding(dp(4), 0, 0, 0)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
        )
        val clearBtn = headerButton("সব মুছুন").apply {
            setOnClickListener {
                store.clearUnpinned()
                refresh()
            }
        }
        val backBtn = headerButton("কখগ").apply {
            setOnClickListener { onBack() }
        }
        header.addView(clearBtn)
        header.addView(backBtn)
        root.addView(header)

        // নিচে স্ক্রল করা তালিকা
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        listBox = box
        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            ).apply { setMargins(0, dp(4), 0, 0) }
            addView(box)
        }
        root.addView(scroll)

        refresh()
        return root
    }
}
