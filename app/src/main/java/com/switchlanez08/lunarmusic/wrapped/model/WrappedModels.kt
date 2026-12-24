package com.switchlanez08.lunarmusic.wrapped.model

import java.time.LocalDate

enum class WrappedTab(val apiParam: String, val label: String) {
    MONTH("month", "Month"),
    YEAR("year", "Year"),
    ALL_TIME("all", "All Time")
}

data class WrappedStats(
    val period: String = "Year",
    val month: Int? = null,
    val year: Int = LocalDate.now().year,
    val sourceUsed: String = "",
    val activeSources: List<String> = emptyList(),
    val warnings: List<String> = emptyList(),
    val totalMinutes: Double = 0.0,
    val totalPlays: Int = 0,
    val uniqueSongs: Int = 0,
    val uniqueArtists: Int = 0,
    val uniqueAlbums: Int = 0,
    val topSongs: List<WrappedSongItem> = emptyList(),
    val topArtists: List<WrappedArtistItem> = emptyList(),
    val topAlbums: List<WrappedAlbumItem> = emptyList(),
    val topMoods: List<WrappedShareItem> = emptyList(),
    val topGenres: List<WrappedShareItem> = emptyList(),
    val monthlyMinutes: List<Double> = emptyList(),
    val dailyMinutes: List<Double> = emptyList(),
    val yearlyMinutes: Map<String, Double> = emptyMap(),
    val peakHour: Int = 0,
    val peakDayOfWeek: String = "",
    val topMonth: String = "",
    val longestStreakDays: Int = 0,
    val topClient: String? = null
)

data class WrappedSongItem(
    val itemId: String? = null,
    val name: String = "",
    val artistName: String = "",
    val albumId: String? = null,
    val albumName: String? = null,
    val playCount: Int = 0,
    val minutes: Double = 0.0,
    val hasPrimaryImage: Boolean = false
)

data class WrappedArtistItem(
    val itemId: String? = null,
    val name: String = "",
    val playCount: Int = 0,
    val minutes: Double = 0.0,
    val hasPrimaryImage: Boolean = false
)

data class WrappedAlbumItem(
    val itemId: String? = null,
    val name: String = "",
    val artistName: String = "",
    val playCount: Int = 0,
    val minutes: Double = 0.0,
    val hasPrimaryImage: Boolean = false
)

data class WrappedShareItem(
    val name: String = "",
    val playCount: Int = 0,
    val minutes: Double = 0.0,
    val percentage: Double = 0.0
)
