package com.example.login_team.common

import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import coil.load
import com.example.login_team.R

object AvatarHelper {

    // photoUri가 있으면(설정에서 사용자가 고른 사진) 그 사진을 꽉 채워 보여주고, 없으면 기본
    // 사람 아이콘 실루엣을 보여준다.
    fun build(context: Context, iconSize: Int, iconTopMargin: Int, photoUri: String? = null): FrameLayout {
        return FrameLayout(context).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#6F6F73"))
            }
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
            if (photoUri.isNullOrBlank()) {
                addView(ImageView(context).apply {
                    setImageResource(R.drawable.figma_nav_person)
                    setColorFilter(Color.parseColor("#B7B7B8"))
                }, FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply {
                    topMargin = iconTopMargin
                })
            } else {
                addView(ImageView(context).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    load(photoUri) {
                        crossfade(true)
                        allowHardware(false)
                        placeholder(R.drawable.figma_nav_person)
                        error(R.drawable.figma_nav_person)
                    }
                }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
            }
        }
    }
}
