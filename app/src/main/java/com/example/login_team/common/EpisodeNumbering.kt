package com.example.login_team.common

import com.example.login_team.network.SeasonDto

// 통산 회차 번호(1..totalEpisodes)를 시즌 라벨로 보여주기 위한 변환.
// EpisodeRecordActivity/HighlightRecordActivity의 회차 선택 팝업에서 공용으로 쓴다.
object EpisodeNumbering {
    fun seasonLabel(absolute: Int, seasons: List<SeasonDto>): String? {
        if (seasons.size <= 1) return null
        var start = 1
        for (s in seasons) {
            if (absolute < start + s.episodeCount) {
                return "${s.name ?: "시즌 ${s.seasonNumber}"} · ${absolute - start + 1}화"
            }
            start += s.episodeCount
        }
        return null
    }
}
