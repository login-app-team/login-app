package com.example.login_team.common

import java.io.Serializable

data class ContentData(
    val title: String,
    val releaseDate: String,
    val description: String,
    val cast: List<String>,
    val posterRes: Int,
    val type: ContentType,
    val posterUrl: String? = null,
    val contentId: Int = 0
) : Serializable
