package com.example.login_team.common

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import androidx.annotation.DrawableRes
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

// empty_state_illustration처럼 배경이 투명이 아니라 앱 배경색(#212121)으로 꽉 채워진 정사각형
// 에셋을, 화면 배경이 단색이 아닌 곳(그라디언트 블롭 위 등)에 올려도 사각형 테두리가 안 보이게
// 그 배경색만 투명으로 걷어낸다(크로마키). 가장자리는 배경색과의 거리로 알파를 보간해 계단현상
//없이 부드럽게 잘린다. 같은 리소스는 한 번만 처리해서 캐시해 둔다.
object TransparentAsset {
    private val cache = mutableMapOf<Triple<Int, Int, Int>, Bitmap>()

    fun keyedOut(
        context: Context,
        @DrawableRes resId: Int,
        bgColor: Int = Color.parseColor("#212121"),
        threshold: Int = 36
    ): Bitmap {
        val cacheKey = Triple(resId, bgColor, threshold)
        cache[cacheKey]?.let { return it }

        val src = BitmapFactory.decodeResource(context.resources, resId)
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        val bgR = Color.red(bgColor)
        val bgG = Color.green(bgColor)
        val bgB = Color.blue(bgColor)
        val fadeRange = threshold * 2

        for (i in pixels.indices) {
            val p = pixels[i]
            val r = Color.red(p)
            val g = Color.green(p)
            val b = Color.blue(p)
            val dist = max(abs(r - bgR), max(abs(g - bgG), abs(b - bgB)))
            val alpha = when {
                dist <= threshold -> 0
                dist >= threshold + fadeRange -> 255
                else -> ((dist - threshold) * 255 / fadeRange)
            }
            pixels[i] = Color.argb(min(alpha, 255), r, g, b)
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        cache[cacheKey] = out
        return out
    }
}
