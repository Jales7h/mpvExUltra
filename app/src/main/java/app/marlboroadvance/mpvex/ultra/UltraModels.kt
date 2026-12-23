package app.marlboroadvance.mpvex.ultra

enum class MediaKind {
    MOVIE,
    SERIES_EPISODE,
    OTHER
}

data class CastMember(
    val id: Int,
    val name: String,
    val character: String = "",
    val profilePath: String? = null
)

data class TmdbEpisodeMeta(
    val seasonNumber: Int,
    val episodeNumber: Int,
    val name: String,
    val overview: String? = null,
    val airDate: String? = null,
    val runtimeMinutes: Int? = null,
    val voteAverage: Double? = null,
    val stillPath: String? = null
)

data class TmdbDetails(
    val id: Int,
    val genres: List<String> = emptyList(),
    val runtimeMinutes: Int? = null,
    val releaseDate: String? = null,
    val voteAverage: Double? = null,
    val cast: List<CastMember> = emptyList(),
    val seasons: List<TmdbSeasonSummary> = emptyList()
)

data class TmdbSeasonSummary(
    val seasonNumber: Int,
    val name: String,
    val episodeCount: Int,
    val posterPath: String? = null
)

data class TmdbMeta(
    val id: Int,
    val title: String,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val overview: String? = null,
    val voteAverage: Double? = null,
    val year: String? = null,
    val isManualOverride: Boolean = false
)

data class PlaybackProgress(
    val uriString: String,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val completed: Boolean = false,
    val lastPlayedEpochMs: Long = 0L
) {
    val progressFraction: Float
        get() = when {
            completed -> 1f
            durationMs > 0L -> (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
            else -> 0f
        }

    val isInProgress: Boolean
        get() = !completed && positionMs > 15_000L && (durationMs <= 0L || progressFraction < 0.95f)
}

data class MediaItem(
    val id: String,
    val uriString: String,
    val fileName: String,
    val displayTitle: String,
    val kind: MediaKind,
    val sizeBytes: Long = 0L,
    val durationMs: Long = 0L,
    val seriesKey: String? = null,
    val seasonNumber: Int? = null,
    val episodeNumber: Int? = null,
    val tmdb: TmdbMeta? = null,
    val progress: PlaybackProgress? = null,
    val folderName: String = "",
    val folderPath: String = ""
)

data class SeriesGroup(
    val key: String,
    val title: String,
    val episodes: List<MediaItem>,
    val tmdb: TmdbMeta? = null
) {
    val episodeCount: Int get() = episodes.size
}

data class FolderGroup(
    val key: String,
    val name: String,
    val path: String,
    val videos: List<MediaItem>
) {
    val videoCount: Int get() = videos.size
}

data class UltraLibraryState(
    val isLoading: Boolean = false,
    val movies: List<MediaItem> = emptyList(),
    val series: List<SeriesGroup> = emptyList(),
    val folders: List<FolderGroup> = emptyList(),
    val continueWatching: List<MediaItem> = emptyList(),
    val watchlistKeys: Set<String> = emptySet(),
    val errorMessage: String? = null
)
