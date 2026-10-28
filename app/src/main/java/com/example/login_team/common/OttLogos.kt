package com.example.login_team.common

import com.example.login_team.R

// 온보딩 OTT 선택 화면(OttSelectionActivity)에서 쓰는 로고를 콘텐츠 상세 화면에서도 그대로
// 재사용한다. 콘텐츠 상세 API(ottProviders)가 주는 TMDB 제공처 이름("Netflix", "Disney Plus" 등)과
// 온보딩 서버가 주는 이름이 다를 수 있어 양쪽 다 커버하도록 별칭을 넉넉히 둔다.
// 추천 탭(FRONT_HOME_EXPLORE.md ottNames)은 "왓챠"처럼 한글 표시명으로 오므로 한글 별칭도 둔다.
object OttLogos {
    private val logoByName = mapOf(
        "netflix" to R.drawable.ott_netflix,
        "넷플릭스" to R.drawable.ott_netflix,
        "netflixstandardwithads" to R.drawable.ott_netflix,
        "netflixbasicwithads" to R.drawable.ott_netflix,
        "tving" to R.drawable.ott_tving,
        "티빙" to R.drawable.ott_tving,
        "coupangplay" to R.drawable.ott_coupangplay,
        "쿠팡플레이" to R.drawable.ott_coupangplay,
        "disneyplus" to R.drawable.ott_disneyplus,
        "disney+" to R.drawable.ott_disneyplus,
        "디즈니+" to R.drawable.ott_disneyplus,
        "디즈니플러스" to R.drawable.ott_disneyplus,
        "watcha" to R.drawable.ott_watcha,
        "왓챠" to R.drawable.ott_watcha,
        "wavve" to R.drawable.ott_wavve,
        "웨이브" to R.drawable.ott_wavve,
        "laftel" to R.drawable.ott_laftel,
        "라프텔" to R.drawable.ott_laftel,
        "appletv" to R.drawable.ott_appletv,
        "appletv+" to R.drawable.ott_appletv,
        "appletvplus" to R.drawable.ott_appletv,
        "애플tv" to R.drawable.ott_appletv,
        "amazonprime" to R.drawable.ott_amazonprime,
        "amazonprimevideo" to R.drawable.ott_amazonprime,
        "primevideo" to R.drawable.ott_amazonprime,
        "아마존프라임" to R.drawable.ott_amazonprime
    )

    fun logoFor(name: String): Int? = logoByName[name.lowercase().replace(" ", "").replace("-", "")]
}
