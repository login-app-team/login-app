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
