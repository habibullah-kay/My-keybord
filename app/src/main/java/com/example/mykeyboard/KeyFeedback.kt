package com.example.mykeyboard

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

// কী চাপলে ভাইব্রেশন আর শব্দ (সেটিংস অ্যাপের মান অনুযায়ী)
object KeyFeedback {

    private var vibrator: Vibrator? = null
    private var audio: AudioManager? = null

    private fun vibratorOf(app: Context): Vibrator? {
        if (vibrator == null) {
            vibrator = try {
                if (Build.VERSION.SDK_INT >= 31) {
                    val vm = app.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                    vm?.defaultVibrator
                } else {
                    @Suppress("DEPRECATION")
                    app.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
                }
            } catch (_: Exception) {
                null
            }
        }
        return vibrator
    }

    private fun audioOf(app: Context): AudioManager? {
        if (audio == null) {
            audio = try {
                app.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
            } catch (_: Exception) {
                null
            }
        }
        return audio
    }

    // একটা কী চাপা হলে ডাকুন
    fun press(context: Context) {
        val app = context.applicationContext

        if (KeyboardSettings.vibrationOn) {
            try {
                val v = vibratorOf(app)
                val ms = KeyboardSettings.vibrationMs.toLong()
                if (v != null && v.hasVibrator()) {
                    if (Build.VERSION.SDK_INT >= 26) {
                        v.vibrate(
                            VibrationEffect.createOneShot(ms, VibrationEffect.DEFAULT_AMPLITUDE)
                        )
                    } else {
                        @Suppress("DEPRECATION")
                        v.vibrate(ms)
                    }
                }
            } catch (_: Exception) {
            }
        }

        // শব্দ বাজে ফোনের "টাচ সাউন্ড" চালু থাকলে (ফোনের সেটিংসের Sound-এ আছে)
        if (KeyboardSettings.soundOn) {
            try {
                audioOf(app)?.playSoundEffect(AudioManager.FX_KEYPRESS_STANDARD)
            } catch (_: Exception) {
            }
        }
    }
}
