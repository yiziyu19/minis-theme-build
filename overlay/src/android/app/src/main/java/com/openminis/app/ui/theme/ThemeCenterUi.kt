package com.openminis.app.ui.theme

import android.graphics.BitmapFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.openminis.app.ui.chat.ChatBackdrop
import com.openminis.app.ui.chat.GLASS_COMPOSER
import com.openminis.app.ui.chat.chatGlass

/**
 * Theme state handed down through composition by [MinisTheme].
 * [spec] is the active theme (or null) and [parts] is the enabled bitmask.
 */
@Immutable
data class MinisThemeUiState(
    val spec: MinisThemeSpec?,
    val parts: Int,
) {
    val hasWallpaper: Boolean
        get() = spec != null && spec.backgroundImage != null &&
            (parts and MinisThemeCenter.PART_WALLPAPER) != 0

    val bubblesOn: Boolean
        get() = spec != null && (parts and MinisThemeCenter.PART_BUBBLES) != 0

    val fontOn: Boolean
        get() = spec != null && spec.fontFile != null && (parts and MinisThemeCenter.PART_FONT) != 0

    val inputOn: Boolean
        get() = spec != null && (parts and MinisThemeCenter.PART_INPUT) != 0
}

val LocalMinisThemeUi = compositionLocalOf<MinisThemeUiState?> { null }

@Immutable
data class BubbleLook(
    val color: Int?,
    val textColor: Int?,
    val image: ImageBitmap?,
    val cropLeft: Float,
    val cropTop: Float,
    val cropRight: Float,
    val cropBottom: Float,
)

internal fun decodeThemeBitmap(path: String, maxDim: Int): ImageBitmap? = runCatching {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(path, bounds)
    if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null
    var sample = 1
    val big = maxOf(bounds.outWidth, bounds.outHeight)
    while (big / (sample * 2) >= maxDim) sample *= 2
    val opts = BitmapFactory.Options().apply { inSampleSize = sample }
    BitmapFactory.decodeFile(path, opts)?.asImageBitmap()
}.getOrNull()

@Composable
internal fun rememberThemeWallpaper(ui: MinisThemeUiState?): ImageBitmap? {
    val path = if (ui != null && ui.hasWallpaper) {
        ui.spec?.let { s -> MinisThemeCenter.assetPath(s, s.backgroundImage) }
    } else null
    return remember(path) { path?.let { decodeThemeBitmap(it, 1600) } }
}

@Composable
internal fun rememberUserBubbleLook(ui: MinisThemeUiState?): BubbleLook? {
    if (ui == null || !ui.bubblesOn) return null
    val s = ui.spec ?: return null
    if (s.userBubbleImage == null && s.userBubbleColor == null && s.userTextColor == null) return null
    val img = remember(s.id, s.userBubbleImage) {
        s.userBubbleImage?.let { n -> MinisThemeCenter.assetPath(s, n)?.let { decodeThemeBitmap(it, 1024) } }
    }
    return BubbleLook(
        color = s.userBubbleColor,
        textColor = s.userTextColor,
        image = img,
        cropLeft = s.userCropLeft,
        cropTop = s.userCropTop,
        cropRight = s.userCropRight,
        cropBottom = s.userCropBottom,
    )
}

@Composable
internal fun rememberAiBubbleLook(ui: MinisThemeUiState?): BubbleLook? {
    if (ui == null || !ui.bubblesOn) return null
    val s = ui.spec ?: return null
    if (s.aiBubbleImage == null && s.aiBubbleColor == null && s.aiTextColor == null) return null
    val img = remember(s.id, s.aiBubbleImage) {
        s.aiBubbleImage?.let { n -> MinisThemeCenter.assetPath(s, n)?.let { decodeThemeBitmap(it, 1024) } }
    }
    return BubbleLook(
        color = s.aiBubbleColor,
        textColor = s.aiTextColor,
        image = img,
        cropLeft = s.aiCropLeft,
        cropTop = s.aiCropTop,
        cropRight = s.aiCropRight,
        cropBottom = s.aiCropBottom,
    )
}

