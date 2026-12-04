package com.example.mykeyboard

import android.inputmethodservice.InputMethodService
import android.view.HapticFeedbackConstants
import android.view.KeyEvent
import android.view.View
import android.widget.Button
import android.widget.TextView

class MyKeyboardService : InputMethodService() {

    private var isBangla = true
    private var isUpperCase = false
    private lateinit var keyContainers: List<View>
    private lateinit var mainTexts: List<TextView>
    private lateinit var subTexts: List<TextView>
    private lateinit var spaceButton: Button
    private lateinit var dariButton: Button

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

    override fun onCreateInputView(): View {
        val view = layoutInflater.inflate(R.layout.keyboard_my, null)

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

        for (i in keyContainers.indices) {
            val container = keyContainers[i]

            // সাধারণ ক্লিক: মূল অক্ষর টাইপ হবে
            container.setOnClickListener {
                val charToCommit = mainTexts[i].text.toString()
                currentInputConnection?.commitText(charToCommit, 1)
                if (isUpperCase) {
                    isUpperCase = false
                    refreshKeys()
                }
            }

            // লং-প্রেস: উপরের হালকা Shift অক্ষরটি সরাসরি টাইপ হবে
            container.setOnLongClickListener {
                it.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                val shiftChar = if (isBangla) probhatUpper[i] else englishUpper[i]
                currentInputConnection?.commitText(shiftChar, 1)
                if (isUpperCase) {
                    isUpperCase = false
                    refreshKeys()
                }
                true
            }
        }

        view.findViewById<Button>(R.id.k_shift)?.setOnClickListener {
            isUpperCase = !isUpperCase
            refreshKeys()
        }

        view.findViewById<Button>(R.id.k_lang)?.setOnClickListener {
            isBangla = !isBangla
            isUpperCase = false
            refreshKeys()
        }

        view.findViewById<Button>(R.id.k_comma)?.setOnClickListener {
            currentInputConnection?.commitText(",", 1)
        }

        dariButton.setOnClickListener {
            currentInputConnection?.commitText(dariButton.text.toString(), 1)
        }

        spaceButton.setOnClickListener {
            currentInputConnection?.commitText(" ", 1)
        }

        view.findViewById<Button>(R.id.k_del)?.setOnClickListener {
            currentInputConnection?.deleteSurroundingText(1, 0)
        }

        view.findViewById<Button>(R.id.k_enter)?.setOnClickListener {
            currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        }

        refreshKeys()
        return view
    }

    private fun refreshKeys() {
        val lowerList = if (isBangla) probhatLower else englishLower
        val upperList = if (isBangla) probhatUpper else englishUpper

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

        spaceButton.text = if (isBangla) "প্রভাত" else "English"
        dariButton.text = if (isBangla) "।" else "."
    }
}
