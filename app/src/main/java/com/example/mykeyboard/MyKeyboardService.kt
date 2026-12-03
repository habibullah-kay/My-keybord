package com.example.mykeyboard

import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.widget.Button

class MyKeyboardService : InputMethodService() {

    private var isBangla = true
    private var isUpperCase = false
    private lateinit var letterButtons: List<Button>
    private lateinit var spaceButton: Button
    private lateinit var langButton: Button

    // প্রভাত লেআউট (স্বাভাবিক অবস্থা) — ২৬টি বাটন
    private val probhatLower = listOf(
        // Row 1: q w e r t y u i o p
        "দ", "ূ", "ে", "র", "ট", "এ", "ু", "ি", "ও", "প",
        // Row 2: a s d f g h j k l
        "া", "স", "ড", "ত", "গ", "হ", "জ", "ক", "ল",
        // Row 3: z x c v b n m
        "য", "ো", "চ", "খ", "ব", "ন", "ম"
    )

    // প্রভাত লেআউট (Shift চাপলে) — ২৬টি বাটন
    private val probhatUpper = listOf(
        // Row 1: Q W E R T Y U I O P
        "ধ", "ূ", "ৈ", "ড়", "ঠ", "ঐ", "ী", "ৃ", "ঔ", "ফ",
        // Row 2: A S D F G H J K L
        "অ", "ষ", "ঢ", "থ", "ঘ", "ঃ", "ঝ", "খ", "ং",
        // Row 3: Z X C V B N M
        "য়", "ৌ", "ছ", "্", "ভ", "ণ", "ঙ"
    )

    // ইংরেজি QWERTY লেআউট
    private val englishLower = listOf(
        "q", "w", "e", "r", "t", "y", "u", "i", "o", "p",
        "a", "s", "d", "f", "g", "h", "j", "k", "l",
        "z", "x", "c", "v", "b", "n", "m"
    )

    private val englishUpper = englishLower.map { it.uppercase() }

    override fun onCreateInputView(): View {
        val view = layoutInflater.inflate(R.layout.keyboard_my, null)

        val ids = listOf(
            R.id.k_q, R.id.k_w, R.id.k_e, R.id.k_r, R.id.k_t,
            R.id.k_y, R.id.k_u, R.id.k_i, R.id.k_o, R.id.k_p,
            R.id.k_a, R.id.k_s, R.id.k_d, R.id.k_f, R.id.k_g,
            R.id.k_h, R.id.k_j, R.id.k_k, R.id.k_l,
            R.id.k_z, R.id.k_x, R.id.k_c, R.id.k_v, R.id.k_b,
            R.id.k_n, R.id.k_m
        )

        letterButtons = ids.map { view.findViewById(it) }
        spaceButton = view.findViewById(R.id.k_space)
        langButton = view.findViewById(R.id.k_lang)

        for (btn in letterButtons) {
            btn.setOnClickListener {
                currentInputConnection?.commitText(btn.text.toString(), 1)
                if (isUpperCase) {
                    isUpperCase = false
                    refreshKeys()
                }
            }
        }

        view.findViewById<Button>(R.id.k_shift)?.setOnClickListener {
            isUpperCase = !isUpperCase
            refreshKeys()
        }

        langButton.setOnClickListener {
            isBangla = !isBangla
            isUpperCase = false
            refreshKeys()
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
        val keys = if (isBangla) {
            if (isUpperCase) probhatUpper else probhatLower
        } else {
            if (isUpperCase) englishUpper else englishLower
        }

        for (i in letterButtons.indices) {
            if (i < keys.size) {
                letterButtons[i].text = keys[i]
            }
        }

        spaceButton.text = if (isBangla) "বাংলা (প্রভাত)" else "English (QWERTY)"
    }
}
