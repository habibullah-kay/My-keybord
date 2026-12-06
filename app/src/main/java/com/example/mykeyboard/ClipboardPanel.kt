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

// কপি করা লেখার তালিকা (ফোনে জমা থাকে)
class ClipboardStore(context: Context) {

    private val prefs = context.getSharedPreferences("clip_history", Context.MODE_PRIVATE)
    private val items = ArrayList<String>()
    private val maxItems = 30        // সর্বোচ্চ কয়টা লেখা জমবে
    private val maxLength = 5000     // এর চেয়ে লম্বা লেখা জমবে না

    init {
        load()
    }

    fun all(): List<String> = items.toList()

    fun add(text: String) {
        val t = text.trim()
        if (t.isEmpty() || t.length > maxLength) return
        items.remove(t)
        items.add(0, t)
        while (items.size > maxItems) items.removeAt(items.size - 1)
        save()
    }

    fun remove(text: String) {
        items.remove(text)
        save()
    }

    fun clear() {
        items.clear()
        save()
    }

    private fun load() {
        try {
            val arr = JSONArray(prefs.getString("items", "[]"))
            for (i in 0 until arr.length()) items.add(arr.getString(i))
        } catch (_: Exception) {
            items.clear()
        }
    }

    private fun save() {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        prefs.edit().putString("items", arr.toString()).apply()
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

    // একটা লেখার সারি
    private fun itemRow(text: String): View {
        val row = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = bg(whiteKey)
            isClickable = true
            setOnClickListener { onPaste(text) }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, dp(itemGapDp)) }
            setPadding(dp(12), dp(10), dp(4), dp(10))
        }

        row.addView(
            TextView(context).apply {
                this.text = text
                textSize = itemTextSize
                setTextColor(textColor)
                maxLines = 3
                ellipsize = TextUtils.TruncateAt.END
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
        )

        row.addView(
            TextView(context).apply {
                this.text = "✕"
                textSize = 16f
                gravity = Gravity.CENTER
                setTextColor(hintColor)
                isClickable = true
                setOnClickListener {
                    store.remove(text)
                    refresh()
                }
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(36))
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

        // ওপরের সারি: নাম | সব মুছুন | কখগ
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
                store.clear()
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
