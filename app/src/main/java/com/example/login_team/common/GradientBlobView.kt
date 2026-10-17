package com.example.login_team.common

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.view.View

// 피그마 "그라디언트_배경" 컴포넌트: 594x546 뷰박스 안에 두 개의 원형 라디얼 그라디언트
// (Ellipse 1: cx=208.5, cy=208.5, r=208.5 / Ellipse 2: cx=396.5, cy=348.5, r=197.5,
// 둘 다 #DAFF9E → transparent). 홈 화면과 총평/명장면 상세 화면에서 같은 배경을 쓴다.
object GradientBlobView {
    fun create(context: Context): View {
        return object : View(context) {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            // 총 opacity = circle_opacity(0.7) × fill-opacity(0.6) × stop-opacity
            private val colorCenter = Color.argb(32, 0xDA, 0xFF, 0x9E)
            private val colorMid = Color.argb(16, 0xDA, 0xFF, 0x9E)
            private val colorEdge = Color.argb(0, 0x22, 0x22, 0x22)

            override fun onDraw(canvas: Canvas) {
                val s = width / 594f

                paint.shader = RadialGradient(
                    208.5f * s, 208.5f * s, 208.5f * s,
                    intArrayOf(colorCenter, colorMid, colorEdge),
                    floatArrayOf(0f, 0.5913f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(208.5f * s, 208.5f * s, 208.5f * s, paint)

                paint.shader = RadialGradient(
                    396.5f * s, 348.5f * s, 197.5f * s,
                    intArrayOf(colorCenter, colorMid, colorEdge),
                    floatArrayOf(0f, 0.5913f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(396.5f * s, 348.5f * s, 197.5f * s, paint)
            }
        }.apply { setWillNotDraw(false) }
    }
}
