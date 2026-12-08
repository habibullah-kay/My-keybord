package com.example.mykeyboard

import android.content.Intent
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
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

    // মাপ আসে KeyboardSizes.kt থেকে, অক্ষর আসে লেআউটের ফাইল থেকে
    private val S = KeyboardSizes
    private val layout get() = Layouts.current

    // রং আসে থিম থেকে (KeyboardTheme.kt), মাপের কিছু অংশ সেটিংস থেকে
    private val T get() = KeyboardThemes.current

    // লেখার সাইজ (সেটিংস থেকে)
    private fun keyTextSize(): Float = KeyboardSettings.keyTextSp.toFloat()
    private fun smallTextSize(): Float = (KeyboardSettings.keyTextSp - 2).toFloat()
    private fun hintTextSize(): Float = (KeyboardSettings.keyTextSp / 2f).coerceAtLeast(8f)

    // যে সেটিংসে কিবোর্ডের চেহারা শেষবার বানানো হয়েছিল
    private var builtSignature = ""

    // লং প্রেসের ব্যবস্থা (LongPress.kt)
    private val longPress by lazy { LongPress(this) }

    // স্পেস বারে সোয়াইপ করে লেআউট বদল (SpaceSwipe.kt)
    private val spaceSwipe by lazy {
        SpaceSwipe(
            context = this,
            getCurrent = { Layouts.current },
            onSpace = { type(" ") },
            onPick = { picked -> switchLayout(picked, true) }
        )
    }

    private class LetterKey(val main: TextView, val hint: TextView)

    // কোন পাতা খোলা: false = অক্ষরের পাতা, true = সংখ্যা ও চিহ্নের পাতা
    private var onSymbols = false

    // শিফটের অবস্থা: 0 = বন্ধ, 1 = একবারের জন্য, 2 = আটকানো (ক্যাপস লক বা সংখ্যার দ্বিতীয় পাতা)
    private var shiftState = 0

    private var lastShiftTap = 0L
    private val letterKeys = ArrayList<LetterKey>()
    private var modeKey: Button? = null
    private var shiftKey: ImageView? = null

    // এন্টার কী (সার্চ বক্সে সার্চ আইকন হয়)
    private var enterKey: ImageView? = null
    private var searchMode = false

    // কিবোর্ড ও প্যানেলগুলো
    private var suggestionBar: SuggestionBar? = null
    private var keysView: LinearLayout? = null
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
        KeyboardSettings.load(this)

        // ফোনে জমা থাকা পছন্দের লেআউট
        Layouts.current = Layouts.chosen(this)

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

    // ---------- পাতা, অক্ষর ও লং প্রেসের ঘর ----------

    // এখন যে পাতা চলছে (অক্ষর বা সংখ্যা)
    private fun page(): KeyPage = if (onSymbols) layout.symbols else layout.letters

    private fun isShifted() = shiftState != 0

    // এই মুহূর্তে কী-গুলোতে যে অক্ষর
    private fun currentList(): List<String> = page().list(isShifted())

    // লং প্রেসের ঘরগুলো (ক্রম অনুযায়ী)
    private fun longOptions(i: Int): List<String> = page().longOptions(i, isShifted())

    // কী-র কোণে হালকা লেখা
    private fun hintFor(i: Int): String = page().hint(i, isShifted())

    // ---------- কী বানানোর সাহায্যকারী ----------

    // একটা কী-র জায়গা: চওড়া = ভাগ, চারপাশে ফাঁকার অর্ধেক করে মার্জিন
    private fun cellLp(weight: Float): LinearLayout.LayoutParams {
        val hm = dp(S.keyGapDp) / 2
        val vm = dp(S.rowGapDp) / 2
        return LinearLayout.LayoutParams(0, keyH, weight).apply {
            setMargins(hm, vm, hm, vm)
        }
    }

    private fun keyBackground(normal: Int, pressed: Int): StateListDrawable {
        fun shape(color: Int) = GradientDrawable().apply {
            cornerRadius = dp(6).toFloat()
            setColor(color)
        }
        return StateListDrawable().apply {
            addState(intArrayOf(android.R.attr.state_pressed), shape(pressed))
            addState(intArrayOf(), shape(normal))
        }
    }

    // শিফট, মোছা, স্পেস ইত্যাদির কী-র ব্যাকগ্রাউন্ড
    private fun funcBackground(normal: Int = T.funcKey): StateListDrawable =
        keyBackground(normal, T.funcPressed)

    private fun key(label: String, weight: Float, onTap: () -> Unit): Button {
        return Button(this).apply {
            tag = KeyGrid.KEY_TAG
            text = label
            isAllCaps = false
            textSize = smallTextSize()
            setTextColor(T.text)
            background = funcBackground()
            setPadding(0, 0, 0, 0)
            layoutParams = cellLp(weight)
            setOnClickListener { onTap() }
        }
    }

    // লং প্রেস আছে এমন সাধারণ কী (যেমন নিচের সারির দাড়ি বা ফুলস্টপ)
    private fun textKey(label: String, weight: Float, longOpts: List<String>): FrameLayout {
        val tv = TextView(this).apply {
            text = label
            textSize = keyTextSize()
            gravity = Gravity.CENTER
            setTextColor(T.text)
        }
        return FrameLayout(this).apply {
            tag = KeyGrid.KEY_TAG
            background = funcBackground()
            isClickable = true
            layoutParams = cellLp(weight)
            addView(
                tv,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )
            setOnTouchListener { v, e ->
                when (e.actionMasked) {
                    MotionEvent.ACTION_DOWN -> longPress.down(v, e, longOpts, label)
                    MotionEvent.ACTION_MOVE -> longPress.move(v, e)
                    MotionEvent.ACTION_UP -> {
                        when (val r = longPress.up(v)) {
                            is LongResult.Pick -> type(r.text)
                            is LongResult.Tap -> type(label)
                            is LongResult.Cancelled -> {}
                        }
                    }
                    MotionEvent.ACTION_CANCEL -> longPress.cancel(v)
                }
                true
            }
        }
    }

    private fun iconKey(kind: Int, weight: Float, onTap: () -> Unit): ImageView {
        return ImageView(this).apply {
            tag = KeyGrid.KEY_TAG
            setImageDrawable(IconDrawable(kind, T.icon))
            scaleType = ImageView.ScaleType.FIT_XY
            background = funcBackground()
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

    // শিফট (একবারের) চাপা থাকলে একটা অক্ষর লেখার পর ছেড়ে দেয়
    private fun resetShift() {
        if (!onSymbols && shiftState == 1) {
            shiftState = 0
            refreshKeys()
        }
    }

    private fun letterKey(i: Int, weight: Float): FrameLayout {
        val main = TextView(this).apply {
            text = currentList()[i]
            textSize = keyTextSize()
            setTextColor(T.text)
            gravity = Gravity.CENTER
        }
        val hint = TextView(this).apply {
            text = hintFor(i)
            textSize = hintTextSize()
            setTextColor(T.hint)
        }
        letterKeys.add(LetterKey(main, hint))

        return FrameLayout(this).apply {
            tag = KeyGrid.KEY_TAG
            // চাপলে হালকা ছাই রং হয়
            background = keyBackground(T.letterKey, T.letterPressed)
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
                    // চাপলে ওপরে প্রিভিউ বক্সে অক্ষরটা দেখায়
                    MotionEvent.ACTION_DOWN ->
                        longPress.down(v, e, longOptions(i), currentList()[i])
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

    // শিফট কী:
    //  অক্ষরের পাতায়: একবার চাপলে একটা অক্ষর, ইংরেজিতে দুবার চাপলে ক্যাপস লক
    //  সংখ্যার পাতায়: দ্বিতীয় পাতা খোলে, আবার চাপলে প্রথম পাতায় ফেরে
    private fun onShiftTap() {
        val p = page()
        if (!p.canShift) return

        if (onSymbols) {
            shiftState = if (shiftState == 0) 2 else 0
            refreshKeys()
            return
        }

        val now = SystemClock.uptimeMillis()
        shiftState = when {
            shiftState == 2 -> 0
            layout.hasCapsLock && shiftState == 1 && now - lastShiftTap < 400 -> 2
            shiftState == 1 -> 0
            else -> 1
        }
        lastShiftTap = now
        refreshKeys()
    }

    // স্পেস বার: দুপাশে ‹ ›, মাঝে লেআউটের নাম, সোয়াইপে লেআউট বদল
    private fun spaceBar(weight: Float): View {
        val frame = FrameLayout(this).apply {
            tag = KeyGrid.KEY_TAG
            background = funcBackground()
            layoutParams = cellLp(weight)
        }
        frame.addView(
            TextView(this).apply {
                text = Layouts.current.name
                textSize = smallTextSize()
                gravity = Gravity.CENTER
                setTextColor(T.text)
            },
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        frame.addView(
            TextView(this).apply {
                text = "‹"
                textSize = keyTextSize() + 4
                gravity = Gravity.CENTER_VERTICAL
                setTextColor(T.chevron)
            },
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.START
            ).apply { setMargins(dp(14), 0, 0, 0) }
        )
        frame.addView(
            TextView(this).apply {
                text = "›"
                textSize = keyTextSize() + 4
                gravity = Gravity.CENTER_VERTICAL
                setTextColor(T.chevron)
            },
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.MATCH_PARENT,
                Gravity.END
            ).apply { setMargins(0, 0, dp(14), 0) }
        )
        spaceSwipe.attach(frame)
        return frame
    }

    // ---------- লেআউট বদল ----------

    private fun switchLayout(newLayout: KeyboardLayout, save: Boolean) {
        Layouts.current = newLayout
        if (save) Layouts.saveChosen(this, newLayout)
        onSymbols = false
        shiftState = 0
        rebuildKeys()
    }

    // কিবোর্ডের সারিগুলো নতুন করে সাজায়
    private fun rebuildKeys() {
        val keys = keysView ?: return
        keys.removeAllViews()
        letterKeys.clear()
        fillKeys(keys)
    }

    // এখনকার পাতা অনুযায়ী চার সারি সাজায়
    private fun fillKeys(keys: LinearLayout) {
        val L = layout
        val p = page()
        val r1 = p.rows[0]
        val r2 = p.rows[1]
        val r3 = p.rows[2]
        val s2 = p.rowStart(1)
        val s3 = p.rowStart(2)

        // সারি ১
        keys.addView(row((0 until r1).map { letterKey(it, p.w1) }))

        // সারি ২: দরকার হলে দুপাশে ফাঁকা
        val second = ArrayList<View>()
        if (p.w2Spacer > 0f) second.add(spacer(p.w2Spacer))
        (s2 until s2 + r2).forEach { second.add(letterKey(it, p.w2)) }
        if (p.w2Spacer > 0f) second.add(spacer(p.w2Spacer))
        keys.addView(row(second))

        // সারি ৩: বামে শিফট, ডানে ব্যাকস্পেস
        val shift = iconKey(IconKind.SHIFT, p.w3Side) { onShiftTap() }
        shiftKey = shift
        keys.addView(
            row(
                listOf<View>(shift) +
                    (s3 until s3 + r3).map { letterKey(it, p.w3) } +
                    deleteKey(p.w3Side)
            )
        )

        // সারি ৪: ১২৩ | কমা | স্পেস | দাড়ি | এন্টার
        val toggle = key(
            if (onSymbols) L.lettersToggle else L.symbolsToggle, S.w4Big
        ) {
            onSymbols = !onSymbols
            shiftState = 0
            rebuildKeys()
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
                    spaceBar(S.w4Space),
                    textKey(p.periodKey, S.w4Small, p.periodLong),
                    enterBtn
                )
            )
        )

        refreshKeys()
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
        clipWatcher?.checkNow()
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
        enterKey?.setImageDrawable(IconDrawable(kind, T.icon))
    }

    // ইনপুট বক্সের ধরন দেখে ব্যবস্থা নেয় (InputInfo.kt)
    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)

        // সেটিংস অ্যাপে কিছু বদলে থাকলে নতুন মান পড়ে, চেহারা বদলালে কিবোর্ড নতুন করে বানায়
        KeyboardSettings.load(this)
        if (builtSignature.isNotEmpty() && builtSignature != KeyboardSettings.viewSignature()) {
            setInputView(onCreateInputView())
        }

        val input = InputInfo.from(info)

        inPassword = input.isPassword
        clipWatcher?.checkNow()
        searchMode = input.isSearch
        applyEnterIcon()

        // ইমেইল, ওয়েব ঠিকানা ও পাসওয়ার্ডের ঘরে ইংরেজি, নইলে পছন্দের লেআউট
        val wantsEnglish = input.isEmail || input.isUrl || input.isPassword
        val target = if (wantsEnglish) englishLayout else Layouts.chosen(this)
        if (target !== Layouts.current) {
            switchLayout(target, false)
        } else if (onSymbols || shiftState != 0) {
            onSymbols = false
            shiftState = 0
            rebuildKeys()
        }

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
        KeyboardSettings.load(this)
        builtSignature = KeyboardSettings.viewSignature()

        onSymbols = false
        shiftState = 0
        panelState = 0

        // ওপরের আইকন বার
        val sb = SuggestionBar(this) { kind -> onBarKey(kind) }
        suggestionBar = sb
        val bar = sb.build()

        // কিবোর্ডের সারিগুলো একটা অদৃশ্য আবরণে (KeyGrid.kt):
        // ফাঁক বা কিনারায় চাপলেও সবচেয়ে কাছের কী কাজ করে
        val keys = KeyGrid(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(
                dp(S.sidePadDp), dp(S.topBottomPadDp),
                dp(S.sidePadDp), dp(S.topBottomPadDp)
            )
        }
        keysView = keys
        letterKeys.clear()
        fillKeys(keys)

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
            setBackgroundColor(T.background)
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
        spaceSwipe.dismiss()
        closePanels()
        // পাসওয়ার্ড ঘর ছাড়ার পর কপি ধরা আবার চালু হয়
        inPassword = false
        super.onFinishInputView(finishingInput)
    }

    // কী-গুলোর লেখা, কোণের হালকা অক্ষর আর শিফটের চেহারা নতুন করে বসায়
    private fun refreshKeys() {
        val list = currentList()
        letterKeys.forEachIndexed { i, k ->
            k.main.text = list[i]
            k.hint.text = hintFor(i)
        }
        modeKey?.text = if (onSymbols) layout.lettersToggle else layout.symbolsToggle

        val kind = if (isShifted()) IconKind.SHIFT_FILLED else IconKind.SHIFT
        shiftKey?.setImageDrawable(IconDrawable(kind, T.icon))
        // আটকানো অবস্থায় (ক্যাপস লক বা সংখ্যার দ্বিতীয় পাতা) শিফট কী-র রং গাঢ় হয়
        shiftKey?.background = funcBackground(
            if (shiftState == 2) T.capsLock else T.funcKey
        )
    }

    // ---------- লেখা, মোছা, এন্টার ----------

    // লেখার নিয়ম TextRules.kt-তে (যেমন র‍্য-এর অটো ZWJ)
    private fun type(s: String) {
        val ic = currentInputConnection ?: return
        ic.commitText(TextRules.apply(ic, s), 1)
    }

    // মোছা: সাধারণ অক্ষর একটা একটা, ইমোজি পুরোটা একবারে (TextRules.kt)
    private fun deleteOne() {
        val ic = currentInputConnection ?: return
        val sel = ic.getSelectedText(0)
        if (sel != null && sel.isNotEmpty()) {
            ic.commitText("", 1)
            return
        }
        val before = ic.getTextBeforeCursor(32, 0)
        val n = if (before == null) 1 else TextRules.backspaceLength(before)
        ic.deleteSurroundingText(n.coerceAtLeast(1), 0)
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
