package com.fpsthebest.app.overlay

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import com.fpsthebest.app.data.CrosshairConfig
import com.fpsthebest.app.data.CrosshairShape
import com.fpsthebest.app.data.DeviceSnapshot
import kotlin.math.max
import kotlin.math.min

@SuppressLint("ViewConstructor")
class CrosshairView(context: Context, var config: CrosshairConfig) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.BUTT
    }
    private val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
    }

    fun update(newConfig: CrosshairConfig) {
        config = newConfig
        invalidate()
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val cx = width / 2f
        val cy = height / 2f
        val density = resources.displayMetrics.density
        val color = config.color
        val baseAlpha = (Color.alpha(color) * config.alpha).toInt().coerceIn(0, 255)
        val visibleColor = Color.argb(baseAlpha, Color.red(color), Color.green(color), Color.blue(color))
        val stroke = config.thicknessDp * density
        val gap = config.gapDp * density
        val size = config.sizeDp * density

        when (config.shape) {
            CrosshairShape.CROSS -> {
                drawCross(canvas, cx, cy, stroke, gap, size, visibleColor, outline = true)
            }
            CrosshairShape.DOT -> {
                val radius = max(2f * density, size * 0.4f)
                drawCircleWithOutline(canvas, cx, cy, radius, visibleColor)
            }
            CrosshairShape.RING -> {
                val radius = max(4f * density, size)
                if (config.outline) {
                    paint.color = Color.argb(150, 0, 0, 0)
                    paint.strokeWidth = stroke + 2f * density
                    canvas.drawCircle(cx, cy, radius, paint)
                }
                paint.color = visibleColor
                paint.strokeWidth = stroke
                canvas.drawCircle(cx, cy, radius, paint)
            }
            CrosshairShape.TRIPLE -> {
                val radius = max(1.6f * density, size * 0.28f)
                val spread = radius + gap + size * 0.55f
                val topY = cy - spread * 0.9f
                val bottomY = cy + spread * 0.65f
                val halfX = spread * 0.85f
                drawCircleWithOutline(canvas, cx, topY, radius, visibleColor)
                drawCircleWithOutline(canvas, cx - halfX, bottomY, radius, visibleColor)
                drawCircleWithOutline(canvas, cx + halfX, bottomY, radius, visibleColor)
            }
        }
    }

    private fun drawCross(
        canvas: Canvas,
        cx: Float,
        cy: Float,
        stroke: Float,
        gap: Float,
        size: Float,
        color: Int,
        outline: Boolean
    ) {
        val inner = min(gap, size)
        val outer = gap + size
        if (outline) {
            paint.color = Color.argb(150, 0, 0, 0)
            paint.strokeWidth = stroke + 2f * density()
            canvas.drawLine(cx - outer, cy, cx - inner, cy, paint)
            canvas.drawLine(cx + inner, cy, cx + outer, cy, paint)
            canvas.drawLine(cx, cy - outer, cx, cy - inner, paint)
            canvas.drawLine(cx, cy + inner, cx, cy + outer, paint)
        }
        paint.color = color
        paint.strokeWidth = stroke
        canvas.drawLine(cx - outer, cy, cx - inner, cy, paint)
        canvas.drawLine(cx + inner, cy, cx + outer, cy, paint)
        canvas.drawLine(cx, cy - outer, cx, cy - inner, paint)
        canvas.drawLine(cx, cy + inner, cx, cy + outer, paint)
    }

    private fun drawCircleWithOutline(canvas: Canvas, x: Float, y: Float, radius: Float, color: Int) {
        if (config.outline) {
            fillPaint.color = Color.argb(150, 0, 0, 0)
            canvas.drawCircle(x, y, radius + density(), fillPaint)
        }
        fillPaint.color = color
        canvas.drawCircle(x, y, radius, fillPaint)
    }

    private fun density(): Float = resources.displayMetrics.density
}

