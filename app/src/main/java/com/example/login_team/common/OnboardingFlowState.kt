package com.example.login_team.common

import com.example.login_team.network.OnboardingOptions
import com.example.login_team.network.OnboardingPreferences

// 온보딩 5단계(콘텐츠 선호/장르/관심 작품/분위기/OTT) 화면들이 공유하는 선택 상태.
// PUT /api/onboarding은 5개 필드를 한 번에 전체 교체하므로, 화면 하나만 열어 수정할 때도
// (마이페이지에서 "선호 장르"만 바꾸는 경우 등) 나머지 4개 필드를 들고 있어야 한다.
object OnboardingFlowState {

    var options: OnboardingOptions? = null

    var preferredContentType: String? = null
    val interestedContentIds: MutableSet<String> = mutableSetOf()
    val genreIds: MutableSet<String> = mutableSetOf()
    val moodCodes: MutableSet<String> = mutableSetOf()
    val ottIds: MutableSet<String> = mutableSetOf()

    // 새 온보딩을 처음 시작할 때 (신규 가입/REQUIRED) 호출.
    fun reset() {
        options = null
        preferredContentType = null
        interestedContentIds.clear()
        genreIds.clear()
        moodCodes.clear()
        ottIds.clear()
    }

    // 마이페이지에서 특정 항목만 수정할 때, 서버의 기존 선택값으로 채워 넣는다.
    fun loadFrom(preferences: OnboardingPreferences) {
        preferredContentType = preferences.preferredContentType
        interestedContentIds.clear(); interestedContentIds.addAll(preferences.interestedContentIds)
        genreIds.clear(); genreIds.addAll(preferences.genreIds)
        moodCodes.clear(); moodCodes.addAll(preferences.moodCodes)
        ottIds.clear(); ottIds.addAll(preferences.ottIds)
    }

    // 5개 필드가 전부 채워져야 PUT이 성공한다 (서버가 각 배열에 minItems:1을 요구함).
    fun isComplete(): Boolean =
        preferredContentType != null &&
            interestedContentIds.isNotEmpty() &&
            genreIds.isNotEmpty() &&
            moodCodes.isNotEmpty() &&
            ottIds.isNotEmpty()

    fun toPreferences(): OnboardingPreferences? {
        val contentType = preferredContentType ?: return null
        if (interestedContentIds.isEmpty() || genreIds.isEmpty() || moodCodes.isEmpty() || ottIds.isEmpty()) return null
        return OnboardingPreferences(
            preferredContentType = contentType,
            interestedContentIds = interestedContentIds.toList(),
            genreIds = genreIds.toList(),
            moodCodes = moodCodes.toList(),
            ottIds = ottIds.toList()
        )
    }
}
