package com.example.blackmusic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Radio
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

// Liquid mode on hai ya dark mode
val LocalLiquid = compositionLocalOf { true }

val tilePalette = listOf(
    Color(0xFFD7263D), Color(0xFF1B7F3B), Color(0xFF8E44FF), Color(0xFF7CB518),
    Color(0xFFFF9F1C), Color(0xFF8B5A2B), Color(0xFFC9B900), Color(0xFF0077FF),
    Color(0xFF1B9AAA), Color(0xFFB8860B), Color(0xFFE040FB), Color(0xFF0D47A1),
    Color(0xFF00C853), Color(0xFF607D8B), Color(0xFFFF6E40)
)

// Glass surface: liquid mode mein halki chamak, upar highlight aur roshan border
@Composable
fun Modifier.glass(radius: Dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return if (LocalLiquid.current) {
        this
            .clip(shape)
            .background(
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.22f), Color.White.copy(alpha = 0.04f))
                )
            )
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = Brush.verticalGradient(
                        listOf(Color.White.copy(alpha = 0.18f), Color.Transparent),
                        endY = size.height * 0.45f
                    )
                )
            }
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.65f),
                        Color.White.copy(alpha = 0.05f),
                        Color.White.copy(alpha = 0.3f)
                    )
                ),
                shape
            )
    } else {
        this
            .clip(shape)
            .background(Color(0xFF141414))
            .border(1.dp, Color.White.copy(alpha = 0.12f), shape)
    }
}

@Composable
fun LiquidPill(active: Boolean = false, onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    val tint = if (LocalLiquid.current) Color(0xFF8B6CFF).copy(alpha = 0.55f) else Color.White.copy(alpha = 0.25f)
    Row(
        Modifier
            .glass(50.dp)
            .then(if (active) Modifier.background(tint) else Modifier)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
fun GlassIcon(
    icon: ImageVector,
    description: String,
    size: Dp = 46.dp,
    iconSize: Dp = 22.dp,
    tint: Color = Color.White,
    onClick: () -> Unit
) {
    Box(
        Modifier
            .size(size)
            .glass(size / 2)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun GlassPlayButton(playing: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .size(92.dp)
            .glass(46.dp)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = if (playing) PauseIcon else PlayIcon,
            contentDescription = if (playing) "Pause" else "Play",
            tint = Color.White,
            modifier = Modifier.size(44.dp)
        )
    }
}

// Bubble jaisa thumb aur glossy tube jaisa track
@Composable
fun LiquidSlider(value: Float, onChange: (Float) -> Unit, modifier: Modifier = Modifier) {
    val v = value.coerceIn(0f, 1f)
    Slider(
        value = v,
        onValueChange = onChange,
        modifier = modifier,
        thumb = { _ ->
            Box(
                Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.radialGradient(
                            listOf(Color.White, Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.15f))
                        )
                    )
                    .border(1.dp, Color.White.copy(alpha = 0.8f), CircleShape)
            )
        },
        track = { _ ->
            Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                val r = CornerRadius(size.height / 2, size.height / 2)
                drawRoundRect(color = Color.White.copy(alpha = 0.18f), cornerRadius = r)
                drawRoundRect(
                    brush = Brush.horizontalGradient(listOf(Color.White.copy(alpha = 0.45f), Color.White)),
                    size = Size(size.width * v, size.height),
                    cornerRadius = r
                )
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.5f),
                    cornerRadius = r,
                    style = Stroke(width = 1.dp.toPx())
                )
            }
        }
    )
}

@Composable
fun LiquidNav(selected: Int, onSelect: (Int) -> Unit) {
    val labels = listOf("Library", "For You", "Browse", "Radio", "Search")
    val icons = listOf(
        Icons.Filled.MusicNote,
        Icons.Filled.Favorite,
        Icons.Filled.Explore,
        Icons.Filled.Radio,
        Icons.Filled.Search
    )
    val liquid = LocalLiquid.current
    Row(
        Modifier
            .fillMaxWidth()
            .glass(34.dp)
            .padding(6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        labels.forEachIndexed { i, label ->
            val on = i == selected
            Column(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        if (on) {
                            if (liquid) Color(0xFF8B6CFF).copy(alpha = 0.7f) else Color.White.copy(alpha = 0.2f)
                        } else {
                            Color.Transparent
                        }
                    )
                    .clickable { onSelect(i) }
                    .padding(vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(icons[i], contentDescription = label, tint = Color.White, modifier = Modifier.size(22.dp))
                Text(label, color = Color.White, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@Composable
fun FilterTile(label: String, modifier: Modifier, onClick: () -> Unit) {
    val base = tilePalette[(label.hashCode() and 0x7fffffff) % tilePalette.size]
    Box(
        modifier
            .height(96.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(listOf(base, base.copy(alpha = 0.45f))))
            .clickable(onClick = onClick)
            .padding(10.dp),
        contentAlignment = Alignment.BottomStart
    ) {
        Text(
            label,
            color = Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = 15.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MenuRow(text: String, color: Color = Color.White, onClick: () -> Unit) {
    Text(
        text = text,
        color = color,
        fontSize = 17.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 16.dp)
    )
}

@Composable
fun GlassDialog(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .glass(28.dp)
                .padding(vertical = 10.dp),
            content = content
        )
    }
}

private val PlayIcon = Icons.Filled.PlayArrow
private val PauseIcon = Icons.Filled.Pause
