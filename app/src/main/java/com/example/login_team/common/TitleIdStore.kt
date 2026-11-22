package com.example.login_team.common

import android.content.Context

// 홈 줄·추천 탭 섹션의 titleId(문구 버전)를 기기에 저장해, 다음 요청에 prevTitleIds로 보낸다.
// 서버가 같은 문구를 반복하지 않고 다양하게 보여주기 위함(FRONT_HOME_EXPLORE.md titleId 참고).
object TitleIdStore {

    private const val PREFS_NAME = "title_id_history"
    private const val KEY_IDS = "ids"
    private const val MAX_SIZE = 50

    fun getPrevTitleIds(context: Context): List<String> {
        val raw = prefs(context).getString(KEY_IDS, null) ?: return emptyList()
        return raw.split(",").filter { it.isNotBlank() }
    }

    fun recordTitleIds(context: Context, titleIds: Collection<String>) {
        if (titleIds.isEmpty()) return
        val merged = (getPrevTitleIds(context) + titleIds).distinct().takeLast(MAX_SIZE)
        prefs(context).edit().putString(KEY_IDS, merged.joinToString(",")).apply()
    }

    private fun prefs(context: Context) =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
}
