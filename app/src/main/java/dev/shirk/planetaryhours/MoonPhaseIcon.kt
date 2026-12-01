package dev.shirk.planetaryhours

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.drawable.Icon
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos

/**
 * Monochrome moon-phase glyph for complication icon slots: the lit part is filled and the dark part
 * is just an outline, so it reads correctly after the watch face tints it. Northern-hemisphere view
 * (waxing lit on the right).
 */
object MoonPhaseIcon {
    private const val SIZE = 48

    fun forLunarDay(lunarDay: Int): Icon = Icon.createWithBitmap(draw(phaseFraction(lunarDay)))

    /**
     * 0 = new, 0.5 = full, 1 = new again. Luna xiv is the ecclesiastical full moon, so the waxing half
     * spans luna j..xiv and the waning half luna xiv..xxx.
     */
    internal fun phaseFraction(lunarDay: Int): Double =
        if (lunarDay <= 14) (lunarDay - 1) / 13.0 * 0.5
        else 0.5 + (lunarDay - 14) / 16.0 * 0.5

    private fun draw(phase: Double): Bitmap {
        val bitmap = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val stroke = SIZE * 0.07f
        val r = SIZE / 2f - stroke / 2f
        val c = SIZE / 2f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFFFFFFF.toInt() }

        // Outline of the whole disc, so the dark part (and the new moon) stays visible.
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = stroke
        canvas.drawCircle(c, c, r, paint)

        // Lit region: the half-disc on the lit side, minus (crescent) or plus (gibbous) the half of the
        // terminator ellipse whose width is r·|cos θ|.
        val theta = 2 * PI * phase
        val waxing = phase < 0.5
        val disc = RectF(c - r, c - r, c + r, c + r)
        val halfDisc = Path().apply {
            // Right half for waxing (sweep from top through right), left half for waning.
            addArc(disc, -90f, if (waxing) 180f else -180f)
            close()
        }
        val rx = (r * abs(cos(theta))).toFloat()
        val ellipse = Path().apply { addOval(RectF(c - rx, c - r, c + rx, c + r), Path.Direction.CW) }
        val lit = Path(halfDisc).apply {
            op(ellipse, if (cos(theta) > 0) Path.Op.DIFFERENCE else Path.Op.UNION)
        }
        paint.style = Paint.Style.FILL
        canvas.drawPath(lit, paint)
        return bitmap
    }
}
