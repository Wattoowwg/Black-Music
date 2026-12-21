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
import androidx.compose.ui.platform.LocalContext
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

// Poori screen ka blurred background. Library ke liye zyada dark.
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
                    .alpha(if (sharp) 0.85f else 0.4f)
            )
            Canvas(Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val a = phase * 2f * PI.toFloat()
                val c1 = Offset(w * (0.5f + 0.35f * sin(a)), h * (0.3f + 0.2f * cos(a)))
                val c2 = Offset(w * (0.5f - 0.3f * cos(a)), h * (0.7f + 0.15f * sin(a)))
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0x33B394FF), Color.Transparent), center = c1, radius = w),
                    radius = w,
                    center = c1
                )
                drawCircle(
                    brush = Brush.radialGradient(listOf(Color(0x336A3DF0), Color.Transparent), center = c2, radius = w),
                    radius = w,
                    center = c2
                )
            }
            val overlayColors = if (sharp) {
                listOf(
                    Color.Black.copy(alpha = 0.35f),
                    Color.Black.copy(alpha = 0.15f),
                    Color.Black.copy(alpha = 0.9f)
                )
            } else {
                listOf(Color.Black.copy(alpha = 0.6f), Color.Black.copy(alpha = 0.85f))
            }
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(overlayColors))
            )
        }
    }
