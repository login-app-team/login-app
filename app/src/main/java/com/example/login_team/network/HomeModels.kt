package com.example.login_team.network

import com.example.login_team.common.ContentData
import com.example.login_team.common.ContentType

// ─── 홈 화면 (GET /api/home) ───

data class HomeUser(
    // userId는 서버에서 int 또는 string으로 올 수 있어 타입이 불안정하다. 세션의 userId를
    // 이미 갖고 있으므로 여기서는 받지 않는다 (Gson 타입 불일치로 파싱이 깨지는 걸 피함).
    val nickname: String? = null
)

data class HomeRecentRecord(
    val recordId: String? = null,
    val recordType: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val recentRecordAt: String? = null,
    val contentId: Int = 0,
    val title: String = "",
    val posterUrl: String? = null,
    val releaseYear: Int? = null,
    val episodeNumber: Int? = null,
    val contentType: String? = null,
    val description: String = "",
    val detailPath: String? = null
)

data class HomeContentSummary(
    val contentId: Int = 0,
    val title: String = "",
    val posterUrl: String? = null,
    val contentType: String? = null,
    val releaseYear: Int? = null,
    val genre: String? = null,
    val genres: String? = null,
    val detailPath: String? = null
)

// HomeContentSummary + 추천 전용 필드 (allOf). Gson은 필드명만 맞으면 되므로 한 클래스로 합친다.
data class HomeRecommendedContent(
    val contentId: Int = 0,
    val title: String = "",
    val posterUrl: String? = null,
    val contentType: String? = null,
    val releaseYear: Int? = null,
    val genre: String? = null,
    val genres: String? = null,
    val detailPath: String? = null,
    val tmdbId: Int? = null,
    val releaseDate: String? = null,
    val overview: String? = null,
    val popularity: Double? = null,
    val voteAverage: Double? = null,
    val recommendationSource: String? = null,
    val reason: String? = null
)

data class HomeData(
    val user: HomeUser? = null,
    val recentRecord: HomeRecentRecord? = null,
    val recommendedMovies: List<HomeRecommendedContent> = emptyList(),
    val recommendedDramas: List<HomeRecommendedContent> = emptyList(),
    val onboardingStatus: String? = null,
    val newContents: List<HomeContentSummary> = emptyList()
)

data class HomeResponse(
    val success: Boolean = false,
    val data: HomeData? = null
)

// 기존 추천 가로 스크롤 행(recommendRow)이 ContentData를 받으므로, 홈 API 응답도 같은 모양으로 맞춘다.
fun HomeRecommendedContent.toContentData(): ContentData = ContentData(
    title = title,
    releaseDate = releaseDate?.replace("-", ".") ?: releaseYear?.toString() ?: "",
    description = overview ?: "",
    cast = emptyList(),
    posterRes = 0,
    type = if (contentType == "MOVIE") ContentType.MOVIE else ContentType.TV,
    posterUrl = posterUrl,
    contentId = contentId
)

