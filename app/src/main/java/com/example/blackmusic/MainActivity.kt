package com.example.blackmusic

import android.Manifest
import android.app.Activity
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
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay30
import androidx.compose.material.icons.filled.Forward30
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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

// ---------- STORE (phone mein permanent save) ----------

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
        return v.optString("g", "Unknown") to v.optBoolean("s", false)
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
    data class Genre(val name: String) : ListFilter()
    data class Playlist(val name: String) : ListFilter()
}

private enum class Mode { None, Menu, AddPlaylist, NewPlaylist, Rename, About }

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

            val id = c.getLong(idCol)
            val albumId = c.getLong(albumCol)
            val rawArtist = c.getString(artistCol)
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
                title = cleanT.ifBlank { name },
                artist = artist
            )
        }
    }
    return list
}

// ---------- UI HELPERS ----------

fun Modifier.glass(dark: Boolean, radius: Dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .background(
            if (dark) {
                Brush.verticalGradient(listOf(Color(0xFF161616), Color(0xFF0A0A0A)))
            } else {
                Brush.verticalGradient(
                    listOf(Color.White.copy(alpha = 0.24f), Color.White.copy(alpha = 0.06f))
                )
            }
        )
        .border(
            1.dp,
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.5f), Color.White.copy(alpha = 0.05f))
            ),
            shape
        )
}

@Composable
fun Backdrop(art: Uri?, dark: Boolean) {
    if (dark || art == null) {
        Box(Modifier.fillMaxSize().background(Color.Black))
    } else {
        Box(Modifier.fillMaxSize()) {
            AsyncImage(
                model = art,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().blur(100.dp).alpha(0.5f)
            )
            Box(
                Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.35f), Color.Black.copy(alpha = 0.92f))
                        )
                    )
            )
        }
    }
}