@SuppressLint("ViewConstructor")
class HudView(
    context: Context,
    private val onBoost: () -> Unit,
    private val onHide: () -> Unit
) : LinearLayout(context) {

    private val titleView: TextView
    private val ramView: TextView
    private val cpuView: TextView
    private val batteryView: TextView
    private val refreshView: TextView
    private val pingView: TextView
    private val boostButton: TextView

    init {
        orientation = VERTICAL
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        setPadding(dp(14), dp(11), dp(14), dp(11))
        background = GradientDrawable().apply {
            cornerRadius = dp(16).toFloat()
            setColor(0xE60B1016.toInt())
            setStroke(dp(1), 0x55B8FF2C)
        }
        elevation = dp(8).toFloat()

        val labelColor = 0xFFB8FF2C.toInt()
        val valueColor = 0xFFF2F7EE.toInt()
        val muted = 0xFF9FB0A4.toInt()

        titleView = makeText(11f, labelColor, true).apply {
            letterSpacing = 0.08f
            text = "FPS THE BEST"
        }
        addView(titleView)

        ramView = makeText(12f, valueColor, false)
        addView(ramView)
        cpuView = makeText(12f, valueColor, false)
        addView(cpuView)
        batteryView = makeText(12f, valueColor, false)
        addView(batteryView)
        refreshView = makeText(12f, 0xFF38E1FF.toInt(), false)
        addView(refreshView)
        pingView = makeText(12f, muted, false)
        addView(pingView)

        val row = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, dp(8), 0, 0)
        }

        boostButton = makeButton("BOOST", 0xFFB8FF2C.toInt(), 0xFF07090D.toInt()).apply {
            setOnClickListener { onBoost() }
        }
        val hideButton = makeButton("HIDE", 0xFF202A35.toInt(), 0xFFF2F7EE.toInt()).apply {
            setOnClickListener { onHide() }
        }
        val btnLp = LayoutParams(0, dp(34), 1f).apply { marginEnd = dp(6) }
        row.addView(boostButton, btnLp)
        val hideLp = LayoutParams(0, dp(34), 0.7f).apply { marginStart = dp(6) }
        row.addView(hideButton, hideLp)
        addView(row)
    }

    private fun makeText(sizeSp: Float, color: Int, bold: Boolean): TextView =
        TextView(context).apply {
            setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
            setTextColor(color)
            typeface = Typeface.create(
                if (bold) Typeface.MONOSPACE else Typeface.DEFAULT,
                if (bold) Typeface.BOLD else Typeface.NORMAL
            )
            includeFontPadding = false
            setPadding(0, (2 * resources.displayMetrics.density).toInt(), 0, 0)
        }

    private fun makeButton(label: String, bg: Int, fg: Int): TextView =
        TextView(context).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f)
            setTextColor(fg)
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                cornerRadius = 8 * resources.displayMetrics.density
                setColor(bg)
            }
            isClickable = true
            isFocusable = false
            includeFontPadding = false
        }

    fun render(
        snapshot: DeviceSnapshot?,
        title: String,
        pingMs: Int?,
        boostLabel: String
    ) {
        titleView.text = title
        boostButton.text = boostLabel
        if (snapshot == null) {
            ramView.text = "RAM  --"
            cpuView.text = "CPU  --"
            batteryView.text = "BATT --"
            refreshView.text = "REF  -- Hz"
            pingView.text = "PING --"
            return
        }
        val usedGb = snapshot.ramUsedMb / 1024f
        val totalGb = snapshot.ramTotalMb / 1024f
        ramView.text = String.format(
            java.util.Locale.US,
            "RAM  %.1f / %.1f GB  %.0f%%",
            usedGb, totalGb, snapshot.ramUsedPercent
        )
        cpuView.text = String.format(java.util.Locale.US, "CPU  %.0f%%", snapshot.cpuLoadPercent)
        val temp = if (snapshot.batteryTempC.isNaN()) "" else
            String.format(java.util.Locale.US, " · %.1f°C", snapshot.batteryTempC)
        val charge = if (snapshot.charging) " ⚡" else ""
        batteryView.text = "BATT ${snapshot.batteryPercent}%$charge$temp"
        refreshView.text = String.format(
            java.util.Locale.US, "REF  %.0f Hz · %s", snapshot.refreshRateHz, snapshot.networkLabel
        )
        pingView.text = if (pingMs == null) "PING --" else "PING $pingMs ms"
    }
}

fun makeBeaconView(context: Context): TextView {
    val density = context.resources.displayMetrics.density
    val size = (42 * density).toInt()
    return TextView(context).apply {
        text = "⚡"
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
        setTextColor(0xFF07090D.toInt())
        gravity = Gravity.CENTER
        typeface = Typeface.DEFAULT_BOLD
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(0xF2B8FF2C.toInt())
            setStroke((2 * density).toInt(), 0x66000000)
        }
        layoutParams = LinearLayout.LayoutParams(size, size)
        includeFontPadding = false
    }
}

fun dpToPx(context: Context, dp: Int): Int =
    (dp * context.resources.displayMetrics.density).toInt()

fun makeRectF(left: Float, top: Float, right: Float, bottom: Float): RectF =
    RectF(left, top, right, bottom)
