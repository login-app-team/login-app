package com.example.login_team.common

import android.content.Context

// 회원가입 설문(장르/분위기/OTT)에서 선택한 항목을 저장해 마이페이지에서 불러올 수 있게 한다.
object UserPreferencesStore {

    private const val PREFS_NAME = "user_preferences"
    private const val KEY_GENRES = "genres"
    private const val KEY_TASTES = "tastes"
    private const val KEY_OTT = "ott"
    private const val KEY_NAME = "name"
    private const val KEY_GENDER = "gender"
    private const val KEY_BIRTH_YEAR = "birth_year"
    private const val KEY_TOUR_COMPLETED = "tour_completed"
    private const val KEY_ONBOARDING_IN_PROGRESS = "onboarding_in_progress"

    fun saveGenres(context: Context, genres: Collection<String>) = save(context, KEY_GENRES, genres)
    fun saveTastes(context: Context, tastes: Collection<String>) = save(context, KEY_TASTES, tastes)
    fun saveOtt(context: Context, services: Collection<String>) = save(context, KEY_OTT, services)

    fun getGenres(context: Context): List<String> = load(context, KEY_GENRES)
    fun getTastes(context: Context): List<String> = load(context, KEY_TASTES)
    fun getOtt(context: Context): List<String> = load(context, KEY_OTT)

    fun saveName(context: Context, name: String) = putValue(context, KEY_NAME, name)
    fun saveGender(context: Context, gender: String) = putValue(context, KEY_GENDER, gender)
    fun saveBirthYear(context: Context, year: String) = putValue(context, KEY_BIRTH_YEAR, year)

    fun getName(context: Context, default: String): String = getValue(context, KEY_NAME, default)
    fun getGender(context: Context, default: String): String = getValue(context, KEY_GENDER, default)
    fun getBirthYear(context: Context, default: String): String = getValue(context, KEY_BIRTH_YEAR, default)

    fun hasCompletedTour(context: Context): Boolean =
        prefs(context).getBoolean(KEY_TOUR_COMPLETED, false)

    fun setTourCompleted(context: Context) {
        prefs(context).edit().putBoolean(KEY_TOUR_COMPLETED, true).apply()
    }

    // 회원가입 직후 온보딩(콘텐츠 선호→장르→분위기→OTT) 진행 중 앱이 종료됐다가 다시 열렸을 때,
    // TourActivity가 세션이 있다는 이유만으로 홈으로 보내버리던 문제 수정용 플래그. 온보딩
    // 1단계(ContentPreferenceActivity) 진입 시 true, 마지막 단계 저장 성공 시 false로 되돌린다.
    fun isOnboardingInProgress(context: Context): Boolean =
        prefs(context).getBoolean(KEY_ONBOARDING_IN_PROGRESS, false)

    fun setOnboardingInProgress(context: Context, inProgress: Boolean) {
        prefs(context).edit().putBoolean(KEY_ONBOARDING_IN_PROGRESS, inProgress).apply()
    }

    // 로그아웃 시 호출: 다음 계정으로 로그인했을 때 이전 계정의 로컬 프로필/취향이 보이지 않게 한다.
    // 투어 완료 여부(KEY_TOUR_COMPLETED)는 기기 단위 상태라 계정과 무관하게 유지한다.
    fun clearProfileAndPreferences(context: Context) {
        prefs(context).edit()
            .remove(KEY_GENRES)
            .remove(KEY_TASTES)
            .remove(KEY_OTT)
            .remove(KEY_NAME)
            .remove(KEY_GENDER)
            .remove(KEY_BIRTH_YEAR)
            .apply()
    }

    private fun putValue(context: Context, key: String, value: String) {
        prefs(context).edit().putString(key, value).apply()
    }

    private fun getValue(context: Context, key: String, default: String): String =
        prefs(context).getString(key, null) ?: default

    private fun save(context: Context, key: String, values: Collection<String>) {
        prefs(context).edit().putString(key, values.joinToString(",")).apply()
    }

    private fun load(context: Context, key: String): List<String> {
        val raw = prefs(context).getString(key, null) ?: return emptyList()
        return raw.split(",").filter { it.isNotBlank() }
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
