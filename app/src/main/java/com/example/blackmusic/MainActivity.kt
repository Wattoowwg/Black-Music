package com.example.blackmusic

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.item
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    background = Color.Black,
                    surface = Color.Black,
                    onBackground = Color.White,
                    onSurface = Color.White,
                    primary = Color.White
                )
            ) {
                Surface(color = Color.Black, modifier = Modifier.fillMaxSize()) {
                    PlayerScreen()
                }
            }
        }
    }
}

// ---------- DATA ----------

data class Track(
    val uri: Uri,
    val albumArt: Uri,
    val title: String,
    val artist: String
)

private val junkWords = Regex(
    "(?i)\\b(mp3|320\\s*kbps|128\\s*kbps|download|pagalworld|pagalfree|djmaza|official|video|audio|lyrics?|hd|full\\s*song)\\b"
)

fun cleanTitle(raw: String): Pair<String, String> {
    var s = raw.substringBeforeLast('.')
    s = s.replace(Regex("[\\[({][^\\])}]*[\\])}]"), " ")
    s = s.replace('_', ' ')
    s = junkWords.replace(s, " ")
    s = s.replace(Regex("\\s+"), " ").trim(' ', '-', '|', '.')

    Regex("^(.+?)\\s+by\\s+(.+)$", RegexOption.IGNORE_CASE).find(s)?.let {
        return it.groupValues[1].trim() to it.groupValues[2].trim()
    }
    Regex("^(.+?)\\s+[-|]\\s+(.+)$").find(s)?.let {
        return it.groupValues[1].trim() to it.groupValues[2].trim()
    }
    return s to ""
}

fun loadTracks(context: Context): List<Track> {
    val list = mutableListOf<Track>()
    val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
    val albumArtBase = Uri.parse("content://media/external/audio/albumart")

    val projection = arrayOf(
        MediaStore.Audio.Media._ID,
        MediaStore.Audio.Media.DISPLAY_NAME,
        MediaStore.Audio.Media.ARTIST,
        MediaStore.Audio.Media.ALBUM_ID,
        MediaStore.Audio.Media.DATA
    )
    val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
    val sort = "${MediaStore.Audio.Media.TITLE} ASC"

    context.contentResolver.query(collection, projection, selection, null, sort)?.use { c ->
        val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val nameCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
        val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
        val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
        val pathCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)

        while (c.moveToNext()) {
            val name = c.getString(nameCol) ?: ""
            val path = c.getString(pathCol) ?: ""

            if (path.contains("WhatsApp", ignoreCase = true) ||
                name.startsWith("AUD-") || name.startsWith("PTT-")
            ) continue

            val id = c.getLong(idCol)
            val albumId = c.getLong(albumCol)
            val rawArtist = c.getString(artistCol)

            val (cleanT, cleanA) = cleanTitle(name)
            val artist = when {
                cleanA.isNotBlank() -> cleanA
                !rawArtist.isNullOrBlank() && rawArtist != "<unknown>" -> rawArtist
                else -> ""
            }

            list += Track(
                uri = ContentUris.withAppendedId(collection, id),
                albumArt = ContentUris.withAppendedId(albumArtBase, albumId),
                title = cleanT.ifBlank { name },
                artist = artist
            )
        }
    }
    return list
}

// ---------- UI ----------

@Composable
fun LiquidGlassPoster(art: Uri, modifier: Modifier = Modifier) {
    val shape = RoundedCornerShape(36.dp)
    Box(
        modifier
            .clip(shape)
            .border(
                1.dp,
                Brush.linearGradient(
                    listOf(
                        Color.White.copy(alpha = 0.6f),
                        Color.White.copy(alpha = 0.05f),
                        Color.White.copy(alpha = 0.3f)
                    )
                ),
                shape
            )
    ) {
        AsyncImage(
            model = art,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize().blur(80.dp).alpha(0.6f)
        )
        AsyncImage(
            model = art,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
                .clip(RoundedCornerShape(26.dp))
                .background(Color.DarkGray)
        )
        Box(
            Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.White.copy(alpha = 0.25f),
                            Color.Transparent,
                            Color.White.copy(alpha = 0.08f)
                        )
                    )
                )
        )
    }
}

