package com.example.blackmusic

import android.Manifest
import android.app.Activity
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Forward30
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Replay30
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val PurpleStart = Color(0xFFB394FF)
private val PurpleEnd = Color(0xFF6A3DF0)
private val purpleBrush = Brush.linearGradient(listOf(PurpleStart, PurpleEnd))

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        Store.init(this)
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

// ---------- STORE ----------

object Store {
    private const val PREFS = "blackmusic_store"
    private lateinit var prefs: SharedPreferences

    fun init(context: Context) {
        if (!::prefs.isInitialized) {
            prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        }
    }

    private fun obj(key: String): JSONObject =
        try {
            JSONObject(prefs.getString(key, "{}") ?: "{}")
        } catch (e: Exception) {
            JSONObject()
        }

    private fun write(key: String, o: JSONObject) {
        prefs.edit().putString(key, o.toString()).apply()
    }

    fun darkMode(): Boolean = prefs.getBoolean("dark", false)

    fun saveDarkMode(v: Boolean) {
        prefs.edit().putBoolean("dark", v).apply()
    }

    fun smart(): Boolean = prefs.getBoolean("smart", false)

    fun saveSmart(v: Boolean) {
        prefs.edit().putBoolean("smart", v).apply()
    }

    fun hidden(): Set<String> = obj("hidden").keys().asSequence().toSet()

    fun saveHidden(ids: Set<String>) {
        val o = JSONObject()
        ids.forEach { o.put(it, true) }
        write("hidden", o)
    }

    fun liked(): Set<String> = obj("liked").keys().asSequence().toSet()

    fun saveLiked(ids: Set<String>) {
        val o = JSONObject()
        ids.forEach { o.put(it, true) }
        write("liked", o)
    }

    fun allStats(): Map<String, Pair<Int, Int>> {
        val o = obj("stats")
        return o.keys().asSequence().associateWith { k ->
            val v = o.optJSONObject(k)
            (v?.optInt("p", 0) ?: 0) to (v?.optInt("s", 0) ?: 0)
        }
    }

    fun bumpStat(id: String, plays: Int, skips: Int) {
        val o = obj("stats")
        val cur = o.optJSONObject(id) ?: JSONObject()
        cur.put("p", cur.optInt("p", 0) + plays)
        cur.put("s", cur.optInt("s", 0) + skips)
        o.put(id, cur)
        write("stats", o)
    }

    fun analysis(id: String): Pair<String, Boolean>? {
        val v = obj("analysis").optJSONObject(id) ?: return null
        return v.optString("g", "") to v.optBoolean("s", false)
    }

    fun saveAnalysis(id: String, genre: String, isSong: Boolean) {
        val o = obj("analysis")
        o.put(id, JSONObject().put("g", genre).put("s", isSong))
        write("analysis", o)
    }

    fun names(id: String): Pair<String, String>? {
        val a = obj("names").optJSONArray(id) ?: return null
        return a.optString(0) to a.optString(1)
    }

    fun saveName(id: String, title: String, artist: String) {
        val o = obj("names")
        o.put(id, JSONArray().put(title).put(artist))
        write("names", o)
    }

    fun renames(): Map<String, String> {
        val o = obj("renames")
        return o.keys().asSequence().associateWith { o.optString(it) }
    }

    fun saveRenames(map: Map<String, String>) {
        val o = JSONObject()
        map.forEach { (k, v) -> o.put(k, v) }
        write("renames", o)
    }

    fun playlists(): Map<String, List<String>> {
        val o = obj("playlists")
        return o.keys().asSequence().associateWith { k ->
            val a = o.optJSONArray(k) ?: JSONArray()
            (0 until a.length()).map { a.optString(it) }
        }
    }

    fun savePlaylists(map: Map<String, List<String>>) {
        val o = JSONObject()
        map.forEach { (k, v) -> o.put(k, JSONArray(v)) }
        write("playlists", o)
    }
}

// ---------- DATA ----------

data class Track(
    val id: String,
    val uri: Uri,
    val albumArt: Uri,
    val title: String,
    val artist: String
)

sealed class ListFilter {
    object All : ListFilter()
    object Hidden : ListFilter()
    object Liked : ListFilter()
    data class Playlist(val name: String) : ListFilter()
}

private enum class Mode { None, Menu, AddPlaylist, NewPlaylist, Rename, About, Categories }

