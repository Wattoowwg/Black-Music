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

// Scroll ki speed se wave ki shiddat aur phase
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
                // Scroll rukne par speed dheere dheere 0 ho jati hai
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

// Paani wala effect: list ke neeche (progress bar) aur upar (status bar) ki taraf
// row dhundli, chhoti, blur wali aur dheere dheere gayab hoti hai, aur scroll ki lehar bhi.
fun Modifier.waterRow(listState: LazyListState, wave: WaveState, index: Int): Modifier =
    graphicsLayer {
        val layout = listState.layoutInfo
        val info = layout.visibleItemsInfo.firstOrNull { it.index == index }

        var a = 1f
        var dy = 0f
        var s = 1f
        var blur = 0f

        if (info != null) {
            val top = info.offset.toFloat()
            val bottom = (info.offset + info.size).toFloat()
            val vStart = layout.viewportStartOffset.toFloat()
            val vEnd = layout.viewportEndOffset.toFloat()
            val band = 110f

            // Neeche wali edge: row progress bar ke neeche paani mein jaati hai
            val dBottom = vEnd - bottom
            if (dBottom < band) {
                val t = (dBottom / band).coerceIn(0f, 1f)
                a *= t
                dy += (1f - t) * 24f
                s *= 0.9f + 0.1f * t
                blur = maxOf(blur, (1f - t) * 14f)
            }

            // Upar wali edge: row status bar ki taraf paani mein dubti hai
            val dTop = top - vStart
            if (dTop < band) {
                val t = (dTop / band).coerceIn(0f, 1f)
                a *= t
                dy -= (1f - t) * 24f
                s *= 0.9f + 0.1f * t
                blur = maxOf(blur, (1f - t) * 14f)
            }
        }

        // Scroll ki speed wali lehar
        val w = wave.amp
        val wobble = if (w > 0.05f) sin(wave.phase + index * 0.8f) * w * 0.5f else 0f

        translationX = wobble
        translationY = dy
        alpha = a.coerceIn(0f, 1f)
        scaleX = s
        scaleY = s
        applyBlur(blur)
    }
