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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.VolumeOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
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
}

// ---------- DATA ----------

data class Track(
    val id: String,
    val uri: Uri,
    val albumArt: Uri,
    val title: String,
    val artist: String,
    val durationMs: Long
)

sealed class ListFilter {
    object All : ListFilter()
    object Hidden : ListFilter()
    object Liked : ListFilter()
}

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
    return "%02d:%02d".format(s / 60, s % 60)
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
        MediaStore.Audio.Media.DATA,
        MediaStore.Audio.Media.DURATION
    )
    val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0"
    val sort = "${MediaStore.Audio.Media.TITLE} ASC"

    context.contentResolver.query(collection, projection, selection, null, sort)?.use { c ->
        val idCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
        val nameCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
        val artistCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
        val albumCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
        val pathCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DATA)
        val durCol = c.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)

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
                artist = artist,
                durationMs = c.getLong(durCol)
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

// ---------- UI HELPERS ----------

private val UiNavyTop = Color(0xFF00235E)
private val UiNavyBottom = Color(0xFF001237)
private val UiGrey = Color(0xFF9B9B9B)
private val UiIcon = Color(0xFFB9B3D6)
private val UiPurple = Color(0xFF8A1DFF)
private val UiPurpleBright = Color(0xFFB000FF)
private val UiDrawerSelected = Color(0xFF2A1A4A)
private val UiDivider = Color(0xFF1E1E1E)

// Purple progress bar, purple bubble thumb
@Composable
fun UiPurpleSlider(value: Float, onChange: (Float) -> Unit, modifier: Modifier = Modifier) {
    val v = value.coerceIn(0f, 1f)
    val latest = rememberUpdatedState(onChange)
    Canvas(
        modifier
            .height(24.dp)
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
        val trackH = 5.dp.toPx()
        val r = CornerRadius(trackH / 2f, trackH / 2f)
        drawRoundRect(
            color = Color(0xFFB9B7C8),
            topLeft = Offset(0f, cy - trackH / 2f),
            size = Size(size.width, trackH),
            cornerRadius = r
        )
        drawRoundRect(
            brush = Brush.horizontalGradient(listOf(Color(0xFF5A14FF), UiPurpleBright)),
            topLeft = Offset(0f, cy - trackH / 2f),
            size = Size(size.width * v, trackH),
            cornerRadius = r
        )
        drawCircle(
            color = UiPurple,
            radius = 9.dp.toPx(),
            center = Offset(size.width * v, cy)
        )
    }
}

@Composable
fun UiDialogRow(text: String, color: Color = Color.White, onClick: () -> Unit) {
    Text(
        text = text,
        color = color,
        fontSize = 16.sp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp)
    )
}

@Composable
fun DrawerItem(
    label: String,
    selected: Boolean,
    icon: ImageVector,
    iconTint: Color,
    onClick: () -> Unit
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) UiDrawerSelected else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = label, tint = iconTint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(18.dp))
        Text(label, color = Color.White, fontSize = 16.sp)
    }
}

// ---------- SCREEN ----------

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

