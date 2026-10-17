package com.example.login_team.network

// ─── 온보딩 (GET/PUT /api/onboarding, GET /api/onboarding/options) ───
// id·code 값은 options 응답이 준 그대로 저장한다 (라벨이 아니라 id/code로 저장해야 함).

data class OnboardingPreferences(
    val preferredContentType: String,
    val interestedContentIds: List<String>,
    val genreIds: List<String>,
    val moodCodes: List<String>,
    val ottIds: List<String>
)

// GET(REQUIRED/COMPLETED/LEGACY_SKIPPED)과 PUT 응답(항상 COMPLETED)을 하나의 모양으로 받는다.
data class OnboardingStateResponse(
    val success: Boolean = false,
    val status: String = "",
    val completedAt: String? = null,
    val preferences: OnboardingPreferences? = null
)

data class OnboardingCodeOption(
    val code: String,
    val displayName: String
)

data class OnboardingNamedOption(
    val id: String,
    val name: String,
    val displayName: String
)

data class OnboardingContentOption(
    val contentId: String,
    val title: String,
    val contentType: String? = null,
    val releaseYear: Int? = null,
    val posterUrl: String? = null
)

data class OnboardingContentPage(
    val contents: List<OnboardingContentOption> = emptyList(),
    val page: Int = 0,
    val size: Int = 0,
    val totalElements: Int = 0,
    val totalPages: Int = 0,
    val hasNext: Boolean = false
)

data class OnboardingOptions(
    val preferredContentTypes: List<OnboardingCodeOption> = emptyList(),
    val genres: List<OnboardingNamedOption> = emptyList(),
    val moodCodes: List<OnboardingCodeOption> = emptyList(),
    val ottProviders: List<OnboardingNamedOption> = emptyList(),
    val interestedContents: OnboardingContentPage = OnboardingContentPage()
)

data class OnboardingOptionsResponse(
    val success: Boolean = false,
    val options: OnboardingOptions = OnboardingOptions()
)
