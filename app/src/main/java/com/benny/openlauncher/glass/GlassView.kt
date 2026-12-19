package com.benny.openlauncher.glass

import android.content.Context
import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout
import com.benny.openlauncher.R

/**
 * Container that applies the liquid-glass surface and, on API 31+,
 * backdrop blur via RenderEffect on a backdrop view.
 */
class GlassView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    init {
        if (GlassSettings.enabled(context)) {
            background = GlassDrawable(context)
        }
    }

    /** Re-read the settings and re-apply (or clear) the glass background. */
    fun refresh() {
        background = if (GlassSettings.enabled(context)) GlassDrawable(context) else null
        invalidate()
    }

    companion object {

        /** Apply the glass background to [view] if liquid glass is enabled. */
        @JvmStatic
        fun applyGlass(view: View?) {
            if (view != null && GlassSettings.enabled(view.context)) {
                view.background = GlassDrawable(view.context)
            }
        }

        /**
         * Blur whatever is drawn in [backdrop] (API 31+); no-op below.
         *
         * The last applied blur radius is cached in the view's
         * [R.id.glass_blur_tag] tag, so [View.setRenderEffect] is only
         * called when the effective blur value actually changes.
         */
        @JvmStatic
        fun applyBackdropBlur(context: Context, backdrop: View?) {
            if (Build.VERSION.SDK_INT < 31 || backdrop == null) return
            val blur = if (GlassSettings.enabled(context)) GlassSettings.blur(context) else 0
            val cached = backdrop.getTag(R.id.glass_blur_tag) as? Int
            if (cached == blur) return
            backdrop.setTag(R.id.glass_blur_tag, blur)
            backdrop.setRenderEffect(
                if (blur > 0) {
                    RenderEffect.createBlurEffect(
                        blur.toFloat(),
                        blur.toFloat(),
                        Shader.TileMode.CLAMP,
                    )
                } else {
                    null
                },
            )
        }
    }
}
