package com.leovonix.core.ui.views

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.view.HapticFeedbackConstants
import android.view.MotionEvent
import android.view.View
import android.view.animation.OvershootInterpolator
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

/**
 * Shared spring/rail animations inspired by machined Braun x Teenage Engineering hardware UI.
 */
object MachinedAnim {
    fun pressLatch(view: View, selected: Boolean) {
        view.animate().cancel()
        if (selected) {
            view.scaleX = 0.91f
            view.scaleY = 0.91f
            view.translationY = 2f * view.resources.displayMetrics.density
            view.animate()
                .scaleX(1f)
                .scaleY(1f)
                .translationY(0f)
                .setDuration(260L)
                .setInterpolator(OvershootInterpolator(2.0f))
                .start()
        } else {
            view.animate()
                .scaleX(1f)
                .scaleY(1f)
                .translationY(0f)
                .setDuration(180L)
                .start()
        }
    }

    fun railSlideExpand(view: View) {
        val shift = 28f * view.resources.displayMetrics.density
        view.animate().cancel()
        view.alpha = 0f
        view.translationX = -shift
        view.scaleX = 0.94f
        view.animate()
            .alpha(1f)
            .translationX(0f)
            .scaleX(1f)
            .setDuration(300L)
            .setInterpolator(OvershootInterpolator(1.25f))
            .start()
    }
}

/**
 * Hold-to-Delete tactile key + analog torque needle gauge (Braun/TE style).
 * User must hold for ~850ms to sweep needle 0 -> 100 and trigger onConfirmed.
 */
