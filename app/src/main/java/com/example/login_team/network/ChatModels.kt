package com.example.login_team.network

// ─── 챗봇 (CHAT_API_SPEC.md, POST /api/chat) ───

data class ChatRequest(
    val message: String,
    val limit: Int? = null
)

data class ChatOttProvider(
    val name: String = "",
    val logoUrl: String? = null,
    val watchUrl: String? = null
)

// contentId는 서버가 문자열로 내려준다. 상세 화면으로 넘길 때만 Int로 변환한다(contentIdOrNull 참고).
data class ChatRecommendation(
    val contentId: String = "",
    val title: String = "",
    val contentType: String? = null,
    val genres: String? = null,
    val posterUrl: String? = null,
    val overview: String? = null,
    val reason: String? = null,
    val ottProviders: List<ChatOttProvider> = emptyList()
)

data class ChatResponse(
    val reply: String = "",
    val recommendations: List<ChatRecommendation> = emptyList()
)

fun ChatRecommendation.contentIdOrNull(): Int? = contentId.toIntOrNull()

// 장르 한글 변환 등 기존 로직(toDisplayGenre/toTypeLabel/toContentType/toContentData)을 그대로
// 재사용하기 위해 ContentSummary로 변환한다.
fun ChatRecommendation.toContentSummary(): ContentSummary = ContentSummary(
    contentId = contentIdOrNull() ?: 0,
    title = title,
    contentType = contentType,
    genres = genres,
    overview = overview,
    posterUrl = posterUrl
)
