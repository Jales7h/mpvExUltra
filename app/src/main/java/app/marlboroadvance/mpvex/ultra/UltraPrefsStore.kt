package app.marlboroadvance.mpvex.ultra

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

class UltraPrefsStore(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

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

    fun moveProgressKey(oldUri: String, newUri: String) {
        if (oldUri.isBlank() || newUri.isBlank() || oldUri == newUri) return
        val map = loadJsonMap(KEY_PROGRESS)
        val raw = map.remove(oldUri) ?: return
        val updated = runCatching {
            val obj = JSONObject(raw)
            obj.put("uriString", newUri)
            obj.toString()
        }.getOrDefault(raw)
        map[newUri] = updated
        saveJsonMap(KEY_PROGRESS, map)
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

    fun moveManualOverrideKey(oldKey: String, newKey: String) {
        if (oldKey.isBlank() || newKey.isBlank() || oldKey == newKey) return
        val map = loadJsonMap(KEY_OVERRIDES)
        val raw = map.remove(oldKey) ?: return
        map[newKey] = raw
        saveJsonMap(KEY_OVERRIDES, map)
    }

    fun clearManualOverride(mediaKey: String) {
        if (mediaKey.isBlank()) return
        val map = loadJsonMap(KEY_OVERRIDES)
        if (map.remove(mediaKey) != null) {
            saveJsonMap(KEY_OVERRIDES, map)
        }
    }

    fun clearAllManualOverrides() {
        prefs.edit().remove(KEY_OVERRIDES).apply()
    }

    fun clearMetadataCaches() {
        appContext.getSharedPreferences("mpvex_ultra_tmdb_cache", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
        appContext.getSharedPreferences("mpvex_ultra_tmdb_detail_cache", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .apply()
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

    fun getCustomFolders(): List<String> = loadStringList(KEY_CUSTOM_FOLDERS)

    fun addCustomFolder(path: String) {
        val clean = path.trim().trimEnd('/')
        if (clean.isBlank()) return
        val updated = (getCustomFolders() + clean).distinct()
        saveStringList(KEY_CUSTOM_FOLDERS, updated)
    }

    fun removeCustomFolder(path: String) {
        val updated = getCustomFolders().filterNot { it == path }
        saveStringList(KEY_CUSTOM_FOLDERS, updated)
    }

    fun getExcludedFolders(): List<String> = loadStringList(KEY_EXCLUDED_FOLDERS)

    fun addExcludedFolder(path: String) {
        val clean = path.trim().trimEnd('/')
        if (clean.isBlank()) return
        val existing = getExcludedFolders()
        if (existing.any { it.equals(clean, ignoreCase = true) }) return
        saveStringList(KEY_EXCLUDED_FOLDERS, existing + clean)
    }

    fun removeExcludedFolder(path: String) {
        val clean = path.trim().trimEnd('/')
        val updated = getExcludedFolders().filterNot {
            it == path || it.trimEnd('/').equals(clean, ignoreCase = true)
        }
        saveStringList(KEY_EXCLUDED_FOLDERS, updated)
    }

    private fun loadStringList(prefKey: String): List<String> {
        val raw = prefs.getString(prefKey, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val path = arr.optString(i).trim()
                    if (path.isNotBlank()) add(path)
                }
            }.distinct()
        }.getOrDefault(emptyList())
    }

    private fun saveStringList(prefKey: String, folders: List<String>) {
        val arr = JSONArray()
        folders.forEach { arr.put(it) }
        prefs.edit().putString(prefKey, arr.toString()).apply()
    }

    fun getWatchlistKeys(): Set<String> = emptySet()

    fun isHideNonMediaClips(): Boolean = prefs.getBoolean(KEY_HIDE_SHORT_CLIPS, true)

    fun setHideNonMediaClips(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_SHORT_CLIPS, enabled).apply()
    }

    fun isShowRatings(): Boolean = prefs.getBoolean(KEY_SHOW_RATINGS, true)

    fun setShowRatings(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_RATINGS, enabled).apply()
    }

    fun getGridColumns(): Int = prefs.getInt(KEY_GRID_COLUMNS, 2).coerceIn(2, 3)

    fun setGridColumns(columns: Int) {
        prefs.edit().putInt(KEY_GRID_COLUMNS, columns.coerceIn(2, 3)).apply()
    }

    fun isAdaptiveColorEnabled(): Boolean = prefs.getBoolean(KEY_ADAPTIVE_COLOR_ENABLED, true)

    fun setAdaptiveColorEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_ADAPTIVE_COLOR_ENABLED, enabled).apply()
    }

    fun isAmoledBlackEnabled(): Boolean = !isAdaptiveColorEnabled()

    fun setAmoledBlackEnabled(enabled: Boolean) {
        setAdaptiveColorEnabled(!enabled)
    }

    fun getAccentThemeMode(): String = prefs.getString(KEY_ACCENT_THEME_MODE, "adaptive") ?: "adaptive"

    fun setAccentThemeMode(mode: String) {
        prefs.edit().putString(KEY_ACCENT_THEME_MODE, mode).apply()
    }

    fun getGlowIntensity(): Int = prefs.getInt(KEY_GLOW_INTENSITY, 2).coerceIn(1, 3)

    fun setGlowIntensity(level: Int) {
        val safe = level.coerceIn(1, 3)
        prefs.edit()
            .putInt(KEY_GLOW_INTENSITY, safe)
            .putInt(
                KEY_GLOW_STRENGTH_PERCENT,
                when (safe) {
                    1 -> 30
                    3 -> 100
                    else -> 65
                }
            )
            .apply()
    }

    fun getGlowStrengthPercent(): Int {
        return if (prefs.contains(KEY_GLOW_STRENGTH_PERCENT)) {
            prefs.getInt(KEY_GLOW_STRENGTH_PERCENT, 65).coerceIn(0, 100)
        } else {
            when (getGlowIntensity()) {
                1 -> 30
                3 -> 100
                else -> 65
            }
        }
    }

    fun setGlowStrengthPercent(percent: Int) {
        val safe = percent.coerceIn(0, 100)
        val mappedLevel = when {
            safe <= 35 -> 1
            safe <= 72 -> 2
            else -> 3
        }
        prefs.edit()
            .putInt(KEY_GLOW_STRENGTH_PERCENT, safe)
            .putInt(KEY_GLOW_INTENSITY, mappedLevel)
            .apply()
    }

    fun getIgnoredUpdateVersion(): String? = prefs.getString(KEY_IGNORED_UPDATE_VERSION, null)

    fun setIgnoredUpdateVersion(version: String) {
        prefs.edit().putString(KEY_IGNORED_UPDATE_VERSION, version).apply()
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
        private const val KEY_CUSTOM_FOLDERS = "custom_scan_folders_json"
        private const val KEY_EXCLUDED_FOLDERS = "excluded_scan_folders_json"
        private const val KEY_HIDE_SHORT_CLIPS = "hide_short_clips"
        private const val KEY_SHOW_RATINGS = "show_ratings"
        private const val KEY_GRID_COLUMNS = "grid_columns"
        private const val KEY_ADAPTIVE_COLOR_ENABLED = "adaptive_color_enabled"
        private const val KEY_ACCENT_THEME_MODE = "accent_theme_mode"
        private const val KEY_GLOW_INTENSITY = "glow_intensity"
        private const val KEY_GLOW_STRENGTH_PERCENT = "glow_strength_percent"
        private const val KEY_IGNORED_UPDATE_VERSION = "ignored_update_version"
    }
}
