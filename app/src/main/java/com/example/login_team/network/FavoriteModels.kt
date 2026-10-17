package com.example.login_team.network

// ─── 좋아요 (GET /api/favorites, GET/PUT /api/contents/{contentId}/user-state) ───
// 응답 스키마가 Swagger에 상세히 적혀 있지 않아, 이 앱의 다른 목록 API(records/contents 등)와
// 같은 모양("contents" 배열)으로 가정한다. 다르게 오면 Gson이 빈 목록으로 처리해 안전하게 둔다.

data class FavoriteContentDto(
    val contentId: Int,
    val tmdbId: Int? = null,
    val title: String = "",
    val contentType: String? = null,
    val releaseYear: Int? = null,
    val posterUrl: String? = null
)

data class FavoritesResponse(
    val success: Boolean = false,
    val contents: List<FavoriteContentDto> = emptyList()
)

data class UpdateFavoriteRequest(
    val isFavorite: Boolean
)

data class UserStateResponse(
    val success: Boolean = false,
    val contentId: Int? = null,
    val isFavorite: Boolean = false,
    val watchStatus: String? = null
)