private val junkWords = Regex(
    "(?i)\\b(mp3|320\\s*kbps|128\\s*kbps|download|pagalworld|pagalfree|djmaza|official|video|audio|lyrics?|hd|full\\s*song)\\b"
)

fun hasEmoji(s: String): Boolean {
    var i = 0
    while (i < s.length) {
        val cp = s.codePointAt(i)
        if (cp in 0x1F000..0x1FAFF ||
            cp in 0x2600..0x27BF ||
            cp in 0x2300..0x23FF ||
            cp in 0x2B00..0x2BFF ||
            cp == 0xFE0F
        ) return true
        i += Character.charCount(cp)
    }
    return false
}

fun stripDigits(s: String): String =
    s.replace(Regex("[0-9]+"), " ")
        .replace(Regex("\\s+"), " ")
        .trim(' ', '-', '|', '.', '_', ':', '(', ')', '[', ']')

fun displayTitle(s: String): String = stripDigits(s).ifBlank { "Untitled" }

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

fun fmtTime(ms: Long): String {
    val s = ms.coerceAtLeast(0L) / 1000
    return "%d:%02d".format(s / 60, s % 60)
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

            val rawArtist = c.getString(artistCol)
            if (hasEmoji(name) || hasEmoji(rawArtist ?: "")) continue

            val id = c.getLong(idCol)
            val albumId = c.getLong(albumCol)
            val uri = ContentUris.withAppendedId(collection, id)

            val (cleanT, cleanA) = cleanTitle(name)
            val artist = when {
                cleanA.isNotBlank() -> cleanA
                !rawArtist.isNullOrBlank() && rawArtist != "<unknown>" -> rawArtist
                else -> ""
            }

            list += Track(
                id = uri.toString(),
                uri = uri,
                albumArt = ContentUris.withAppendedId(albumArtBase, albumId),
                title = displayTitle(cleanT.ifBlank { name }),
                artist = artist
            )
        }
    }
    return list
}

// Smart score: pasand, sune aur skip ke hisaab se, aur genre ke hisaab se
fun scoreMap(tracks: List<Track>, genres: Map<String, String>, liked: Set<String>): Map<String, Float> {
    val st = Store.allStats()
    val bonus = HashMap<String, Float>()
    for (t in tracks) {
        val g = genres[t.id]?.takeIf { it.isNotBlank() && it != "Unknown" } ?: continue
        val (p, s) = st[t.id] ?: (0 to 0)
        val add = (if (t.id in liked) 3f else 0f) + p * 0.5f - s
        bonus[g] = (bonus[g] ?: 0f) + add
    }
    return tracks.associate { t ->
        val (p, s) = st[t.id] ?: (0 to 0)
        val g = genres[t.id]?.takeIf { it.isNotBlank() && it != "Unknown" }
        val gs = if (g != null) (bonus[g] ?: 0f) else 0f
        t.id to (gs + (if (t.id in liked) 5f else 0f) + p - s * 2f)
    }
}

// ---------- BACKGROUND, ALBUM, PROGRESS, MINI PLAYER ----------

// Poori screen ka blurred background
@Composable
fun Backdrop(art: Uri?, sharp: Boolean) {
    val liquid = LocalLiquid.current
    val inf = rememberInfiniteTransition(label = "bg")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "phase"
    )

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        if (liquid && art != null) {
            AsyncImage(
                model = art,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .then(if (sharp) Modifier else Modifier.blur(70.dp))
                    .alpha(if (sharp) 0.85f else 0.6f)
            )
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val a = phase * 2f * PI.toFloat()
                val c1 = Offset(w * (0.5f + 0.35f * sin(a)), h * (0.3f + 0.2f * cos(a)))
                val c2 = Offset(w * (0.5f - 0.3f * cos(a)), h * (0.7f + 0.15f * sin(a)))
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0x55B394FF), Color.Transparent), center = c1, radius = w),
                    radius = w,
                    center = c1
                )
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0x556A3DF0), Color.Transparent), center = c2, radius = w),
                    radius = w,
                    center = c2
                )
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            if (sharp) {
                                listOf(
                                    Color.Black.copy(alpha = 0.35f),
                                    Color.Black.copy(alpha = 0.15f),
                                    Color.Black.copy(alpha = 0.9f)
                                )
                            } else {
                                listOf(Color.Black.copy(alpha = 0.25f), Color.Black.copy(alpha = 0.6f))
                            }
                        )
                    )
            )
        }
    }
}

