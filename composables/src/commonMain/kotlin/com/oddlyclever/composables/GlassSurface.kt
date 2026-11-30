package com.oddlyclever.composables

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp


/**
 * Whether what lies behind a [GlassSurface] can be blurred here. True unless the app's entry point says
 * otherwise: Android draws no blur before version 12, and glass that let busy content show through
 * unblurred would be unreadable, so an app provides false there and the glass is drawn solid.
 */
public val LocalBackdropBlur: ProvidableCompositionLocal<Boolean> = staticCompositionLocalOf { true }

/**
 * What a [GlassSurface] shows through itself: a recording of whatever carries [glassBackdrop], and where
 * that is in the window. It is a handle rather than a modifier pair because the content behind and the
 * glass in front are usually siblings, laid out apart; made with [rememberGlassBackdrop] and given to both.
 */
@Stable
public class GlassBackdrop internal constructor(internal val layer: GraphicsLayer) {
    /** Where the recorded content's top left corner is in the window. */
    internal var origin: Offset by mutableStateOf(Offset.Zero)
}

/** A [GlassBackdrop] kept for as long as the caller is on screen. */
@Composable
public fun rememberGlassBackdrop(): GlassBackdrop {
    val layer = rememberGraphicsLayer()
    return remember(layer) { GlassBackdrop(layer) }
}

/**
 * Marks this as what a [GlassSurface] given the same [backdrop] shows through itself. The content is
 * drawn as it always was, and a record of the drawing is kept as it goes. A glass surface must not be
 * inside what carries this, since it would then be drawing itself.
 */
public fun Modifier.glassBackdrop(backdrop: GlassBackdrop): Modifier = this
    .onGloballyPositioned { backdrop.origin = it.positionInRoot() }
    .drawWithContent {
        backdrop.layer.record { this@drawWithContent.drawContent() }
        drawLayer(backdrop.layer)
    }

/** The look a [GlassSurface] has unless its caller says otherwise. */
public object GlassDefaults {
    /** How far what is behind the glass is blurred: enough that text behind it cannot be read through it. */
    public val Blur: Dp = 18.dp

    /** How much of the tint covers what is behind: enough that what is on the glass reads against anything. */
    public const val TintAlpha: Float = 0.72f
}

/**
 * A surface that shows what is behind it, blurred and tinted: frosted glass. [backdrop] is the content
 * behind, marked with [glassBackdrop]; the part of it under this surface is drawn blurred by [blur], then
 * covered with [tint] at [tintAlpha], and [content] goes on top. The surface is cut to [shape].
 *
 * It is for a surface that floats over content which scrolls beneath it, such as a message box over a
 * conversation; a surface with nothing moving behind it should be an ordinary opaque one. With no
 * [backdrop], or where [LocalBackdropBlur] is false, it is drawn in the solid [tint], so the same call
 * serves every platform.
 */
@Composable
public fun GlassSurface(
    backdrop: GlassBackdrop?,
    shape: Shape,
    tint: Color,
    modifier: Modifier = Modifier,
    blur: Dp = GlassDefaults.Blur,
    tintAlpha: Float = GlassDefaults.TintAlpha,
    content: @Composable () -> Unit,
) {
    val blurs = backdrop != null && LocalBackdropBlur.current
    var origin by remember { mutableStateOf(Offset.Zero) }
    Box(modifier = modifier.clip(shape).onGloballyPositioned { origin = it.positionInRoot() }) {
        if (blurs && backdrop != null) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val radius = blur.toPx()
                        renderEffect = BlurEffect(radius, radius, TileMode.Clamp)
                        clip = true
                    }
                    .drawBehind {
                        val shift = backdrop.origin - origin
                        translate(shift.x, shift.y) { drawLayer(backdrop.layer) }
                    },
            )
        }
        Box(modifier = Modifier.matchParentSize().background(if (blurs) tint.copy(alpha = tintAlpha) else tint))
        content()
    }
}
