package com.benny.openlauncher.glass

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorFilter
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.drawable.Drawable
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * iOS-style liquid glass surface: translucent fill, specular top highlight,
 * bright rim border and soft inner shadow. True backdrop blur needs a
 * RenderEffect on the content behind (API 31+); this drawable provides the
 * frosted-glass look on every API level and pairs with GlassView's blur.
 *
 * All geometry and shaders are cached in [onBoundsChange]; [draw] performs
 * zero allocations.
 */
class GlassDrawable : Drawable {

    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val rim = Paint(Paint.ANTI_ALIAS_FLAG)
    private val sheen = Paint(Paint.ANTI_ALIAS_FLAG)

    private val radius: Float
    private val opacity: Int
    private val border: Boolean

    // Cached in onBoundsChange, reused by every draw() call.
    private val rect = RectF()
    private val insetRect = RectF()
    private var sheenBottom = 0f

    constructor(context: Context) : this(
        radiusPx = GlassSettings.radiusDp(context) *
            context.resources.displayMetrics.density,
        opacityPct = GlassSettings.opacity(context),
        border = GlassSettings.border(context),
    )

    constructor(radiusPx: Float, opacityPct: Int, border: Boolean) {
        radius = radiusPx
        opacity = opacityPct
        this.border = border
        rim.style = Paint.Style.STROKE
    }

    override fun onBoundsChange(bounds: Rect) {
        super.onBoundsChange(bounds)
        if (bounds.isEmpty) {
            rect.setEmpty()
            insetRect.setEmpty()
            return
        }
        rect.set(bounds)
        val top = bounds.top.toFloat()
        val bottom = bounds.bottom.toFloat()
        sheenBottom = top + bounds.height() * 0.55f

        val alpha = (255f * opacity / 100f).roundToInt()
        fill.shader = LinearGradient(
            0f, top, 0f, bottom,
            Color.argb(alpha, 255, 255, 255),
            Color.argb(max(0, alpha - 40), 210, 225, 245),
            Shader.TileMode.CLAMP,
        )
        sheen.shader = LinearGradient(
            0f, top, 0f, sheenBottom,
            Color.argb(90, 255, 255, 255),
            Color.TRANSPARENT,
            Shader.TileMode.CLAMP,
        )
        if (border) {
            rim.strokeWidth = max(1f, bounds.width() / 360f)
            rim.shader = LinearGradient(
                0f, top, 0f, bottom,
                Color.argb(200, 255, 255, 255),
                Color.argb(60, 255, 255, 255),
                Shader.TileMode.CLAMP,
            )
            insetRect.set(rect)
            val halfStroke = rim.strokeWidth / 2f
            insetRect.inset(halfStroke, halfStroke)
        }
    }

    override fun draw(canvas: Canvas) {
        if (rect.isEmpty) return
        canvas.drawRoundRect(rect, radius, radius, fill)
        canvas.save()
        canvas.clipRect(rect.left, rect.top, rect.right, sheenBottom)
        canvas.drawRoundRect(rect, radius, radius, sheen)
        canvas.restore()
        if (border) {
            canvas.drawRoundRect(insetRect, radius, radius, rim)
        }
    }

    override fun setAlpha(alpha: Int) {
        fill.alpha = alpha
        rim.alpha = alpha
        sheen.alpha = alpha
    }

    override fun setColorFilter(colorFilter: ColorFilter?) {
        fill.colorFilter = colorFilter
        rim.colorFilter = colorFilter
    }

    override fun getOpacity(): Int = PixelFormat.TRANSLUCENT
}
