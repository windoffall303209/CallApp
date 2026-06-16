package com.example.touchapplauncher

import android.content.Context
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.roundToInt

class RailsGapDecoration(
    context: Context
) : RecyclerView.ItemDecoration() {

    private val railDrawable: Drawable =
        requireNotNull(ContextCompat.getDrawable(context, R.drawable.icon_cables))

    private val railWidth: Int = context.dp(28)

    private val sideMetalSize: Int = context.dp(64)

    private val railCenterAdjust: Int = context.dp(0)

    private val railConnectOverlap: Int = context.dp(6)

    override fun onDraw(canvas: Canvas, parent: RecyclerView, state: RecyclerView.State) {
        super.onDraw(canvas, parent, state)

        if (parent.childCount == 0) return

        val halfRail = railWidth / 2

        // Tâm rail trùng với tâm cục metal trái/phải
        val leftCenterX = sideMetalSize / 2 + railCenterAdjust
        val rightCenterX = parent.width - sideMetalSize / 2 - railCenterAdjust

        val leftRailLeft = leftCenterX - halfRail
        val leftRailRight = leftCenterX + halfRail

        val rightRailLeft = rightCenterX - halfRail
        val rightRailRight = rightCenterX + halfRail

        fun drawRailSegment(top: Int, bottom: Int) {
            if (bottom <= top) return

            railDrawable.setBounds(leftRailLeft, top, leftRailRight, bottom)
            railDrawable.draw(canvas)

            railDrawable.setBounds(rightRailLeft, top, rightRailRight, bottom)
            railDrawable.draw(canvas)
        }

        var previousMetalBottom: Int? = null

        for (i in 0 until parent.childCount) {
            val child = parent.getChildAt(i)

            val childTop = child.top
            val childHeight = child.height

            // Metal nằm giữa itemRoot theo chiều dọc
            val metalTop = childTop + (childHeight - sideMetalSize) / 2
            val metalBottom = metalTop + sideMetalSize

            if (previousMetalBottom == null) {
                // Rail từ đầu RecyclerView tới metal đầu tiên, chui nhẹ vào metal
                drawRailSegment(
                    top = 0,
                    bottom = metalTop + railConnectOverlap
                )
            } else {
                // Rail nối giữa 2 metal, chui nhẹ vào cả metal trên và metal dưới
                // Vì rail được vẽ dưới item nên phần chui vào sẽ bị metal che,
                // nhìn như nối liền, không hở khe.
                drawRailSegment(
                    top = previousMetalBottom!! - railConnectOverlap,
                    bottom = metalTop + railConnectOverlap
                )
            }

            previousMetalBottom = metalBottom
        }

        // Rail từ metal cuối tới cuối RecyclerView, chui nhẹ vào metal cuối
        previousMetalBottom?.let { lastBottom ->
            drawRailSegment(
                top = lastBottom - railConnectOverlap,
                bottom = parent.height
            )
        }
    }

    private fun Context.dp(value: Int): Int {
        return (value * resources.displayMetrics.density).roundToInt()
    }
}
