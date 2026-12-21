package app.marlboroadvance.mpvex.ultra

import java.util.Locale

object MediaParser {

    private val seasonEpisodeRegex = Regex(
        pattern = """(?i)\b(?:s(\d{1,2})[._ -]?e(\d{1,3})|(\d{1,2})x(\d{1,3}))\b"""
    )
    private val episodeOnlyRegex = Regex(
        pattern = """(?i)\b(?:ep(?:isode)?[._ -]?|e)(\d{1,3})\b"""
    )
    private val noiseRegex = Regex(
        pattern = """(?i)\b(2160p|1080p|720p|480p|web-?dl|webrip|bluray|brrip|hdrip|x264|x265|hevc|av1|aac|ddp5?\.?1|10bit|dual.?audio|hindi|eng|sub|esub|yts|rarbg)\b"""
    )

    data class ParsedMedia(
        val kind: MediaKind,
        val cleanTitle: String,
        val seriesKey: String?,
        val seasonNumber: Int?,
        val episodeNumber: Int?
    )

    fun parse(fileName: String, folderName: String? = null): ParsedMedia {
        val withoutExt = fileName.substringBeforeLast('.', fileName)
        val normalized = withoutExt.replace('.', ' ').replace('_', ' ')

        val seMatch = seasonEpisodeRegex.find(normalized)
        val epMatch = if (seMatch == null) episodeOnlyRegex.find(normalized) else null

        val season = seMatch?.let { (it.groupValues[1].ifEmpty { it.groupValues[3] }).toIntOrNull() }
        val episode = when {
            seMatch != null -> (seMatch.groupValues[2].ifEmpty { seMatch.groupValues[4] }).toIntOrNull()
            epMatch != null -> epMatch.groupValues[1].toIntOrNull()
            else -> null
        }

        val cutIndex = seMatch?.range?.first ?: epMatch?.range?.first ?: normalized.length
        val rawTitle = normalized.substring(0, cutIndex)
        val cleanTitle = cleanTitle(rawTitle).ifBlank { cleanTitle(normalized) }

        val isSeries = season != null || episode != null || looksLikeSeriesFolder(folderName)
        val seriesSource = if (isSeries && !folderName.isNullOrBlank() && !isGenericFolder(folderName)) {
            cleanTitle(folderName)
        } else {
            cleanTitle
        }

        val seriesKey = if (isSeries) {
            seriesSource.lowercase(Locale.ROOT).replace(Regex("""[^a-z0-9]+"""), "_").trim('_')
        } else {
            null
        }

        val kind = if (isSeries) MediaKind.SERIES_EPISODE else MediaKind.MOVIE

        return ParsedMedia(
            kind = kind,
            cleanTitle = cleanTitle,
            seriesKey = seriesKey,
            seasonNumber = season,
            episodeNumber = episode
        )
    }

    fun groupSeries(items: List<MediaItem>): List<SeriesGroup> {
        return items
            .filter { it.kind == MediaKind.SERIES_EPISODE && !it.seriesKey.isNullOrBlank() }
            .groupBy { it.seriesKey!! }
            .map { (key, episodes) ->
                val sorted = episodes.sortedWith(
                    compareBy<MediaItem> { it.seasonNumber ?: Int.MAX_VALUE }
                        .thenBy { it.episodeNumber ?: Int.MAX_VALUE }
                        .thenBy { it.displayTitle }
                )
                val title = sorted.firstOrNull()?.displayTitle ?: key
                SeriesGroup(
                    key = key,
                    title = title,
                    episodes = sorted,
                    tmdb = sorted.firstNotNullOfOrNull { it.tmdb }
                )
            }
            .sortedBy { it.title.lowercase(Locale.ROOT) }
    }

    private fun cleanTitle(input: String): String {
        return input
            .replace(Regex("""[\[\]()]"""), " ")
            .replace(noiseRegex, " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun looksLikeSeriesFolder(folderName: String?): Boolean {
        if (folderName.isNullOrBlank()) return false
        return Regex("""(?i)\b(season|s\d{1,2}|episodes?|anime|series)\b""").containsMatchIn(folderName)
    }

    private fun isGenericFolder(folderName: String): Boolean {
        val lower = folderName.trim().lowercase(Locale.ROOT)
        return lower in setOf("download", "downloads", "movies", "video", "videos", "dcim", "telegram")
    }
}