@Composable
fun AlbumArt(art: Uri, dark: Boolean, modifier: Modifier = Modifier) {
    val grayscale: ColorFilter? =
        if (dark) ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) }) else null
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
            colorFilter = grayscale,
            modifier = Modifier.matchParentSize().blur(80.dp).alpha(0.5f)
        )
        AsyncImage(
            model = art,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            colorFilter = grayscale,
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
fun GlassDialog(dark: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .glass(dark, 28.dp)
                .padding(vertical = 10.dp),
            content = content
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

// Pill ke andar kuch bhi rakh sakte hain: text, icon ya dono
@Composable
fun Pill(active: Boolean = false, onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier
            .clip(RoundedCornerShape(50))
            .background(Color.White.copy(alpha = if (active) 0.28f else 0.12f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content
    )
}

@Composable
fun PillButton(label: String, active: Boolean = false, onClick: () -> Unit) {
    Pill(active = active, onClick = onClick) {
        Text(label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
fun PillIcon(icon: ImageVector, description: String, onClick: () -> Unit) {
    Pill(onClick = onClick) {
        Icon(icon, contentDescription = description, tint = Color.White, modifier = Modifier.size(20.dp))
    }
}

// ---------- SCREEN ----------

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PlayerScreen() {
    val context = LocalContext.current

    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var permissionDenied by remember { mutableStateOf(false) }
    var dark by remember { mutableStateOf(Store.darkMode()) }

    var hiddenIds by remember { mutableStateOf(Store.hidden()) }
    var liked by remember { mutableStateOf(Store.liked()) }
    var smart by remember { mutableStateOf(Store.smart()) }
    var renames by remember { mutableStateOf(Store.renames()) }
    var playlists by remember { mutableStateOf(Store.playlists()) }

    val speeds = remember { listOf(1f, 1.25f, 1.5f, 2f, 0.75f) }
    val speedLabels = remember { listOf("1x", "1.25x", "1.5x", "2x", "0.75x") }
    var speedIdx by remember { mutableIntStateOf(0) }

    val genres = remember { mutableStateMapOf<String, String>() }
    val songs = remember { mutableStateMapOf<String, Boolean>() }
    val names = remember { mutableStateMapOf<String, Pair<String, String>>() }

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

    val player = remember { ExoPlayer.Builder(context).build() }
    DisposableEffect(Unit) { onDispose { player.release() } }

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

    LaunchedEffect(tracks) {
        for (t in tracks) {
            if (songs.containsKey(t.id)) continue
            val cached = Store.analysis(t.id)
            if (cached != null) {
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

    fun titleOf(t: Track): String = renames[t.id] ?: names[t.id]?.first ?: t.title
    fun artistOf(t: Track): String = names[t.id]?.second ?: t.artist
    fun isHidden(t: Track): Boolean = t.id in hiddenIds
    fun isSong(t: Track): Boolean = songs[t.id] != false

    val playable = tracks.filter { !isHidden(it) && isSong(it) }
    val shown = tracks.filter { t ->
        when (val f = filter) {
            ListFilter.All -> !isHidden(t) && isSong(t)
            ListFilter.Hidden -> isHidden(t)
            ListFilter.Liked -> !isHidden(t) && t.id in liked
            is ListFilter.Genre -> !isHidden(t) && isSong(t) && genres[t.id] == f.name
            is ListFilter.Playlist -> !isHidden(t) && t.id in (playlists[f.name] ?: emptyList())
        }
    }
    val genreNames = playable.mapNotNull { genres[it.id] }
        .filter { it != "Unknown" }.distinct().sorted()
    val playlistNames = playlists.keys.sorted()
    val cur = tracks.find { it.id == currentId }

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

        if (smart && dir > 0) {
            val others = playable.filter { it.id != c.id }
            if (others.isEmpty()) return playable.first()
            val st = Store.allStats()

            val bonus = HashMap<String, Float>()
            for (t in playable) {
                val g = genres[t.id] ?: continue
                if (g == "Unknown") continue
                val (p, s) = st[t.id] ?: (0 to 0)
                val add = (if (t.id in liked) 3f else 0f) + p * 0.5f - s * 1f
                bonus[g] = (bonus[g] ?: 0f) + add
            }
            fun score(t: Track): Float {
                val (p, s) = st[t.id] ?: (0 to 0)
                val g = genres[t.id]
                val genreScore = if (g != null) (bonus[g] ?: 0f) else 0f
                return genreScore + (if (t.id in liked) 5f else 0f) + p - s * 2f
            }
            return others.shuffled().maxByOrNull { score(it) }
        }

        val g = genres[c.id]
        val group = if (g == null || g == "Unknown") playable else playable.filter { genres[it.id] == g }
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
            player.setMediaItem(MediaItem.fromUri(t.uri))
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
                // Delete nahi hua, kuch nahi badla
            }
        }
    }

    val fieldColors = TextFieldDefaults.colors(
        focusedTextColor = Color.White,
        unfocusedTextColor = Color.White,
        focusedContainerColor = Color.White.copy(alpha = 0.08f),
        unfocusedContainerColor = Color.White.copy(alpha = 0.05f),
        cursorColor = Color.White,
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent
    )

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Backdrop(art = cur?.albumArt, dark = dark)

        Column(
            Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 20.dp)
        ) {
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Black Music", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                PillButton(if (dark) "Liquid" else "Dark") {
                    dark = !dark
                    Store.saveDarkMode(dark)
                }
            }
            Spacer(Modifier.height(16.dp))

            if (cur != null) {
                val curId = cur.id
                val isLiked = curId in liked

                AlbumArt(
                    art = cur.albumArt,
                    dark = dark,
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .fillMaxWidth(0.78f)
                        .aspectRatio(1f)
                )
                Spacer(Modifier.height(16.dp))

                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    PillButton("About") {
                        target = cur
                        mode = Mode.About
                    }
                }
                Spacer(Modifier.height(12.dp))

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            titleOf(cur),
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            artistOf(cur),
                            color = Color.White.copy(alpha = 0.7f),
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Box(
                        Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable { toggleLike(curId) },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (isLiked) "Pasand se hatayein" else "Pasand karein",
                            tint = if (isLiked) Color(0xFFFF453A) else Color.White,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
                Spacer(Modifier.height(10.dp))

                Slider(
                    value = if (duration > 0) position / duration.toFloat() else 0f,
                    onValueChange = { player.seekTo((it * duration).toLong()) },
                    colors = SliderDefaults.colors(
                        thumbColor = Color.White,
                        activeTrackColor = Color.White,
                        inactiveTrackColor = Color.White.copy(alpha = 0.2f)
                    )
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(fmtTime(position), color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp)
                    Text(
                        "-" + fmtTime(duration - position),
                        color = Color.White.copy(alpha = 0.5f),
                        fontSize = 12.sp
                    )
                }
                Spacer(Modifier.height(10.dp))

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        player.seekTo((player.currentPosition - 30_000L).coerceAtLeast(0L))
                    }) {
                        Icon(
                            Icons.Filled.Replay30,
                            contentDescription = "30 second peeche",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                    Box(
                        Modifier
                            .size(76.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.15f))
                            .clickable { if (player.isPlaying) player.pause() else player.play() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (playing) "Pause" else "Play",
                            tint = Color.White,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                    IconButton(onClick = {
                        player.seekTo(player.currentPosition + 30_000L)
                    }) {
                        Icon(
                            Icons.Filled.Forward30,
                            contentDescription = "30 second aage",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))

                Row(
                    Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Pill(onClick = { cycleSpeed() }) {
                        Text(speedLabels[speedIdx], color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    Pill(active = smart, onClick = {
                        smart = !smart
                        Store.saveSmart(smart)
                    }) {
                        Icon(
                            Icons.Filled.AutoAwesome,
                            contentDescription = "Smart",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Smart", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
                    }
                    PillIcon(Icons.Filled.Share, "Share") { shareTrack(cur) }
                    PillIcon(Icons.Filled.Cast, "Cast") {
                        Toast.makeText(context, "Cast abhi available nahi", Toast.LENGTH_SHORT).show()
                    }
                    PillIcon(Icons.Filled.MoreHoriz, "Aur options") {
                        target = cur
                        mode = Mode.Menu
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            if (permissionDenied) {
                Text("Gaane dekhne ke liye storage ki permission dein", color = Color.White.copy(alpha = 0.7f))
            } else if (tracks.isEmpty()) {
                Text("Koi gaana nahi mila", color = Color.White.copy(alpha = 0.7f))
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filter == ListFilter.All,
                        onClick = { filter = ListFilter.All },
                        label = { Text("Sab") }
                    )
                }
                if (liked.isNotEmpty()) {
                    item {
                        FilterChip(
                            selected = filter == ListFilter.Liked,
                            onClick = { filter = ListFilter.Liked },
                            label = { Text("Pasand (${liked.size})") }
                        )
                    }
                }
                if (hiddenIds.isNotEmpty()) {
                    item {
                        FilterChip(
                            selected = filter == ListFilter.Hidden,
                            onClick = { filter = ListFilter.Hidden },
                            label = { Text("Chhupe (${hiddenIds.size})") }
                        )
                    }
                }
                items(genreNames) { g ->
                    FilterChip(
                        selected = filter == ListFilter.Genre(g),
                        onClick = { filter = ListFilter.Genre(g) },
                        label = { Text(g, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
                items(playlistNames) { p ->
                    FilterChip(
                        selected = filter == ListFilter.Playlist(p),
                        onClick = { filter = ListFilter.Playlist(p) },
                        label = { Text(p, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                    )
                }
            }
            Spacer(Modifier.height(8.dp))

            LazyColumn(Modifier.weight(1f)) {
                items(shown, key = { it.id }) { t ->
                    val selected = t.id == currentId
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .combinedClickable(
                                onClick = { playTrack(t) },
                                onLongClick = {
                                    target = t
                                    mode = Mode.Menu
                                }
                            )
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
                                titleOf(t),
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.85f),
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                artistOf(t),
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

        val menuTrack = target
        if (menuTrack != null && mode == Mode.Menu) {
            GlassDialog(dark = dark, onDismiss = { closeMenu() }) {
                Text(
                    titleOf(menuTrack),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp)
                )
                MenuRow(if (menuTrack.id in liked) "Pasand se hatayein" else "Pasand karein") {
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
            GlassDialog(dark = dark, onDismiss = { closeMenu() }) {
                Text(
                    titleOf(menuTrack),
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp)
                )
                Text(
                    "Genre: ${genres[menuTrack.id] ?: "pata nahi"}",
                    color = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp)
                )
                Text(
                    "Poora suna: ${st.first} baar",
                    color = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp)
                )
                Text(
                    "Skip kiya: ${st.second} baar",
                    color = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp)
                )
                Text(
                    if (menuTrack.id in liked) "Aap ko ye gaana pasand hai" else "Pasand mein shamil nahi",
                    color = Color.White.copy(alpha = 0.8f),
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 4.dp)
                )
                MenuRow("Band karein", color = Color(0xFF64D2FF)) { closeMenu() }
            }
        }

        if (menuTrack != null && mode == Mode.AddPlaylist) {
            GlassDialog(dark = dark, onDismiss = { closeMenu() }) {
                Text(
                    "Playlist chunein",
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
                MenuRow("+ Naya playlist", color = Color(0xFF64D2FF)) {
                    newPlaylistName = ""
                    mode = Mode.NewPlaylist
                }
            }
        }

        if (menuTrack != null && mode == Mode.NewPlaylist) {
            GlassDialog(dark = dark, onDismiss = { closeMenu() }) {
                Text(
                    "Naya playlist",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp)
                )
                TextField(
                    value = newPlaylistName,
                    onValueChange = { newPlaylistName = it },
                    singleLine = true,
                    placeholder = { Text("Naam likhein") },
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
            GlassDialog(dark = dark, onDismiss = { closeMenu() }) {
                Text(
                    "Naam badlein",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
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
