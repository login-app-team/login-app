package com.example.login_team

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.core.view.doOnAttach
import eightbitlab.com.blurview.BlurAlgorithm
import eightbitlab.com.blurview.BlurView
import eightbitlab.com.blurview.RenderEffectBlur
import eightbitlab.com.blurview.RenderScriptBlur

object NavBarHelper {

    fun attach(root: FrameLayout, activeIndex: Int, bottomInset: Int = 0) {
        val ctx = root.context
        root.addView(
            build(ctx, root, activeIndex),
            FrameLayout.LayoutParams(sdp(ctx, 340), sdp(ctx, 64), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
                bottomMargin = sdp(ctx, 16) + bottomInset
            }
        )
    }

    private fun build(context: Context, root: ViewGroup, activeIndex: Int): BlurView {
        val tabs = listOf(
            R.drawable.figma_nav_home,
            R.drawable.figma_nav_search,
            R.drawable.figma_nav_archive,
            R.drawable.figma_nav_explore,
            R.drawable.figma_nav_person
        )
        return BlurView(context).apply {
            elevation = sdp(context, 10).toFloat()
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, view.height / 2f)
                }
            }
            clipToOutline = true
            doOnAttach {
                val algorithm: BlurAlgorithm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    RenderEffectBlur()
                } else {
                    @Suppress("DEPRECATION")
                    RenderScriptBlur(context)
                }
                setupWith(root, algorithm)
                    .setBlurRadius(10f)
                    .setBlurAutoUpdate(true)
                    .setOverlayColor(Color.parseColor("#803B3B3E"))
            }
            addView(
                LinearLayout(context).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER
                    setPadding(sdp(context, 5), sdp(context, 4), sdp(context, 5), sdp(context, 4))
                    tabs.forEachIndexed { index, icon ->
                        addView(FrameLayout(context).apply {
                            if (index == activeIndex) {
                                addView(
                                    View(context).apply { background = pill(context, "#17171B") },
                                    FrameLayout.LayoutParams(sdp(context, 56), sdp(context, 56), Gravity.CENTER)
                                )
                            }
                            addView(
                                ImageView(context).apply {
                                    setImageResource(icon)
                                    setColorFilter(
                                        if (index == activeIndex) Color.parseColor("#DAFF9E")
                                        else Color.parseColor("#9F9FA1")
                                    )
                                },
                                FrameLayout.LayoutParams(sdp(context, 24), sdp(context, 24), Gravity.CENTER)
                            )
                            when (index) {
                                0 -> setOnClickListener {
                                    context.startActivity(Intent(context, HomeActivity::class.java))
                                }
                                2 -> setOnClickListener {
                                    context.startActivity(Intent(context, MainActivity::class.java))
                                }
                            }
                        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f))
                    }
                },
                FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            )
        }
    }

    private fun sdp(context: Context, value: Int): Int {
        val dm = context.resources.displayMetrics
        val widthDp = dm.widthPixels / dm.density
        val scale = (widthDp / 360f).coerceIn(1f, 1.18f)
        return (value * scale * dm.density).toInt()
    }

    private fun pill(context: Context, colorHex: String): GradientDrawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(colorHex))
            cornerRadius = sdp(context, 999).toFloat()
        }
    }
}
