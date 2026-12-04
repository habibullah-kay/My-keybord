package com.example.mykeyboard

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.inputmethodservice.InputMethodService
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class MyKeyboardService : InputMethodService() {

    private var isBangla = true
    private var isUpperCase = false
    private var isSymbolMode = false

    private lateinit var keyContainers: List<View>
    private lateinit var mainTexts: List<TextView>
    private lateinit var subTexts: List<TextView>
    private lateinit var spaceButton: Button
    private lateinit var dariButton: Button
    private lateinit var symButton: Button
    private lateinit var suggestionContainer: LinearLayout

    // ব্যাকস্পেস চেপে ধরে রাখলে একটানা মোছার জন্য Handler
    private val deleteHandler = Handler(Looper.getMainLooper())
    private val deleteRunnable = object : Runnable {
        override fun run() {
            deleteOneChar()
            updateSuggestions()
            deleteHandler.postDelayed(this, 60)
        }
    }

    // সাজেশন বারের জন্য সাধারণ বাংলা শব্দ তালিকা (প্রয়োজনে আরও শব্দ যোগ করতে পারেন)
    private val banglaDictionary = listOf(
        "আমি", "আমরা", "আপনি", "আমার", "আমাদের", "আজ", "আগামীকাল", "আসা", "আলো",
        "কথা", "কাজ", "কী", "কি", "করে", "করুন", "কিবোর্ড", "খবর", "খুব", "খাবার",
        "গেল", "গেছে", "ঘর", "চলে", "চলুন", "ছবি", "জন্য", "জানি", "জীবন",
        "ঠিক", "তাই", "তুমি", "তোমার", "তখন", "থেকে", "থাকুন", "দিন", "দেখা",
        "ধন্যবাদ", "নতুন", "নাম", "নিয়ে", "না", "পড়া", "পারি", "পারবেন", "প্রভাত",
        "ভালো", "ভালোবাসা", "মন", "মানুষ", "মতো", "যাবো", "যেতে", "রাত", "লাগে",
        "লেখা", "লিখুন", "সব", "সময়", "সকাল", "সাথে", "হবে", "হয়েছে", "হয়"
    )

    // সাজেশন বারের জন্য সাধারণ ইংরেজি শব্দ তালিকা
    private val englishDictionary = listOf(
        "about", "after", "again", "all", "always", "and", "are", "because",
        "been", "before", "best", "better", "but", "call", "can", "come",
        "could", "day", "did", "do", "down", "even", "find", "first",
        "for", "from", "get", "give", "go", "good", "great", "have",
        "he", "hello", "help", "her", "here", "him", "his", "how",
        "if", "in", "into", "is", "it", "just", "keyboard", "know",
        "like", "little", "look", "make", "man", "many", "may", "me",
        "more", "most", "my", "new", "no", "not", "now", "of",
        "on", "one", "only", "or", "other", "our", "out", "over",
        "people", "please", "say", "see", "she", "so", "some", "take",
        "than", "that", "the", "their", "them", "then", "there", "these",
        "they", "thing", "think", "this", "time", "to", "two", "up",
        "us", "use", "very", "want", "way", "we", "well", "what",
        "when", "which", "who", "will", "with", "work", "would", "year",
        "yes", "you", "your"
    )

    // বাংলা প্রভাত (স্বাভাবিক অবস্থা) — মোট ৩০টি ঘর
    private val probhatLower = listOf(
        // Row 1 (12 keys)
        "দ", "ূ", "ী", "র", "ট", "এ", "ু", "ি", "ও", "প", "ে", "ো",
        // Row 2 (9 keys)
        "া", "স", "ড", "ত", "গ", "হ", "জ", "ক", "ল",
        // Row 3 (9 keys)
        "য়", "শ", "চ", "আ", "ব", "ন", "ম", ",", "."
    )

    // বাংলা প্রভাত (Shift ও Long-Press অক্ষর) — মোট ৩০টি ঘর
    private val probhatUpper = listOf(
        // Row 1 (12 keys)
        "ধ", "ঊ", "ঈ", "ড়", "ঠ", "ঐ", "উ", "ই", "ঔ", "ফ", "ৈ", "ৌ",
        // Row 2 (9 keys)
        "অ", "ষ", "ঢ", "থ", "ঘ", "ঃ", "ঝ", "খ", "ং",
        // Row 3 (9 keys)
        "য", "্", "ছ", "ঋ", "ভ", "ণ", "ঙ", "ঁ", "ৎ"
    )

    // ইংরেজি লেআউট — মোট ৩০টি ঘর
    private val englishLower = listOf(
        "q", "w", "e", "r", "t", "y", "u", "i", "o", "p", "[", "]",
        "a", "s", "d", "f", "g", "h", "j", "k", "l",
        "z", "x", "c", "v", "b", "n", "m", ",", "."
    )

    // ইংরেজি Shift ও Long-Press লেআউট — মোট ৩০টি ঘর
    private val englishUpper = listOf(
        "Q", "W", "E", "R", "T", "Y", "U", "I", "O", "P", "{", "}",
        "A", "S", "D", "F", "G", "H", "J", "K", "L",
        "Z", "X", "C", "V", "B", "N", "M", "<", ">"
    )

    // বাংলা সংখ্যা ও চিহ্ন (স্বাভাবিক) — ৩০টি ঘর
    private val banglaSymbolLower = listOf(
        "১", "২", "৩", "৪", "৫", "৬", "৭", "৮", "৯", "০", "৳", "%",
        "+", "-", "*", "/", "=", "(", ")", "[", "]",
        "!", "@", "#", "$", "&", "?", ":", ";"
    )

    // বাংলা সংখ্যা ও চিহ্ন (Shift ও Long-Press) — ৩০টি ঘর
    private val banglaSymbolUpper = listOf(
        "~", "`", "|", "•", "√", "π", "÷", "×", "¶", "∆", "£", "¢",
        "^", "_", "\\", "{", "}", "<", ">", "«", "»",
        "¡", "€", "¥", "§", "™", "¿", "\"", "'"
    )

    // ইংরেজি সংখ্যা ও চিহ্ন — ৩০টি ঘর
    private val englishSymbolLower = listOf(
        "1", "2", "3", "4", "5", "6", "7", "8", "9", "0", "$", "%",
        "+", "-", "*", "/", "=", "(", ")", "[", "]",
        "!", "@", "#", "^", "&", "?", ":", ";"
    )

    private fun getBackspaceHoldDelay(): Long {
        val prefs = getSharedPreferences(MainActivity.PREFS_NAME, Context.MODE_PRIVATE)
        val saved = prefs.getInt(MainActivity.KEY_BACKSPACE_DELAY, MainActivity.DEFAULT_DELAY)
        return saved.coerceIn(MainActivity.MIN_DELAY, MainActivity.MIN_DELAY + 650).toLong()
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreateInputView(): View {
        val view = layoutInflater.inflate(R.layout.keyboard_my, null)
        suggestionContainer = view.findViewById(R.id.suggestionContainer)

        val ids = listOf(
            R.id.k_1, R.id.k_2, R.id.k_3, R.id.k_4, R.id.k_5, R.id.k_6,
            R.id.k_7, R.id.k_8, R.id.k_9, R.id.k_10, R.id.k_11, R.id.k_12,
            R.id.k_13, R.id.k_14, R.id.k_15, R.id.k_16, R.id.k_17, R.id.k_18,
            R.id.k_19, R.id.k_20, R.id.k_21,
            R.id.k_22, R.id.k_23, R.id.k_24, R.id.k_25, R.id.k_26, R.id.k_27,
            R.id.k_28, R.id.k_29, R.id.k_30
        )

        keyContainers = ids.map { view.findViewById(it) }
        mainTexts = keyContainers.map { it.findViewById(R.id.tvMain) }
        subTexts = keyContainers.map { it.findViewById(R.id.tvSub) }
        spaceButton = view.findViewById(R.id.k_space)
        dariButton = view.findViewById(R.id.k_dari)
        symButton = view.findViewById(R.id.k_sym)

        for (i in keyContainers.indices) {
            val container = keyContainers[i]

            container.setOnClickListener {
                val charToCommit = mainTexts[i].text.toString()
                currentInputConnection?.commitText(charToCommit, 1)
                if (isUpperCase) {
                    isUpperCase = false
                    refreshKeys()
                }
                updateSuggestions()
            }

            container.setOnLongClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                val shiftChar = subTexts[i].text.toString()
                currentInputConnection?.commitText(shiftChar, 1)
                if (isUpperCase) {
                    isUpperCase = false
                    refreshKeys()
                }
                updateSuggestions()
                true
            }
        }

        view.findViewById<Button>(R.id.k_shift)?.setOnClickListener {
            isUpperCase = !isUpperCase
            refreshKeys()
        }

        symButton.setOnClickListener {
            isSymbolMode = !isSymbolMode
            isUpperCase = false
            refreshKeys()
            updateSuggestions()
        }

        view.findViewById<Button>(R.id.k_lang)?.setOnClickListener {
            isBangla = !isBangla
            isSymbolMode = false
            isUpperCase = false
            refreshKeys()
            updateSuggestions()
        }

        view.findViewById<Button>(R.id.k_comma)?.setOnClickListener {
            currentInputConnection?.commitText(",", 1)
            updateSuggestions()
        }

        dariButton.setOnClickListener {
            currentInputConnection?.commitText(dariButton.text.toString(), 1)
            updateSuggestions()
        }

        spaceButton.setOnClickListener {
            currentInputConnection?.commitText(" ", 1)
            updateSuggestions()
        }

        view.findViewById<Button>(R.id.k_del)?.setOnTouchListener { v, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    v.isPressed = true
                    deleteOneChar()
                    updateSuggestions()
                    val holdDelay = getBackspaceHoldDelay()
                    deleteHandler.postDelayed(deleteRunnable, holdDelay)
                    true
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.isPressed = false
                    deleteHandler.removeCallbacks(deleteRunnable)
                    updateSuggestions()
                    true
                }
                else -> false
            }
        }

        view.findViewById<Button>(R.id.k_enter)?.setOnClickListener {
            currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
            updateSuggestions()
        }

        refreshKeys()
        updateSuggestions()
        return view
    }

    override fun onStartInputView(info: android.view.inputmethod.EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        updateSuggestions()
    }

    private fun getCurrentPrefix(): String {
        val beforeText = currentInputConnection?.getTextBeforeCursor(30, 0)?.toString() ?: return ""
        if (beforeText.isEmpty() || beforeText.last().isWhitespace()) return ""
        val lastToken = beforeText.takeLastWhile { !it.isWhitespace() }
        return lastToken.trimStart('"', '\'', '(', '[', ',', '.', '।', '!', '?')
    }

    private fun updateSuggestions() {
        suggestionContainer.removeAllViews()
        if (isSymbolMode) return

        val prefix = getCurrentPrefix()
        val sourceList = if (isBangla) banglaDictionary else englishDictionary

        val matches = if (prefix.isEmpty()) {
            sourceList.take(8)
        } else {
            val lowerPrefix = prefix.lowercase()
            val startsWithList = sourceList.filter { it.lowercase().startsWith(lowerPrefix) }
            val containsList = sourceList.filter {
                !it.lowercase().startsWith(lowerPrefix) && it.lowercase().contains(lowerPrefix)
            }
            val combined = (startsWithList + containsList).distinct().toMutableList()
            if (combined.none { it.equals(prefix, ignoreCase = true) }) {
                combined.add(0, prefix)
            }
            combined.take(8)
        }

        for (word in matches) {
            val chip = TextView(this).apply {
                text = word
                textSize = 14f
                setTextColor(Color.parseColor("#111827"))
                gravity = Gravity.CENTER
                setPadding(dp(12), dp(4), dp(12), dp(4))
                background = GradientDrawable().apply {
                    shape = GradientDrawable.RECTANGLE
                    cornerRadius = dp(14).toFloat()
                    setColor(Color.parseColor("#E5E7EB"))
                }
                val params = LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                ).apply {
                    marginEnd = dp(6)
                }
                layoutParams = params
                setOnClickListener {
                    applySuggestion(word)
                }
            }
            suggestionContainer.addView(chip)
        }
    }

    private fun applySuggestion(word: String) {
        val ic = currentInputConnection ?: return
        val currentPrefix = getCurrentPrefix()
        ic.beginBatchEdit()
        if (currentPrefix.isNotEmpty()) {
            ic.deleteSurroundingText(currentPrefix.length, 0)
        }
        ic.commitText("$word ", 1)
        ic.endBatchEdit()
        updateSuggestions()
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun refreshKeys() {
        val lowerList: List<String>
        val upperList: List<String>

        if (isSymbolMode) {
            if (isBangla) {
                lowerList = banglaSymbolLower
                upperList = banglaSymbolUpper
            } else {
                lowerList = englishSymbolLower
                upperList = banglaSymbolUpper
            }
        } else if (isBangla) {
            lowerList = probhatLower
            upperList = probhatUpper
        } else {
            lowerList = englishLower
            upperList = englishUpper
        }

        for (i in mainTexts.indices) {
            if (i < lowerList.size && i < upperList.size) {
                if (isUpperCase) {
                    mainTexts[i].text = upperList[i]
                    subTexts[i].text = lowerList[i]
                } else {
                    mainTexts[i].text = lowerList[i]
                    subTexts[i].text = upperList[i]
                }
            }
        }

        symButton.text = if (isSymbolMode) {
            if (isBangla) "কখগ" else "ABC"
        } else {
            "১২৩"
        }

        spaceButton.text = when {
            isSymbolMode && isBangla -> "বাংলা সংখ্যা ও চিহ্ন"
            isSymbolMode && !isBangla -> "English Symbols"
            isBangla -> "প্রভাত"
            else -> "English"
        }

        dariButton.text = if (isBangla) "।" else "."
    }

    private fun deleteOneChar() {
        val ic = currentInputConnection ?: return
        val selectedText = ic.getSelectedText(0)
        if (selectedText.isNullOrEmpty()) {
            ic.deleteSurroundingText(1, 0)
        } else {
            ic.commitText("", 1)
        }
    }
}
