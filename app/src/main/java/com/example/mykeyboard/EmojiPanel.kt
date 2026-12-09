package com.example.mykeyboard

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import org.json.JSONArray

// সম্প্রতি ব্যবহার করা ইমোজি (ফোনে জমা থাকে)
class EmojiRecent(context: Context) {

    private val prefs = context.getSharedPreferences("emoji_recent", Context.MODE_PRIVATE)
    private val items = ArrayList<String>()
    private val maxItems = 32

    init {
        try {
            val arr = JSONArray(prefs.getString("items", "[]"))
            for (i in 0 until arr.length()) items.add(arr.getString(i))
        } catch (_: Exception) {
            items.clear()
        }
    }

    fun all(): List<String> = items.toList()

    fun add(e: String) {
        items.remove(e)
        items.add(0, e)
        while (items.size > maxItems) items.removeAt(items.size - 1)
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        prefs.edit().putString("items", arr.toString()).apply()
    }
}

class EmojiPanel(
    private val context: Context,
    private val heightDp: Int,
    private val onType: (String) -> Unit,
    private val onDelete: () -> Unit,
    private val onBack: () -> Unit
) {

    // =====================================================
    //  মাপ (এখানের সংখ্যা বদলে ঠিক করুন), রং আসে থিম থেকে
    // =====================================================
    private val columns = 8            // এক সারিতে কয়টা ইমোজি
    private val cellHeightDp = 44      // একটা ইমোজির ঘরের উচ্চতা
    private val emojiSize = 26f        // ইমোজির সাইজ
    private val tabBarDp = 40          // ওপরের ট্যাব সারির উচ্চতা
    private val bottomBarDp = 40       // নিচের সারির (কখগ, স্পেস, ব্যাকস্পেস) উচ্চতা
    private val sidePadDp = 6          // দুপাশের জায়গা
    private val topBottomPadDp = 4     // ওপর-নিচের জায়গা
    private val holdDelayMs = 400L     // কতক্ষণ চেপে ধরলে একটানা মোছা শুরু
    private val repeatMs = 60L         // একটানা মোছার সময় প্রতিবারের মাঝের সময়
    // =====================================================

    private val T get() = KeyboardThemes.current

    private val recent = EmojiRecent(context)
    private val handler = Handler(Looper.getMainLooper())

    private var selected = 1
    private var gridBox: LinearLayout? = null
    private var scrollView: ScrollView? = null
    private val tabViews = ArrayList<TextView>()

    // ব্যাকস্পেসের একটানা মোছা
    private var held = false
    private var deleteBtn: ImageView? = null

    private val repeatRunnable = object : Runnable {
        override fun run() {
            val b = deleteBtn
            // আঙুল না থাকলে, বাটন ঢাকা পড়লে বা চাপা অবস্থা শেষ হলে মোছা থামে
            if (!held || b == null || !b.isPressed || !b.isShown) {
                stopRepeat()
                return
            }
            onDelete()
            handler.postDelayed(this, repeatMs)
        }
    }

    private fun stopRepeat() {
        held = false
        handler.removeCallbacks(repeatRunnable)
        deleteBtn?.isPressed = false
    }

    private fun dp(v: Int) = (context.resources.displayMetrics.density * v + 0.5f).toInt()

    // ---------- ইমোজির তালিকা ----------

    private val smileys = listOf(
        "😀", "😃", "😄", "😁", "😆", "😅", "😂", "🤣", "🥲", "☺️", "😊", "😇",
        "🙂", "🙃", "😉", "😌", "😍", "🥰", "😘", "😗", "😙", "😚", "😋", "😛",
        "😝", "😜", "🤪", "🤨", "🧐", "🤓", "😎", "🥳", "😏", "😒", "😞", "😔",
        "😟", "😕", "🙁", "☹️", "😣", "😖", "😫", "😩", "🥺", "😢", "😭", "😤",
        "😠", "😡", "🤬", "🤯", "😳", "🥵", "🥶", "😱", "😨", "😰", "😥", "😓",
        "🤗", "🤔", "🤭", "🤫", "🤥", "😶", "😐", "😑", "😬", "🙄", "😯", "😦",
        "😧", "😮", "😲", "🥱", "😴", "🤤", "😪", "😵", "🤐", "🥴", "🤢", "🤮",
        "🤧", "😷", "🤒", "🤕", "🤑", "🤠", "😈", "👿", "👹", "👺", "🤡", "💩",
        "👻", "💀", "☠️", "👽", "🤖", "🎃", "😺", "😸", "😹", "😻", "😼", "😽"
    )

    private val people = listOf(
        "👍", "👎", "👌", "🤌", "🤏", "✌️", "🤞", "🤟", "🤘", "🤙", "👈", "👉",
        "👆", "👇", "☝️", "✋", "🤚", "🖐️", "🖖", "👋", "🤝", "🙏", "🤲", "✍️",
        "💪", "🦾", "👏", "🙌", "👐", "👀", "👁️", "👅", "👄", "🧠", "🦷", "👂",
        "👃", "👶", "👦", "👧", "🧑", "👨", "👩", "🧓", "👴", "👵", "👮", "🕵️",
        "💂", "👷", "🤴", "👸", "🧕", "🤵", "👰", "🤰", "🤱", "🎅", "🤶", "🧙",
        "🧚", "🧛", "🧜", "🧞", "🧟", "💆", "💇", "🚶", "🏃", "💃", "🕺", "👯"
    )

    private val symbols = listOf(
        "❤️", "🧡", "💛", "💚", "💙", "💜", "🖤", "🤍", "🤎", "💔", "❣️", "💕",
        "💞", "💓", "💗", "💖", "💘", "💝", "💟", "☮️", "✝️", "☪️", "🕉️", "☸️",
        "✡️", "🔯", "☯️", "✅", "❌", "❎", "⭕", "❗", "❓", "‼️", "⁉️", "💯",
        "🔥", "✨", "⭐", "🌟", "💫", "⚡", "💥", "💢", "💦", "💨", "🎵", "🎶",
        "🔔", "🔕", "📢", "💬", "💭", "🗯️", "♻️", "⚠️", "🚫", "⛔", "🔞", "🆗",
        "🆕", "🆒", "🆓", "🔝", "🔙", "🔜", "➕", "➖", "➗", "✖️", "💲", "©️"
    )

    private val nature = listOf(
        "🐶", "🐱", "🐭", "🐹", "🐰", "🦊", "🐻", "🐼", "🐨", "🐯", "🦁", "🐮",
        "🐷", "🐸", "🐵", "🙈", "🙉", "🙊", "🐔", "🐧", "🐦", "🐤", "🦆", "🦅",
        "🦉", "🦇", "🐺", "🐗", "🐴", "🦄", "🐝", "🐛", "🦋", "🐌", "🐞", "🐜",
        "🐢", "🐍", "🦎", "🐙", "🦑", "🦐", "🦀", "🐡", "🐠", "🐟", "🐬", "🐳",
        "🐋", "🦈", "🐊", "🐅", "🐆", "🦓", "🦍", "🐘", "🦏", "🐪", "🐫", "🦒",
        "🐃", "🐂", "🐄", "🐎", "🐖", "🐏", "🐑", "🐐", "🦌", "🐕", "🐩", "🐈",
        "🐓", "🦃", "🕊️", "🐇", "🐿️", "🌵", "🎄", "🌲", "🌳", "🌴", "🌱", "🌿",
        "☘️", "🍀", "🍁", "🍂", "🍃", "🌺", "🌻", "🌹", "🌷", "🌼", "🌸", "💐",
        "🍄", "🌾", "🌙", "🌞", "🌝", "🌛", "☀️", "🌈", "☁️", "⛅", "⛈️", "🌧️",
        "❄️", "☃️", "💧", "🌊"
    )

    private val food = listOf(
        "🍏", "🍎", "🍐", "🍊", "🍋", "🍌", "🍉", "🍇", "🍓", "🍈", "🍒", "🍑",
        "🥭", "🍍", "🥥", "🥝", "🍅", "🍆", "🥑", "🥦", "🥬", "🥒", "🌶️", "🌽",
        "🥕", "🧄", "🧅", "🥔", "🍠", "🥐", "🍞", "🥖", "🥨", "🧀", "🥚", "🍳",
        "🥞", "🧇", "🥓", "🥩", "🍗", "🍖", "🌭", "🍔", "🍟", "🍕", "🥪", "🌮",
        "🌯", "🥗", "🍝", "🍜", "🍲", "🍛", "🍣", "🍱", "🥟", "🍤", "🍙", "🍚",
        "🍘", "🍥", "🥠", "🍢", "🍡", "🍧", "🍨", "🍦", "🥧", "🧁", "🍰", "🎂",
        "🍮", "🍭", "🍬", "🍫", "🍿", "🍩", "🍪", "🌰", "🥜", "🍯", "🥛", "☕",
        "🍵", "🧃", "🥤", "🍶", "🍺", "🍻", "🥂", "🍷", "🍸", "🍹", "🧊", "🍴"
    )

    private val objects = listOf(
        "⚽", "🏀", "🏈", "⚾", "🎾", "🏐", "🏉", "🎱", "🏓", "🏸", "🥊", "🎯",
        "🎮", "🎲", "🎭", "🎨", "🎬", "🎤", "🎧", "🎼", "🎹", "🥁", "🎷", "🎺",
        "🎸", "🎻", "🚗", "🚕", "🚌", "🚑", "🚒", "🚓", "🚚", "🚜", "🏍️", "🚲",
        "✈️", "🚀", "🚁", "⛵", "🚢", "🏠", "🏡", "🏢", "🏥", "🏦", "🏫", "🕌",
        "🕋", "⛪", "🗼", "🗽", "🏰", "🌍", "🌎", "🌏", "🗺️", "⌚", "📱", "💻",
        "⌨️", "🖥️", "🖨️", "📷", "📹", "📺", "📻", "⏰", "🔋", "🔌", "💡", "🔦",
        "📚", "📖", "📝", "✏️", "📌", "📎", "✂️", "🔒", "🔑", "🔨", "🧰", "💰",
        "💵", "💳", "💎", "⚖️", "🎁", "🎈", "🎉", "🎊", "🏆", "🥇", "🥈", "🥉",
        "📿", "🧿"
    )

    // ট্যাবের আইকন ও তালিকা (প্রথম ট্যাব "সম্প্রতি", তার তালিকা আলাদা)
    private val categories = listOf(
        "😀" to smileys,
        "👋" to people,
        "❤️" to symbols,
        "🐶" to nature,
        "🍔" to food,
        "⚽" to objects
    )

    // ---------- কী বানানোর সাহায্যকারী ----------

    private fun pressBg(normal: Int, radiusDp: Int): StateListDrawable {
        fun shape(color: Int) = GradientDrawable().apply {
            cornerRadius = dp(radiusDp).toFloat()
            setColor(color)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), shape(T.funcPressed))
            addState(intArrayOf(), shape(normal))
        }
    }

    private fun emojiCell(e: String): TextView {
        return TextView(context).apply {
            text = e
            textSize = emojiSize
            gravity = Gravity.CENTER
            background = pressBg(0x00000000, 8)
            isClickable = true
            layoutParams = LinearLayout.LayoutParams(0, dp(cellHeightDp), 1f)
            setOnClickListener {
                onType(e)
                recent.add(e)
            }
        }
    }

    // ---------- তালিকা সাজানো ----------

    private fun fillGrid() {
        val box = gridBox ?: return
        box.removeAllViews()

        val list = if (selected == 0) recent.all() else categories[selected - 1].second

        if (list.isEmpty()) {
            box.addView(
                TextView(context).apply {
                    text = "এখনো কোনো ইমোজি ব্যবহার করা হয়নি"
                    textSize = 15f
                    gravity = Gravity.CENTER
                    setTextColor(T.hint)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, dp(90)
                    )
                }
            )
            return
        }

        list.chunked(columns).forEach { chunk ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            chunk.forEach { row.addView(emojiCell(it)) }
            // শেষ সারিতে ফাঁকা ঘর, যাতে ইমোজির মাপ সমান থাকে
            repeat(columns - chunk.size) {
                row.addView(
                    View(context).apply {
                        layoutParams = LinearLayout.LayoutParams(0, dp(cellHeightDp), 1f)
                    }
                )
            }
            box.addView(row)
        }
    }

    private fun select(index: Int) {
        selected = index
        tabViews.forEachIndexed { i, tv ->
            tv.background = if (i == index) {
                GradientDrawable().apply {
                    cornerRadius = dp(8).toFloat()
                    setColor(T.letterKey)
                }
            } else {
                null
            }
        }
        fillGrid()
        scrollView?.scrollTo(0, 0)
    }

    // প্যানেল খোলার সময় ডাকুন: "সম্প্রতি" নতুন থাকে, আটকে থাকা মোছাও পরিষ্কার হয়
    fun refresh() {
        stopRepeat()
        if (selected == 0) fillGrid()
    }

    // ---------- ওপরের ট্যাব সারি ----------

    private fun tabCell(label: String, index: Int): TextView {
        return TextView(context).apply {
            text = label
            textSize = 20f
            gravity = Gravity.CENTER
            isClickable = true
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                .apply { setMargins(dp(2), dp(3), dp(2), dp(3)) }
            setOnClickListener { select(index) }
        }
    }

    // ---------- নিচের সারি: কখগ | স্পেস | ব্যাকস্পেস ----------

    private fun backButton(): TextView {
        return TextView(context).apply {
            text = "কখগ"
            textSize = 15f
            gravity = Gravity.CENTER
            setTextColor(T.text)
            background = pressBg(T.funcKey, 8)
            isClickable = true
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.6f)
                .apply { setMargins(dp(2), dp(3), dp(4), dp(3)) }
            setOnClickListener { onBack() }
        }
    }

    // স্পেস কী (ইমোজির মাঝে ফাঁকা দিতে)
    private fun spaceButton(): TextView {
        return TextView(context).apply {
            text = "␣"
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(T.chevron)
            background = pressBg(T.funcKey, 8)
            isClickable = true
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 4f)
                .apply { setMargins(dp(4), dp(3), dp(4), dp(3)) }
            setOnClickListener { onType(" ") }
        }
    }

    // ব্যাকস্পেস: একবার চাপলে একবার মোছে, চেপে ধরলে একটানা মোছে, ছাড়লেই থামে
    private fun deleteButton(): ImageView {
        val btn = ImageView(context).apply {
            setImageDrawable(IconDrawable(IconKind.BACKSPACE, T.icon))
            background = pressBg(T.funcKey, 8)
            setPadding(dp(8), dp(8), dp(8), dp(8))
            isClickable = true
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1.6f)
                .apply { setMargins(dp(4), dp(3), dp(2), dp(3)) }

            setOnTouchListener { v, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        // নতুন চাপে আগের মোছা (থাকলে) বন্ধ করে নতুন করে শুরু
                        stopRepeat()
                        held = true
                        v.isPressed = true
                        onDelete()
                        handler.postDelayed(repeatRunnable, holdDelayMs)
                    }
                    MotionEvent.ACTION_UP,
                    MotionEvent.ACTION_CANCEL -> stopRepeat()
                    MotionEvent.ACTION_MOVE -> {
                        if (e.x < 0 || e.y < 0 || e.x > v.width || e.y > v.height) {
                            stopRepeat()
                        }
                    }
                }
                true
            }

            // প্যানেল সরে গেলে মোছা থামে
            addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
                override fun onViewAttachedToWindow(v: View) {}
                override fun onViewDetachedFromWindow(v: View) {
                    stopRepeat()
                }
            })
        }
        deleteBtn = btn
        return btn
    }

    // ---------- প্যানেল বানানো ----------

    fun build(): View {
        tabViews.clear()

        val root = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(sidePadDp), dp(topBottomPadDp), dp(sidePadDp), dp(topBottomPadDp))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(heightDp)
            )
        }

        // ওপরে ট্যাব সারি: সম্প্রতি + ছয় ক্যাটাগরি, পুরো চওড়ায়
        val tabs = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(tabBarDp)
            )
        }
        val recentTab = tabCell("🕒", 0)
        tabViews.add(recentTab)
        tabs.addView(recentTab)
        categories.forEachIndexed { i, c ->
            val tab = tabCell(c.first, i + 1)
            tabViews.add(tab)
            tabs.addView(tab)
        }
        root.addView(tabs)

        // ট্যাব সারির নিচে সরু দাগ
        root.addView(
            View(context).apply {
                setBackgroundColor(T.line)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, dp(1)
                )
            }
        )

        // মাঝে স্ক্রল করা ইমোজির গ্রিড
        val box = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
        }
        gridBox = box
        val scroll = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f
            )
            addView(box)
        }
        scrollView = scroll
        root.addView(scroll)

        // নিচের সারি: কখগ | স্পেস | ব্যাকস্পেস
        val bottom = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(bottomBarDp)
            )
        }
        bottom.addView(backButton())
        bottom.addView(spaceButton())
        bottom.addView(deleteButton())
        root.addView(bottom)

        // শুরুতে সম্প্রতি ব্যবহার করা থাকলে সেটা, নইলে হাসিমুখ
        select(if (recent.all().isNotEmpty()) 0 else 1)
        return root
    }
}
