package com.example.login_team.archive

import android.content.Context
import android.content.Intent
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.ScrollView
import coil.load
import com.example.login_team.common.ArchiveItem
import com.example.login_team.common.ArchiveStatus
import com.example.login_team.common.ContentType
import com.example.login_team.home.HomeActivity
import com.example.login_team.home.detail.ContentDetailActivity
import com.example.login_team.home.detail.DramaDetailActivity

class ArchiveCompletedView(
    context: Context,
    selectedType: ContentType,
    items: List<ArchiveItem>,
    statusBarInset: Int,
    navigationBarInset: Int,
    private val loaded: Boolean,
    onTypeChange: (ContentType) -> Unit,
    onStatusChange: (ArchiveStatus) -> Unit
) : ArchiveBaseView(
    context,
    selectedType,
    ArchiveStatus.COMPLETED,
    statusBarInset,
    navigationBarInset,
    onTypeChange,
    onStatusChange
) {
    // 서버가 내려준 순서를 그대로 쓴다 (정렬 기준은 서버 정책이며 추가 재정렬을 하지 않는다).
    private val visibleItems = items
        .filter { it.type == selectedType && it.status == ArchiveStatus.COMPLETED }

    private lateinit var gridContainer: FrameLayout

    init {
        installArchiveContent(contentView())
    }

    private fun contentView(): View {
        if (visibleItems.isEmpty()) {
            // 로딩이 끝나기 전엔 빈 상태 화면을 보여주지 않는다(서버 데이터 도착 전 깜빡임 방지).
            if (!loaded) return FrameLayout(context)
            return emptyArchiveState("아직 기록이  없어요", "기록하러가기") {
                context.startActivity(Intent(context, HomeActivity::class.java))
            }
        }
        return ScrollView(context).apply {
            clipToPadding = false
            setPadding(0, 0, 0, navigationBarInset + sdp(96))
            gridContainer = FrameLayout(context).apply {
                setPadding(sdp(9), sdp(24), sdp(9), sdp(24))
                addView(grid(visibleItems), LayoutParams(wrap, wrap, Gravity.TOP or Gravity.START))
            }
            addView(gridContainer)
        }
    }

    override fun onSearchQuery(query: String) {
        if (!::gridContainer.isInitialized) return
        gridContainer.removeAllViews()
        val filtered = if (query.isBlank()) visibleItems
                       else visibleItems.filter { it.title.contains(query, ignoreCase = true) }
        gridContainer.addView(
            grid(filtered),
            LayoutParams(wrap, wrap, Gravity.TOP or Gravity.START)
        )
    }

    private fun grid(items: List<ArchiveItem>): GridLayout {
        return GridLayout(context).apply {
            columnCount = 3
            items.forEach { item ->
                addView(ImageView(context).apply {
                    if (item.posterUrl != null) {
                        load(item.posterUrl) { crossfade(true); allowHardware(false) }
                    } else {
                        setImageResource(item.posterRes)
                    }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    background = rounded("#303033", 12f)
                    clipToOutline = true
                    setOnClickListener {
                        val target = if (item.type == ContentType.MOVIE) ContentDetailActivity::class.java
                                     else DramaDetailActivity::class.java
                        context.startActivity(
                            Intent(context, target).apply {
                                putExtra("title", item.title)
                                putExtra("releaseDate", item.year)
                                putExtra("posterRes", item.posterRes)
                                putExtra("posterUrl", item.posterUrl)
                                putExtra("contentId", item.contentId)
                            }
                        )
                    }
                }, GridLayout.LayoutParams().apply {
                    width = sdp(102)
                    height = sdp(item.posterHeight)
                    setMargins(sdp(6), 0, sdp(6), sdp(12))
                })
            }
        }
    }
}
