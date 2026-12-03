package com.example.mykeyboard

import android.inputmethodservice.InputMethodService
import android.view.KeyEvent
import android.view.View
import android.widget.Button

class MyKeyboardService : InputMethodService() {

    private var isUpperCase = false
    private lateinit var letterButtons: List<Button>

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

        letterButtons = ids.map { view.findViewById<Button>(it) }

        for (btn in letterButtons) {
            btn.setOnClickListener {
                currentInputConnection?.commitText(btn.text.toString(), 1)
                if (isUpperCase) {
                    isUpperCase = false
                    refreshCase()
                }
            }
        }

        view.findViewById<Button>(R.id.k_shift)?.setOnClickListener {
            isUpperCase = !isUpperCase
            refreshCase()
        }

        view.findViewById<Button>(R.id.k_space)?.setOnClickListener {
            currentInputConnection?.commitText(" ", 1)
        }

        view.findViewById<Button>(R.id.k_del)?.setOnClickListener {
            currentInputConnection?.deleteSurroundingText(1, 0)
        }

        view.findViewById<Button>(R.id.k_enter)?.setOnClickListener {
            currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, KeyEvent.KEYCODE_ENTER))
            currentInputConnection?.sendKeyEvent(KeyEvent(KeyEvent.ACTION_UP, KeyEvent.KEYCODE_ENTER))
        }

        return view
    }

    private fun refreshCase() {
        for (btn in letterButtons) {
            val current = btn.text.toString()
            btn.text = if (isUpperCase) current.uppercase() else current.lowercase()
        }
    }
}
