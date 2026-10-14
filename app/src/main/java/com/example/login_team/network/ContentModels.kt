package com.example.login_team.network

import com.example.login_team.common.ContentData
import com.example.login_team.common.ContentType

data class ContentSummary(
    val contentId: Int,
    val tmdbId: Int? = null,
    val title: String = "",
    val contentType: String? = null,
    val releaseDate: String? = null,
    val releaseYear: Int? = null,
    val genre: String? = null,
    val genres: String? = null,
    val overview: String? = null,
    val posterUrl: String? = null,
    val popularity: Double? = null,
    val voteAverage: Double? = null
)

data class ContentsResponse(
    val contents: List<ContentSummary> = emptyList(),
    val page: Int = 0,
    val size: Int = 0,
    val totalElements: Int = 0,
    val totalPages: Int = 0,
    val hasNext: Boolean = false,
    val sort: String? = null
)

fun ContentSummary.toContentType(): ContentType =
    if (contentType == "MOVIE") ContentType.MOVIE else ContentType.TV

fun ContentSummary.toFormattedReleaseDate(): String =
    releaseDate?.replace("-", ".") ?: releaseYear?.toString() ?: ""

// TMDB 장르명(영문/국문 혼재)을 화면에 보여줄 한글 라벨로 통일
private val genreKoreanNames = mapOf(
    "action" to "액션",
    "adventure" to "모험",
    "animation" to "애니메이션",
    "comedy" to "코미디",
    "crime" to "범죄",
    "documentary" to "다큐멘터리",
    "drama" to "드라마",
    "family" to "가족",
    "fantasy" to "판타지",
    "history" to "역사",
    "horror" to "공포",
    "music" to "음악",
    "mystery" to "미스터리",
    "romance" to "로맨스",
    "science fiction" to "SF",
    "sci-fi & fantasy" to "SF",
    "tv movie" to "TV 영화",
    "thriller" to "스릴러",
    "war" to "전쟁",
    "war & politics" to "전쟁",
    "western" to "서부",
    "action & adventure" to "액션",
    "kids" to "키즈",
    "news" to "뉴스",
    "reality" to "예능",
    "soap" to "드라마",
    "talk" to "토크쇼"
)

// 장르 중 "애니메이션"/"예능(리얼리티·토크)" 성격이면 영화·드라마 대신 더 정확한 콘텐츠 유형 라벨로 보여준다
private val animationGenreHints = listOf("animation", "애니메이션", "애니")
private val varietyGenreHints = listOf("reality", "talk", "예능", "리얼리티", "토크쇼")

private fun translateGenre(raw: String): String {
    val trimmed = raw.trim()
    return genreKoreanNames[trimmed.lowercase()] ?: trimmed
}

fun ContentSummary.toTypeLabel(): String {
    val rawGenres = (genres ?: genre).orEmpty().lowercase()
    return when {
        animationGenreHints.any { rawGenres.contains(it) } -> "애니"
        varietyGenreHints.any { rawGenres.contains(it) } -> "예능"
        contentType == "MOVIE" -> "영화"
        else -> "드라마"
    }
}

// 첫 번째 장르만 칩으로 노출 (피그마: 콘텐츠 유형/연도 칩 옆에 장르 칩 1개)
fun ContentSummary.toDisplayGenre(): String? =
    (genres ?: genre)?.split(",")?.map { it.trim() }?.firstOrNull { it.isNotEmpty() }?.let(::translateGenre)

fun ContentSummary.toContentData(): ContentData = ContentData(
    title = title,
    releaseDate = toFormattedReleaseDate(),
    description = overview ?: "",
    cast = emptyList(),
    posterRes = 0,
    type = toContentType(),
    posterUrl = posterUrl,
    contentId = contentId
)
