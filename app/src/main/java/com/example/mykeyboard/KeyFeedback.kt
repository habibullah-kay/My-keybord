package com.example.mykeyboard

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

// কী চাপলে ভাইব্রেশন আর শব্দ (সেটিংস অ্যাপের মান অনুযায়ী)
object KeyFeedback {

    private var vibrator: Vibrator? = null

    // ---------- শব্দ ----------
    private var pool: SoundPool? = null
    private var soundId = 0
    private var loaded = false
    private var preparing = false

    // কী-র ক্লিকের শব্দ নিজে বানিয়ে ফোনের ক্যাশে রাখে (কোনো আলাদা ফাইল লাগে না)
    private fun makeClickWav(file: File) {
        val sampleRate = 22050
        val n = (sampleRate * 0.03).toInt()          // ৩০ মিলিসেকেন্ডের ছোট ক্লিক
        val pcm = ByteArray(n * 2)
        var seed = 12345
        for (i in 0 until n) {
            val t = i / sampleRate.toDouble()
            val env = Math.exp(-t * 170.0)           // দ্রুত মিলিয়ে যায়
            seed = seed * 1103515245 + 12345
            val noise = ((seed shr 16) and 0x7FFF) / 16384.0 - 1.0
            val tone = Math.sin(2.0 * Math.PI * 2200.0 * t)
            val v = (tone * 0.7 + noise * 0.3) * env * 0.8
            val s = (v * 32767).toInt().coerceIn(-32768, 32767)
            pcm[2 * i] = (s and 0xFF).toByte()
            pcm[2 * i + 1] = ((s shr 8) and 0xFF).toByte()
        }

        val dataLen = pcm.size
        val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
        h.put("RIFF".toByteArray())
        h.putInt(36 + dataLen)
        h.put("WAVE".toByteArray())
        h.put("fmt ".toByteArray())
        h.putInt(16)
        h.putShort(1)                    // PCM
        h.putShort(1)                    // মনো
        h.putInt(sampleRate)
        h.putInt(sampleRate * 2)
        h.putShort(2)
        h.putShort(16)
        h.put("data".toByteArray())
        h.putInt(dataLen)

        file.outputStream().use {
            it.write(h.array())
            it.write(pcm)
        }
    }

    private fun prepareSound(app: Context) {
        if (pool != null || preparing) return
        preparing = true
        try {
            val file = File(app.cacheDir, "key_click.wav")
            if (!file.exists() || file.length() < 100) makeClickWav(file)

            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val sp = SoundPool.Builder()
                .setMaxStreams(4)
                .setAudioAttributes(attrs)
                .build()
            sp.setOnLoadCompleteListener { _, id, status ->
                if (status == 0 && id == soundId) loaded = true
            }
            soundId = sp.load(file.absolutePath, 1)
            pool = sp
        } catch (_: Exception) {
            pool = null
        } finally {
            preparing = false
        }
    }

    // ---------- ভাইব্রেশন ----------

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

        if (KeyboardSettings.soundOn) {
            try {
                prepareSound(app)
                val sp = pool
                if (sp != null && loaded) {
                    sp.play(soundId, 1f, 1f, 1, 0, 1f)
                }
            } catch (_: Exception) {
            }
        }
    }
}