/** Background for a chat bubble: theme image (optionally nine-sliced) or colour, else the caller's fallback. */
internal fun Modifier.bubbleSurface(
    look: BubbleLook?,
    fallback: Color,
    shape: RoundedCornerShape,
): Modifier {
    if (look == null) return background(fallback, shape).clip(shape)
    val img = look.image
    if (img != null) {
        return clip(shape).drawBehind {
            drawBubbleImage(img, look.cropLeft, look.cropTop, look.cropRight, look.cropBottom)
        }
    }
    val c = look.color?.let { Color(it) } ?: fallback
    return background(c, shape).clip(shape)
}

/** Draws [img] into the bubble: stretch, or 3-slice horizontally when the pack gives crop ratios. */
internal fun DrawScope.drawBubbleImage(
    img: ImageBitmap,
    left: Float,
    top: Float,
    right: Float,
    bottom: Float,
) {
    val w = size.width.toInt()
    val h = size.height.toInt()
    if (w <= 0 || h <= 0) return
    val iw = img.width
    val ih = img.height
    if (iw <= 0 || ih <= 0) return
    val lw = (left * iw).toInt().coerceIn(0, iw / 2)
    val rw = (right * iw).toInt().coerceIn(0, iw / 2)
    if (lw == 0 && rw == 0) {
        drawImage(
            image = img,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(iw, ih),
            dstOffset = IntOffset.Zero,
            dstSize = IntSize(w, h),
            filterQuality = FilterQuality.Low,
        )
        return
    }
    val midSrcW = (iw - lw - rw).coerceAtLeast(0)
    val dstL = lw.coerceAtMost(w)
    val dstR = rw.coerceAtMost(w - dstL)
    val midDst = (w - dstL - dstR).coerceAtLeast(0)
    if (dstL > 0 && lw > 0) {
        drawImage(
            image = img,
            srcOffset = IntOffset(0, 0),
            srcSize = IntSize(lw, ih),
            dstOffset = IntOffset(0, 0),
            dstSize = IntSize(dstL, h),
            filterQuality = FilterQuality.Low,
        )
    }
    if (midDst > 0 && midSrcW > 0) {
        drawImage(
            image = img,
            srcOffset = IntOffset(lw, 0),
            srcSize = IntSize(midSrcW, ih),
            dstOffset = IntOffset(dstL, 0),
            dstSize = IntSize(midDst, h),
            filterQuality = FilterQuality.Low,
        )
    }
    if (dstR > 0 && rw > 0) {
        drawImage(
            image = img,
            srcOffset = IntOffset(iw - rw, 0),
            srcSize = IntSize(rw, ih),
            dstOffset = IntOffset(dstL + midDst, 0),
            dstSize = IntSize(dstR, h),
            filterQuality = FilterQuality.Low,
        )
    }
}

/**
 * The composer's background: the theme's input image / colour when the pack
 * supplies one, otherwise the stock glass surface.
 */
@Composable
internal fun Modifier.themeComposerSurface(backdrop: ChatBackdrop?): Modifier {
    val ui = LocalMinisThemeUi.current
    val spec = ui?.spec
    if (ui == null || spec == null || !ui.inputOn) {
        return this.chatGlass(backdrop, RoundedCornerShape(20.dp), GLASS_COMPOSER)
    }
    val shape = RoundedCornerShape(20.dp)
    val img = remember(spec.id, spec.inputImage) {
        spec.inputImage?.let { n -> MinisThemeCenter.assetPath(spec, n)?.let { decodeThemeBitmap(it, 1024) } }
    }
    if (img != null) {
        return this.clip(shape).drawBehind {
            val w = size.width.toInt()
            val h = size.height.toInt()
            if (w > 0 && h > 0) {
                drawImage(
                    image = img,
                    srcOffset = IntOffset.Zero,
                    srcSize = IntSize(img.width, img.height),
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(w, h),
                    filterQuality = FilterQuality.Low,
                )
            }
        }
    }
    val color = spec.inputColor
    if (color != null) {
        return this
            .background(Color(color), shape)
            .border(0.5.dp, ChatColors.toolBorder, shape)
    }
    return this.chatGlass(backdrop, RoundedCornerShape(20.dp), GLASS_COMPOSER)
}
