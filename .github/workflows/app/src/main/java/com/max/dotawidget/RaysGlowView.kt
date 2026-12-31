package com.max.dotawidget

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import android.view.animation.LinearInterpolator
import java.util.Random
import kotlin.math.cos
import kotlin.math.sin

class RaysGlowView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private class Ray(
        var centerAngle: Float,
        var sweepAngle: Float,
        var isBright: Boolean,
        var baseAlpha: Float,
        var phaseOffset: Float
    )

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rays = mutableListOf<Ray>()
    private val random = Random(42)
    private var animator: ValueAnimator? = null
    private var animProgress = 0f
    private var isRunning = false

    init {
        val count = 15
        val angleStep = 360f / count
        for (i in 0 until count) {
            val centerAngle = i * angleStep + (random.nextFloat() * 10f - 5f)
            val sweepAngle = 6f + random.nextFloat() * 14f
            val isBright = random.nextFloat() < 0.35f
            val baseAlpha = if (isBright) 0.6f + random.nextFloat() * 0.3f else 0.3f + random.nextFloat() * 0.3f
            val phaseOffset = random.nextFloat() * Math.PI.toFloat() * 2f
            rays.add(Ray(centerAngle, sweepAngle, isBright, baseAlpha, phaseOffset))
        }
    }

    fun startRaysAnimation() {
        if (isRunning) return
        isRunning = true
        if (animator == null) {
            animator = ValueAnimator.ofFloat(0f, 1f).apply {
                duration = 4000L
                repeatMode = ValueAnimator.REVERSE
                repeatCount = ValueAnimator.INFINITE
                interpolator = LinearInterpolator()
                addUpdateListener { anim ->
                    animProgress = anim.animatedValue as Float
                    invalidate()
                }
            }
        }
        animator?.start()
        invalidate()
    }

    fun stopRaysAnimation() {
        isRunning = false
        animator?.cancel()
        invalidate()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        if (visibility == View.VISIBLE) {
            startRaysAnimation()
        }
    }

    override fun onDetachedFromWindow() {
        stopRaysAnimation()
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val cx = w / 2f
        val cy = h / 2f
        val maxRadius = kotlin.math.hypot(w, h) * 0.7f

        for (i in rays.indices) {
            val ray = rays[i]
            val pulse = kotlin.math.sin(animProgress * Math.PI.toFloat() * 2f + ray.phaseOffset).toFloat()
            val currentAlpha = (ray.baseAlpha * (0.75f + 0.25f * pulse)).coerceIn(0f, 1f)

            val innerColor = if (ray.isBright) {
                argbWithAlpha(Color.parseColor("#E8FFF5"), currentAlpha * 0.85f)
            } else {
                argbWithAlpha(Color.parseColor("#2C936A"), currentAlpha * 0.7f)
            }
            val outerColor = argbWithAlpha(Color.parseColor("#2C936A"), 0f)

            val shader = RadialGradient(
                cx, cy, maxRadius,
                intArrayOf(innerColor, outerColor),
                floatArrayOf(0.15f, 1.0f),
                Shader.TileMode.CLAMP
            )
            paint.shader = shader

            val path = Path()
            path.moveTo(cx, cy)
            val halfSweep = ray.sweepAngle / 2f
            val startRad = Math.toRadians((ray.centerAngle - halfSweep).toDouble())
            val endRad = Math.toRadians((ray.centerAngle + halfSweep).toDouble())

            val x1 = cx + maxRadius * cos(startRad).toFloat()
            val y1 = cy + maxRadius * sin(startRad).toFloat()
            val x2 = cx + maxRadius * cos(endRad).toFloat()
            val y2 = cy + maxRadius * sin(endRad).toFloat()

            path.lineTo(x1, y1)
            path.arcTo(cx - maxRadius, cy - maxRadius, cx + maxRadius, cy + maxRadius, ray.centerAngle - halfSweep, ray.sweepAngle, false)
            path.lineTo(cx, cy)
            path.close()

            canvas.drawPath(path, paint)
        }

        if (isRunning) {
            postInvalidateOnAnimation()
        }
    }

    private fun argbWithAlpha(color: Int, alphaRatio: Float): Int {
        val a = (Color.alpha(color) * alphaRatio).toInt().coerceIn(0, 255)
        val r = Color.red(color)
        val g = Color.green(color)
        val b = Color.blue(color)
        return Color.argb(a, r, g, b)
    }
}
