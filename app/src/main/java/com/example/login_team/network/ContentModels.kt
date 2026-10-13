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

fun ContentSummary.toPrimaryGenre(): String =
    (genres ?: genre)?.split(",")?.firstOrNull()?.trim() ?: ""

fun ContentSummary.toContentData(): ContentData = ContentData(
    title = title,
    releaseDate = toFormattedReleaseDate(),
    description = overview ?: "",
    cast = emptyList(),
    posterRes = 0,
    type = toContentType(),
    posterUrl = posterUrl
)
