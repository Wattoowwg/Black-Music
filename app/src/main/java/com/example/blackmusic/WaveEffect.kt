package com.example.blackmusic

import android.graphics.RenderEffect
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import kotlin.math.abs
import kotlin.math.sin

// Scroll ki speed se lehar ki shiddat aur phase
class WaveState {
    var speed by mutableFloatStateOf(0f)
    var phase by mutableFloatStateOf(0f)
    var amp by mutableFloatStateOf(0f)
}

@Composable
fun rememberWaveState(listState: LazyListState): WaveState {
    val wave = remember { WaveState() }
    LaunchedEffect(listState) {
        var lastPos = Float.NaN
        while (true) {
            withFrameNanos { }
            val info = listState.layoutInfo.visibleItemsInfo
            val itemH = (info.firstOrNull()?.size ?: 0).toFloat()
            val pos = listState.firstVisibleItemIndex * itemH + listState.firstVisibleItemScrollOffset
            if (!lastPos.isNaN()) {
                val d = pos - lastPos
                wave.speed = wave.speed * 0.85f + d * 0.15f
                wave.phase += wave.speed * 0.02f
            }
            lastPos = pos
            wave.amp = (abs(wave.speed) * 0.4f).coerceAtMost(16f)
        }
    }
    return wave
}

// Blur sirf Android 12 (API 31) aur usse upar chalta hai
private fun GraphicsLayerScope.applyBlur(radius: Float) {
    if (Build.VERSION.SDK_INT >= 31 && radius > 0.5f) {
        applyBlurApi31(radius)
    }
}

@RequiresApi(31)
private fun GraphicsLayerScope.applyBlurApi31(radius: Float) {
    renderEffect = RenderEffect
        .createBlurEffect(radius, radius, Shader.TileMode.CLAMP)
        .asComposeRenderEffect()
}

// topLimit / bottomLimit: screen ki coordinates (px).
// topBand / bottomBand: dip ka ilaqa (px). Band 0 ho to us taraf koi effect nahi.
//
// Row jab status bar ki taraf jaati hai (top edge topBand ke andar aaye), to:
//  - alpha kam hoti hai (dhundli hoti hai)
//  - chhoti hoti hai (scale)
//  - thoda upar sarakti hai (paani mein dubne ka tassur)
//  - blur hoti hai
// Jab row progress bar ki taraf jaati hai, to neeche wali band mein wahi effect hota hai.
fun Modifier.waterRow(
    listState: LazyListState,
    wave: WaveState,
    index: Int,
    topLimit: Float,
    topBand: Float,
    bottomLimit: Float,
    bottomBand: Float
): Modifier = graphicsLayer {
    val info = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }

    var a = 1f
    var dy = 0f
    var s = 1f
    var blur = 0f

    if (info != null) {
        val top = info.offset.toFloat()
        val bottom = (info.offset + info.size).toFloat()

        // Neeche: progress bar ki taraf
        if (bottomBand > 0f) {
            val dBottom = bottomLimit - bottom
            if (dBottom < bottomBand) {
                val t = (dBottom / bottomBand).coerceIn(0f, 1f)
                a *= t
                dy += (1f - t) * 12f
                s *= 0.95f + 0.05f * t
                blur = maxOf(blur, (1f - t) * 10f)
            }
        }

        // Upar: status bar ki taraf (dip effect)
        if (topBand > 0f) {
            val dTop = top - topLimit
            if (dTop < topBand) {
                val t = (dTop / topBand).coerceIn(0f, 1f)
                a *= t
                dy -= (1f - t) * 16f
                s *= 0.85f + 0.15f * t
                blur = maxOf(blur, (1f - t) * 12f)
            }
        }
    }

    val w = wave.amp
    translationX = if (w > 0.05f) sin(wave.phase + index * 0.8f) * w * 0.5f else 0f
    translationY = dy
    alpha = a.coerceIn(0f, 1f)
    scaleX = s
    scaleY = s
    applyBlur(blur)
}
