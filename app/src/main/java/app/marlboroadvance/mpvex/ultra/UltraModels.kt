package app.marlboroadvance.mpvex.ultra

enum class MediaKind {
    MOVIE,
    SERIES_EPISODE,
    OTHER
}

data class TmdbMeta(
    val id: Int,
    val title: String,
    val posterPath: String? = null,
    val backdropPath: String? = null,
    val overview: String? = null,
    val voteAverage: Double? = null,
    val year: String? = null
)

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
    val tmdb: TmdbMeta? = null
)

data class SeriesGroup(
    val key: String,
    val title: String,
    val episodes: List<MediaItem>,
    val tmdb: TmdbMeta? = null
) {
    val episodeCount: Int get() = episodes.size
}

data class UltraLibraryState(
    val isLoading: Boolean = false,
    val movies: List<MediaItem> = emptyList(),
    val series: List<SeriesGroup> = emptyList(),
    val errorMessage: String? = null
)
