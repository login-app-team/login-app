package com.example.login_team.network

// ─── 최근 본 콘텐츠 (GET /api/recent-contents, PUT /api/contents/{contentId}/view-history) ───
// 다른 목록 API와 달리 contentId/tmdbId가 정수가 아니라 10진 문자열로 내려온다(Swagger 스펙 그대로).

data class RecentContentDto(
    val contentId: String = "",
    val tmdbId: String? = null,
    val contentType: String? = null,
    val title: String = "",
    val posterUrl: String? = null,
    val lastViewedAt: String? = null
)

data class RecentContentsResponse(
    val success: Boolean = false,
    val contents: List<RecentContentDto> = emptyList()
)

data class ViewHistoryResponse(
    val success: Boolean = false,
    val contentId: String? = null,
    val lastViewedAt: String? = null
)
