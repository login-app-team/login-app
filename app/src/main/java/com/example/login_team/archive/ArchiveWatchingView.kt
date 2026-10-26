package com.example.login_team.archive

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import coil.load
import com.example.login_team.R
import com.example.login_team.common.ArchiveItem
import com.example.login_team.common.ArchiveStatus
import com.example.login_team.common.ContentType
import com.example.login_team.home.HomeActivity
import com.example.login_team.home.detail.ContentDetailActivity
import com.example.login_team.home.detail.DramaDetailActivity
import com.example.login_team.home.detail.ReviewRecordActivity
import kotlin.math.abs

class ArchiveWatchingView(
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

    // "기록 완료" 전환은 서버가 총평 작성 여부로 판단한다. 스와이프로 화면에서만 상태를
    // 바꾸면 새로고침 시 다시 "기록 중"으로 돌아오므로, 체크 버튼은 실제 완료 조건인
    // 총평 작성 화면으로 보낸다. 저장되면 다음 진입 시 서버 응답으로 기록완료에 반영된다.
    private var openRow: View? = null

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
        openRow = null
        val filtered = if (query.isBlank()) visibleItems
                       else visibleItems.filter { it.title.contains(query, ignoreCase = true) }
        filtered.forEach { item ->
            rowContainer.addView(rowContent(item), LinearLayout.LayoutParams(match, sdp(76)).apply {
                bottomMargin = sdp(12)
            })
        }
    }

    private fun rowContent(item: ArchiveItem): View {
        val revealWidth = sdp(70).toFloat()
        lateinit var foreground: View

        val reveal = FrameLayout(context).apply {
            background = rounded("#FF7C73", 12f)
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_check)
            }, LayoutParams(sdp(24), sdp(24), Gravity.CENTER))
            setOnClickListener {
                closeRow(foreground)
                navigateToReview(item)
            }
        }

        foreground = horizontal().apply {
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
                    if (item.genre.isNotBlank()) {
                        addView(
                            chip(item.genre, "#C9E6FF").apply { setPadding(sdp(6), 0, sdp(6), 0) },
                            LinearLayout.LayoutParams(wrap, dp(16)).apply { leftMargin = sdp(4) }
                        )
                    }
                }, LinearLayout.LayoutParams(match, dp(16)).apply {
                    topMargin = sdp(12)
                })
            }, LinearLayout.LayoutParams(0, wrap, 1f).apply {
                leftMargin = sdp(20)
            })
            isClickable = true
            isFocusable = true
            setOnClickListener {
                if (translationX != 0f) {
                    closeRow(this)
                } else {
                    navigateToDetail(item)
                }
            }
        }

        attachSwipe(foreground, revealWidth)

        return FrameLayout(context).apply {
            addView(reveal, LayoutParams(sdp(70), sdp(76), Gravity.END or Gravity.CENTER_VERTICAL))
            addView(foreground, LayoutParams(match, sdp(76)))
        }
    }

    // 왼쪽으로 드래그하면 체크 버튼이 드러나고(피그마 "아카이빙-기록 중_저장"), 손을 떼면
    // 절반 이상 끌렸을 때만 열린 채로 멈춘다. 스크롤뷰 안이라 가로 드래그가 확실할 때만
    // 부모의 세로 스크롤을 막아서(requestDisallowInterceptTouchEvent) 서로 간섭하지 않게 한다.
    private fun attachSwipe(row: View, revealWidth: Float) {
        var downX = 0f
        var downY = 0f
        var startTranslation = 0f
        var dragging = false
        val touchSlop = ViewConfiguration.get(context).scaledTouchSlop

        row.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downY = event.rawY
                    startTranslation = v.translationX
                    dragging = false
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    val dy = event.rawY - downY
                    if (!dragging && abs(dx) > touchSlop && abs(dx) > abs(dy)) {
                        dragging = true
                        requestParentDisallowIntercept(v, true)
                    }
                    if (dragging) {
                        v.translationX = (startTranslation + dx).coerceIn(-revealWidth, 0f)
                        true
                    } else {
                        false
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    requestParentDisallowIntercept(v, false)
                    if (dragging) {
                        val shouldOpen = v.translationX < -revealWidth / 2
                        if (shouldOpen) {
                            openRow?.takeIf { it != v }?.let { closeRow(it) }
                            openRow = v
                        } else if (openRow == v) {
                            openRow = null
                        }
                        v.animate().translationX(if (shouldOpen) -revealWidth else 0f).setDuration(150).start()
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }
    }

    private fun requestParentDisallowIntercept(v: View, disallow: Boolean) {
        var p = v.parent
        while (p != null) {
            p.requestDisallowInterceptTouchEvent(disallow)
            p = p.parent
        }
    }

    private fun closeRow(v: View) {
        v.animate().translationX(0f).setDuration(150).start()
        if (openRow == v) openRow = null
    }

    private fun navigateToDetail(item: ArchiveItem) {
        val target = if (item.type == ContentType.MOVIE) ContentDetailActivity::class.java else DramaDetailActivity::class.java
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

    private fun navigateToReview(item: ArchiveItem) {
        context.startActivity(
            Intent(context, ReviewRecordActivity::class.java).apply {
                putExtra("title", item.title)
                putExtra("releaseDate", item.year)
                putExtra("posterUrl", item.posterUrl)
                putExtra("contentId", item.contentId)
            }
        )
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
