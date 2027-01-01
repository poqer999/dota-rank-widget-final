package com.max.dotawidget

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.util.AttributeSet
import android.view.View
import kotlin.math.max

data class MatchPoint(
    val value: Float,
    val won: Boolean,
    val label: String = ""
)

class StatsChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    enum class ChartType {
        LINE, BAR
    }

    private var chartType = ChartType.LINE
    private var dataPoints: List<MatchPoint> = emptyList()

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#1F2933")
        strokeWidth = 1f
        style = Paint.Style.STROKE
    }

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2C936A")
        strokeWidth = 2.5f * resources.displayMetrics.density
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val winDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#2C936A")
        style = Paint.Style.FILL
    }

    private val loseDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#C94A4A")
        style = Paint.Style.FILL
    }

    private val barWinPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF2C936A")
        style = Paint.Style.FILL
    }

    private val barLosePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FFC94A4A")
        style = Paint.Style.FILL
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#FF8A94A6")
        textSize = 10f * resources.displayMetrics.density
    }

    private val linePath = Path()
    private val fillPath = Path()

    fun setData(points: List<MatchPoint>, type: ChartType) {
        this.dataPoints = points
        this.chartType = type
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        updateGradient(h.toFloat())
    }

    private fun updateGradient(height: Float) {
        if (height > 0f) {
            fillPaint.shader = LinearGradient(
                0f, 0f, 0f, height,
                Color.parseColor("#402C936A"),
                Color.parseColor("#002C936A"),
                Shader.TileMode.CLAMP
            )
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (dataPoints.isEmpty()) {
            val text = "Нет данных для отображения"
            val x = (width - textPaint.measureText(text)) / 2f
            val y = height / 2f
            canvas.drawText(text, x, y, textPaint)
            return
        }

        val paddingLeft = 45f * resources.displayMetrics.density
        val paddingRight = 16f * resources.displayMetrics.density
        val paddingTop = 16f * resources.displayMetrics.density
        val paddingBottom = 24f * resources.displayMetrics.density

        val chartWidth = width - paddingLeft - paddingRight
        val chartHeight = height - paddingTop - paddingBottom

        if (chartWidth <= 0 || chartHeight <= 0) return

        val values = dataPoints.map { it.value }
        val rawMin = values.minOrNull() ?: 0f
        val rawMax = values.maxOrNull() ?: 1f
        val minVal = if (rawMin == rawMax) 0f else rawMin * 0.9f
        val maxVal = if (rawMin == rawMax) rawMax + 1f else rawMax * 1.05f
        val valRange = max(maxVal - minVal, 1f)

        // Draw grid lines (3 horizontal lines)
        for (i in 0..2) {
            val y = paddingTop + (chartHeight / 2f) * i
            canvas.drawLine(paddingLeft, y, width - paddingRight, y, gridPaint)
            val gridVal = maxVal - (i / 2f) * valRange
            canvas.drawText(String.format("%.0f", gridVal), 4f, y + 4f, textPaint)
        }

        if (chartType == ChartType.LINE) {
            linePath.reset()
            fillPath.reset()

            val stepX = if (dataPoints.size > 1) chartWidth / (dataPoints.size - 1) else chartWidth

            val firstX = paddingLeft
            val firstY = paddingTop + chartHeight - ((dataPoints[0].value - minVal) / valRange) * chartHeight

            linePath.moveTo(firstX, firstY)
            fillPath.moveTo(firstX, paddingTop + chartHeight)
            fillPath.lineTo(firstX, firstY)

            for (i in 1 until dataPoints.size) {
                val x = paddingLeft + i * stepX
                val y = paddingTop + chartHeight - ((dataPoints[i].value - minVal) / valRange) * chartHeight
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }

            val lastX = paddingLeft + (dataPoints.size - 1) * stepX
            fillPath.lineTo(lastX, paddingTop + chartHeight)
            fillPath.close()

            canvas.drawPath(fillPath, fillPaint)
            canvas.drawPath(linePath, linePaint)

            for (i in dataPoints.indices) {
                val x = paddingLeft + i * stepX
                val y = paddingTop + chartHeight - ((dataPoints[i].value - minVal) / valRange) * chartHeight
                val dotPaint = if (dataPoints[i].won) winDotPaint else loseDotPaint
                canvas.drawCircle(x, y, 4f * resources.displayMetrics.density, dotPaint)
            }

        } else {
            val n = dataPoints.size
            if (n == 0) return
            val totalBarSpace = chartWidth / n
            val barWidth = max(4f, totalBarSpace * 0.65f)
            val cornerRadius = 3f * resources.displayMetrics.density

            for (i in dataPoints.indices) {
                val x = paddingLeft + i * totalBarSpace + (totalBarSpace - barWidth) / 2f
                val barH = ((dataPoints[i].value - minVal) / valRange) * chartHeight
                val top = paddingTop + chartHeight - barH
                val bottom = paddingTop + chartHeight
                val left = x
                val right = x + barWidth

                val paint = if (dataPoints[i].won) barWinPaint else barLosePaint
                canvas.drawRoundRect(left, top, right, bottom, cornerRadius, cornerRadius, paint)
            }
        }
    }
}
