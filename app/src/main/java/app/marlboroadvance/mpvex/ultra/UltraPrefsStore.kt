package app.marlboroadvance.mpvex.ultra

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class UltraPrefsStore(context: Context) {

    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun saveProgress(
        uriString: String,
        positionMs: Long,
        durationMs: Long,
        completed: Boolean = false,
        nowEpochMs: Long = System.currentTimeMillis()
    ) {
        if (uriString.isBlank()) return
        val safeDuration = durationMs.coerceAtLeast(0L)
        val safePosition = positionMs.coerceAtLeast(0L)
        val isDone = completed || (safeDuration > 0L && safePosition.toFloat() / safeDuration.toFloat() >= 0.95f)

        val obj = JSONObject().apply {
            put("uriString", uriString)
            put("positionMs", if (isDone) safeDuration else safePosition)
            put("durationMs", safeDuration)
            put("completed", isDone)
            put("lastPlayedEpochMs", nowEpochMs)
        }

        val map = loadJsonMap(KEY_PROGRESS)
        map[uriString] = obj.toString()
        saveJsonMap(KEY_PROGRESS, map)
    }

    fun markCompleted(uriString: String, completed: Boolean) {
        val current = getProgress(uriString)
        val duration = current?.durationMs ?: 0L
        saveProgress(
            uriString = uriString,
            positionMs = if (completed) duration else 0L,
            durationMs = duration,
            completed = completed
        )
    }

    fun resetProgress(uriString: String) {
        if (uriString.isBlank()) return
        val map = loadJsonMap(KEY_PROGRESS)
        if (map.remove(uriString) != null) {
            saveJsonMap(KEY_PROGRESS, map)
        }
    }

    fun getProgress(uriString: String): PlaybackProgress? {
        if (uriString.isBlank()) return null
        val raw = loadJsonMap(KEY_PROGRESS)[uriString] ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            PlaybackProgress(
                uriString = obj.optString("uriString", uriString),
                positionMs = obj.optLong("positionMs", 0L),
                durationMs = obj.optLong("durationMs", 0L),
                completed = obj.optBoolean("completed", false),
                lastPlayedEpochMs = obj.optLong("lastPlayedEpochMs", 0L)
            )
        }.getOrNull()
    }

    fun getAllProgress(): Map<String, PlaybackProgress> {
        val map = loadJsonMap(KEY_PROGRESS)
        val result = LinkedHashMap<String, PlaybackProgress>(map.size)
        for ((uri, raw) in map) {
            runCatching {
                val obj = JSONObject(raw)
                result[uri] = PlaybackProgress(
                    uriString = obj.optString("uriString", uri),
                    positionMs = obj.optLong("positionMs", 0L),
                    durationMs = obj.optLong("durationMs", 0L),
                    completed = obj.optBoolean("completed", false),
                    lastPlayedEpochMs = obj.optLong("lastPlayedEpochMs", 0L)
                )
            }.getOrNull()
        }
        return result
    }

    fun saveManualOverride(mediaKey: String, meta: TmdbMeta) {
        if (mediaKey.isBlank()) return
        val obj = JSONObject().apply {
            put("id", meta.id)
            put("title", meta.title)
            put("posterPath", meta.posterPath ?: JSONObject.NULL)
            put("backdropPath", meta.backdropPath ?: JSONObject.NULL)
            put("overview", meta.overview ?: JSONObject.NULL)
            if (meta.voteAverage != null) put("voteAverage", meta.voteAverage) else put("voteAverage", JSONObject.NULL)
            put("year", meta.year ?: JSONObject.NULL)
            put("isManualOverride", true)
        }

        val map = loadJsonMap(KEY_OVERRIDES)
        map[mediaKey] = obj.toString()
        saveJsonMap(KEY_OVERRIDES, map)
    }

    fun clearManualOverride(mediaKey: String) {
        if (mediaKey.isBlank()) return
        val map = loadJsonMap(KEY_OVERRIDES)
        if (map.remove(mediaKey) != null) {
            saveJsonMap(KEY_OVERRIDES, map)
        }
    }

    fun getManualOverride(mediaKey: String): TmdbMeta? {
        if (mediaKey.isBlank()) return null
        val raw = loadJsonMap(KEY_OVERRIDES)[mediaKey] ?: return null
        return runCatching {
            val obj = JSONObject(raw)
            val ratingRaw = if (obj.isNull("voteAverage")) Double.NaN else obj.optDouble("voteAverage", Double.NaN)
            TmdbMeta(
                id = obj.optInt("id", -1),
                title = obj.optString("title", ""),
                posterPath = obj.optString("posterPath").takeIf { it.isNotBlank() && it != "null" },
                backdropPath = obj.optString("backdropPath").takeIf { it.isNotBlank() && it != "null" },
                overview = obj.optString("overview").takeIf { it.isNotBlank() && it != "null" },
                voteAverage = ratingRaw.takeIf { !it.isNaN() && it > 0.0 },
                year = obj.optString("year").takeIf { it.isNotBlank() && it != "null" },
                isManualOverride = true
            )
        }.getOrNull()
    }

    fun getAllManualOverrides(): Map<String, TmdbMeta> {
        val map = loadJsonMap(KEY_OVERRIDES)
        val result = LinkedHashMap<String, TmdbMeta>(map.size)
        for (key in map.keys) {
            val meta = getManualOverride(key)
            if (meta != null) result[key] = meta
        }
        return result
    }

    fun getWatchlistKeys(): Set<String> {
        val raw = prefs.getString(KEY_WATCHLIST, null) ?: return emptySet()
        return runCatching {
            val arr = JSONArray(raw)
            val out = LinkedHashSet<String>(arr.length())
            for (i in 0 until arr.length()) {
                val item = arr.optString(i, "")
                if (item.isNotBlank()) out.add(item)
            }
            out
        }.getOrElse { emptySet() }
    }

    fun isInWatchlist(mediaKey: String): Boolean {
        if (mediaKey.isBlank()) return false
        return mediaKey in getWatchlistKeys()
    }

    fun toggleWatchlist(mediaKey: String): Boolean {
        if (mediaKey.isBlank()) return false
        val current = LinkedHashSet(getWatchlistKeys())
        val added = if (current.contains(mediaKey)) {
            current.remove(mediaKey)
            false
        } else {
            current.add(mediaKey)
            true
        }
        val arr = JSONArray()
        for (k in current) {
            arr.put(k)
        }
        prefs.edit().putString(KEY_WATCHLIST, arr.toString()).apply()
        return added
    }

    private fun loadJsonMap(prefKey: String): LinkedHashMap<String, String> {
        val raw = prefs.getString(prefKey, null) ?: return LinkedHashMap()
        return runCatching {
            val root = JSONObject(raw)
            val out = LinkedHashMap<String, String>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = root.optString(k, "")
                if (v.isNotBlank()) out[k] = v
            }
            out
        }.getOrElse { LinkedHashMap() }
    }

    private fun saveJsonMap(prefKey: String, map: Map<String, String>) {
        val root = JSONObject()
        for ((k, v) in map) {
            root.put(k, v)
        }
        prefs.edit().putString(prefKey, root.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "mpvex_ultra_prefs"
        private const val KEY_PROGRESS = "playback_progress_json"
        private const val KEY_OVERRIDES = "tmdb_overrides_json"
        private const val KEY_WATCHLIST = "watchlist_keys_json"
    }
}
