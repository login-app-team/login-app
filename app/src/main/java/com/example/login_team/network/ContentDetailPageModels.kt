package com.example.login_team.network

// GET /api/contents/{contentType}/{contentId}/detail 응답 중 출연진·예고편만 쓴다.
// 이 API는 content/ottProviders/similarContents도 주지만, 지금은 이 두 가지만 필요해서
// 나머지 필드는 선언하지 않는다(Gson이 모르는 필드는 그냥 무시하므로 안전함).
data class CastDto(
    val actorName: String = "",
    val characterName: String? = null,
    val profileUrl: String? = null
)

// /api/videos(검색 모드)는 서버에서 UPSTREAM_API_ERROR가 나는 상태라, 같은 콘텐츠의 TMDB
// 연동 예고편을 돌려주는 이 detail 응답의 videos를 대신 쓴다. videoId는 YouTube 영상 ID.
// webUrl/appUrlAndroid는 영상을 YouTube 앱으로 바로 여는 데 쓴다(ContentDetailActivity.openYoutubeVideo 참고).
data class ContentDetailVideoDto(
    val videoId: String = "",
    val title: String = "",
    val thumbnailUrl: String? = null,
    val webUrl: String? = null,
    val appUrlAndroid: String? = null
)

// ageRating.code: 백엔드가 KR→US 순으로 등급을 확정해 내려주는 내부 코드값
// ("ALL"/"12"/"15"/"19"/"UNKNOWN"). RatingBadge.kt가 이 값만 보고 배지를 고른다.
data class AgeRatingDto(
    val code: String? = null,
    val source: String? = null,
    val raw: String? = null
)

// seasons: 시즌 번호순, 스페셜(시즌 0) 제외. 회차 선택 팝업에서 시즌 라벨용으로만 쓴다.
data class SeasonDto(
    val seasonNumber: Int = 0,
    val name: String? = null,
    val episodeCount: Int = 0
)

// watchGrade: TMDB/연령등급 원본 데이터를 그대로 내려준다("ALL"/"12"/"15"/"19" 같은 국내 등급과
// "R"/"NC-17"/"TV-14" 같은 해외 등급 문자열이 섞여 있음). 배지 표시는 ageRating.code를 쓴다.
// totalEpisodes: 통산 회차 수(1..totalEpisodes). null이면 회차 정보가 없는 것(영화 등).
data class ContentDetailInfo(
    val watchGrade: String? = null,
    val overview: String? = null,
    val releaseDate: String? = null,
    val overviewLanguage: String? = null,
    val ageRating: AgeRatingDto? = null,
    val seasons: List<SeasonDto> = emptyList(),
    val totalEpisodes: Int? = null
)

// ottProviders: 국내(KR) flatrate(구독형) 제공처만 내려준다. watchUrl은 공식 링크 매핑이
// 없어 항상 null이라 fallbackUrl(TMDB 시청 정보 페이지)을 대신 쓴다.
data class OttProviderDto(
    val providerId: Int = 0,
    val name: String = "",
    val logoUrl: String? = null,
    val watchUrl: String? = null,
    val fallbackUrl: String? = null
)

data class ContentDetailPageResponse(
    val content: ContentDetailInfo? = null,
    val casts: List<CastDto> = emptyList(),
    val videos: List<ContentDetailVideoDto> = emptyList(),
    val ottProviders: List<OttProviderDto> = emptyList()
)
