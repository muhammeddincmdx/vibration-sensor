package com.mdstudio.vibrationsensorapp

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import androidx.core.content.ContextCompat
import kotlin.math.max

class VibrationChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val density = resources.displayMetrics.density

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.chart_grid)
        strokeWidth = density
        style = Paint.Style.STROKE
    }

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.accent)
        strokeWidth = density * 3
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.chart_fill)
        style = Paint.Style.FILL
    }

    private val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.text_secondary)
        textSize = TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11f, resources.displayMetrics)
        textAlign = Paint.Align.CENTER
    }

    private val values = mutableListOf<Float>()
    private val timeLabels = mutableListOf<String>()

    fun setValues(newValues: List<Float>) {
        values.clear()
        values.addAll(newValues)
        invalidate()
    }

    fun setTimeLabels(labels: List<String>) {
        timeLabels.clear()
        timeLabels.addAll(labels)
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val left = paddingLeft.toFloat()
        val top = paddingTop.toFloat()
        val right = width - paddingRight.toFloat()
        val bottom = height - paddingBottom.toFloat()
        val labelArea = if (timeLabels.isEmpty()) 0f else labelPaint.textSize + (12f * density)
        val chartBottom = bottom - labelArea
        val chartWidth = right - left
        val chartHeight = chartBottom - top

        if (chartWidth <= 0f || chartHeight <= 0f) return

        drawGrid(canvas, left, top, right, chartBottom)
        drawLabels(canvas, left, right, bottom)

        if (values.isEmpty()) return

        val maxValue = max(values.maxOrNull() ?: 1f, 1f)
        val stepX = if (values.size == 1) 0f else chartWidth / (values.size - 1)
        val linePath = Path()
        val fillPath = Path()

        values.forEachIndexed { index, value ->
            val x = left + (stepX * index)
            val ratio = (value / maxValue).coerceIn(0f, 1f)
            val y = chartBottom - (ratio * chartHeight)

            if (index == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, chartBottom)
                fillPath.lineTo(x, y)
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
        }

        fillPath.lineTo(left + (stepX * (values.size - 1)), chartBottom)
        fillPath.close()

        canvas.drawPath(fillPath, fillPaint)
        canvas.drawPath(linePath, linePaint)
    }

    private fun drawGrid(canvas: Canvas, left: Float, top: Float, right: Float, bottom: Float) {
        val rows = 4
        repeat(rows + 1) { index ->
            val y = top + ((bottom - top) / rows) * index
            canvas.drawLine(left, y, right, y, gridPaint)
        }
    }

    private fun drawLabels(canvas: Canvas, left: Float, right: Float, bottom: Float) {
        if (timeLabels.isEmpty()) return
        val usableWidth = right - left
        val baseY = bottom - 4f * density

        timeLabels.forEachIndexed { index, label ->
            val ratio = if (timeLabels.size == 1) 0f else index.toFloat() / (timeLabels.size - 1)
            val x = left + (usableWidth * ratio)
            canvas.drawText(label, x, baseY, labelPaint)
        }
    }
}