class MachinedHoldToDeleteView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var onConfirmed: (() -> Unit)? = null
    var buttonLabel: String = "HOLD"
    var subLabel: String = "to delete"
    var confirmedLabel: String = "DELETED"

    private var progress: Float = 0f
    private var confirmed = false
    private var animator: ValueAnimator? = null

    private val density = resources.displayMetrics.density
    private val chassisRect = RectF()
    private val keyRect = RectF()
    private val gaugeRect = RectF()
    private val arcRect = RectF()

    private val chassisPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#131A29")
    }
    private val chassisStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = 1.4f * density
        color = Color.parseColor("#2E3C56")
    }
    private val keyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0A0F1A")
    }
    private val gaugeBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#070B14")
    }
    private val arcBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 3.5f * density
        color = Color.parseColor("#25324B")
    }
    private val arcActivePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 4f * density
        color = Color.parseColor("#FF5722")
    }
    private val needlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeCap = Paint.Cap.ROUND
        strokeWidth = 2.6f * density
        color = Color.parseColor("#FF5722")
    }
    private val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#F1F5F9")
        textSize = 15f * resources.displayMetrics.scaledDensity
        isFakeBoldText = true
        textAlign = Paint.Align.CENTER
    }
    private val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#94A3B8")
        textSize = 11f * resources.displayMetrics.scaledDensity
        textAlign = Paint.Align.CENTER
    }
    private val ledPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val tickPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        strokeWidth = 1.3f * density
        color = Color.parseColor("#64748B")
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val desiredH = (92f * density).toInt()
        val w = MeasureSpec.getSize(widthMeasureSpec)
        val h = resolveSize(desiredH, heightMeasureSpec)
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        val pad = 4f * density
        val radius = 16f * density

        chassisRect.set(pad, pad, w - pad, h - pad)
        canvas.drawRoundRect(chassisRect, radius, radius, chassisPaint)
        canvas.drawRoundRect(chassisRect, radius, radius, chassisStrokePaint)

        val splitX = w * 0.50f
        val innerPad = 10f * density
        val pressInset = if (progress > 0f && !confirmed) 2f * density else 0f

        // Left mechanical key
        keyRect.set(
            innerPad + pressInset,
            innerPad + pressInset,
            splitX - 5f * density - pressInset,
            h - innerPad - pressInset
        )
        keyPaint.color = when {
            confirmed -> Color.parseColor("#0D3B2A")
            progress > 0f -> Color.parseColor("#2B1312")
            else -> Color.parseColor("#0A0F1A")
        }
        canvas.drawRoundRect(keyRect, 12f * density, 12f * density, keyPaint)
        canvas.drawRoundRect(keyRect, 12f * density, 12f * density, chassisStrokePaint)

        titlePaint.color = if (confirmed) Color.parseColor("#20C967") else Color.parseColor("#F1F5F9")
        val label = if (confirmed) confirmedLabel else buttonLabel
        canvas.drawText(label, keyRect.centerX(), keyRect.centerY() - 2f * density, titlePaint)
        val sub = if (confirmed) "complete" else if (progress > 0f) "${(progress * 100).toInt()}%" else subLabel
        canvas.drawText(sub, keyRect.centerX(), keyRect.centerY() + 15f * density, subPaint)

        // Right OLED torque gauge
        gaugeRect.set(splitX + 5f * density, innerPad, w - innerPad, h - innerPad)
        canvas.drawRoundRect(gaugeRect, 12f * density, 12f * density, gaugeBgPaint)
        canvas.drawRoundRect(gaugeRect, 12f * density, 12f * density, chassisStrokePaint)

        val cx = gaugeRect.centerX()
        val cy = gaugeRect.bottom - 14f * density
        val r = min(gaugeRect.width() * 0.36f, gaugeRect.height() * 0.62f)
        arcRect.set(cx - r, cy - r, cx + r, cy + r)

        canvas.drawArc(arcRect, 180f, 180f, false, arcBgPaint)
        arcActivePaint.color = if (confirmed) Color.parseColor("#20C967") else Color.parseColor("#FF5722")
        canvas.drawArc(arcRect, 180f, 180f * progress, false, arcActivePaint)

        for (i in 0..8) {
            val angleRad = Math.toRadians(180.0 + i * 22.5)
            val x1 = cx + (r - 5f * density) * cos(angleRad).toFloat()
            val y1 = cy + (r - 5f * density) * sin(angleRad).toFloat()
            val x2 = cx + (r + 2f * density) * cos(angleRad).toFloat()
            val y2 = cy + (r + 2f * density) * sin(angleRad).toFloat()
            canvas.drawLine(x1, y1, x2, y2, tickPaint)
        }

        val needleDeg = 180.0 + 180.0 * progress
        val needleRad = Math.toRadians(needleDeg)
        val nx = cx + (r - 7f * density) * cos(needleRad).toFloat()
        val ny = cy + (r - 7f * density) * sin(needleRad).toFloat()
        needlePaint.color = if (confirmed) Color.parseColor("#20C967") else Color.parseColor("#FF5722")
        canvas.drawLine(cx, cy, nx, ny, needlePaint)

        ledPaint.color = if (confirmed) Color.parseColor("#20C967") else Color.parseColor("#00E5FF")
        canvas.drawCircle(cx, cy, 3.5f * density, ledPaint)

        // Status LED corner dot on gauge
        ledPaint.color = when {
            confirmed -> Color.parseColor("#20C967")
            progress > 0f -> Color.parseColor("#FF5722")
            else -> Color.parseColor("#334155")
        }
        canvas.drawCircle(gaugeRect.right - 9f * density, gaugeRect.top + 9f * density, 3f * density, ledPaint)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        if (confirmed) return true
        when (event.action) {
            MotionEvent.ACTION_DOWN -> {
                parent?.requestDisallowInterceptTouchEvent(true)
                performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                startHold()
                return true
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                parent?.requestDisallowInterceptTouchEvent(false)
                if (!confirmed) reverseHold()
                return true
            }
        }
        return super.onTouchEvent(event)
    }

    private fun startHold() {
        animator?.cancel()
        animator = ValueAnimator.ofFloat(progress, 1f).apply {
            duration = ((1f - progress) * 850f).toLong().coerceAtLeast(120L)
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
                if (progress >= 0.999f && !confirmed) {
                    confirmed = true
                    progress = 1f
                    performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    invalidate()
                    postDelayed({ onConfirmed?.invoke() }, 180L)
                }
            }
            start()
        }
    }

    private fun reverseHold() {
        animator?.cancel()
        animator = ValueAnimator.ofFloat(progress, 0f).apply {
            duration = 220L
            addUpdateListener {
                progress = it.animatedValue as Float
                invalidate()
            }
            start()
        }
    }
}

/**
 * 14-pinpoint machined LED bar indicator inspired by TE hardware precision sliders & slot-load bars.
 */
class MachinedLedBarView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var progressFraction: Float = 0f
        set(value) {
            field = value.coerceIn(0f, 1f)
            invalidate()
        }

    private val density = resources.displayMetrics.density
    private val ledCount = 14
    private val ledPaint = Paint(Paint.ANTI_ALIAS_FLAG)

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val h = resolveSize((14f * density).toInt(), heightMeasureSpec)
        val w = MeasureSpec.getSize(widthMeasureSpec)
        setMeasuredDimension(w, h)
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val availW = width - paddingLeft - paddingRight
        if (availW <= 0) return
        val step = availW.toFloat() / ledCount
        val radius = min(2.6f * density, step * 0.28f)
        val cy = height / 2f
        val litCount = (progressFraction * ledCount + 0.4f).toInt().coerceIn(0, ledCount)

        for (i in 0 until ledCount) {
            val cx = paddingLeft + step * i + step * 0.5f
            ledPaint.color = when {
                i >= litCount -> Color.parseColor("#243047")
                i >= 11 -> Color.parseColor("#FF5722")
                else -> Color.parseColor("#00E5FF")
            }
            canvas.drawCircle(cx, cy, radius, ledPaint)
        }
    }
}
