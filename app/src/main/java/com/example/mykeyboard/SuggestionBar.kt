package com.example.mykeyboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.RectF
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout

class SuggestionBar(
    private val context: Context,
    private val onKey: (Int) -> Unit
) {

    companion object {
        const val LOGO = 0
        const val EMOJI = 1
        const val CLIPBOARD = 2
        const val CURSOR = 3
        const val NUMBERS = 4
        const val SCAN = 5
        const val TRANSLATE = 6
        const val GRID = 7
        const val MIC = 8
    }

    // =====================================================
    //  মাপ (এখানের সংখ্যা বদলে ঠিক করুন), রং আসে থিম থেকে
    // =====================================================
    private val barHeightDp = 48      // বারের উচ্চতা
    private val iconSizeDp = 26       // আইকনের সাইজ
    private val micCircleDp = 40      // মাইকের বৃত্ত
    private val sidePadDp = 4         // দুপাশের জায়গা
    // =====================================================

    private val T get() = KeyboardThemes.current

    private val icons = HashMap<Int, ImageView>()

    private fun dp(v: Int) = (context.resources.displayMetrics.density * v + 0.5f).toInt()

    // আইকনের রং: মাইক আলাদা, বাকিগুলো সাধারণ বা সক্রিয়
    private fun colorFor(kind: Int, active: Boolean): Int = when {
        kind == MIC -> T.micIcon
        active -> T.barActive
        else -> T.barIcon
    }

    private class BarIcon(private val kind: Int, private val dark: Int) : Drawable() {

        override fun draw(canvas: Canvas) {
            val b = bounds
            val s = minOf(b.width(), b.height()) / 24f
            canvas.save()
            canvas.translate(
                b.left + (b.width() - 24f * s) / 2f,
                b.top + (b.height() - 24f * s) / 2f
            )
            canvas.scale(s, s)

            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = dark
                style = Paint.Style.FILL
            }
            val white = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.FILL
            }
            val lineW = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.STROKE
                strokeWidth = 2f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val lineD = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = dark
                style = Paint.Style.STROKE
                strokeWidth = 2f
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            val text = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textAlign = Paint.Align.CENTER
                isFakeBoldText = true
            }

            fun badge() {
                canvas.drawRoundRect(RectF(1f, 2f, 23f, 22f), 4f, 4f, fill)
            }

            when (kind) {
                LOGO -> {
                    canvas.drawCircle(12f, 12f, 11f, fill)
                    text.textSize = 10f
                    canvas.drawText("প্র", 12f, 15.5f, text)
                }
                EMOJI -> {
                    canvas.drawCircle(12f, 12f, 11f, fill)
                    canvas.drawCircle(8.5f, 10f, 1.6f, white)
                    canvas.drawCircle(15.5f, 10f, 1.6f, white)
                    canvas.drawArc(RectF(6.5f, 8.5f, 17.5f, 18.5f), 20f, 140f, false, lineW)
                }
                CLIPBOARD -> {
                    canvas.drawRoundRect(RectF(4f, 4f, 20f, 22f), 3f, 3f, fill)
                    canvas.drawRoundRect(RectF(8f, 1.5f, 16f, 6.5f), 2f, 2f, fill)
                    canvas.drawLine(8f, 12f, 16f, 12f, lineW)
                    canvas.drawLine(8f, 16.5f, 13f, 16.5f, lineW)
                }
                CURSOR -> {
                    badge()
                    // মাঝে I-কার্সর
                    canvas.drawLine(12f, 6.5f, 12f, 17.5f, lineW)
                    canvas.drawLine(10f, 6.5f, 14f, 6.5f, lineW)
                    canvas.drawLine(10f, 17.5f, 14f, 17.5f, lineW)
                    // বাম তীর
                    canvas.drawLine(8f, 9.5f, 5.5f, 12f, lineW)
                    canvas.drawLine(5.5f, 12f, 8f, 14.5f, lineW)
                    // ডান তীর
                    canvas.drawLine(16f, 9.5f, 18.5f, 12f, lineW)
                    canvas.drawLine(18.5f, 12f, 16f, 14.5f, lineW)
                }
                NUMBERS -> {
                    badge()
                    text.textSize = 8.5f
                    canvas.drawText("123", 12f, 15.2f, text)
                }
                SCAN -> {
                    badge()
                    // বারকোডের দাগ (ছোট-বড় চওড়া)
                    canvas.drawRect(RectF(5.5f, 6.5f, 7f, 17.5f), white)
                    canvas.drawRect(RectF(8.3f, 6.5f, 9f, 17.5f), white)
                    canvas.drawRect(RectF(10.3f, 6.5f, 12.3f, 17.5f), white)
                    canvas.drawRect(RectF(13.6f, 6.5f, 14.3f, 17.5f), white)
                    canvas.drawRect(RectF(15.6f, 6.5f, 17f, 17.5f), white)
                    canvas.drawRect(RectF(18.3f, 6.5f, 18.8f, 17.5f), white)
                }
                TRANSLATE -> {
                    badge()
                    text.textSize = 9.5f
                    canvas.drawText("অA", 12f, 15.3f, text)
                }
                GRID -> {
                    canvas.drawRoundRect(RectF(3f, 3f, 10.5f, 10.5f), 2f, 2f, fill)
                    canvas.drawRoundRect(RectF(13.5f, 3f, 21f, 10.5f), 2f, 2f, fill)
                    canvas.drawRoundRect(RectF(3f, 13.5f, 10.5f, 21f), 2f, 2f, fill)
                    canvas.drawRoundRect(RectF(13.5f, 13.5f, 21f, 21f), 2f, 2f, fill)
                }
                MIC -> {
                    canvas.drawRoundRect(RectF(9f, 2.5f, 15f, 13.5f), 3f, 3f, fill)
                    canvas.drawArc(RectF(6f, 6.5f, 18f, 18f), 0f, 180f, false, lineD)
                    canvas.drawLine(12f, 18f, 12f, 21.5f, lineD)
                    canvas.drawLine(9f, 21.5f, 15f, 21.5f, lineD)
                }
            }
            canvas.restore()
        }

        override fun setAlpha(alpha: Int) {}

        override fun setColorFilter(colorFilter: ColorFilter?) {}

        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
    }

    // একটা আইকনের ঘর
    private fun item(kind: Int): View {
        val icon = ImageView(context).apply {
            setImageDrawable(BarIcon(kind, colorFor(kind, false)))
            layoutParams = FrameLayout.LayoutParams(
                dp(iconSizeDp), dp(iconSizeDp), Gravity.CENTER
            )
        }
        icons[kind] = icon

        val cell = FrameLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            isClickable = true
            setOnClickListener { onKey(kind) }
        }

        if (kind == MIC) {
            val circle = FrameLayout(context).apply {
                layoutParams = FrameLayout.LayoutParams(
                    dp(micCircleDp), dp(micCircleDp), Gravity.CENTER
                )
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(T.micCircle)
                }
            }
            circle.addView(icon)
            cell.addView(circle)
        } else {
            cell.addView(icon)
        }
        return cell
    }

    // কোনো আইকনকে সক্রিয় (সবুজ) বা সাধারণ করে
    fun setActive(kind: Int, on: Boolean) {
        icons[kind]?.setImageDrawable(BarIcon(kind, colorFor(kind, on)))
    }

    // বারটা বানিয়ে ফেরত দেয়
    fun build(): View {
        icons.clear()
        return LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(T.barBg)
            setPadding(dp(sidePadDp), 0, dp(sidePadDp), 0)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(barHeightDp)
            )
            for (kind in LOGO..MIC) addView(item(kind))
        }
    }
}
