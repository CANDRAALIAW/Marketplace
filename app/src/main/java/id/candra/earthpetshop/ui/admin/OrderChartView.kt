package id.candra.earthpetshop.ui.admin

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View
import id.candra.earthpetshop.R
import id.candra.earthpetshop.data.model.RevenuePoint

class OrderChartView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    private var dataPoints: List<RevenuePoint> = emptyList()

    private val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 6f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val gridPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 2f
        color = Color.parseColor("#E0E0E0")
        pathEffect = DashPathEffect(floatArrayOf(10f, 10f), 0f)
    }

    private val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = 28f
        color = Color.parseColor("#757575")
    }

    private val dotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    private val primaryColor = context.getColor(R.color.primary)

    init {
        linePaint.color = primaryColor
        dotPaint.color = primaryColor
    }

    fun setData(points: List<RevenuePoint>) {
        this.dataPoints = points
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (dataPoints.isEmpty()) {
            textPaint.textAlign = Paint.Align.CENTER
            canvas.drawText("Tidak ada data", width / 2f, height / 2f, textPaint)
            return
        }

        val paddingLeft = 140f
        val paddingRight = 40f
        val paddingTop = 40f
        val paddingBottom = 85f

        val chartWidth = width - paddingLeft - paddingRight
        val chartHeight = height - paddingTop - paddingBottom

        val maxVal = dataPoints.maxOf { it.total }.coerceAtLeast(10000.0)
        val maxRounded = Math.ceil(maxVal / 10000.0) * 10000.0

        // Draw 3 horizontal grid lines (0%, 50%, 100% of max)
        for (i in 0..2) {
            val ratio = i / 2f
            val y = paddingTop + chartHeight * (1f - ratio)
            canvas.drawLine(paddingLeft, y, width - paddingRight, y, gridPaint)

            // Draw Y-axis label
            val valText = formatAbbreviated(maxRounded * ratio)
            textPaint.textAlign = Paint.Align.RIGHT
            canvas.drawText(valText, paddingLeft - 16f, y + 10f, textPaint)
        }

        val stepX = if (dataPoints.size > 1) chartWidth / (dataPoints.size - 1) else chartWidth

        val linePath = Path()
        val fillPath = Path()

        var firstPoint = true
        var startX = paddingLeft
        var lastX = paddingLeft

        for (i in dataPoints.indices) {
            val pt = dataPoints[i]
            val x = paddingLeft + i * stepX
            val ratioY = if (maxRounded > 0) (pt.total / maxRounded).toFloat() else 0f
            val y = paddingTop + chartHeight * (1f - ratioY)

            if (firstPoint) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, paddingTop + chartHeight)
                fillPath.lineTo(x, y)
                startX = x
                firstPoint = false
            } else {
                linePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            lastX = x
        }

        if (dataPoints.isNotEmpty()) {
            fillPath.lineTo(lastX, paddingTop + chartHeight)
            fillPath.lineTo(startX, paddingTop + chartHeight)
            fillPath.close()

            val fillGradient = LinearGradient(
                0f, paddingTop, 0f, paddingTop + chartHeight,
                adjustAlpha(primaryColor, 0.35f),
                adjustAlpha(primaryColor, 0.02f),
                Shader.TileMode.CLAMP
            )
            fillPaint.shader = fillGradient
            canvas.drawPath(fillPath, fillPaint)

            canvas.drawPath(linePath, linePaint)

            val xLabelStep = Math.max(1, dataPoints.size / 6)
            for (i in dataPoints.indices) {
                val pt = dataPoints[i]
                val x = paddingLeft + i * stepX
                val ratioY = if (maxRounded > 0) (pt.total / maxRounded).toFloat() else 0f
                val y = paddingTop + chartHeight * (1f - ratioY)

                canvas.drawCircle(x, y, 8f, dotPaint)

                if (i % xLabelStep == 0 || i == dataPoints.size - 1) {
                    var label = if (pt.label.isNotEmpty()) pt.label else pt.date
                    if (label.contains("-") && label.length >= 8) {
                        val parts = label.split("-")
                        if (parts.size == 3) {
                            label = parts[2]
                        }
                    }
                    canvas.save()
                    canvas.translate(x, height - 55f)
                    canvas.rotate(25f)
                    textPaint.textAlign = Paint.Align.LEFT
                    canvas.drawText(label, 0f, 0f, textPaint)
                    canvas.restore()
                }
            }
        }
    }

    private fun formatAbbreviated(value: Double): String {
        return when {
            value >= 1_000_000 -> String.format("%.1fJt", value / 1_000_000.0)
            value >= 1_000 -> String.format("%.0fRb", value / 1_000.0)
            else -> String.format("%.0f", value)
        }
    }

    private fun adjustAlpha(color: Int, factor: Float): Int {
        val alpha = Math.round(Color.alpha(color) * factor)
        val red = Color.red(color)
        val green = Color.green(color)
        val blue = Color.blue(color)
        return Color.argb(alpha, red, green, blue)
    }
}
