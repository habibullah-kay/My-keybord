package com.example.mykeyboard

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView

private const val STAGE_WELCOME = 0   // স্বাগত পর্দা
private const val STAGE_SWITCH = 1    // কিবোর্ড বদলের পর্দা
private const val STAGE_HOME = 2      // হোম (সব সেটিংস)

class MainActivity : Activity() {

    private val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
    private val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT

    private var stage = -1
    private var skippedSwitch = false

    private lateinit var root: FrameLayout
    private var previewBox: LinearLayout? = null

    // রং আসে থিম থেকে (KeyboardTheme.kt), অ্যাপের জোর দেওয়া রং সবুজ
    private val T get() = KeyboardThemes.current
    private val accent get() = T.barActive

    // =====================================================
    //  শুরু
    // =====================================================

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        KeyboardSettings.load(this)
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        root = FrameLayout(this)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        KeyboardSettings.load(this)
        val next = decideStage()
        if (next != stage) {
            stage = next
            render()
        }
    }

    // কিবোর্ড বাছার তালিকা বন্ধ হলে ফিরে এসে পর্দা ঠিক করে
    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus && stage != STAGE_HOME) {
            val next = decideStage()
            if (next != stage) {
                stage = next
                render()
            }
        }
    }

    // ---------- কিবোর্ড চালু ও বাছা আছে কি না ----------

    private fun isEnabled(): Boolean {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        return imm.enabledInputMethodList.any { it.packageName == packageName }
    }

    private fun isSelected(): Boolean {
        val id = Settings.Secure.getString(
            contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD
        ) ?: return false
        return id.startsWith("$packageName/")
    }

    // কোন পর্দা দেখাবে (হোমে একবার গেলে আর পিছনে যায় না)
    private fun decideStage(): Int {
        if (stage == STAGE_HOME) return STAGE_HOME
        return when {
            !isEnabled() -> STAGE_WELCOME
            !isSelected() && !skippedSwitch -> STAGE_SWITCH
            else -> STAGE_HOME
        }
    }

    // =====================================================
    //  পর্দা আঁকা
    // =====================================================

    private fun render() {
        applyWindowColors()
        root.setBackgroundColor(T.background)
        root.removeAllViews()
        val page = when (stage) {
            STAGE_WELCOME -> welcomePage()
            STAGE_SWITCH -> switchPage()
            else -> homePage()
        }
        root.addView(page, FrameLayout.LayoutParams(MATCH, MATCH))
    }

    @Suppress("DEPRECATION")
    private fun applyWindowColors() {
        window.statusBarColor = T.background
        window.navigationBarColor = T.background
        val light = KeyboardSettings.theme == KeyboardSettings.THEME_LIGHT
        var flags = 0
        if (light) {
            flags = flags or View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR
            if (android.os.Build.VERSION.SDK_INT >= 26) {
                flags = flags or View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR
            }
        }
        window.decorView.systemUiVisibility = flags
    }

    // =====================================================
    //  ছোট সাহায্যকারী
    // =====================================================

    private fun dp(v: Int) = (resources.displayMetrics.density * v + 0.5f).toInt()

    private fun roundBg(color: Int, radiusDp: Int, strokeColor: Int = 0, strokeDp: Int = 0) =
        GradientDrawable().apply {
            cornerRadius = dp(radiusDp).toFloat()
            setColor(color)
            if (strokeDp > 0) setStroke(dp(strokeDp), strokeColor)
        }

    private fun label(text: String, size: Float, color: Int, bold: Boolean = false) =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) paint.isFakeBoldText = true
        }

    private fun button(text: String, filled: Boolean, onClick: () -> Unit): TextView =
        TextView(this).apply {
            this.text = text
            textSize = 16f
            gravity = Gravity.CENTER
            paint.isFakeBoldText = true
            setTextColor(if (filled) 0xFFFFFFFF.toInt() else accent)
            background = if (filled) {
                roundBg(accent, 12)
            } else {
                roundBg(0x00000000, 12, accent, 1)
            }
            setPadding(dp(20), dp(14), dp(20), dp(14))
            isClickable = true
            setOnClickListener { onClick() }
        }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        background = roundBg(T.letterKey, 14)
        setPadding(dp(16), dp(14), dp(16), dp(14))
        layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply {
            setMargins(0, 0, 0, dp(12))
        }
    }

    private fun sectionTitle(text: String): TextView =
        label(text, 17f, T.text, true).apply { setPadding(0, 0, 0, dp(8)) }

    private fun sliderRow(
        title: String, lo: Int, hi: Int, value: Int, unit: String,
        onChange: (Int) -> Unit
    ): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(6), 0, dp(6))
        }
        val top = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        val name = label(title, 15f, T.text).apply {
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
        }
        val valueView = label("$value $unit", 14f, T.hint)
        top.addView(name)
        top.addView(valueView)

        val bar = SeekBar(this).apply {
            max = hi - lo
            progress = value - lo
            progressTintList = ColorStateList.valueOf(accent)
            thumbTintList = ColorStateList.valueOf(accent)
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, p: Int, fromUser: Boolean) {
                    val v = lo + p
                    valueView.text = "$v $unit"
                    if (fromUser) onChange(v)
                }

                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        col.addView(top)
        col.addView(bar)
        return col
    }

    private fun switchRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit): View {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(6), 0, dp(6))
        }
        row.addView(
            label(title, 15f, T.text).apply {
                layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f)
            }
        )
        row.addView(
            Switch(this).apply {
                isChecked = checked
                setOnCheckedChangeListener { _, c -> onChange(c) }
            }
        )
        return row
    }

    // =====================================================
    //  পর্দা ১ ও ২: স্বাগত ও কিবোর্ড বদল
    // =====================================================

    private fun introPage(
        step: String, title: String, body: String,
        buttonText: String, onButton: () -> Unit,
        skipText: String? = null, onSkip: (() -> Unit)? = null
    ): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(28), dp(48), dp(28), dp(32))
        }

        // গোল লোগো
        col.addView(
            TextView(this).apply {
                text = "প্র"
                textSize = 38f
                gravity = Gravity.CENTER
                paint.isFakeBoldText = true
                setTextColor(0xFFFFFFFF.toInt())
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(accent)
                }
                layoutParams = LinearLayout.LayoutParams(dp(104), dp(104)).apply {
                    setMargins(0, dp(16), 0, dp(28))
                }
            }
        )

        col.addView(
            label(step, 13f, T.hint).apply { setPadding(0, 0, 0, dp(8)) }
        )
        col.addView(
            label(title, 24f, T.text, true).apply {
                gravity = Gravity.CENTER
                setPadding(0, 0, 0, dp(14))
            }
        )
        col.addView(
            label(body, 16f, T.hint).apply {
                gravity = Gravity.CENTER
                setLineSpacing(0f, 1.25f)
                setPadding(0, 0, 0, dp(32))
            }
        )

        col.addView(
            button(buttonText, true, onButton).apply {
                layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)
            }
        )

        if (skipText != null && onSkip != null) {
            col.addView(
                label(skipText, 15f, T.hint).apply {
                    gravity = Gravity.CENTER
                    setPadding(dp(16), dp(20), dp(16), dp(10))
                    isClickable = true
                    setOnClickListener { onSkip() }
                }
            )
        }

        return ScrollView(this).apply {
            isFillViewport = true
            addView(col)
        }
    }

    private fun welcomePage(): View = introPage(
        step = "ধাপ ১ / ২",
        title = "প্রভাত কিবোর্ডে স্বাগতম",
        body = "বাংলা লেখার জন্য সাজানো আপনার নিজের কিবোর্ড।\n\n" +
            "শুরুতে ফোনের সেটিংস থেকে এই কিবোর্ডটা চালু করতে হবে। " +
            "নিচের বাটন চাপলে সেটিংস খুলবে, সেখানে \"My Keyboard\"-এর পাশের সুইচ চালু করে ফিরে আসুন।",
        buttonText = "কিবোর্ড চালু করুন",
        onButton = {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }
    )

    private fun switchPage(): View = introPage(
        step = "ধাপ ২ / ২",
        title = "কিবোর্ড বদলান",
        body = "দারুণ, কিবোর্ড চালু হয়েছে।\n\n" +
            "এবার ফোনের কিবোর্ড হিসেবে প্রভাত বেছে নিন। " +
            "নিচের বাটন চাপলে কিবোর্ডের তালিকা আসবে, সেখান থেকে প্রভাত বেছে নিন।",
        buttonText = "কিবোর্ড বদলান",
        onButton = {
            val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        },
        skipText = "এখন নয়",
        onSkip = {
            skippedSwitch = true
            stage = STAGE_HOME
            render()
        }
    )

    // =====================================================
    //  পর্দা ৩: হোম
    // =====================================================

    private fun homePage(): View {
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(20), dp(16), dp(28))
        }

        // শিরোনাম
        col.addView(
            label("প্রভাত কিবোর্ড", 24f, T.text, true).apply {
                setPadding(dp(4), 0, 0, dp(2))
            }
        )
        col.addView(
            label("সেটিংস", 14f, T.hint).apply {
                setPadding(dp(4), 0, 0, dp(14))
            }
        )

        col.addView(previewCard())
        col.addView(tryCard())
        col.addView(themeCard())
        col.addView(sizeCard())
        col.addView(feedbackCard())
        col.addView(clipboardCard())

        col.addView(
            button("সব সেটিংস শুরুর মানে ফেরান", false) { confirmReset() }.apply {
                layoutParams = LinearLayout.LayoutParams(MATCH, WRAP)
            }
        )

        return ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(col)
        }
    }

    // ---------- প্রিভিউ: কিবোর্ডের সত্যিকারের মাপ ও রঙে ----------

    private fun previewCard(): View {
        val c = card()
        c.addView(sectionTitle("প্রিভিউ"))
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = roundBg(T.background, 10, T.popupStroke, 1)
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        previewBox = box
        fillPreview(box)
        c.addView(box)
        return c
    }

    // সেটিংস বদলালে প্রিভিউ নতুন করে সাজায়
    private fun fillPreview(box: LinearLayout) {
        box.removeAllViews()
        val t = T
        val h = dp(KeyboardSettings.keyHeightDp)
        val hm = dp(KeyboardSettings.keyGapDp) / 2
        val vm = dp(KeyboardSettings.keyGapDp + 4) / 2
        val size = KeyboardSettings.keyTextSp.toFloat()

        fun key(text: String, weight: Float, gray: Boolean, small: Boolean = false): View =
            TextView(this).apply {
                this.text = text
                gravity = Gravity.CENTER
                textSize = if (small) size - 3f else size
                maxLines = 1
                setTextColor(t.text)
                background = roundBg(if (gray) t.funcKey else t.letterKey, 6)
                layoutParams = LinearLayout.LayoutParams(0, h, weight).apply {
                    setMargins(hm, vm, hm, vm)
                }
            }

        fun row(vararg keys: View): LinearLayout = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            keys.forEach { addView(it) }
        }

        fun letters(list: List<String>): Array<View> =
            list.map { key(it, 1f, false) }.toTypedArray()

        box.addView(row(*letters(listOf("দ", "ূ", "ী", "র", "ট", "এ", "ু", "ি"))))
        box.addView(row(*letters(listOf("া", "স", "ড", "ত", "গ", "হ", "জ", "ক"))))
        box.addView(
            row(
                key("⇧", 1.4f, true),
                *letters(listOf("শ", "চ", "আ", "ব", "ন", "ম")),
                key("⌫", 1.4f, true)
            )
        )
        box.addView(
            row(
                key("১২৩", 1.6f, true, true),
                key(",", 1f, true),
                key("প্রভাত", 4f, true, true),
                key("।", 1f, true),
                key("↵", 1.6f, true)
            )
        )
    }

    private fun refreshPreview() {
        previewBox?.let { fillPreview(it) }
    }

    // ---------- লিখে দেখার ঘর ----------

    private fun tryCard(): View {
        val c = card()
        c.addView(sectionTitle("লিখে দেখুন"))
        c.addView(
            EditText(this).apply {
                hint = "এখানে চাপ দিয়ে কিবোর্ড পরীক্ষা করুন"
                setHintTextColor(T.hint)
                setTextColor(T.text)
                textSize = 16f
                minLines = 2
                gravity = Gravity.TOP or Gravity.START
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
                background = roundBg(T.background, 10, T.popupStroke, 1)
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }
        )
        c.addView(
            button("কিবোর্ড বদলান", false) {
                val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.showInputMethodPicker()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(MATCH, WRAP).apply {
                    setMargins(0, dp(10), 0, 0)
                }
                textSize = 14f
                setPadding(dp(16), dp(10), dp(16), dp(10))
            }
        )
        return c
    }

    // ---------- থিম ----------

    private fun themeCard(): View {
        val c = card()
        c.addView(sectionTitle("রং ও থিম"))

        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        row.addView(themeChoice("হালকা", KeyboardSettings.THEME_LIGHT, KeyboardThemes.light))
        row.addView(themeChoice("গাঢ়", KeyboardSettings.THEME_DARK, KeyboardThemes.dark))
        c.addView(row)
        return c
    }

    private fun themeChoice(name: String, value: Int, th: KeyboardTheme): View {
        val selected = KeyboardSettings.theme == value
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            background = roundBg(
                0x00000000, 12,
                if (selected) accent else T.popupStroke,
                if (selected) 3 else 1
            )
            setPadding(dp(10), dp(10), dp(10), dp(10))
            layoutParams = LinearLayout.LayoutParams(0, WRAP, 1f).apply {
                setMargins(dp(4), 0, dp(4), 0)
            }
            isClickable = true
            setOnClickListener {
                if (KeyboardSettings.theme != value) {
                    KeyboardSettings.setTheme(this@MainActivity, value)
                    render()
                }
            }
        }

        // ছোট নমুনা: পেছনের রঙে তিনটা কী
        val swatch = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = roundBg(th.background, 8)
            setPadding(dp(8), dp(10), dp(8), dp(10))
            layoutParams = LinearLayout.LayoutParams(MATCH, dp(56))
        }
        listOf(th.letterKey, th.funcKey, th.letterKey).forEach { colour ->
            swatch.addView(
                View(this).apply {
                    background = roundBg(colour, 4)
                    layoutParams = LinearLayout.LayoutParams(0, MATCH, 1f).apply {
                        setMargins(dp(3), 0, dp(3), 0)
                    }
                }
            )
        }
        box.addView(swatch)
        box.addView(
            label(name, 15f, T.text, selected).apply {
                setPadding(0, dp(8), 0, 0)
            }
        )
        return box
    }

    // ---------- কী-র মাপ ----------

    private fun sizeCard(): View {
        val c = card()
        c.addView(sectionTitle("কী-র মাপ"))
        c.addView(
            sliderRow(
                "কী-র উচ্চতা",
                KeyboardSettings.KEY_HEIGHT_MIN, KeyboardSettings.KEY_HEIGHT_MAX,
                KeyboardSettings.keyHeightDp, "dp"
            ) {
                KeyboardSettings.setKeyHeight(this, it)
                refreshPreview()
            }
        )
        c.addView(
            sliderRow(
                "কী-র মাঝের ফাঁক",
                KeyboardSettings.KEY_GAP_MIN, KeyboardSettings.KEY_GAP_MAX,
                KeyboardSettings.keyGapDp, "dp"
            ) {
                KeyboardSettings.setKeyGap(this, it)
                refreshPreview()
            }
        )
        c.addView(
            sliderRow(
                "লেখার সাইজ",
                KeyboardSettings.TEXT_SIZE_MIN, KeyboardSettings.TEXT_SIZE_MAX,
                KeyboardSettings.keyTextSp, "sp"
            ) {
                KeyboardSettings.setKeyText(this, it)
                refreshPreview()
            }
        )
        return c
    }

    // ---------- ভাইব্রেশন ও শব্দ ----------

    private fun feedbackCard(): View {
        val c = card()
        c.addView(sectionTitle("ভাইব্রেশন ও শব্দ"))

        val strength = sliderRow(
            "ভাইব্রেশনের জোর",
            KeyboardSettings.VIBRATION_MIN, KeyboardSettings.VIBRATION_MAX,
            KeyboardSettings.vibrationMs, "ms"
        ) { KeyboardSettings.setVibrationMs(this, it) }
        strength.alpha = if (KeyboardSettings.vibrationOn) 1f else 0.4f

        c.addView(
            switchRow("কী চাপলে ভাইব্রেশন", KeyboardSettings.vibrationOn) { on ->
                KeyboardSettings.setVibrationOn(this, on)
                strength.alpha = if (on) 1f else 0.4f
            }
        )
        c.addView(strength)
        c.addView(
            switchRow("কী চাপলে শব্দ", KeyboardSettings.soundOn) { on ->
                KeyboardSettings.setSoundOn(this, on)
            }
        )
        return c
    }

    // ---------- ক্লিপবোর্ড ----------

    private fun clipboardCard(): View {
        val c = card()
        c.addView(sectionTitle("ক্লিপবোর্ড"))
        c.addView(
            sliderRow(
                "Recent-এ কতগুলো লেখা জমবে",
                KeyboardSettings.CLIP_MAX_MIN, KeyboardSettings.CLIP_MAX_MAX,
                KeyboardSettings.clipMax, "টি"
            ) { KeyboardSettings.setClipMax(this, it) }
        )
        return c
    }

    // ---------- শুরুর মানে ফেরানো ----------

    private fun confirmReset() {
        AlertDialog.Builder(this)
            .setTitle("সব সেটিংস শুরুর মানে ফেরাবেন?")
            .setMessage("থিম, মাপ, ভাইব্রেশন ও ক্লিপবোর্ডের সব সেটিংস শুরুর মানে ফিরে যাবে। কপি করা লেখা মুছবে না।")
            .setNegativeButton("না", null)
            .setPositiveButton("ফেরান") { _, _ ->
                KeyboardSettings.resetAll(this)
                render()
            }
            .show()
    }
}
