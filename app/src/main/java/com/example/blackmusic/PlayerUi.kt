package com.example.blackmusic

import android.graphics.RenderEffect
import android.graphics.RuntimeShader
import android.net.Uri
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import kotlin.math.PI
import kotlin.math.sin

// Glass lens shader: bubble ke kinaron par content ko andar ki taraf mod deta hai
private const val GLASS_SKSL = """
uniform shader content;
uniform float2 size;
uniform float strength;
half4 main(float2 coord) {
    float2 c = size * 0.5;
    float2 d = (coord - c) / c;
    float r = clamp(length(d), 0.0, 1.0);
    float bulge = pow(r, 3.0) * strength;
    float2 src = coord - d * bulge * c;
    return content.eval(src);
}
"""

@RequiresApi(33)
@Composable
fun Modifier.refractiveApi33(strength: Float): Modifier {
    val shader = remember { RuntimeShader(GLASS_SKSL) }
    var w by remember { mutableFloatStateOf(0f) }
    var h by remember { mutableFloatStateOf(0f) }
    return this
        .onSizeChanged {
            w = it.width.toFloat()
            h = it.height.toFloat()
        }
        .graphicsLayer {
            if (w > 0f && h > 0f) {
                shader.setFloatUniform("size", w, h)
                shader.setFloatUniform("strength", strength)
                renderEffect = RenderEffect
                    .createRuntimeShaderEffect(shader, "content")
                    .asComposeRenderEffect()
            }
        }
}

// Android 13+ par refraction, purane phones par simple glass
@Composable
fun Modifier.bubbleGlass(): Modifier =
    if (Build.VERSION.SDK_INT >= 33) refractiveApi33(0.12f) else this

// Glass bubble button: album ka blur, upar highlight, aur refraction
@Composable
fun GlassBubble(
    art: Uri?,
    icon: ImageVector,
    description: String,
    bubbleSize: Dp,
    iconSize: Dp,
    tint: Color = Color.White,
    active: Boolean = false,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(bubbleSize)
            .clip(CircleShape)
            .bubbleGlass()
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (art != null) {
            AsyncImage(
                model = art,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(10.dp).alpha(0.9f)
            )
        }
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.White.copy(alpha = if (active) 0.22f else 0.10f))
        )
        Canvas(Modifier.fillMaxSize()) {
            drawOval(
                brush = Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.55f), Color.Transparent),
                    startY = 0f,
                    endY = size.height * 0.5f
                ),
                topLeft = Offset(size.width * 0.14f, size.height * 0.05f),
                size = Size(size.width * 0.72f, size.height * 0.42f)
            )
            drawCircle(
                color = Color.White.copy(alpha = 0.55f),
                radius = size.minDimension / 2f - 1.dp.toPx(),
                style = Stroke(width = 1.dp.toPx())
            )
        }
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(iconSize))
    }
}

// Tube progress bar: glass ki nali, andar paani ki lehar, aur bubble thumb
@Composable
fun TubeProgressBar(value: Float, onChange: (Float) -> Unit, modifier: Modifier = Modifier) {
    val v = value.coerceIn(0f, 1f)
    val latest = rememberUpdatedState(onChange)
    val inf = rememberInfiniteTransition(label = "tube")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(3200, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "tubePhase"
    )

    Canvas(
        modifier
            .fillMaxWidth()
            .height(44.dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { o -> latest.value((o.x / size.width).coerceIn(0f, 1f)) }
                )
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, _ ->
                        latest.value((change.position.x / size.width).coerceIn(0f, 1f))
                    }
                )
            }
    ) {
        val w = size.width
        val h = size.height
        val cy = h / 2f
        val tubeH = 22.dp.toPx()
        val top = cy - tubeH / 2f
        val corner = CornerRadius(tubeH / 2f, tubeH / 2f)

        // Tube ka body
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(
                    Color.White.copy(alpha = 0.30f),
                    Color.White.copy(alpha = 0.06f),
                    Color.White.copy(alpha = 0.22f)
                )
            ),
            topLeft = Offset(0f, top),
            size = Size(w, tubeH),
            cornerRadius = corner
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.6f),
            topLeft = Offset(0f, top),
            size = Size(w, tubeH),
            cornerRadius = corner,
            style = Stroke(width = 1.dp.toPx())
        )

        // Paani ki lehar (filled hisse mein)
        val fillX = w * v
        val amp = 3.5.dp.toPx()
        val path = Path()
        path.moveTo(0f, cy)
        var x = 0f
        while (x <= fillX) {
            path.lineTo(x, cy + sin(x * 0.04f + phase) * amp)
            x += 4f
        }
        drawPath(path, color = Color.White.copy(alpha = 0.55f), style = Stroke(width = 2.dp.toPx()))

        // Bubble thumb
        val r = tubeH * 0.85f
        drawCircle(
            brush = Brush.radialGradient(
                listOf(Color.White.copy(alpha = 0.95f), Color.White.copy(alpha = 0.25f)),
                center = Offset(fillX - r * 0.3f, cy - r * 0.3f),
                radius = r
            ),
            radius = r,
            center = Offset(fillX, cy)
        )
        drawCircle(
            color = Color.White.copy(alpha = 0.8f),
            radius = r,
            center = Offset(fillX, cy),
            style = Stroke(width = 1.dp.toPx())
        )
    }
}
