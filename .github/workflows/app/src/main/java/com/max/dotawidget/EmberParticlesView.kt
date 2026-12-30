package com.max.dotawidget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.util.AttributeSet
import android.view.View
import java.util.Random

class EmberParticlesView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private class Particle(
        var x: Float,
        var y: Float,
        var speedX: Float,
        var speedY: Float,
        var radius: Float,
        var alpha: Float,
        var maxAlpha: Float,
        var color: Int,
        var isEmber: Boolean,
        var angle: Float,
        var oscSpeed: Float
    )

    private val particles = mutableListOf<Particle>()
    private val random = Random()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private var isAnimating = false

    private val colors = intArrayOf(
        Color.parseColor("#E54D35"),
        Color.parseColor("#FF7A3D"),
        Color.parseColor("#6E7685")
    )

    private fun initParticles(w: Int, h: Int) {
        if (w <= 0 || h <= 0) return
        particles.clear()
        for (i in 0 until 32) {
            particles.add(createParticle(w, h, random.nextFloat() * h))
        }
    }

    private fun createParticle(w: Int, h: Int, startY: Float): Particle {
        val px = random.nextFloat() * (w * 0.45f)
        val py = if (startY >= 0f) startY else random.nextFloat() * (h * 0.35f)
        val speedX = 0.4f + random.nextFloat() * 1.2f
        val speedY = 0.7f + random.nextFloat() * 1.8f
        val radiusDp = 1.5f + random.nextFloat() * 2.5f
        val density = resources.displayMetrics.density
        val radius = radiusDp * density
        val maxAlpha = 0.3f + random.nextFloat() * 0.6f
        val color = colors[random.nextInt(colors.size)]
        val isEmber = (color != Color.parseColor("#6E7685") && random.nextFloat() < 0.4f)
        val angle = random.nextFloat() * Math.PI.toFloat() * 2f
        val oscSpeed = 0.02f + random.nextFloat() * 0.04f

        return Particle(px, py, speedX, speedY, radius, maxAlpha, maxAlpha, color, isEmber, angle, oscSpeed)
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        initParticles(w, h)
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        isAnimating = true
        invalidate()
    }

    override fun onDetachedFromWindow() {
        isAnimating = false
        super.onDetachedFromWindow()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        for (p in particles) {
            p.angle += p.oscSpeed
            val sineOffset = kotlin.math.sin(p.angle.toDouble()).toFloat() * 1.2f
            p.x += p.speedX + sineOffset
            p.y += p.speedY

            val progressY = p.y / h
            if (progressY > 0.8f) {
                p.alpha = p.maxAlpha * (1.0f - (progressY - 0.8f) / 0.2f)
            } else {
                p.alpha = p.maxAlpha
            }

            if (p.y > h + 20f || p.x > w + 20f || p.alpha <= 0f) {
                val fresh = createParticle(width, height, -10f)
                p.x = fresh.x
                p.y = fresh.y
                p.speedX = fresh.speedX
                p.speedY = fresh.speedY
                p.radius = fresh.radius
                p.maxAlpha = fresh.maxAlpha
                p.alpha = fresh.maxAlpha
                p.color = fresh.color
                p.isEmber = fresh.isEmber
                p.angle = fresh.angle
                p.oscSpeed = fresh.oscSpeed
            }

            if (p.isEmber) {
                paint.color = p.color
                paint.alpha = (p.alpha * 60).toInt()
                canvas.drawCircle(p.x, p.y, p.radius * 2.5f, paint)
            }

            paint.color = p.color
            paint.alpha = (p.alpha * 255).toInt()
            canvas.drawCircle(p.x, p.y, p.radius, paint)
        }

        if (isAnimating) {
            postInvalidateOnAnimation()
        }
    }
}
