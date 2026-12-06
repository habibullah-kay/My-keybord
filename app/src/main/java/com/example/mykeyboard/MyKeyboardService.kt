package com.example.mykeyboard

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

class MyKeyboardService : InputMethodService() {

    // মাপ আসে KeyboardSizes.kt থেকে, অক্ষর আসে Layout.kt থেকে
    private val S = KeyboardSizes
    private val layout get() = Layouts.current
    private val lower get() = layout.lower
    private val upper get() = layout.upper
    private val symbols get() = layout.symbols

    private val hintColor = 0xFF9CA3AF.toInt()
    private val iconColor = 0xFF374151.toInt()

    // লং প্রেসের ব্যবস্থা (LongPress.kt)
    private val longPress by lazy { LongPress(this) }

    private class LetterKey(val main: TextView, val hint: TextView)

    // mode: 0 = ছোট, 1 = শিফট, 2 = সংখ্যা/চিহ্ন
    private var mode = 0
    private val letterKeys = ArrayList<LetterKey>()
    private var modeKey: Button? = null
    private var shiftKey: ImageView? = null

    // এন্টার কী (সার্চ বক্সে সার্চ আইকন হয়)
    private var enterKey: ImageView? = null
    private var searchMode = false

    // কিবোর্ড ও প্যানেলগুলো
    private var suggestionBar: SuggestionBar? = null
    private var keysView: View? = null
    private var cursorPanelView: View? = null
    private var numberPadView: View? = null
    private var numberPad: NumberPad? = null
    private var clipPanelView: View? = null
    private var clipPanel: ClipboardPanel? = null
    private var clipStore: ClipboardStore? = null
    private var clipWatcher: ClipboardWatcher? = null
    private var emojiPanelView: View? = null
    private var emojiPanel: EmojiPanel? = null

    // 0 = কিবোর্ড, 1 = কার্সর প্যানেল, 2 = নাম্বার প্লেট, 3 = ক্লিপবোর্ড, 4 = ইমোজি
    private var panelState = 0

    // পাসওয়ার্ড ঘরে কপি জমানো হবে না
    private var inPassword = false

    private val handler = Handler(Looper.getMainLooper())
    private var deleting = false

    private val deleteRunnable = object : Runnable {
        override fun run() {
            if (!deleting) return
            deleteOne()
            handler.postDelayed(this, 60)
        }
    }

    private fun stopDelete() {
        deleting = false
        handler.removeCallbacks(deleteRunnable)
    }

    private fun dp(v: Int) = (resources.displayMetrics.density * v + 0.5f).toInt()

    private val keyH get() = dp(S.keyHeightDp)

    // ---------- শুরু ও শেষ ----------

    override fun onCreate() {
        super.onCreate()
        val store = ClipboardStore(this)
        clipStore = store
        val watcher = ClipboardWatcher(
            context = this,
            store = store,
            isBlocked = { inPassword },
            onChanged = { clipPanel?.refresh() }
        )
        clipWatcher = watcher
        watcher.start()
    }

    override fun onDestroy() {
        clipWatcher?.stop()
        super.onDestroy()
    }

    // ---------- অক্ষর ও লং প্রেসের ঘর ----------

    // লং প্রেসের ঘরগুলো (ক্রম অনুযায়ী): মেইনে = শিফটের অক্ষর, তারপর অতিরিক্ত
    // শিফট মোডে = শুধু অতিরিক্ত
    private fun longOptions(i: Int): List<String> {
        val res = ArrayList<String>()
        when (mode) {
            0 -> {
                if (upper[i] != lower[i]) res.add(upper[i])
                layout.extraFor(i)?.let { res.add(it) }
            }
            1 -> layout.extraFor(i)?.let { res.add(it) }
        }
        return res
    }

    // কী-র কোণে হালকা লেখা
    private fun hintFor(i: Int): String = when (mode) {
        0 -> if (upper[i] != lower[i]) upper[i] else ""
        1 -> layout.extraFor(i) ?: ""
        else -> ""
    }

    private fun currentList(): List<String> = when (mode) {
        1 -> upper
        2 -> symbols
        else -> lower
    }

    // ---------- কী বানানোর সাহায্যকারী ----------

