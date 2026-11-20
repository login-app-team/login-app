package com.example.login_team.common

enum class ContentType(val label: String) {
    TV("드라마"),
    MOVIE("영화")
}

enum class ArchiveStatus(val label: String) {
    COMPLETED("기록 완료"),
    WATCHING("기록 중")
}

data class ArchiveItem(
    val id: String,
    val type: ContentType,
    val title: String,
    val status: ArchiveStatus,
    val updatedAt: String,
    val posterRes: Int,
    val year: String = "2026",
    val genre: String = "",
    val synopsis: String = "",
    val contentId: Int = 0,
    val posterUrl: String? = null
) {
    val posterHeight: Int
        get() = when (id) {
            "tv-1" -> 149
            "tv-2", "tv-6", "tv-9", "tv-12" -> 147
            "tv-3", "tv-10" -> 143
            "tv-11" -> 145
            else -> 146
        }
}
