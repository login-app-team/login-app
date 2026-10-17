package com.example.login_team.common

import com.example.login_team.R

// GET /detail의 content.watchGrade는 국내 등급("ALL"/"12"/"15"/"19")과 해외 등급
// ("R"/"NC-17"/"TV-14"/"NR" 등)이 섞여 내려온다. 디자인에 맞는 배지 4종만 있으므로
// 알려진 값만 매핑하고, 모르는 값/null이면 배지를 아예 숨긴다(잘못된 등급 표시 방지).
object RatingBadge {
    fun drawableFor(watchGrade: String?): Int? = when (watchGrade?.trim()?.uppercase()) {
        "ALL", "G", "TV-G", "TV-Y", "TV-Y7" -> R.drawable.rating_all
        "12", "PG", "PG-13" -> R.drawable.rating_12
        "15", "TV-14" -> R.drawable.rating_15
        "18", "19", "R", "NC-17", "TV-MA" -> R.drawable.rating_19
        else -> null
    }
}
