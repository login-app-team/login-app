package com.example.login_team

import android.content.Context
import android.content.Intent
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.GridLayout
import android.widget.ImageView
import android.widget.ScrollView

class ArchiveCompletedView(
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
    ArchiveStatus.COMPLETED,
    statusBarInset,
    navigationBarInset,
    onTypeChange,
    onStatusChange
) {
    private val visibleItems = items
        .filter { it.type == selectedType && it.status == ArchiveStatus.COMPLETED }
        .sortedByDescending { it.updatedAt }

    init {
        installArchiveContent(contentView())
    }

    private fun contentView(): View {
        return ScrollView(context).apply {
            clipToPadding = false
            setPadding(0, 0, 0, navigationBarInset + sdp(96))
            addView(FrameLayout(context).apply {
                setPadding(0, sdp(24), 0, sdp(24))
                addView(grid(), FrameLayout.LayoutParams(wrap, wrap, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
            })
        }
    }

    private fun grid(): GridLayout {
        return GridLayout(context).apply {
            columnCount = 3
            visibleItems.forEach { item ->
                addView(ImageView(context).apply {
                    setImageResource(item.posterRes)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    background = rounded("#303033", 12f)
                    clipToOutline = true
                    setOnClickListener {
                        context.startActivity(
                            Intent(context, DramaDetailActivity::class.java)
                                .putExtra("contentId", item.id)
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
