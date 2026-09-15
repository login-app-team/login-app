package com.example.login_team.common

import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import com.example.login_team.R

object AvatarHelper {

    fun build(context: Context, iconSize: Int, iconTopMargin: Int): FrameLayout {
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
            addView(ImageView(context).apply {
                setImageResource(R.drawable.figma_nav_person)
                setColorFilter(Color.parseColor("#B7B7B8"))
            }, FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER_HORIZONTAL or Gravity.TOP).apply {
                topMargin = iconTopMargin
            })
        }
    }
}