// Album poster. Dark mode mein grayscale.
@Composable
fun AlbumArt(art: Uri, grayscale: Boolean, modifier: Modifier = Modifier) {
    val cf: ColorFilter? =
        if (grayscale) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null
    Box(
        modifier
            .clip(RoundedCornerShape(24.dp))
            .background(Color(0xFF1A1A1A))
    ) {
        AsyncImage(
            model = art,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = cf,
            modifier = Modifier.fillMaxSize()
        )
    }
}

// Library ka progress bar: white, bubble thumb
@Composable
fun ProgressBar(value: Float, onChange: (Float) -> Unit, modifier: Modifier = Modifier) {
    val v = value.coerceIn(0f, 1f)
    val latest = rememberUpdatedState(onChange)
    Canvas(
        modifier
            .fillMaxWidth()
            .height(28.dp)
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
        val cy = size.height / 2f
        val trackH = 6.dp.toPx()
        val radius = CornerRadius(trackH / 2f, trackH / 2f)
        drawRoundRect(
            color = Color.White.copy(alpha = 0.2f),
            topLeft = Offset(0f, cy - trackH / 2f),
            size = Size(size.width, trackH),
            cornerRadius = radius
        )
        drawRoundRect(
            color = Color.White,
            topLeft = Offset(0f, cy - trackH / 2f),
            size = Size(size.width * v, trackH),
            cornerRadius = radius
        )
        drawCircle(
            color = Color.White,
            radius = 8.dp.toPx(),
            center = Offset(size.width * v, cy)
        )
    }
}

