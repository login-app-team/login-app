package com.example.login_team.common

import com.example.login_team.R

// GET /detail의 content.ageRating.code는 백엔드가 KR→US 순으로 이미 확정해서 내려주는
// 내부 코드값("ALL"/"12"/"15"/"19"/"UNKNOWN")이다. 원본 등급 문자열(watchGrade/ageRating.raw)을
// Android에서 직접 매핑하지 않고 이 code만 보고 배지를 고른다. UNKNOWN/null이면 배지를 숨긴다.
object RatingBadge {
    fun drawableFor(code: String?): Int? = when (code?.trim()?.uppercase()) {
        "ALL" -> R.drawable.rating_all
        "12" -> R.drawable.rating_12
        "15" -> R.drawable.rating_15
        "19" -> R.drawable.rating_19
        else -> null
    }
}