@Composable
fun PlayerContent(player: Player) {
    val context = LocalContext.current

    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    var permissionDenied by remember { mutableStateOf(false) }
    var hiddenIds by remember { mutableStateOf(Store.hidden()) }
    var liked by remember { mutableStateOf(Store.liked()) }
    var smart by remember { mutableStateOf(Store.smart()) }
    var shuffle by remember { mutableStateOf(false) }
    var repeatOne by remember { mutableStateOf(false) }
    var muted by remember { mutableStateOf(false) }

    val genres = remember { mutableStateMapOf<String, String>() }
    val songs = remember { mutableStateMapOf<String, Boolean>() }
    val names = remember { mutableStateMapOf<String, Pair<String, String>>() }

    var showPlayer by remember { mutableStateOf(false) }
    var filter by remember { mutableStateOf<ListFilter>(ListFilter.All) }
    var currentId by remember { mutableStateOf<String?>(null) }
    var position by remember { mutableLongStateOf(0L) }
    var duration by remember { mutableLongStateOf(0L) }
    var playing by remember { mutableStateOf(false) }
    var menuTrack by remember { mutableStateOf<Track?>(null) }
    var pendingDeleteIds by remember { mutableStateOf<List<String>>(emptyList()) }

    val drawerState = rememberDrawerState(DrawerValue.Closed)
    val scope = rememberCoroutineScope()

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

    fun titleOf(t: Track): String = displayTitle(names[t.id]?.first ?: t.title)
    fun artistOf(t: Track): String = names[t.id]?.second ?: t.artist
    fun isHidden(t: Track): Boolean = t.id in hiddenIds
    fun isSong(t: Track): Boolean = songs[t.id] != false

    val playable = tracks.filter { !isHidden(it) && isSong(it) }
    val scores = remember(tracks.size, liked, genres.size, songs.size, hiddenIds) {
        scoreMap(playable, genres, liked)
    }
    val shown = tracks.filter { t ->
        when (filter) {
            ListFilter.All -> !isHidden(t) && isSong(t)
            ListFilter.Hidden -> isHidden(t)
            ListFilter.Liked -> !isHidden(t) && t.id in liked
        }
    }
    val cur = tracks.find { it.id == currentId }

    fun recordPrevious() {
        val prev = currentId ?: return
        val dur = player.duration
        val pos = player.currentPosition
        if (dur <= 0) return
        if (pos >= dur * 9 / 10) {
            Store.bumpStat(prev, 1, 0)
        } else if (pos < dur * 3 / 10) {
            Store.bumpStat(prev, 0, 1)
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

        val pos = playable.indexOfFirst { it.id == c.id }
        if (pos < 0) return playable.first()
        return playable[(pos + dir + playable.size) % playable.size]
    }

    fun playTrack(t: Track) {
        recordPrevious()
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
        player.prepare()
        player.play()
    }

    val onEndedRef = rememberUpdatedState {
        val n = nextFrom(1)
        if (n != null) playTrack(n)
    }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_ENDED) onEndedRef.value()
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

    BackHandler {
        when {
            drawerState.isOpen -> scope.launch { drawerState.close() }
            menuTrack != null -> menuTrack = null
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

    fun shareTrack(t: Track) {
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "audio/*"
            putExtra(Intent.EXTRA_STREAM, t.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(i, "Share"))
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
                Toast.makeText(context, "Delete nahi hua", Toast.LENGTH_SHORT).show()
            }
        }
    }

    fun showMessage(text: String) {
        Toast.makeText(context, text, Toast.LENGTH_SHORT).show()
    }

    // Drawer ka selection: sirf Songs aur filters kaam karte hain
    fun pickFromDrawer(label: String) {
        when (label) {
            "Songs" -> filter = ListFilter.All
            else -> showMessage("$label abhi available nahi")
        }
        scope.launch { drawerState.close() }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        drawerContent = {
            ModalDrawerSheet(
                drawerContainerColor = Color(0xFF0B0B0B),
                modifier = Modifier.width(290.dp)
            ) {
                Column(Modifier.fillMaxSize().padding(top = 8.dp)) {
                    Spacer(Modifier.height(16.dp))
                    DrawerItem("Artists", false, Icons.Filled.Person, UiIcon) {
                        pickFromDrawer("Artists")
                    }
                    DrawerItem("Albums", false, Icons.Filled.Album, UiIcon) {
                        pickFromDrawer("Albums")
                    }
                    DrawerItem(
                        "Songs",
                        filter == ListFilter.All,
                        Icons.Filled.MusicNote,
                        UiPurpleBright
                    ) {
                        pickFromDrawer("Songs")
                    }
                    DrawerItem("Folder", false, Icons.Filled.Folder, UiIcon) {
                        pickFromDrawer("Folder")
                    }
                    DrawerItem("Playlists", false, Icons.Filled.QueueMusic, UiIcon) {
                        pickFromDrawer("Playlists")
                    }
                    DrawerItem("Genre", false, Icons.Filled.Audiotrack, UiIcon) {
                        pickFromDrawer("Genre")
                    }

                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp)
                            .height(2.dp)
                            .background(UiDivider)
                    )

                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 26.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            Icons.Filled.AutoAwesome,
                            contentDescription = "Smart Mode",
                            tint = UiPurpleBright,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(Modifier.width(18.dp))
                        Text(
                            "Smart Mode",
                            color = Color.White,
                            fontSize = 16.sp,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = smart,
                            onCheckedChange = {
                                smart = it
                                Store.saveSmart(it)
                            },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = UiPurple,
                                uncheckedThumbColor = Color.White,
                                uncheckedTrackColor = Color(0xFF3A3A3A)
                            )
                        )
                    }

                    DrawerItem(
                        "Liked Songs",
                        filter == ListFilter.Liked,
                        Icons.Filled.FavoriteBorder,
                        UiIcon
                    ) {
                        filter = ListFilter.Liked
                        scope.launch { drawerState.close() }
                    }
                    DrawerItem(
                        "Hidden Songs",
                        filter == ListFilter.Hidden,
                        Icons.Filled.VisibilityOff,
                        UiIcon
                    ) {
                        filter = ListFilter.Hidden
                        scope.launch { drawerState.close() }
                    }

                    Box(
                        Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp)
                            .height(2.dp)
                            .background(UiDivider)
                    )

                    DrawerItem("Settings", false, Icons.Filled.Settings, UiIcon) {
                        showMessage("Settings abhi available nahi")
                        scope.launch { drawerState.close() }
                    }
                    DrawerItem("About", false, Icons.Filled.Info, UiIcon) {
                        showMessage("Black Music: offline music player")
                        scope.launch { drawerState.close() }
                    }
                }
            }
        }
    ) {
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            if (showPlayer && cur != null) {
                // ----- FULL PLAYER -----
                val c = cur
                val isLiked = c.id in liked

                Column(
                    Modifier
                        .fillMaxSize()
                        .background(Brush.verticalGradient(listOf(UiNavyTop, UiNavyBottom)))
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    AsyncImage(
                        model = c.albumArt,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(360.dp)
                    )

                    Column(
                        Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 24.dp, top = 14.dp, bottom = 12.dp)
                    ) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Spacer(Modifier.width(28.dp))
                            Column(
                                Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    titleOf(c),
                                    color = Color.White,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    artistOf(c),
                                    color = Color.White,
                                    fontSize = 16.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                Icons.Filled.MoreVert,
                                contentDescription = "Options",
                                tint = Color.White,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clickable { menuTrack = c }
                            )
                        }

                        Spacer(Modifier.height(28.dp))

                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(fmtTime(position), color = Color.White, fontSize = 13.sp)
                            Spacer(Modifier.width(10.dp))
                            UiPurpleSlider(
                                value = if (duration > 0) position / duration.toFloat() else 0f,
                                onChange = { player.seekTo((it * duration).toLong()) },
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(fmtTime(duration), color = Color.White, fontSize = 13.sp)
                        }

                        Spacer(Modifier.weight(1f))

                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (repeatOne) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                                contentDescription = "Repeat",
                                tint = if (repeatOne) UiPurple else UiIcon,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clickable {
                                        repeatOne = !repeatOne
                                        player.repeatMode =
                                            if (repeatOne) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
                                    }
                            )
                            Icon(
                                Icons.Filled.FastRewind,
                                contentDescription = "Back 10 seconds",
                                tint = UiPurple,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clickable {
                                        player.seekTo((player.currentPosition - 10_000L).coerceAtLeast(0L))
                                    }
                            )
                            Box(
                                Modifier
                                    .size(78.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        if (player.isPlaying) player.pause() else player.play()
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                    contentDescription = if (playing) "Pause" else "Play",
                                    tint = UiPurple,
                                    modifier = Modifier.size(64.dp)
                                )
                            }
                            Icon(
                                Icons.Filled.FastForward,
                                contentDescription = "Forward 10 seconds",
                                tint = UiPurple,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clickable {
                                        player.seekTo(player.currentPosition + 10_000L)
                                    }
                            )
                            Icon(
                                Icons.Filled.Shuffle,
                                contentDescription = "Shuffle",
                                tint = if (shuffle) UiPurple else UiIcon,
                                modifier = Modifier
                                    .size(30.dp)
                                    .clickable { shuffle = !shuffle }
                            )
                        }

                        Spacer(Modifier.weight(1f))

                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (muted) Icons.Filled.VolumeOff else Icons.Filled.VolumeUp,
                                contentDescription = "Mute",
                                tint = UiIcon,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clickable {
                                        muted = !muted
                                        player.volume = if (muted) 0f else 1f
                                    }
                            )
                            Icon(
                                imageVector = if (isLiked) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = "Like",
                                tint = if (isLiked) UiPurpleBright else UiIcon,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clickable { toggleLike(c.id) }
                            )
                            Icon(
                                Icons.Filled.Bedtime,
                                contentDescription = "Sleep timer",
                                tint = UiIcon,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clickable { showMessage("Sleep timer abhi available nahi") }
                            )
                            Icon(
                                Icons.Filled.Tune,
                                contentDescription = "Smart",
                                tint = if (smart) UiPurpleBright else UiIcon,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clickable {
                                        smart = !smart
                                        Store.saveSmart(smart)
                                    }
                            )
                            Icon(
                                Icons.Filled.Menu,
                                contentDescription = "Back to list",
                                tint = UiIcon,
                                modifier = Modifier
                                    .size(26.dp)
                                    .clickable { showPlayer = false }
                            )
                        }
                    }
                }
            } else {
                // ----- LIBRARY -----
                Column(
                    Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                        .statusBarsPadding()
                        .navigationBarsPadding()
                ) {
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp)
                    ) {
                        Icon(
                            Icons.Filled.Menu,
                            contentDescription = "Open drawer",
                            tint = Color.White,
                            modifier = Modifier
                                .size(30.dp)
                                .clickable { scope.launch { drawerState.open() } }
                        )
                    }

                    if (permissionDenied) {
                        Text(
                            "Allow storage permission to see your songs",
                            color = UiGrey,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    } else if (tracks.isEmpty()) {
                        Text(
                            "No songs found",
                            color = UiGrey,
                            fontSize = 13.sp,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        )
                    }

                    LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
                        itemsIndexed(shown, key = { _, t -> t.id }) { index, t ->
                            Column(Modifier.fillMaxWidth()) {
                                Row(
                                    Modifier
                                        .fillMaxWidth()
                                        .clickable { playTrack(t) }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AsyncImage(
                                        model = t.albumArt,
                                        contentDescription = null,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(64.dp)
                                            .border(1.dp, Color(0xFF3A3A3A))
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            titleOf(t),
                                            color = Color.White,
                                            fontSize = 17.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            artistOf(t),
                                            color = UiGrey,
                                            fontSize = 14.sp,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Column(horizontalAlignment = Alignment.End) {
                                        Box(
                                            Modifier
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(Color(0xFF2B2B2B))
                                                .padding(horizontal = 7.dp, vertical = 2.dp)
                                        ) {
                                            Text("${index + 1}", color = Color.White, fontSize = 13.sp)
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(fmtTime(t.durationMs), color = UiGrey, fontSize = 13.sp)
                                    }
                                    Spacer(Modifier.width(6.dp))
                                    Icon(
                                        Icons.Filled.MoreVert,
                                        contentDescription = "Options",
                                        tint = UiGrey,
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clickable { menuTrack = t }
                                    )
                                }
                                Box(
                                    Modifier
                                        .fillMaxWidth()
                                        .height(1.dp)
                                        .background(UiDivider)
                                )
                            }
                        }
                    }

                    val cc = cur
                    if (cc != null) {
                        val idx = shown.indexOfFirst { it.id == cc.id }
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .background(Color(0xFF262220))
                                .clickable { showPlayer = true }
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = cc.albumArt,
                                contentDescription = null,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(52.dp)
                                    .border(1.dp, Color(0xFF3A3A3A))
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    titleOf(cc),
                                    color = Color.White,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    artistOf(cc),
                                    color = UiGrey,
                                    fontSize = 14.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (idx >= 0) {
                                Box(
                                    Modifier
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(Color(0xFF3A3530))
                                        .padding(horizontal = 6.dp, vertical = 3.dp)
                                ) {
                                    Text(
                                        "${idx + 1}/${shown.size}",
                                        color = Color.White,
                                        fontSize = 12.sp
                                    )
                                }
                                Spacer(Modifier.width(10.dp))
                            }
                            Icon(
                                Icons.Filled.SkipPrevious,
                                contentDescription = "Previous",
                                tint = Color.White,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clickable {
                                        val p = nextFrom(-1)
                                        if (p != null) playTrack(p)
                                    }
                            )
                            Icon(
                                imageVector = if (playing) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (playing) "Pause" else "Play",
                                tint = Color.White,
                                modifier = Modifier
                                    .size(40.dp)
                                    .clickable {
                                        if (player.isPlaying) player.pause() else player.play()
                                    }
                            )
                            Icon(
                                Icons.Filled.SkipNext,
                                contentDescription = "Next",
                                tint = Color.White,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clickable {
                                        val n = nextFrom(1)
                                        if (n != null) playTrack(n)
                                    }
                            )
                        }
                    }
                }
            }

            // ----- Track options dialog -----
            val mt = menuTrack
            if (mt != null) {
                Dialog(onDismissRequest = { menuTrack = null }) {
                    Column(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color(0xFF1C1C1C))
                            .padding(vertical = 8.dp)
                    ) {
                        Text(
                            titleOf(mt),
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp)
                        )
                        UiDialogRow(if (mt.id in liked) "Unlike" else "Like") {
                            toggleLike(mt.id)
                            menuTrack = null
                        }
                        UiDialogRow(if (filter == ListFilter.Hidden) "Unhide" else "Hide") {
                            setHidden(mt.id, filter != ListFilter.Hidden)
                            menuTrack = null
                        }
                        UiDialogRow("Share") {
                            shareTrack(mt)
                            menuTrack = null
                        }
                        UiDialogRow("Delete", color = Color(0xFFFF453A)) {
                            menuTrack = null
                            deleteTrack(mt)
                        }
                    }
                }
            }
        }
    }
}
