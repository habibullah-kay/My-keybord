package com.example.mykeyboard

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {

    companion object {
        const val PREFS_NAME = "keyboard_prefs"
        const val KEY_BACKSPACE_DELAY = "backspace_long_press_delay"
        const val DEFAULT_DELAY = 350
        const val MIN_DELAY = 150
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        findViewById<Button>(R.id.btnEnableKeyboard).setOnClickListener {
            startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
        }

        findViewById<Button>(R.id.btnSelectKeyboard).setOnClickListener {
            val imm = getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
            imm.showInputMethodPicker()
        }

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val savedDelay = prefs.getInt(KEY_BACKSPACE_DELAY, DEFAULT_DELAY)
            .coerceIn(MIN_DELAY, MIN_DELAY + 650)

        val tvLabel = findViewById<TextView>(R.id.tvBackspaceDelayLabel)
        val seekBar = findViewById<SeekBar>(R.id.seekBackspaceDelay)

        tvLabel.text = "ব্যাকস্পেস চেপে ধরে রাখার সময়: $savedDelay ms"
        seekBar.progress = savedDelay - MIN_DELAY

        seekBar.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                val delayMs = MIN_DELAY + progress
                tvLabel.text = "ব্যাকস্পেস চেপে ধরে রাখার সময়: $delayMs ms"
                prefs.edit().putInt(KEY_BACKSPACE_DELAY, delayMs).apply()
            }

            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        })
    }
}
