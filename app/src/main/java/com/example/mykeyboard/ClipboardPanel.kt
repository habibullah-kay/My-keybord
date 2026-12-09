package com.example.mykeyboard

import android.content.Context
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

class ClipboardPanel(
    private val context: Context,
    private val heightDp: Int,
    private val store: ClipboardStore,
    private val onPaste: (String) -> Unit,
    private val onBack: () -> Unit       // এখন ব্যবহার হয় না: ওপরের ক্লিপবোর্ড আইকন চাপলেই ফেরে
) {

    // =====================================================
    //  মাপ (এখানের সংখ্যা বদলে ঠিক করুন), রং আসে থিম থেকে
    // =====================================================
    private val rightWidthDp = 96          // ডানের ট্যাব কলামের চওড়া
    private val tabHeightDp = 44           // একটা ট্যাবের উচ্চতা
    private val itemCornerDp = 12          // বক্সের কোণের গোল
    private val itemGapDp = 4              // দুই বক্সের মাঝের ফাঁক
    private val maxShownChars = 300        // বক্সে সর্বোচ্চ কত অক্ষর দেখাবে
    // =====================================================

    private val T get() = KeyboardThemes.current

    // লেখার সাইজ (সেটিংসের লেখার সাইজ থেকে)
    private fun itemTextSize(): Float = (KeyboardSettings.keyTextSp - 4).toFloat()
    private fun tabTextSize(): Float = (KeyboardSettings.keyTextSp - 5).toFloat()

    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private val handler = Handler(Looper.getMainLooper())

    // এখন কোন ট্যাব খোলা
    private var current: ClipPlace = ClipPlace.Recent

    private var root: FrameLayout? = null
    private var leftBox: LinearLayout? = null
    private var leftScroll: ScrollView? = null
    private var tabBox: LinearLayout? = null
    private var rightScroll: ScrollView? = null

    // লেখা ছাড়ার জায়গা হতে পারে এমন ট্যাবগুলো (Recent, Pinned, ফোল্ডার)
    private val tabViews = ArrayList<Pair<TextView, ClipPlace>>()

    // টানাটানি
    private var dragging = false
    private var dragItem: ClipItem? = null
    private var ghost: TextView? = null
    private var hover: TextView? = null
    private var lastX = 0f
    private var lastY = 0f
    private var pendingRefresh = false

    // ফোল্ডারের মেনু ও নিশ্চিত করার পর্দা
    private var menuLayer: FrameLayout? = null

    private fun dp(v: Int) = (context.resources.displayMetrics.density * v + 0.5f).toInt()

    private fun same(a: ClipPlace, b: ClipPlace): Boolean = when {
        a is ClipPlace.Recent && b is ClipPlace.Recent -> true
        a is ClipPlace.Pinned && b is ClipPlace.Pinned -> true
        a is ClipPlace.Folder && b is ClipPlace.Folder -> a.id == b.id
        else -> false
    }

    // ---------- রং ও আকার ----------

    private fun outlineBg(): StateListDrawable {
        fun shape(fill: Int) = GradientDrawable().apply {
            cornerRadius = dp(itemCornerDp).toFloat()
            setColor(fill)
            setStroke(dp(1), T.outline)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), shape(T.selected))
            addState(intArrayOf(), shape(0x00000000))
        }
    }

    private fun cardBg(): GradientDrawable = GradientDrawable().apply {
        cornerRadius = dp(10).toFloat()
        setColor(T.popupBg)
        setStroke(dp(1), T.popupStroke)
    }

    private fun divider(): View = View(context).apply {
        setBackgroundColor(T.line)
        layoutParams = LinearLayout.LayoutParams(MATCH, dp(1))
    }

    private fun makeTab(label: String): TextView = TextView(context).apply {
        text = label
        textSize = tabTextSize()
        gravity = Gravity.CENTER
        setTextColor(T.text)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        setPadding(dp(4), 0, dp(4), 0)
        isClickable = true
        layoutParams = LinearLayout.LayoutParams(MATCH, dp(tabHeightDp))
    }

    // ---------- ট্যাব (ডানের তালিকা) ----------

    private fun styleTab(tv: TextView, place: ClipPlace) {
        val bg = when {
            tv === hover -> T.hover
            same(place, current) -> T.selected
            else -> 0
        }
        tv.setBackgroundColor(bg)
    }

    private fun restyleTabs() {
        tabViews.forEach { styleTab(it.first, it.second) }
    }

    private fun select(place: ClipPlace) {
        current = place
        restyleTabs()
        buildItems()
        leftScroll?.scrollTo(0, 0)
    }

    private fun buildTabs() {
        val box = tabBox ?: return
        box.removeAllViews()
        tabViews.clear()
        hover = null

        fun addTab(label: String, place: ClipPlace, folder: ClipFolder?) {
            val tv = makeTab(label)
            tabViews.add(tv to place)
            tv.setOnClickListener { select(place) }
            if (folder != null) {
                tv.setOnLongClickListener {
                    showFolderMenu(tv, folder)
                    true
                }
            }
            box.addView(tv)
            box.addView(divider())
        }

        addTab("Recent", ClipPlace.Recent, null)
        addTab("Pinned", ClipPlace.Pinned, null)
        store.folders().forEach { addTab(it.name, ClipPlace.Folder(it.id), it) }

        // Create Folder: চাপলে নতুন ফোল্ডার এর ঠিক ওপরে বসে
        val create = makeTab("Create Folder")
        create.setOnClickListener {
            store.createFolder()
            buildTabs()
            rightScroll?.post { rightScroll?.fullScroll(View.FOCUS_DOWN) }
        }
        box.addView(create)
        box.addView(divider())

        restyleTabs()
    }

    // ---------- বামের লেখার তালিকা ----------

    private fun buildItems() {
        val box = leftBox ?: return
        box.removeAllViews()
        val items = store.items(current)

        if (items.isEmpty()) {
            box.addView(
                TextView(context).apply {
                    text = "Nothing here yet"
                    textSize = itemTextSize()
                    gravity = Gravity.CENTER
                    setTextColor(T.hint)
                    layoutParams = LinearLayout.LayoutParams(MATCH, dp(90))
                }
            )
            return
        }

        val gap = dp(itemGapDp)
        items.chunked(2).forEach { pair ->
            val row = LinearLayout(context).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)
            }
            pair.forEach { item ->
                val cell = itemCell(item)
                cell.layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
                    .apply { setMargins(gap, gap, gap, gap) }
                row.addView(cell)
            }
            if (pair.size == 1) {
                row.addView(
                    View(context).apply {
                        layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
                            .apply { setMargins(gap, gap, gap, gap) }
                    }
                )
            }
            box.addView(row)
        }
    }

    private fun itemCell(item: ClipItem): View {
        val cell = FrameLayout(context).apply {
            background = outlineBg()
            isClickable = true
            setOnClickListener { onPaste(item.text) }
        }

        // লেখা (সর্বোচ্চ ৩ লাইন)
        cell.addView(
            TextView(context).apply {
                text = item.text.take(maxShownChars)
                textSize = itemTextSize()
                setTextColor(T.text)
                maxLines = 3
                ellipsize = TextUtils.TruncateAt.END
                setPadding(dp(12), dp(20), dp(10), dp(10))
            },
            FrameLayout.LayoutParams(MATCH, WRAP)
        )

        // বামে ওপরে ছোট ✕ (চাপলে মুছে যায়)
        cell.addView(
            TextView(context).apply {
                text = "✕"
                textSize = 11f
                gravity = Gravity.CENTER
                setTextColor(T.hint)
                isClickable = true
                setOnClickListener {
                    store.remove(item.id)
                    buildItems()
                }
            },
            FrameLayout.LayoutParams(dp(22), dp(22), Gravity.TOP or Gravity.START)
                .apply { setMargins(dp(3), dp(1), 0, 0) }
        )

        // চেপে ধরলে টানা শুরু
        cell.setOnLongClickListener {
            startDrag(cell, item)
            true
        }

        // টানার সময় নড়াচড়া ও ছাড়া
        cell.setOnTouchListener { v, e ->
            lastX = e.rawX
            lastY = e.rawY
            if (dragging && dragItem === item) {
                when (e.actionMasked) {
                    MotionEvent.ACTION_MOVE -> moveDrag(e.rawX, e.rawY)
                    MotionEvent.ACTION_UP -> {
                        v.isPressed = false
                        endDrag(e.rawX, e.rawY, true)
                    }
                    MotionEvent.ACTION_CANCEL -> {
                        v.isPressed = false
                        endDrag(e.rawX, e.rawY, false)
                    }
                }
                true
            } else {
                false
            }
        }
        return cell
    }

    // ---------- টানাটানি (ড্র্যাগ) ----------

    private fun startDrag(cell: View, item: ClipItem) {
        val r = root ?: return
        dragging = true
        dragItem = item
        pendingRefresh = false
        cell.parent?.requestDisallowInterceptTouchEvent(true)
        cell.alpha = 0.35f

        val g = TextView(context).apply {
            text = item.text.take(80).replace('\n', ' ')
            textSize = tabTextSize()
            setTextColor(T.text)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(6), dp(10), dp(6))
            background = cardBg()
            alpha = 0.95f
            elevation = dp(8).toFloat()
        }
        r.addView(g, FrameLayout.LayoutParams(dp(150), dp(48)))
        ghost = g

        positionGhost(lastX, lastY)
        updateHover(lastX, lastY)
        handler.post(autoScroll)
    }

    private fun positionGhost(x: Float, y: Float) {
        val g = ghost ?: return
        val r = root ?: return
        val loc = IntArray(2)
        r.getLocationOnScreen(loc)
        val w = dp(150)
        val h = dp(48)
        val tx = (x - loc[0] - w / 2f).coerceIn(0f, (r.width - w).coerceAtLeast(0).toFloat())
        val ty = (y - loc[1] - h - dp(10)).coerceAtLeast(0f)
        g.translationX = tx
        g.translationY = ty
    }

    private fun moveDrag(x: Float, y: Float) {
        positionGhost(x, y)
        updateHover(x, y)
    }

    // আঙুলের নিচে কোন ট্যাব আছে
    private fun findTarget(x: Float, y: Float): Pair<TextView, ClipPlace>? {
        val rs = rightScroll ?: return null
        val sl = IntArray(2)
        rs.getLocationOnScreen(sl)
        if (x < sl[0] || x > sl[0] + rs.width || y < sl[1] || y > sl[1] + rs.height) return null

        val loc = IntArray(2)
        for (p in tabViews) {
            p.first.getLocationOnScreen(loc)
            if (x >= loc[0] && x <= loc[0] + p.first.width &&
                y >= loc[1] && y <= loc[1] + p.first.height
            ) return p
        }
        return null
    }

    private fun updateHover(x: Float, y: Float) {
        val newHover = findTarget(x, y)?.first
        if (newHover !== hover) {
            hover = newHover
            restyleTabs()
        }
    }

    // টানার সময় আঙুল ডানের তালিকার ওপর-নিচ কিনারায় গেলে তালিকা নিজে স্ক্রল হয়
    private val autoScroll = object : Runnable {
        override fun run() {
            if (!dragging) return
            val rs = rightScroll
            if (rs != null) {
                val loc = IntArray(2)
                rs.getLocationOnScreen(loc)
                val top = loc[1]
                val bottom = top + rs.height
                val edge = dp(26)
                if (lastX >= loc[0] && lastX <= loc[0] + rs.width) {
                    if (lastY < top + edge) {
                        rs.scrollBy(0, -dp(6))
                    } else if (lastY > bottom - edge) {
                        rs.scrollBy(0, dp(6))
                    }
                }
                updateHover(lastX, lastY)
            }
            handler.postDelayed(this, 16)
        }
    }

    private fun endDrag(x: Float, y: Float, drop: Boolean) {
        if (!dragging) return
        handler.removeCallbacks(autoScroll)
        val target = if (drop) findTarget(x, y) else null
        val item = dragItem
        dragging = false
        dragItem = null
        ghost?.let { root?.removeView(it) }
        ghost = null
        hover = null

        if (item != null && target != null && !same(target.second, current)) {
            store.moveTo(item.id, target.second)
        }

        if (pendingRefresh) {
            pendingRefresh = false
            refresh()
        } else {
            restyleTabs()
            buildItems()
        }
    }

    // ---------- ফোল্ডারের মেনু ও মোছার নিশ্চিতকরণ ----------

    private fun dismissMenu() {
        menuLayer?.let { root?.removeView(it) }
        menuLayer = null
    }

    private fun newLayer(): FrameLayout {
        dismissMenu()
        val layer = FrameLayout(context).apply {
            setBackgroundColor(0x33000000)
            isClickable = true
            setOnClickListener { dismissMenu() }
        }
        root?.addView(layer, FrameLayout.LayoutParams(MATCH, MATCH))
        menuLayer = layer
        return layer
    }

    private fun menuItem(label: String, enabled: Boolean, onClick: () -> Unit): TextView {
        return TextView(context).apply {
            text = label
            textSize = itemTextSize() + 1
            gravity = Gravity.CENTER_VERTICAL
            setTextColor(if (enabled) T.text else T.hint)
            setPadding(dp(16), 0, dp(16), 0)
            isClickable = true
            layoutParams = LinearLayout.LayoutParams(MATCH, dp(42))
            if (enabled) setOnClickListener { onClick() }
        }
    }

    // ফোল্ডার চেপে ধরলে: Move up, Move down, Delete
    private fun showFolderMenu(tab: View, folder: ClipFolder) {
        val r = root ?: return
        val list = store.folders()
        val idx = list.indexOfFirst { it.id == folder.id }
        val layer = newLayer()

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg()
            elevation = dp(8).toFloat()
        }
        card.addView(menuItem("Move up", idx > 0) {
            store.moveFolder(folder.id, -1)
            dismissMenu()
            buildTabs()
        })
        card.addView(menuItem("Move down", idx in 0 until list.size - 1) {
            store.moveFolder(folder.id, 1)
            dismissMenu()
            buildTabs()
        })
        card.addView(menuItem("Delete", true) {
            showDeleteConfirm(folder)
        })

        val cardW = dp(150)
        val cardH = dp(42) * 3
        val rl = IntArray(2)
        r.getLocationOnScreen(rl)
        val tl = IntArray(2)
        tab.getLocationOnScreen(tl)

        val left = (r.width - dp(rightWidthDp) - cardW - dp(6)).coerceAtLeast(0)
        val top = (tl[1] - rl[1]).coerceIn(0, (r.height - cardH).coerceAtLeast(0))
        layer.addView(
            card,
            FrameLayout.LayoutParams(cardW, WRAP, Gravity.TOP or Gravity.START)
                .apply { setMargins(left, top, 0, 0) }
        )
    }

    // মোছার আগে নিশ্চিত করার প্রশ্ন
    private fun showDeleteConfirm(folder: ClipFolder) {
        val layer = newLayer()

        val card = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = cardBg()
            elevation = dp(8).toFloat()
            setPadding(dp(16), dp(14), dp(16), dp(8))
            isClickable = true
        }
        card.addView(
            TextView(context).apply {
                text = "Delete folder?"
                textSize = itemTextSize() + 2
                setTextColor(T.text)
                paint.isFakeBoldText = true
            }
        )
        card.addView(
            TextView(context).apply {
                text = "\"${folder.name}\" will be deleted. Items inside move to Recent."
                textSize = itemTextSize() - 1
                setTextColor(T.hint)
                setPadding(0, dp(6), 0, dp(10))
            }
        )

        val buttons = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.END
        }
        buttons.addView(
            TextView(context).apply {
                text = "Cancel"
                textSize = itemTextSize() + 1
                setTextColor(T.text)
                setPadding(dp(14), dp(10), dp(14), dp(10))
                isClickable = true
                setOnClickListener { dismissMenu() }
            }
        )
        buttons.addView(
            TextView(context).apply {
                text = "Delete"
                textSize = itemTextSize() + 1
                setTextColor(T.danger)
                paint.isFakeBoldText = true
                setPadding(dp(14), dp(10), dp(14), dp(10))
                isClickable = true
                setOnClickListener {
                    store.deleteFolder(folder.id)
                    val c = current
                    if (c is ClipPlace.Folder && c.id == folder.id) {
                        current = ClipPlace.Recent
                    }
                    dismissMenu()
                    refresh()
                }
            }
        )
        card.addView(buttons)

        layer.addView(
            card,
            FrameLayout.LayoutParams(dp(260), WRAP, Gravity.CENTER)
        )
    }

    // ---------- বাইরে থেকে ডাকা কাজ ----------

    // তালিকা নতুন করে সাজায় (নতুন কপি এলে বা প্যানেল খুললে)
    fun refresh() {
        if (dragging) {
            pendingRefresh = true
            return
        }
        // বাছা ফোল্ডার মুছে গিয়ে থাকলে Recent-এ ফেরে
        val c = current
        if (c is ClipPlace.Folder && store.folders().none { it.id == c.id }) {
            current = ClipPlace.Recent
        }
        buildTabs()
        buildItems()
    }

    // ---------- প্যানেল বানানো ----------

    fun build(): View {
        val r = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(MATCH, dp(heightDp))
        }
        root = r

        val content = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        // বামে: লেখার বক্সগুলো
        val lbox = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        leftBox = lbox
        val ls = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(0, MATCH, 1f)
            setPadding(dp(4), dp(4), dp(2), dp(4))
            clipToPadding = false
            addView(lbox)
        }
        leftScroll = ls

        // মাঝের সরু দাগ
        val line = View(context).apply {
            setBackgroundColor(T.line)
            layoutParams = LinearLayout.LayoutParams(dp(1), MATCH)
                .apply { setMargins(0, dp(8), 0, 0) }
        }

        // ডানে: ওপরে স্ক্রল হওয়া ট্যাব, নিচে স্থির দুটো
        val rcol = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(dp(rightWidthDp), MATCH)
        }
        val tbox = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        tabBox = tbox
        val rs = ScrollView(context).apply {
            isVerticalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(MATCH, 0, 1f)
            addView(tbox)
        }
        rightScroll = rs
        rcol.addView(rs)

        // Open Note ও Settings: নিচে স্থির, স্ক্রল হয় না, এখন কোনো কাজ নেই
        rcol.addView(divider())
        rcol.addView(makeTab("Open Note"))
        rcol.addView(divider())
        rcol.addView(makeTab("Settings"))

        content.addView(ls)
        content.addView(line)
        content.addView(rcol)
        r.addView(content, FrameLayout.LayoutParams(MATCH, MATCH))

        refresh()
        return r
    }
}
