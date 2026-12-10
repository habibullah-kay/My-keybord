package com.example.mykeyboard

import android.content.Context
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout

// কিবোর্ডের সারিগুলোর অদৃশ্য আবরণ
// কী-র ফাঁক, বাইরের কিনারা বা খালি জায়গায় চাপলেও সবচেয়ে কাছের কী-তে টাচ পৌঁছে দেয়
// দেখতে কিছুই বদলায় না, শুধু টাচের এলাকা বাড়ে
// কী-তে আঙুল পড়লে ভাইব্রেশন ও শব্দ চালায় (KeyFeedback.kt)
class KeyGrid(context: Context) : LinearLayout(context) {

    companion object {
        // যে ভিউ কী হিসেবে ধরা হবে তাতে এই ট্যাগ বসাতে হয়
        const val KEY_TAG = "kbd_key"
    }

    private class Active(val target: View, val downTime: Long)

    // কোন আঙুল (pointer) কোন কী-তে আছে
    private val active = HashMap<Int, Active>()

    private var keys: List<View> = emptyList()
    private val rects = HashMap<View, Rect>()

    // ---------- কী খোঁজা ----------

    private fun collect(v: View, out: MutableList<View>) {
        if (v is ViewGroup) {
            for (i in 0 until v.childCount) {
                val c = v.getChildAt(i)
                if (c.tag == KEY_TAG) {
                    if (c.visibility == VISIBLE) out.add(c)
                } else {
                    collect(c, out)
                }
            }
        }
    }

    // কী-র জায়গা এই আবরণের মাপে
    private fun rectOf(v: View): Rect {
        var l = v.left
        var t = v.top
        var p = v.parent
        while (p is View && p !== this) {
            val pv = p as View
            l += pv.left - pv.scrollX
            t += pv.top - pv.scrollY
            p = pv.parent
        }
        return Rect(l, t, l + v.width, t + v.height)
    }

    private fun rebuild() {
        val list = ArrayList<View>()
        collect(this, list)
        keys = list
        rects.clear()
        list.forEach { rects[it] = rectOf(it) }
    }

    // (x, y) বিন্দুর সবচেয়ে কাছের কী
    private fun nearest(x: Float, y: Float): View? {
        var best: View? = null
        var bestD = Float.MAX_VALUE
        for (k in keys) {
            val r = rects[k] ?: continue
            val dx = maxOf(r.left - x, 0f, x - r.right)
            val dy = maxOf(r.top - y, 0f, y - r.bottom)
            val d = dx * dx + dy * dy
            if (d < bestD) {
                bestD = d
                best = k
            }
        }
        return best
    }

    // ---------- টাচ পৌঁছানো ----------

    // একটা আঙুলের টাচ কী-র নিজের মাপে বদলে তাকে পাঠায়
    private fun send(a: Active, action: Int, ev: MotionEvent, index: Int) {
        val t = a.target
        val r = rects[t] ?: return
        val x = ev.getX(index)
        val y = ev.getY(index)

        var lx = x - r.left
        var ly = y - r.top

        // আঙুল এখনো এই কী-র এলাকায় (সবচেয়ে কাছের কী এটাই) থাকলে কী-র ভেতরেই ধরা হয়,
        // অন্য কী-র কাছে চলে গেলে বাইরে ধরা হয় (তখন আগের মতো বাতিল হয়)
        if (action == MotionEvent.ACTION_DOWN || nearest(x, y) === t) {
            lx = lx.coerceIn(0f, (r.width() - 1).coerceAtLeast(0).toFloat())
            ly = ly.coerceIn(0f, (r.height() - 1).coerceAtLeast(0).toFloat())
        }

        val e = MotionEvent.obtain(a.downTime, ev.eventTime, action, lx, ly, ev.metaState)
        t.dispatchTouchEvent(e)
        e.recycle()
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {

            MotionEvent.ACTION_DOWN,
            MotionEvent.ACTION_POINTER_DOWN -> {
                val idx = ev.actionIndex
                val id = ev.getPointerId(idx)
                rebuild()
                val t = nearest(ev.getX(idx), ev.getY(idx)) ?: return false
                val a = Active(t, ev.eventTime)
                active[id] = a

                // কী-তে আঙুল পড়লে ভাইব্রেশন ও শব্দ
                KeyFeedback.press(context)

                send(a, MotionEvent.ACTION_DOWN, ev, idx)
                return true
            }

            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until ev.pointerCount) {
                    val a = active[ev.getPointerId(i)] ?: continue
                    send(a, MotionEvent.ACTION_MOVE, ev, i)
                }
                return true
            }

            MotionEvent.ACTION_UP,
            MotionEvent.ACTION_POINTER_UP -> {
                val idx = ev.actionIndex
                val a = active.remove(ev.getPointerId(idx))
                if (a != null) send(a, MotionEvent.ACTION_UP, ev, idx)
                if (ev.actionMasked == MotionEvent.ACTION_UP) active.clear()
                return true
            }

            MotionEvent.ACTION_CANCEL -> {
                for (i in 0 until ev.pointerCount) {
                    val a = active[ev.getPointerId(i)] ?: continue
                    send(a, MotionEvent.ACTION_CANCEL, ev, i)
                }
                active.clear()
                return true
            }
        }
        return super.dispatchTouchEvent(ev)
    }
}
