package com.example.login_team.network

data class EmotionDto(
    val emotionId: Int,
    val emotionName: String,
    val chipImageUrl: String? = null
)

data class EmotionsResponse(
    val success: Boolean = false,
    val emotions: List<EmotionDto> = emptyList()
)

// ─── Scene Records (명장면) ───

data class SceneRecordDto(
    val sceneRecordId: Int,
    val userId: Int,
    val contentId: Int,
    val episodeNumber: Int? = null,
    val sceneTitle: String,
    val sceneTime: Int,
    val sceneEndTime: Int? = null,
    val imageUrl: String? = null,
    val oneLineReview: String? = null,
    val createdAt: String? = null,
    val updatedAt: String? = null
)

// 작성자는 서버가 Bearer 토큰으로 판별하므로 userId를 보내지 않는다.
data class SceneRecordCreateRequest(
    val episodeNumber: Int? = null,
    val sceneTitle: String,
    val sceneTime: Int,
    val sceneEndTime: Int? = null,
    val imageUrl: String? = null,
    val oneLineReview: String? = null
)

data class SceneRecordUpdateRequest(
    val episodeNumber: Int? = null,
    val sceneTitle: String? = null,
    val sceneTime: Int? = null,
    val sceneEndTime: Int? = null,
    val imageUrl: String? = null,
    val oneLineReview: String? = null,
    val displayOrder: Int? = null
)

data class SceneRecordIdResponse(
    val success: Boolean = false,
    val sceneRecordId: Int = 0
)

data class SceneRecordsListResponse(
    val success: Boolean = false,
    val sceneRecords: List<SceneRecordDto> = emptyList(),
    val page: Int = 0,
    val size: Int = 0,
    val totalElements: Int = 0
)

// ─── Overall Reviews (총평) ───

data class OverallReviewDto(
    val overallReviewId: Int,
    val userId: Int,
    val contentId: Int,
    val reviewText: String,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val emotionIds: List<Int> = emptyList()
)

data class OverallReviewCreateRequest(
    val reviewText: String,
    val emotionIds: List<Int>? = null
)

data class OverallReviewUpdateRequest(
    val reviewText: String? = null,
    val emotionIds: List<Int>? = null
)

data class OverallReviewIdResponse(
    val success: Boolean = false,
    val overallReviewId: Int = 0
)

data class OverallReviewsListResponse(
    val success: Boolean = false,
    val overallReviews: List<OverallReviewDto> = emptyList(),
    val page: Int = 0,
    val size: Int = 0,
    val totalElements: Int = 0
)

// ─── Episode Records (회차) ───

data class EpisodeRecordDto(
    val episodeRecordId: Int,
    val userId: Int,
    val contentId: Int,
    val episodeNumber: Int,
    val reviewText: String,
    val createdAt: String? = null,
    val updatedAt: String? = null,
    val emotionIds: List<Int> = emptyList()
)

data class EpisodeRecordCreateRequest(
    val episodeNumber: Int,
    val reviewText: String,
    val emotionIds: List<Int>? = null
)

data class EpisodeRecordUpdateRequest(
    val episodeNumber: Int? = null,
    val reviewText: String? = null,
    val emotionIds: List<Int>? = null
)

data class EpisodeRecordIdResponse(
    val success: Boolean = false,
    val episodeRecordId: Int = 0
)

data class EpisodeRecordsListResponse(
    val success: Boolean = false,
    val episodeRecords: List<EpisodeRecordDto> = emptyList(),
    val page: Int = 0,
    val size: Int = 0,
    val totalElements: Int = 0
)

// ─── 콘텐츠 상세 진입 시 한 번에 불러오는 통합 레코드 응답 ───

data class ContentRecordsResponse(
    val success: Boolean = false,
    val contentId: Int = 0,
    val userId: Int = 0,
    val overallReviews: List<OverallReviewDto> = emptyList(),
    val sceneRecords: List<SceneRecordDto> = emptyList(),
    val episodeRecords: List<EpisodeRecordDto> = emptyList()
)

// ─── 아카이빙: 기록이 있는 콘텐츠 목록 (GET /api/records/contents) ───

data class RecordedContentDto(
    val contentId: Int,
    val tmdbId: Int? = null,
    val title: String = "",
    val contentType: String? = null,
    val releaseYear: Int? = null,
    val overview: String? = null,
    val posterUrl: String? = null,
    val genre: String? = null,
    val genres: String? = null,
    val totalRecordCount: Int = 0,
    val overallReviewCount: Int = 0,
    val sceneRecordCount: Int = 0,
    val episodeRecordCount: Int = 0,
    val latestRecordAt: String? = null,
    val archiveStatus: String? = null
)

data class RecordedContentsResponse(
    val success: Boolean = false,
    val userId: Int = 0,
    val contents: List<RecordedContentDto> = emptyList(),
    val page: Int = 0,
    val size: Int = 0,
    val totalElements: Int = 0
)

// ─── 아카이빙: 총평 없이 기록 완료 처리 (PUT /api/contents/{contentId}/archive-status) ───

data class ArchiveStatusUpdateRequest(
    val completed: Boolean
)

data class ArchiveStatusUpdateResponse(
    val success: Boolean = false,
    val contentId: Int = 0
)