@Composable
fun PlayerScreen() {
    val context = LocalContext.current
    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var permissionDenied by remember { mutableStateOf(false) }

    // Har gaane ka genre (Uri -> label). Analysis ke saath ye bharta jayega.
    val genres = remember { mutableStateMapOf<Uri, String>() }
    var selectedGenre by remember { mutableStateOf<String?>(null) }

    val permission = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) tracks = loadTracks(context) else permissionDenied = true
    }
    LaunchedEffect(Unit) { permLauncher.launch(permission) }

    val player = remember { ExoPlayer.Builder(context).build() }
    DisposableEffect(Unit) { onDispose { player.release() } }

    var current by remember { mutableIntStateOf(-1) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(false) }

    val volume = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(volume.value) { player.volume = volume.value }

    // Background mein har gaane ka genre nikalna
    LaunchedEffect(tracks) {
        for (t in tracks) {
            if (genres.containsKey(t.uri)) continue
            val g = withContext(Dispatchers.IO) { GenreClassifier.topGenre(context, t.uri) }
            genres[t.uri] = g ?: "Unknown"
        }
    }

    // Agla ya pichla gaana: usi genre ke gaano mein se
    fun pickIndex(dir: Int): Int {
        if (tracks.isEmpty()) return -1
        if (current < 0) return 0
        val g = genres[tracks[current].uri]
        val pool = if (g == null || g == "Unknown") {
            tracks.indices.toList()
        } else {
            tracks.indices.filter { genres[tracks[it].uri] == g }
        }
        val pos = pool.indexOf(current)
        if (pos == -1) return pool.first()
        return pool[(pos + dir + pool.size) % pool.size]
    }

    fun playAt(i: Int) {
        if (tracks.isEmpty() || i < 0) return
        scope.launch {
            if (current >= 0 && player.isPlaying) {
                volume.animateTo(0f, tween(350))
            }
            current = i
            player.setMediaItem(MediaItem.fromUri(tracks[i].uri))
            player.prepare()
            player.play()
            volume.snapTo(0f)
            volume.animateTo(1f, tween(700))
        }
    }

    val onEnded by rememberUpdatedState {
        if (tracks.isNotEmpty()) playAt(pickIndex(1))
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) onEnded()
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }

    LaunchedEffect(Unit) {
        while (true) {
            position = player.currentPosition
            duration = player.duration.coerceAtLeast(0L)
            playing = player.isPlaying
            delay(300)
        }
    }

    val track = tracks.getOrNull(current)
    val currentGenre = track?.let { genres[it.uri] }
    val genreList = genres.values.filter { it != "Unknown" }.distinct().sorted()
    val visibleIdx = tracks.indices.filter {
        selectedGenre == null || genres[tracks[it].uri] == selectedGenre
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(horizontal = 20.dp, vertical = 24.dp)
    ) {
        if (track != null) {
            LiquidGlassPoster(
                art = track.albumArt,
                modifier = Modifier
                    .align(Alignment.CenterHorizontally)
                    .fillMaxWidth(0.7f)
                    .aspectRatio(1f)
            )
            Spacer(Modifier.height(20.dp))
            Text(
                track.title,
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                track.artist,
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 16.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = when (currentGenre) {
                    null -> "Genre: analyse ho raha hai..."
                    "Unknown" -> "Genre: pata nahi"
                    else -> "Genre: $currentGenre"
                },
                color = Color.White.copy(alpha = 0.5f),
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(12.dp))
            Slider(
                value = if (duration > 0) position / duration.toFloat() else 0f,
                onValueChange = { player.seekTo((it * duration).toLong()) },
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.DarkGray
                )
            )
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = { playAt(pickIndex(-1)) }) {
                    Text("⏮", fontSize = 28.sp, color = Color.White)
                }
                TextButton(onClick = { if (player.isPlaying) player.pause() else player.play() }) {
                    Text(if (playing) "⏸" else "▶", fontSize = 36.sp, color = Color.White)
                }
                TextButton(onClick = { playAt(pickIndex(1)) }) {
                    Text("⏭", fontSize = 28.sp, color = Color.White)
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        when {
            permissionDenied -> Text(
                "Gaane dekhne ke liye storage ki permission dein",
                color = Color.White.copy(alpha = 0.7f)
            )
            tracks.isEmpty() -> Text(
                "Koi gaana nahi mila",
                color = Color.White.copy(alpha = 0.7f)
            )
            genres.size < tracks.size -> Text(
                "Analysis: ${genres.size} / ${tracks.size}",
                color = Color.White.copy(alpha = 0.5f),
                fontSize = 12.sp
            )
        }

        if (genreList.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = selectedGenre == null,
                        onClick = { selectedGenre = null },
                        label = { Text("Sab") }
                    )
                }
                items(genreList) { g ->
                    FilterChip(
                        selected = selectedGenre == g,
                        onClick = { selectedGenre = g },
                        label = { Text(g, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
        }

        LazyColumn(Modifier.weight(1f)) {
            items(visibleIdx) { i ->
                val t = tracks[i]
                val selected = i == current
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { playAt(i) }
                        .padding(vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AsyncImage(
                        model = t.albumArt,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.DarkGray)
                    )
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(
                            t.title,
                            color = if (selected) Color.White else Color.White.copy(alpha = 0.85f),
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            t.artist,
                            color = Color.Gray,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
