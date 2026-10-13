package com.example.login_team.common

import com.example.login_team.R

object EmotionIcons {
    val drawables = listOf(
        R.drawable.emotion_excited,
        R.drawable.emotion_interested,
        R.drawable.emotion_angry,
        R.drawable.emotion_thinking,
        R.drawable.emotion_sad
    )

    fun resFor(emotionIndex: Int): Int = drawables.getOrNull(emotionIndex) ?: R.drawable.review_mascot_excited
}