// Neeche ka mini player
@Composable
fun MiniPlayer(
    title: String,
    artist: String,
    art: Uri,
    playing: Boolean,
    shuffle: Boolean,
    repeatOne: Boolean,
    onOpen: () -> Unit,
    onShuffle: () -> Unit,
    onPrev: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onRepeat: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .glass(34.dp)
            .clickable(onClick = onOpen)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AsyncImage(
            model = art,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color.DarkGray)
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(
                title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                artist,
                color = Color.White.copy(alpha = 0.6f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            Modifier
                .size(30.dp)
                .clip(CircleShape)
                .clickable(onClick = onShuffle),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                Icons.Filled.Shuffle,
                contentDescription = "Shuffle",
                tint = if (shuffle) PurpleStart else Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp)
            )
        }
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable(onClick = onPrev),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Box(
            Modifier
                .size(54.dp)
                .clip(CircleShape)
                .background(purpleBrush)
                .clickable(onClick = onPlayPause),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                contentDescription = if (playing) "Pause" else "Play",
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
        }
        Box(
            Modifier
                .size(32.dp)
                .clip(CircleShape)
                .clickable(onClick = onNext),
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(22.dp))
        }
        Box(
            Modifier
                .size(30.dp)
                .clip(CircleShape)
                .clickable(onClick = onRepeat),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (repeatOne) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                contentDescription = "Repeat",
                tint = if (repeatOne) PurpleStart else Color.White.copy(alpha = 0.7f),
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

// ---------- SCREEN (player service se connect) ----------

@Composable
fun PlayerScreen() {
    val context = LocalContext.current
    var controller by remember { mutableStateOf<Player?>(null) }

    DisposableEffect(Unit) {
        val token = SessionToken(context, ComponentName(context, MusicService::class.java))
        val future = MediaController.Builder(context, token).buildAsync()
        future.addListener(
            { controller = future.get() },
            ContextCompat.getMainExecutor(context)
        )
        onDispose { MediaController.releaseFuture(future) }
    }

    val p = controller
    if (p != null) {
        PlayerContent(p)
    } else {
        Box(Modifier.fillMaxSize().background(Color.Black))
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlayerContent(player: Player) {
    val context = LocalContext.current

    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var permissionDenied by remember { mutableStateOf(false) }
    var dark by remember { mutableStateOf(Store.darkMode()) }

    var hiddenIds by remember { mutableStateOf(Store.hidden()) }
    var liked by remember { mutableStateOf(Store.liked()) }
    var smart by remember { mutableStateOf(Store.smart()) }
    var renames by remember { mutableStateOf(Store.renames()) }
    var playlists by remember { mutableStateOf(Store.playlists()) }
    var shuffle by remember { mutableStateOf(false) }
    var repeatOne by remember { mutableStateOf(false) }

    val listState = rememberLazyListState()
    val wave = rememberWaveState(listState)

    var controlsTopPx by remember { mutableFloatStateOf(0f) }
    val bottomEdge = if (controlsTopPx > 0f) controlsTopPx else 100_000f

    val speeds = remember { listOf(1f, 1.25f, 1.5f, 2f, 0.75f) }
    val speedLabels = remember { listOf("1x", "1.25x", "1.5x", "2x", "0.75x") }
    var speedIdx by remember { mutableIntStateOf(0) }

    val genres = remember { mutableStateMapOf<String, String>() }
    val songs = remember { mutableStateMapOf<String, Boolean>() }
    val names = remember { mutableStateMapOf<String, Pair<String, String>>() }

    var showPlayer by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf<ListFilter>(ListFilter.All) }
    var currentId by remember { mutableStateOf<String?>(null) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(false) }

    var target by remember { mutableStateOf<Track?>(null) }
    var mode by remember { mutableStateOf(Mode.None) }
    var renameText by remember { mutableStateOf("") }
    var newPlaylistName by remember { mutableStateOf("") }
    var pendingDeleteIds by remember { mutableStateOf<List<String>>(emptyList()) }

    val volume = remember { Animatable(1f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(volume.value) { player.volume = volume.value }

    val deleteLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val ids = pendingDeleteIds.toSet()
            val cid = currentId
            if (cid != null && cid in ids) {
                player.stop()
                currentId = null
            }
            tracks = tracks.filterNot { it.id in ids }
        }
        pendingDeleteIds = emptyList()
    }

    val notifLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { }

    val permission = if (Build.VERSION.SDK_INT >= 33) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) tracks = loadTracks(context) else permissionDenied = true
        if (Build.VERSION.SDK_INT >= 33) {
            notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    LaunchedEffect(Unit) { permLauncher.launch(permission) }

    LaunchedEffect(tracks) {
        for (t in tracks) {
            if (songs.containsKey(t.id)) continue
            val cached = Store.analysis(t.id)
            if (cached != null && cached.first.isNotBlank()) {
                genres[t.id] = cached.first
                songs[t.id] = cached.second
                continue
            }
            val r = withContext(Dispatchers.IO) { GenreClassifier.analyse(context, t.uri) }
            val g = r.genre ?: "Unknown"
            genres[t.id] = g
            songs[t.id] = r.isSong
            if (r.genre != null || r.isSong) Store.saveAnalysis(t.id, g, r.isSong)
        }
    }

    LaunchedEffect(tracks) {
        for (t in tracks) {
            if (names.containsKey(t.id)) continue
            val cached = Store.names(t.id)
            if (cached != null) {
                names[t.id] = cached
                continue
            }
            val r = withContext(Dispatchers.IO) { NameResolver.resolve(t.title, t.artist) }
            if (r != null) {
                names[t.id] = r
                Store.saveName(t.id, r.first, r.second)
            }
        }
    }

    fun titleOf(t: Track): String =
        displayTitle(renames[t.id] ?: names[t.id]?.first ?: t.title)

    fun artistOf(t: Track): String = names[t.id]?.second ?: t.artist
    fun isHidden(t: Track): Boolean = t.id in hiddenIds
    fun isSong(t: Track): Boolean = songs[t.id] != false

    val playable = tracks.filter { !isHidden(it) && isSong(it) }
    val scores = remember(tracks.size, liked, genres.size, songs.size, hiddenIds) {
        scoreMap(playable, genres, liked)
    }
    val shown = tracks.filter { t ->
        when (val f = filter) {
            ListFilter.All -> !isHidden(t) && isSong(t)
            ListFilter.Hidden -> isHidden(t)
            ListFilter.Liked -> !isHidden(t) && t.id in liked
            is ListFilter.Playlist -> !isHidden(t) && t.id in (playlists[f.name] ?: emptyList())
        }
    }
    val playlistNames = playlists.keys.sorted()
    val cur = tracks.find { it.id == currentId }
    val listItems: List<Track> = shown

    val tiles: List<Pair<String, ListFilter>> = buildList<Pair<String, ListFilter>> {
        add("All" to ListFilter.All)
        if (liked.isNotEmpty()) add("Liked" to ListFilter.Liked)
        if (hiddenIds.isNotEmpty()) add("Hidden" to ListFilter.Hidden)
        playlistNames.forEach { add("Playlist: $it" to ListFilter.Playlist(it)) }
    }

    fun recordPrevious() {
        val prev = currentId ?: return
        val dur = player.duration
        val pos = player.currentPosition
        if (dur <= 0) return
        when {
            pos >= dur * 9 / 10 -> Store.bumpStat(prev, 1, 0)
            pos < dur * 3 / 10 -> Store.bumpStat(prev, 0, 1)
        }
    }

    fun nextFrom(dir: Int): Track? {
        if (playable.isEmpty()) return null
        val c = tracks.find { it.id == currentId } ?: return playable.first()

        if (shuffle) {
            val others = playable.filter { it.id != c.id }
            return others.randomOrNull() ?: playable.first()
        }

        if (smart && dir > 0) {
            val others = playable.filter { it.id != c.id }
            if (others.isEmpty()) return playable.first()
            return others.shuffled().maxByOrNull { scores[it.id] ?: 0f }
        }

        val g = genres[c.id]?.takeIf { it.isNotBlank() && it != "Unknown" }
        val group = if (g == null) playable else playable.filter { genres[it.id] == g }
        val list = if (group.isEmpty()) playable else group
        val pos = list.indexOfFirst { it.id == c.id }
        if (pos < 0) return list.first()
        return list[(pos + dir + list.size) % list.size]
    }

    fun playTrack(t: Track) {
        scope.launch {
            recordPrevious()
            if (currentId != null && player.isPlaying) {
                volume.animateTo(0f, tween(350))
            }
            currentId = t.id
            val item = MediaItem.Builder()
                .setUri(t.uri)
                .setMediaId(t.id)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(titleOf(t))
                        .setArtist(artistOf(t))
                        .setArtworkUri(t.albumArt)
                        .build()
                )
                .build()
            player.setMediaItem(item)
            player.setPlaybackSpeed(speeds[speedIdx])
            player.prepare()
            player.play()
            volume.snapTo(0f)
            volume.animateTo(1f, tween(700))
        }
    }

    val onEnded by rememberUpdatedState {
        val n = nextFrom(1)
        if (n != null) playTrack(n)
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

    fun closeMenu() {
        mode = Mode.None
        target = null
    }

    BackHandler {
        when {
            mode != Mode.None -> closeMenu()
            showPlayer -> showPlayer = false
            filter != ListFilter.All -> filter = ListFilter.All
            else -> (context as? Activity)?.moveTaskToBack(true)
        }
    }

    fun setHidden(id: String, hide: Boolean) {
        val s = hiddenIds.toMutableSet()
        if (hide) s.add(id) else s.remove(id)
        hiddenIds = s
        Store.saveHidden(s)
    }

    fun toggleLike(id: String) {
        val s = liked.toMutableSet()
        if (id in s) s.remove(id) else s.add(id)
        liked = s
        Store.saveLiked(s)
    }

    fun cycleSpeed() {
        speedIdx = (speedIdx + 1) % speeds.size
        player.setPlaybackSpeed(speeds[speedIdx])
    }

    fun shareTrack(t: Track) {
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "audio/*"
            putExtra(Intent.EXTRA_STREAM, t.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(i, "Share"))
    }

    fun addToPlaylist(name: String, id: String) {
        val m = playlists.toMutableMap()
        val list = (m[name] ?: emptyList()).toMutableList()
        if (id !in list) list.add(id)
        m[name] = list
        playlists = m
        Store.savePlaylists(m)
    }

    fun saveRename(t: Track, value: String) {
        val m = renames.toMutableMap()
        val v = value.trim()
        if (v.isEmpty() || v == t.title) m.remove(t.id) else m[t.id] = v
        renames = m
        Store.saveRenames(m)
    }

    fun deleteTrack(t: Track) {
        if (Build.VERSION.SDK_INT >= 30) {
            val pi = MediaStore.createDeleteRequest(context.contentResolver, listOf(t.uri))
            pendingDeleteIds = listOf(t.id)
            deleteLauncher.launch(IntentSenderRequest.Builder(pi.intentSender).build())
        } else {
            try {
                context.contentResolver.delete(t.uri, null, null)
                tracks = tracks.filterNot { it.id == t.id }
            } catch (e: Exception) {
                // Delete nahi hua
            }
        }
    }

    val fieldColors = TextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedContainerColor = Color.Transparent,
        unfocusedContainerColor = Color.Transparent,
        cursorColor = Color.White,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent
    )

    val liquid = !dark
    val isPlayerOpen = showPlayer && cur != null
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val statusTopPx = with(LocalDensity.current) { statusTop.toPx() }

    CompositionLocalProvider(LocalLiquid provides liquid) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (isPlayerOpen && cur != null) {
                // ----- FULL PLAYER -----
                Backdrop(art = cur.albumArt, sharp = true)

                Column(
                    Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 10.dp)
                ) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Black Music",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp
                        )
                        Icon(
                            Icons.Filled.MoreVert,
                            contentDescription = "Options",
                            tint = Color.White,
                            modifier = Modifier
                                .size(28.dp)
                                .clickable { mode = Mode.Categories }
                        )
                    }

                    Spacer(Modifier.weight(1f))

                    if (!liquid) {
                        AlbumArt(
                            art = cur.albumArt,
                            grayscale = true,
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .fillMaxWidth(0.7f)
                                .aspectRatio(1f)
                        )
                        Spacer(Modifier.height(16.dp))
                    }

                    LiquidPill(onClick = {
                        target = cur
                        mode = Mode.About
                    }) {
                        Text("About", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Spacer(Modifier.height(12.dp))

                    val isLiked = cur.id in liked
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(
                                titleOf(cur),
                                color = Color.White,
                                fontSize = 24.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                artistOf(cur),
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        GlassBubble(
                            art = cur.albumArt,
                            icon = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            description = if (isLiked) "Unlike" else "Like",
                            bubbleSize = 48.dp,
                            iconSize = 24.dp,
                            tint = if (isLiked) Color(0xFFFF453A) else Color.White
                        ) { toggleLike(cur.id) }
                    }
                    Spacer(Modifier.height(12.dp))

                    TubeProgressBar(
                        value = if (duration > 0) position / duration.toFloat() else 0f,
                        onChange = { player.seekTo((it * duration).toLong()) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(fmtTime(position), color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                        Text(
                            "-" + fmtTime(duration - position),
                            color = Color.White.copy(alpha = 0.6f),
                            fontSize = 12.sp
                        )
                    }
                    Spacer(Modifier.height(16.dp))

                    // Control bubbles
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        GlassBubble(
                            art = cur.albumArt,
                            icon = Icons.Filled.Replay30,
                            description = "Back 30 seconds",
                            bubbleSize = 56.dp,
                            iconSize = 26.dp
                        ) {
                            player.seekTo((player.currentPosition - 30_000L).coerceAtLeast(0L))
                        }
                        GlassBubble(
                            art = cur.albumArt,
                            icon = Icons.Filled.SkipPrevious,
                            description = "Previous",
                            bubbleSize = 56.dp,
                            iconSize = 26.dp
                        ) {
                            val p = nextFrom(-1)
                            if (p != null) playTrack(p)
                        }
                        GlassBubble(
                            art = cur.albumArt,
                            icon = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            description = if (playing) "Pause" else "Play",
                            bubbleSize = 84.dp,
                            iconSize = 38.dp
                        ) {
                            if (player.isPlaying) player.pause() else player.play()
                        }
                        GlassBubble(
                            art = cur.albumArt,
                            icon = Icons.Filled.SkipNext,
                            description = "Next",
                            bubbleSize = 56.dp,
                            iconSize = 26.dp
                        ) {
                            val n = nextFrom(1)
                            if (n != null) playTrack(n)
                        }
                        GlassBubble(
                            art = cur.albumArt,
                            icon = Icons.Filled.Forward30,
                            description = "Forward 30 seconds",
                            bubbleSize = 56.dp,
                            iconSize = 26.dp
                        ) {
                            player.seekTo(player.currentPosition + 30_000L)
                        }
                    }
                    Spacer(Modifier.height(16.dp))

                    // Neeche ki row: speed, smart, share, cast, more
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        LiquidPill(onClick = { cycleSpeed() }) {
                            Text(
                                speedLabels[speedIdx],
                                color = Color.White,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        LiquidPill(active = smart, onClick = {
                            smart = !smart
                            Store.saveSmart(smart)
                        }) {
                            Icon(
                                Icons.Filled.AutoAwesome,
                                contentDescription = "Smart",
                                tint = Color.White,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(3.dp))
                            Text("Smart", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        }
                        GlassBubble(
                            art = cur.albumArt,
                            icon = Icons.Filled.Share,
                            description = "Share",
                            bubbleSize = 42.dp,
                            iconSize = 18.dp
                        ) { shareTrack(cur) }
                        GlassBubble(
                            art = cur.albumArt,
                            icon = Icons.Filled.Cast,
                            description = "Cast",
                            bubbleSize = 42.dp,
                            iconSize = 18.dp
                        ) {
                            Toast.makeText(context, "Cast is not available yet", Toast.LENGTH_SHORT).show()
                        }
                        GlassBubble(
                            art = cur.albumArt,
                            icon = Icons.Filled.MoreHoriz,
                            description = "More",
                            bubbleSize = 42.dp,
                            iconSize = 18.dp
                        ) {
                            mode = Mode.Categories
                        }
                    }
                }
            } else {
                // ----- LIBRARY -----
                Backdrop(art = cur?.albumArt, sharp = false)

                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = statusTop + 96.dp,
                        bottom = navBottom + 230.dp
                    )
                ) {
                    if (permissionDenied) {
                        item {
                            Text(
                                "Allow storage permission to see your songs",
                                color = Color.White.copy(alpha = 0.7f),
                                fontSize = 13.sp
                            )
                        }
                    } else if (tracks.isEmpty()) {
                        item {
                            Text("No songs found", color = Color.White.copy(alpha = 0.7f), fontSize = 13.sp)
                        }
                    }

                    itemsIndexed(listItems, key = { _, t -> t.id }) { index, t ->
                        val selected = t.id == currentId
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                // topLimit = screen ka top (0). topBand = status bar + 60px.
                                // Row status bar mein dakhil hote hi dhundli aur chhoti hokar dip hogi.
                                .waterRow(listState, wave, index, 0f, statusTopPx + 60f, bottomEdge, 40f)
                                .glass(26.dp)
                                .combinedClickable(
                                    onClick = { playTrack(t) },
                                    onLongClick = {
                                        target = t
                                        mode = Mode.Menu
                                    }
                                )
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = t.albumArt,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color.DarkGray)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    titleOf(t),
                                    color = Color.White,
                                    fontSize = 17.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    artistOf(t),
                                    color = Color.White.copy(alpha = 0.6f),
                                    fontSize = 13.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            GlassIcon(Icons.Filled.MoreHoriz, "Options", size = 38.dp, iconSize = 18.dp) {
                                target = t
                                mode = Mode.Menu
                            }
                        }
                    }
                }

                // Upar ka header (rows isse upar rehti hain)
                Row(
                    Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Black Music",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 28.sp
                    )
                    GlassIcon(Icons.Filled.MoreHoriz, "Categories", size = 40.dp, iconSize = 20.dp) {
                        mode = Mode.Categories
                    }
                }

                // Neeche: progress bar aur mini player (list ki bottom limit)
                Column(
                    Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .onGloballyPositioned { controlsTopPx = it.positionInRoot().y }
                        .navigationBarsPadding()
                        .padding(start = 20.dp, end = 20.dp, bottom = 12.dp, top = 6.dp)
                ) {
                    val cc = cur
                    if (cc != null) {
                        ProgressBar(
                            value = if (duration > 0) position / duration.toFloat() else 0f,
                            onChange = { player.seekTo((it * duration).toLong()) },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(fmtTime(position), color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)
                            Text(
                                "-" + fmtTime(duration - position),
                                color = Color.White.copy(alpha = 0.6f),
                                fontSize = 12.sp
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        MiniPlayer(
                            title = titleOf(cc),
                            artist = artistOf(cc),
                            art = cc.albumArt,
                            playing = playing,
                            shuffle = shuffle,
                            repeatOne = repeatOne,
                            onOpen = { showPlayer = true },
                            onShuffle = { shuffle = !shuffle },
                            onPrev = {
                                val p = nextFrom(-1)
                                if (p != null) playTrack(p)
                            },
                            onPlayPause = {
                                if (player.isPlaying) player.pause() else player.play()
                            },
                            onNext = {
                                val n = nextFrom(1)
                                if (n != null) playTrack(n)
                            },
                            onRepeat = {
                                repeatOne = !repeatOne
                                player.repeatMode = if (repeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                            }
                        )
                    }
                }
            }

            // ----- Categories (3 dots) -----
            if (mode == Mode.Categories) {
                GlassDialog(onDismiss = { closeMenu() }) {
                    Text(
                        "Choose a category",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp)
                    )
                    tiles.chunked(3).forEach { row ->
                        Row(
                            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 5.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            row.forEach { (label, f) ->
                                FilterTile(label, Modifier.weight(1f)) {
                                    filter = f
                                    closeMenu()
                                }
                            }
                            repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
                        }
                    }
                    MenuRow(if (dark) "Liquid mode" else "Dark mode") {
                        dark = !dark
                        Store.saveDarkMode(dark)
                        closeMenu()
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }

            // ----- Track menu, about, playlist aur rename -----
            val menuTrack = target
            if (menuTrack != null && mode == Mode.Menu) {
                GlassDialog(onDismiss = { closeMenu() }) {
                    Text(
                        titleOf(menuTrack),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp)
                    )
                    MenuRow(if (menuTrack.id in liked) "Unlike" else "Like") {
                        toggleLike(menuTrack.id)
                        closeMenu()
                    }
                    MenuRow("Add to playlist") { mode = Mode.AddPlaylist }
                    MenuRow(if (filter == ListFilter.Hidden) "Unhide" else "Hide") {
                        setHidden(menuTrack.id, filter != ListFilter.Hidden)
                        closeMenu()
                    }
                    MenuRow("Rename") {
                        renameText = titleOf(menuTrack)
                        mode = Mode.Rename
                    }
                    MenuRow("Delete", color = Color(0xFFFF453A)) {
                        closeMenu()
                        deleteTrack(menuTrack)
                    }
                }
            }

            if (menuTrack != null && mode == Mode.About) {
                val st = Store.allStats()[menuTrack.id] ?: (0 to 0)
                GlassDialog(onDismiss = { closeMenu() }) {
                    Text(
                        titleOf(menuTrack),
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp)
                    )
                    Text(
                        "Full plays: ${st.first}",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp)
                    )
                    Text(
                        "Skipped: ${st.second}",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp)
                    )
                    Text(
                        if (menuTrack.id in liked) "You liked this song" else "Not in your liked songs",
                        color = Color.White.copy(alpha = 0.8f),
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp)
                    )
                    MenuRow("Close", color = Color(0xFF64D2FF)) { closeMenu() }
                }
            }

            if (menuTrack != null && mode == Mode.AddPlaylist) {
                GlassDialog(onDismiss = { closeMenu() }) {
                    Text(
                        "Choose a playlist",
                        color = Color.White.copy(alpha = 0.7f),
                        fontSize = 14.sp,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp)
                    )
                    playlistNames.forEach { name ->
                        MenuRow(name) {
                            addToPlaylist(name, menuTrack.id)
                            closeMenu()
                        }
                    }
                    MenuRow("+ New playlist", color = Color(0xFF64D2FF)) {
                        newPlaylistName = ""
                        mode = Mode.NewPlaylist
                    }
                }
            }

            if (menuTrack != null && mode == Mode.NewPlaylist) {
                GlassDialog(onDismiss = { closeMenu() }) {
                    Text(
                        "New playlist",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp)
                    )
                    TextField(
                        value = newPlaylistName,
                        onValueChange = { newPlaylistName = it },
                        singleLine = true,
                        placeholder = { Text("Enter a name") },
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    )
                    MenuRow("Save", color = Color(0xFF64D2FF)) {
                        val n = newPlaylistName.trim()
                        if (n.isNotEmpty()) addToPlaylist(n, menuTrack.id)
                        closeMenu()
                    }
                }
            }

            if (menuTrack != null && mode == Mode.Rename) {
                GlassDialog(onDismiss = { closeMenu() }) {
                    Text(
                        "Rename",
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp)
                    )
                    TextField(
                        value = renameText,
                        onValueChange = { renameText = it },
                        singleLine = true,
                        colors = fieldColors,
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
                    )
                    MenuRow("Save", color = Color(0xFF64D2FF)) {
                        saveRename(menuTrack, renameText)
                        closeMenu()
                    }
                }
            }
        }
    }
}
