package com.example.blackmusic

import android.util.Log
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

// MusicBrainz se gaane ka sahi naam dhoondhta hai (free, bina API key)
object NameResolver {

    private const val TAG = "NameResolver"
    private const val MIN_SCORE = 90

    private val cache = HashMap<String, Pair<String, String>>()
    private val lock = Mutex()
    private var lastCall = 0L

    // Ye suspend function hai, background (IO) thread par chalayein
    suspend fun resolve(rawTitle: String, rawArtist: String): Pair<String, String>? {
        val key = "$rawTitle|$rawArtist"
        return lock.withLock {
            cache[key]?.let { return@withLock it }

            // MusicBrainz ki limit: ek second mein ek request
            val wait = 1100L - (System.currentTimeMillis() - lastCall)
            if (wait > 0) delay(wait)

            val result = try {
                query(rawTitle, rawArtist)
            } catch (e: Exception) {
                Log.e(TAG, "lookup failed for $rawTitle", e)
                null
            }
            lastCall = System.currentTimeMillis()
            if (result != null) cache[key] = result
            result
        }
    }

    private fun query(title: String, artist: String): Pair<String, String>? {
        if (title.isBlank()) return null

        val lucene = buildString {
            append("recording:\"").append(clean(title)).append("\"")
            if (artist.isNotBlank()) {
                append(" AND artist:\"").append(clean(artist)).append("\"")
            }
        }
        val url = "https://musicbrainz.org/ws/2/recording/?query=" +
                URLEncoder.encode(lucene, "UTF-8") + "&fmt=json&limit=3"

        val conn = URL(url).openConnection() as HttpURLConnection
        return try {
            conn.setRequestProperty("User-Agent", "BlackMusic/1.0 (personal app)")
            conn.setRequestProperty("Accept", "application/json")
            conn.connectTimeout = 8000
            conn.readTimeout = 8000

            if (conn.responseCode != 200) return null
            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val recs = JSONObject(body).optJSONArray("recordings") ?: return null

            for (i in 0 until recs.length()) {
                val rec = recs.getJSONObject(i)
                if (rec.optInt("score", 0) < MIN_SCORE) continue
                val name = rec.optString("title").trim()
                val credit = rec.optJSONArray("artist-credit")
                    ?.optJSONObject(0)
                    ?.optString("name")
                    ?.trim()
                    .orEmpty()
                if (name.isNotBlank()) return name to credit.ifBlank { artist }
            }
            null
        } finally {
            conn.disconnect()
        }
    }

    private fun clean(s: String) = s.replace("\"", "").trim()
}