    // একটা কী-র জায়গা: চওড়া = ভাগ, চারপাশে ফাঁকার অর্ধেক করে মার্জিন
    private fun cellLp(weight: Float): LinearLayout.LayoutParams {
        val hm = dp(S.keyGapDp) / 2
        val vm = dp(S.rowGapDp) / 2
        return LinearLayout.LayoutParams(0, keyH, weight).apply {
            setMargins(hm, vm, hm, vm)
        }
    }

    private fun keyBackground(normal: Int): StateListDrawable {
        fun shape(color: Int) = GradientDrawable().apply {
            cornerRadius = dp(6).toFloat()
            setColor(color)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), shape(0xFFBFC5CE.toInt()))
            addState(intArrayOf(), shape(normal))
        }
    }

    private fun key(label: String, weight: Float, onTap: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            textSize = 16f
            setTextColor(0xFF111827.toInt())
            background = keyBackground(0xFFD1D5DB.toInt())
            setPadding(0, 0, 0, 0)
            layoutParams = cellLp(weight)
            setOnClickListener { onTap() }
        }
    }

    private fun iconKey(kind: Int, weight: Float, onTap: () -> Unit): ImageView {
        return ImageView(this).apply {
            setImageDrawable(IconDrawable(kind, iconColor))
            scaleType = ImageView.ScaleType.FIT_XY
            background = keyBackground(0xFFD1D5DB.toInt())
            setPadding(dp(10), dp(10), dp(10), dp(10))
            isClickable = true
            layoutParams = cellLp(weight)
            setOnClickListener { onTap() }
        }
    }

    // খালি জায়গা (মাঝের সারির দুপাশে)
    private fun spacer(weight: Float): View {
        return View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, keyH + dp(S.rowGapDp), weight)
        }
    }

    private fun row(keys: List<View>): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            keys.forEach { addView(it) }
        }
    }

    // শিফট চাপা থাকলে একটা অক্ষর লেখার পর ছেড়ে দেয়
    private fun resetShift() {
        if (mode == 1) {
            mode = 0
            refreshKeys()
        }
    }

    private fun letterKey(i: Int, weight: Float): FrameLayout {
        val main = TextView(this).apply {
            text = lower[i]
            textSize = 18f
            setTextColor(0xFF111827.toInt())
            gravity = Gravity.CENTER
        }
        val hint = TextView(this).apply {
            text = hintFor(i)
            textSize = 9f
            setTextColor(hintColor)
        }
        letterKeys.add(LetterKey(main, hint))

        return FrameLayout(this).apply {
            background = keyBackground(0xFFFFFFFF.toInt())
            isClickable = true
            layoutParams = cellLp(weight)
            addView(
                main,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            addView(
                hint,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                ).apply { setMargins(0, dp(2), dp(3), 0) }
            )
            setOnTouchListener { v, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> longPress.down(v, e, longOptions(i))
                    MotionEvent.ACTION_MOVE -> longPress.move(v, e)
                    MotionEvent.ACTION_UP -> {
                        when (val r = longPress.up(v)) {
                            is LongResult.Pick -> {
                                type(r.text)
                                resetShift()
                            }
                            is LongResult.Tap -> {
                                type(currentList()[i])
                                resetShift()
                            }
                            is LongResult.Cancelled -> {}
                        }
                    }
                    MotionEvent.ACTION_CANCEL -> longPress.cancel(v)
                }
                true
            }
        }
    }

    private fun deleteKey(weight: Float): ImageView {
        return iconKey(IconKind.BACKSPACE, weight) {}.apply {
            setOnClickListener(null)
            setOnTouchListener { v, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        v.parent?.requestDisallowInterceptTouchEvent(true)
                        v.isPressed = true
                        deleteOne()
                        deleting = true
                        handler.postDelayed(deleteRunnable, 400)
                    }
                    MotionEvent.ACTION_UP,
                    MotionEvent.ACTION_CANCEL,
                    MotionEvent.ACTION_OUTSIDE -> {
                        v.isPressed = false
                        stopDelete()
                    }
                    MotionEvent.ACTION_MOVE -> {
                        if (e.x < 0 || e.y < 0 || e.x > v.width || e.y > v.height) {
                            v.isPressed = false
                            stopDelete()
                        }
                    }
                }
                true
            }
        }
    }

    // ---------- ওপরের বার ও প্যানেল ----------

    // ওপরের বারের আইকনে চাপলে
    private fun onBarKey(kind: Int) {
        when (kind) {
            SuggestionBar.CURSOR -> {
                if (panelState == 1) closePanels() else showOnly(1)
            }
            SuggestionBar.NUMBERS -> {
                if (panelState == 2) closePanels() else openNumberPad(false)
            }
            SuggestionBar.CLIPBOARD -> {
                if (panelState == 3) closePanels() else openClipboard()
            }
            SuggestionBar.EMOJI -> {
                if (panelState == 4) closePanels() else openEmoji()
            }
            SuggestionBar.SCAN -> startScan()
        }
    }

    private fun showOnly(state: Int) {
        panelState = state
        keysView?.visibility = if (state == 0) View.VISIBLE else View.GONE
        cursorPanelView?.visibility = if (state == 1) View.VISIBLE else View.GONE
        numberPadView?.visibility = if (state == 2) View.VISIBLE else View.GONE
        clipPanelView?.visibility = if (state == 3) View.VISIBLE else View.GONE
        emojiPanelView?.visibility = if (state == 4) View.VISIBLE else View.GONE
        suggestionBar?.setActive(SuggestionBar.NUMBERS, state == 2)
        suggestionBar?.setActive(SuggestionBar.CLIPBOARD, state == 3)
        suggestionBar?.setActive(SuggestionBar.EMOJI, state == 4)
    }

    private fun openNumberPad(english: Boolean) {
        numberPad?.setEnglish(english)
        showOnly(2)
    }

    private fun openClipboard() {
        clipPanel?.refresh()
        showOnly(3)
    }

    private fun openEmoji() {
        emojiPanel?.refresh()
        showOnly(4)
    }

    private fun closePanels() {
        showOnly(0)
    }

    // ---------- QR ও বারকোড স্ক্যান ----------

    // স্ক্যানার খোলে (ScanActivity.kt)
    private fun startScan() {
        try {
            val intent = Intent(this, ScanActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            startActivity(intent)
        } catch (_: Exception) {
        }
    }

    // স্ক্যান করা লেখা থাকলে লেখার ঘরে বসায়
    private fun commitScanned() {
        val ic = currentInputConnection ?: return
        val text = ScanBridge.take() ?: return
        ic.commitText(text, 1)
    }

    // ---------- এন্টার ও ইনপুট ঘর ----------

    // এন্টার কী-র আইকন: সার্চ বক্সে সার্চ, নইলে এন্টার
    private fun applyEnterIcon() {
        val kind = if (searchMode) IconKind.SEARCH else IconKind.ENTER
        enterKey?.setImageDrawable(IconDrawable(kind, iconColor))
    }

    // ইনপুট বক্সের ধরন দেখে ব্যবস্থা নেয় (InputInfo.kt)
    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        val input = InputInfo.from(info)

        inPassword = input.isPassword
        searchMode = input.isSearch
        applyEnterIcon()

        if (input.isNumberField) {
            openNumberPad(true)
        } else {
            closePanels()
        }

        // স্ক্যান থেকে ফিরলে ফল বসায় (কিছুক্ষণ পরপর কয়েকবার দেখে নেয়)
        commitScanned()
        handler.postDelayed({ commitScanned() }, 300)
        handler.postDelayed({ commitScanned() }, 900)
    }

    // ---------- কিবোর্ড বানানো ----------

    override fun onCreateInputView(): View {
        letterKeys.clear()
        mode = 0
        panelState = 0

        // ওপরের আইকন বার
        val sb = SuggestionBar(this) { kind -> onBarKey(kind) }
        suggestionBar = sb
        val bar = sb.build()

        val keys = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                dp(S.sidePadDp), dp(S.topBottomPadDp),
                dp(S.sidePadDp), dp(S.topBottomPadDp)
            )
        }

        // সারি ১: ১২টা কী
        keys.addView(row((0 until 12).map { letterKey(it, S.w1) }))

        // সারি ২: ৯টা কী, দুপাশে ফাঁকা
        keys.addView(
            row(
                listOf(spacer(S.w2Spacer)) +
                    (12 until 21).map { letterKey(it, S.w2) } +
                    listOf(spacer(S.w2Spacer))
            )
        )

        // সারি ৩: বামে শিফট, ৯টা কী, ডানে ব্যাকস্পেস
        val shift = iconKey(IconKind.SHIFT, S.w3Side) {
            if (mode != 2) {
                mode = if (mode == 1) 0 else 1
                refreshKeys()
            }
        }
        shiftKey = shift
        keys.addView(
            row(
                listOf<View>(shift) +
                    (21 until 30).map { letterKey(it, S.w3) } +
                    deleteKey(S.w3Side)
            )
        )

        // সারি ৪: ১২৩ | কমা | স্পেস | দাড়ি | এন্টার (সার্চ বক্সে সার্চ আইকন)
        val toggle = key("১২৩", S.w4Big) {
            mode = if (mode == 2) 0 else 2
            refreshKeys()
        }
        modeKey = toggle

        val enterBtn = iconKey(
            if (searchMode) IconKind.SEARCH else IconKind.ENTER, S.w4Big
        ) { enter() }
        enterKey = enterBtn

        keys.addView(
            row(
                listOf(
                    toggle,
                    key(",", S.w4Small) { type(",") },
                    key(layout.name, S.w4Space) { type(" ") },
                    key("।", S.w4Small) { type("।") },
                    enterBtn
                )
            )
        )
        keysView = keys

        // প্যানেলগুলো (কিবোর্ডের সমান উচ্চতা)
        val panelH = S.panelHeightDp

        val panel = CursorPanel(this, panelH) { currentInputConnection }.build()
        panel.visibility = View.GONE
        cursorPanelView = panel

        val pad = NumberPad(
            context = this,
            heightDp = panelH,
            onType = { s -> type(s) },
            onDelete = { deleteOne() },
            onEnter = { enter() },
            onLetters = { closePanels() }
        )
        numberPad = pad
        val padView = pad.build()
        padView.visibility = View.GONE
        numberPadView = padView

        val store = clipStore ?: ClipboardStore(this).also { clipStore = it }
        val cp = ClipboardPanel(
            context = this,
            heightDp = panelH,
            store = store,
            onPaste = { s -> currentInputConnection?.commitText(s, 1) },
            onBack = { closePanels() }
        )
        clipPanel = cp
        val cpView = cp.build()
        cpView.visibility = View.GONE
        clipPanelView = cpView

        val ep = EmojiPanel(
            context = this,
            heightDp = panelH,
            onType = { s -> currentInputConnection?.commitText(s, 1) },
            onDelete = { deleteOne() },
            onBack = { closePanels() }
        )
        emojiPanel = ep
        val epView = ep.build()
        epView.visibility = View.GONE
        emojiPanelView = epView

        // বার + কিবোর্ড/প্যানেল একসাথে
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(0xFFE5E7EB.toInt())
            addView(bar)
            addView(keys)
            addView(panel)
            addView(padView)
            addView(cpView)
            addView(epView)
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        stopDelete()
        longPress.dismiss()
        closePanels()
        super.onFinishInputView(finishingInput)
    }

    private fun refreshKeys() {
        val list = currentList()
        letterKeys.forEachIndexed { i, k ->
            k.main.text = list[i]
            k.hint.text = hintFor(i)
        }
        modeKey?.text = if (mode == 2) "অআ" else "১২৩"
        val kind = if (mode == 1) IconKind.SHIFT_FILLED else IconKind.SHIFT
        shiftKey?.setImageDrawable(IconDrawable(kind, iconColor))
    }

    // ---------- লেখা, মোছা, এন্টার ----------

    // লেখার নিয়ম TextRules.kt-তে (যেমন র‍্য-এর অটো ZWJ)
    private fun type(s: String) {
        val ic = currentInputConnection ?: return
        ic.commitText(TextRules.apply(ic, s), 1)
    }

    private fun deleteOne() {
        val ic = currentInputConnection ?: return
        val sel = ic.getSelectedText(0)
        if (sel != null && sel.isNotEmpty()) {
            ic.commitText("", 1)
        } else {
            ic.deleteSurroundingText(1, 0)
        }
    }

    // সার্চ বক্সে সার্চ চালায়, নইলে এন্টার দেয়
    private fun enter() {
        val ic = currentInputConnection ?: return
        if (searchMode) {
            ic.performEditorAction(EditorInfo.IME_ACTION_SEARCH)
            return
        }
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
        ic.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
    }
}
