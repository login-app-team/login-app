package com.example.login_team.archive

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import coil.load
import com.example.login_team.common.ArchiveItem
import com.example.login_team.common.ArchiveStatus
import com.example.login_team.common.ContentType
import com.example.login_team.home.HomeActivity

class ArchiveWatchingView(
    context: Context,
    selectedType: ContentType,
    items: List<ArchiveItem>,
    statusBarInset: Int,
    navigationBarInset: Int,
    onTypeChange: (ContentType) -> Unit,
    onStatusChange: (ArchiveStatus) -> Unit
) : ArchiveBaseView(
    context,
    selectedType,
    ArchiveStatus.WATCHING,
    statusBarInset,
    navigationBarInset,
    onTypeChange,
    onStatusChange
) {
    // 서버가 내려준 순서를 그대로 쓴다 (정렬 기준은 서버 정책이며 추가 재정렬을 하지 않는다).
    private val visibleItems = items
        .filter { it.type == selectedType && it.status == ArchiveStatus.WATCHING }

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
                    addView(rowContent(item), LinearLayout.LayoutParams(match, sdp(76)).apply {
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
            rowContainer.addView(rowContent(item), LinearLayout.LayoutParams(match, sdp(76)).apply {
                bottomMargin = sdp(12)
            })
        }
    }

    // "기록 중" 완료 처리는 서버에서 총평 작성 여부로 판단하므로, 여기서는 화면만 바꾸는
    // 스와이프 완료 액션을 두지 않는다 (예전엔 화면에서만 바뀌고 서버에 저장되지 않았음).
    private fun rowContent(item: ArchiveItem): View {
        return horizontal().apply {
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(color("#212121"))
            addView(ImageView(context).apply {
                if (item.posterUrl != null) {
                    load(item.posterUrl) { crossfade(true); allowHardware(false) }
                } else {
                    setImageResource(item.posterRes)
                }
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = rounded("#303033", 12f)
                clipToOutline = true
            }, LinearLayout.LayoutParams(sdp(114), sdp(76)))
            addView(vertical().apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(text(item.title, 16, "#FFFFFF", false), LinearLayout.LayoutParams(match, wrap))
                addView(horizontal().apply {
                    addView(chip(item.type.label, "#DAFF9E"), LinearLayout.LayoutParams(dp(40), dp(16)))
                    addView(chip(item.year, "#FFEF9E"), LinearLayout.LayoutParams(dp(40), dp(16)).apply {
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
