package com.example.mykeyboard

import android.graphics.Canvas
import android.graphics.ColorFilter
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PixelFormat
import android.graphics.drawable.Drawable

// আইকনের নম্বর
object IconKind {
    const val SHIFT = 0           // শিফট (ফাঁকা)
    const val SHIFT_FILLED = 1    // শিফট (ভরাট)
    const val BACKSPACE = 2       // ব্যাকস্পেস
    const val ENTER = 3           // এন্টার
    const val SEARCH = 4          // সার্চ
}

// কোডে আঁকা আইকন (ছবির ফাইল লাগে না)
class IconDrawable(private val kind: Int, private val color: Int) : Drawable() {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
        strokeWidth = 2f
    }

    override fun draw(canvas: Canvas) {
        val b = bounds
        val s = minOf(b.width(), b.height()) / 24f
        canvas.save()
        canvas.translate(
            b.left + (b.width() - 24f * s) / 2f,
            b.top + (b.height() - 24f * s) / 2f
        )
        canvas.scale(s, s)
        paint.color = color
        paint.strokeWidth = 2f
        val p = Path()
        when (kind) {
            IconKind.SHIFT, IconKind.SHIFT_FILLED -> {
                p.moveTo(12f, 4f)
                p.lineTo(4f, 13f)
                p.lineTo(9f, 13f)
                p.lineTo(9f, 20f)
                p.lineTo(15f, 20f)
                p.lineTo(15f, 13f)
                p.lineTo(20f, 13f)
                p.close()
                paint.style = if (kind == IconKind.SHIFT_FILLED) {
                    Paint.Style.FILL_AND_STROKE
                } else {
                    Paint.Style.STROKE
                }
                canvas.drawPath(p, paint)
            }
            IconKind.BACKSPACE -> {
                p.moveTo(9f, 5f)
                p.lineTo(20f, 5f)
                p.lineTo(20f, 19f)
                p.lineTo(9f, 19f)
                p.lineTo(3f, 12f)
                p.close()
                paint.style = Paint.Style.STROKE
                canvas.drawPath(p, paint)
                canvas.drawLine(11.5f, 9.5f, 16.5f, 14.5f, paint)
                canvas.drawLine(16.5f, 9.5f, 11.5f, 14.5f, paint)
            }
            IconKind.ENTER -> {
                p.moveTo(19f, 5f)
                p.lineTo(19f, 13f)
                p.lineTo(6f, 13f)
                p.moveTo(10f, 9f)
                p.lineTo(6f, 13f)
                p.lineTo(10f, 17f)
                paint.style = Paint.Style.STROKE
                canvas.drawPath(p, paint)
            }
            IconKind.SEARCH -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 2.3f
                canvas.drawCircle(10.5f, 10.5f, 6.5f, paint)
                canvas.drawLine(15.5f, 15.5f, 21f, 21f, paint)
            }
        }
        canvas.restore()
    }

    override fun setAlpha(alpha: Int) {
        paint.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        paint.colorFilter = colorFilter
    }

    @Deprecated("Deprecated in Java")
    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
