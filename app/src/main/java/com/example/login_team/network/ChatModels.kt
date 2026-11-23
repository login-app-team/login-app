package com.example.login_team.network

// ─── 챗봇 (CHAT_API_SPEC.md, POST /api/chat) ───

// 대화 이어가기(CHAT_API_SPEC.md 2.1)에 보내는 한 항목. history는 선택이라 안 보내거나
// []이면 기존과 동일하게 동작한다(하위 호환).
data class ChatHistoryEntry(
    val role: String,
    val text: String,
    val recommendedContentIds: List<String>? = null,
    val intent: ChatIntent? = null
)

data class ChatRequest(
    val message: String,
    val limit: Int? = null,
    val history: List<ChatHistoryEntry>? = null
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

// 이번 응답이 어떤 조건으로 찾았는지 — 다음 요청의 history에 그대로 실어 보내면 서버가
// "더 무서운 걸로"/"다른 거" 같은 후속 질문을 이 조건 기준으로 이어서 해석한다.
data class ChatIntent(
    val contentType: String? = null,
    val genres: List<String> = emptyList(),
    val keywords: List<String> = emptyList()
)

data class ChatResponse(
    val reply: String = "",
    val recommendations: List<ChatRecommendation> = emptyList(),
    val intent: ChatIntent? = null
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
