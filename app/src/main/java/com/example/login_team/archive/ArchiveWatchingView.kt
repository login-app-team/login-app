package com.example.login_team.archive

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import com.example.login_team.common.ArchiveItem
import com.example.login_team.common.ArchiveStatus
import com.example.login_team.common.ContentType
import com.example.login_team.home.HomeActivity
import com.example.login_team.R

class ArchiveWatchingView(
    context: Context,
    selectedType: ContentType,
    items: List<ArchiveItem>,
    statusBarInset: Int,
    navigationBarInset: Int,
    onTypeChange: (ContentType) -> Unit,
    onStatusChange: (ArchiveStatus) -> Unit,
    private val onItemComplete: (String) -> Unit
) : ArchiveBaseView(
    context,
    selectedType,
    ArchiveStatus.WATCHING,
    statusBarInset,
    navigationBarInset,
    onTypeChange,
    onStatusChange
) {
    private val visibleItems = items
        .filter { it.type == selectedType && it.status == ArchiveStatus.WATCHING }
        .sortedByDescending { it.updatedAt }

    private lateinit var rowContainer: LinearLayout

    init {
        installArchiveContent(contentView())
    }

    private fun contentView(): View {
        if (visibleItems.isEmpty()) {
            return emptyArchiveState("아직 기록이  없어요", "기록하러가기") {
                context.startActivity(Intent(context, HomeActivity::class.java))
            }
        }
        return ScrollView(context).apply {
            clipToPadding = false
            setPadding(0, 0, 0, navigationBarInset + sdp(96))
            rowContainer = vertical().apply {
                setPadding(sdp(15), sdp(24), sdp(17), sdp(24))
                visibleItems.forEach { item ->
                    addView(row(item), LinearLayout.LayoutParams(match, sdp(76)).apply {
                        bottomMargin = sdp(12)
                    })
                }
            }
            addView(rowContainer)
        }
    }

    override fun onSearchQuery(query: String) {
        if (!::rowContainer.isInitialized) return
        rowContainer.removeAllViews()
        val filtered = if (query.isBlank()) visibleItems
                       else visibleItems.filter { it.title.contains(query, ignoreCase = true) }
        filtered.forEach { item ->
            rowContainer.addView(row(item), LinearLayout.LayoutParams(match, sdp(76)).apply {
                bottomMargin = sdp(12)
            })
        }
    }

    private fun row(item: ArchiveItem): View {
        val revealWidth = sdp(51).toFloat()
        var startX = 0f
        var dragging = false
        lateinit var foreground: View

        return FrameLayout(context).apply {
            clipChildren = false
            val r = sdp(8).toFloat()
            addView(LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(sdp(20), sdp(32), sdp(20), sdp(32))
                clipChildren = false
                clipToPadding = false
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#FF7C73"))
                    cornerRadii = floatArrayOf(0f, 0f, r, r, r, r, 0f, 0f)
                }
                addView(ImageView(context).apply {
                    setImageResource(R.drawable.ic_check)
                    setColorFilter(Color.parseColor("#212121"))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }, LinearLayout.LayoutParams(sdp(20), sdp(20)))
                setOnClickListener { onItemComplete(item.id) }
            }, LayoutParams(sdp(51), match, Gravity.END or Gravity.CENTER_VERTICAL))

            foreground = rowContent(item).apply {
                setOnTouchListener { view, event ->
                    when (event.actionMasked) {
                        MotionEvent.ACTION_DOWN -> {
                            startX = event.rawX
                            dragging = false
                            true
                        }
                        MotionEvent.ACTION_MOVE -> {
                            val dx = (event.rawX - startX).coerceIn(-revealWidth, 0f)
                            if (dx < -sdp(6)) dragging = true
                            view.translationX = dx
                            view.parent?.requestDisallowInterceptTouchEvent(dragging)
                            true
                        }
                        MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                            val target = if (view.translationX < -revealWidth * 0.45f) -revealWidth else 0f
                            view.animate().translationX(target).setDuration(140).start()
                            view.parent?.requestDisallowInterceptTouchEvent(false)
                            true
                        }
                        else -> false
                    }
                }
            }
            addView(foreground, LayoutParams(match, match))
        }
    }

    private fun rowContent(item: ArchiveItem): View {
        return horizontal().apply {
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(color("#212121"))
            addView(ImageView(context).apply {
                setImageResource(item.posterRes)
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = rounded("#303033", 12f)
                clipToOutline = true
            }, LinearLayout.LayoutParams(sdp(114), sdp(76)))
            addView(vertical().apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(text(item.title, 16, "#FFFFFF", false), LinearLayout.LayoutParams(match, wrap))
                addView(horizontal().apply {
                    addView(chip("영화", "#DAFF9E"), LinearLayout.LayoutParams(dp(40), dp(16)))
                    addView(chip(item.year, "#FFEF9E"), LinearLayout.LayoutParams(dp(40), dp(16)).apply {
                        leftMargin = sdp(4)
                    })
                    addView(chip(item.genre, "#C9E6FF"), LinearLayout.LayoutParams(dp(40), dp(16)).apply {
                        leftMargin = sdp(4)
                    })
                }, LinearLayout.LayoutParams(match, dp(16)).apply {
                    topMargin = sdp(12)
                })
            }, LinearLayout.LayoutParams(0, wrap, 1f).apply {
                leftMargin = sdp(20)
            })
        }
    }

    private fun chip(label: String, fill: String): TextView {
        return text(label, 10, "#000000", false).apply {
            gravity = Gravity.CENTER
            includeFontPadding = false
            textSize = 10f
            background = rounded(fill, 999f)
        }
    }
}
