package com.example.login_team.home.detail

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.Outline
import android.os.Build
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnAttach
import com.example.login_team.R
import com.example.login_team.common.expandTouchArea
import com.example.login_team.common.DeleteRecordDialog
import com.example.login_team.common.RecordRepository
import androidx.lifecycle.lifecycleScope
import eightbitlab.com.blurview.BlurAlgorithm
import eightbitlab.com.blurview.BlurView
import eightbitlab.com.blurview.RenderEffectBlur
import eightbitlab.com.blurview.RenderScriptBlur
import kotlinx.coroutines.launch

class HighlightListActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private lateinit var listContainer: LinearLayout
    private var statusBarInset = 0
    private var contentTitle = ""
    private var contentType = "movie"
    private var contentId = 0
    private var highlights = listOf<RecordRepository.HighlightRecord>()
    // null = 기본(서버가 준 순서 그대로 — 드래그로 바꾼 커스텀 순서를 그대로 보여준다).
    // 드롭다운에서 최신순/과거순을 직접 고르면 그때만 실제 생성 시각 기준으로 다시 정렬한다.
    private var explicitSortAscending: Boolean? = null
    private lateinit var sortLabel: TextView
    private var sortMenuViews: Pair<View, View>? = null
    private var openSwipeView: View? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        contentTitle = intent.getStringExtra("title") ?: ""
        contentType = intent.getStringExtra("contentType") ?: "movie"
        contentId = intent.getIntExtra("contentId", 0)

        root = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#212121")) }
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            if (statusBarInset != top) {
                statusBarInset = top
                buildUI()
            }
            insets
        }
        buildUI()
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            highlights = RecordRepository.getHighlights(contentId, contentTitle)
            if (::listContainer.isInitialized) rebuildList()
        }
    }

    private fun buildUI() {
        root.removeAllViews()
        val headerH = statusBarInset + dp(64)
        val scrollPadTop = headerH + dp(32) + dp(24)

        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(dp(16), scrollPadTop, dp(16), dp(156))
        }
        listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        rebuildList()
        scroll.addView(listContainer, ViewGroup.LayoutParams(matchParent, wrapContent))
        root.addView(scroll, FrameLayout.LayoutParams(matchParent, matchParent))

        root.addView(buildHeader(headerH), FrameLayout.LayoutParams(matchParent, headerH))

        root.addView(buildSortPill(), FrameLayout.LayoutParams(wrapContent, dp(32)).apply {
            gravity = Gravity.TOP or Gravity.END
            topMargin = headerH
            rightMargin = dp(16)
        })

        root.addView(buildRecordButton { openNewHighlightRecord() }, FrameLayout.LayoutParams(wrapContent, dp(44)).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(96)
        })
    }

    private fun openNewHighlightRecord() {
        startActivity(
            Intent(this@HighlightListActivity, HighlightRecordActivity::class.java)
                .putExtra("title", contentTitle)
                .putExtra("contentType", contentType)
                .putExtra("contentId", contentId)
        )
    }

    // 피그마 node 2020:5346 하단 "기록하기" 버튼
    private fun buildRecordButton(onClick: () -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#DAFF9E"))
                cornerRadius = dp(999).toFloat()
            }
            setPadding(dp(16), 0, dp(16), 0)
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }

            addView(ImageView(this@HighlightListActivity).apply {
                setImageResource(R.drawable.ic_edit)
            }, LinearLayout.LayoutParams(dp(20), dp(20)))

            addView(TextView(this@HighlightListActivity).apply {
                text = "기록하기"
                setTextColor(Color.parseColor("#191919"))
                textSize = 14f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { leftMargin = dp(4) })
        }
    }

    private fun rebuildList() {
        listContainer.removeAllViews()
        openSwipeView = null
        val items = when (explicitSortAscending) {
            true -> highlights.sortedBy { it.createdAt }
            false -> highlights.sortedByDescending { it.createdAt }
            null -> highlights
        }
        if (items.isEmpty()) {
            listContainer.addView(
                TextView(this).apply {
                    text = "아직 기록된 명장면이 없습니다."
                    setTextColor(Color.parseColor("#9F9FA1"))
                    textSize = 14f
                    gravity = Gravity.CENTER
                },
                LinearLayout.LayoutParams(matchParent, wrapContent).apply { topMargin = dp(40) }
            )
            return
        }

        items.forEachIndexed { idx, record ->
            listContainer.addView(
                buildCard(record),
                LinearLayout.LayoutParams(matchParent, dp(88)).apply { if (idx > 0) topMargin = dp(12) }
            )
        }
    }

    private fun openRecord(record: RecordRepository.HighlightRecord) {
        startActivity(
            Intent(this@HighlightListActivity, HighlightRecordActivity::class.java)
                .putExtra("title", contentTitle)
                .putExtra("contentType", contentType)
                .putExtra("contentId", contentId)
                .putExtra("editMode", true)
                .putExtra("editRecordId", record.id)
                .putExtra("editSceneName", record.sceneName)
                .putExtra("editTimeRange", record.timeRange)
                .putExtra("editComment", record.comment)
                .putExtra("editEpisode", record.episode)
                .putExtra("editSavedAt", record.savedAt)
                .putExtra("editPhotoUri", record.photoUri)
        )
    }

    // 피그마 node 2455:5764: 스와이프하면 카드가 왼쪽으로 밀리면서 뒤에 깔린 삭제 박스(빨강,
    // #FF7C73)가 드러난다. 삭제 아이콘을 누르면 확인 다이얼로그 후 삭제한다.
    private fun buildCard(record: RecordRepository.HighlightRecord): FrameLayout {
        val revealWidth = dp(53)

        val deleteBox = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                cornerRadii = floatArrayOf(
                    0f, 0f,
                    dp(12).toFloat(), dp(12).toFloat(),
                    dp(12).toFloat(), dp(12).toFloat(),
                    0f, 0f
                )
                setColor(Color.parseColor("#FF7C73"))
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { confirmDeleteHighlight(record) }

            addView(ImageView(this@HighlightListActivity).apply {
                setImageResource(R.drawable.ic_delete)
                setColorFilter(Color.parseColor("#212121"))
                contentDescription = "기록 삭제"
            }, FrameLayout.LayoutParams(dp(24), dp(24), Gravity.CENTER))
        }

        val dragHandle = ImageView(this@HighlightListActivity).apply {
            setImageResource(R.drawable.ic_drag_indicator)
            contentDescription = "길게 눌러 순서 바꾸기"
            isClickable = true
            isFocusable = true
        }

        val front = FrameLayout(this).apply {
            background = cardBackground(open = false)

            addView(LinearLayout(this@HighlightListActivity).apply {
                orientation = LinearLayout.VERTICAL

                val displayName = if (record.episode.isNotEmpty()) "${record.episode}ㆍ${record.sceneName}" else record.sceneName
                addView(TextView(this@HighlightListActivity).apply {
                    text = displayName.ifEmpty { "명장면 이름이름" }
                    setTextColor(Color.parseColor("#E7E7E7"))
                    textSize = 18f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    includeFontPadding = false
                    maxLines = 1
                }, LinearLayout.LayoutParams(wrapContent, wrapContent))

                addView(timeText(record.timeRange),
                    LinearLayout.LayoutParams(wrapContent, wrapContent).apply { topMargin = dp(8) })
            }, FrameLayout.LayoutParams(wrapContent, wrapContent).apply {
                gravity = Gravity.TOP or Gravity.START
                leftMargin = dp(20)
                topMargin = dp(20)
            })

            addView(dragHandle, FrameLayout.LayoutParams(dp(24), dp(24)).apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.END
                rightMargin = dp(12)
            })
        }

        attachSwipeToDelete(front, revealWidth) { openRecord(record) }

        val rowContainer = FrameLayout(this).apply {
            tag = record
            addView(deleteBox, FrameLayout.LayoutParams(revealWidth, matchParent).apply { gravity = Gravity.END })
            addView(front, FrameLayout.LayoutParams(matchParent, matchParent))
        }

        // 피그마 node 2064:8849: 점 6개 핸들을 눌러서 세로로 끌면 그 자리에서 바로 순서가
        // 바뀐다(탭은 기존처럼 기록으로 이동).
        attachDragReorder(dragHandle, rowContainer) { openRecord(record) }

        return rowContainer
    }

    // 모든 카드가 같은 높이(88dp)+간격(12dp, 첫 줄 제외)이라 손가락 위치를 그 "칸" 간격으로
    // 나눠서 목표 인덱스를 바로 계산한다. 끄는 카드는 손가락을 그대로 따라가고, 실제로 비켜줘야
    // 하는 다른 카드들만 한 칸씩 슬라이드(애니메이션)한다 — 뷰 트리 재배치는 손을 뗄 때 한 번만
    // 일어나므로 뚝뚝 끊기지 않고 자연스럽게 이동한다.
    private fun attachDragReorder(handle: View, rowContainer: View, onTap: () -> Unit) {
        val step = (dp(88) + dp(12)).toFloat()
        val touchSlop = android.view.ViewConfiguration.get(this).scaledTouchSlop
        var startRawY = 0f
        var originalIndex = 0
        var targetIndex = 0
        var dragging = false
        var siblings: List<View> = emptyList()

        handle.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    startRawY = event.rawY
                    originalIndex = listContainer.indexOfChild(rowContainer)
                    targetIndex = originalIndex
                    dragging = false
                    true
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    val dy = event.rawY - startRawY
                    if (!dragging && kotlin.math.abs(dy) > touchSlop) {
                        dragging = true
                        siblings = (0 until listContainer.childCount).map { listContainer.getChildAt(it) }
                        rowContainer.elevation = dp(8).toFloat()
                        rowContainer.alpha = 0.95f
                        rowContainer.parent.requestDisallowInterceptTouchEvent(true)
                    }
                    if (dragging) {
                        // 맨 위(첫 번째 자리)와 맨 아래를 벗어나지 못하게, 끄는 카드가 보일 수
                        // 있는 위치 자체를 리스트 범위 안으로 묶는다(정렬 드롭다운 쪽으로
                        // 넘어가지 않게).
                        val visualTop = (originalIndex * step + dy).coerceIn(0f, (siblings.size - 1) * step)
                        rowContainer.translationY = visualTop - originalIndex * step
                        val newTarget = Math.round(visualTop / step).coerceIn(0, siblings.size - 1)
                        if (newTarget != targetIndex) {
                            targetIndex = newTarget
                            siblings.forEachIndexed { i, sibling ->
                                if (sibling === rowContainer) return@forEachIndexed
                                val shifted = if (targetIndex > originalIndex) {
                                    i in (originalIndex + 1)..targetIndex
                                } else {
                                    i in targetIndex until originalIndex
                                }
                                val dest = when {
                                    !shifted -> 0f
                                    targetIndex > originalIndex -> -step
                                    else -> step
                                }
                                sibling.animate().translationY(dest).setDuration(150).start()
                            }
                        }
                    }
                    true
                }
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                    rowContainer.parent.requestDisallowInterceptTouchEvent(false)
                    if (dragging) {
                        val wasReordered = targetIndex != originalIndex
                        val finalTargetIndex = targetIndex
                        val draggedSiblings = siblings
                        // removeAllViews()/addView()를 지금 바로 호출하면, 그게 내부적으로
                        // cancelTouchTarget()을 거쳐 "지금 이 터치 리스너"에 ACTION_CANCEL을
                        // 재귀적으로 다시 꽂아 넣는다 — 아직 안 끝난 바깥쪽 호출과 겹치면서
                        // "이미 parent가 있는 뷰"를 addView하려다 크래시가 났다. 뷰 트리를
                        // 건드리는 부분만 다음 메시지 루프로 미뤄서 이 터치 디스패치가 완전히
                        // 끝난 뒤에 안전하게 실행한다.
                        handle.post {
                            val newOrderViews = draggedSiblings.toMutableList().apply {
                                remove(rowContainer)
                                add(finalTargetIndex, rowContainer)
                            }
                            // 지금까지 애니메이션으로 보여준 위치가 곧 각 카드의 "새 자리"이므로,
                            // 실제로 그 순서대로 다시 넣으면서 translationY를 0으로 되돌려도
                            // 시각적으로는 제자리에 멈춘 것처럼 보인다(점프 없음).
                            newOrderViews.forEach { view ->
                                view.animate().cancel()
                                view.translationY = 0f
                            }
                            rowContainer.elevation = 0f
                            rowContainer.alpha = 1f
                            listContainer.removeAllViews()
                            newOrderViews.forEachIndexed { i, view ->
                                val lp = view.layoutParams as LinearLayout.LayoutParams
                                lp.topMargin = if (i == 0) 0 else dp(12)
                                listContainer.addView(view, lp)
                            }
                            if (wasReordered) {
                                highlights = newOrderViews.map { it.tag as RecordRepository.HighlightRecord }
                                // 방금 직접 끌어서 정한 순서를 그대로 보여준다 — 드롭다운에서 다시
                                // 고르기 전까지는 날짜 기준으로 재정렬하지 않는다.
                                explicitSortAscending = null
                                sortLabel.text = "최신순"
                                persistHighlightOrder()
                            }
                        }
                    } else {
                        v.performClick()
                        onTap()
                    }
                    dragging = false
                    true
                }
                else -> false
            }
        }
    }

    private fun persistHighlightOrder() {
        val orderedIds = highlights.map { it.id }
        lifecycleScope.launch {
            val ok = RecordRepository.reorderHighlights(orderedIds)
            if (!ok) {
                Toast.makeText(this@HighlightListActivity, "순서 저장에 실패했어요. 다시 시도해주세요.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 피그마 node 2455:5772: 스와이프로 열린 카드는 오른쪽 모서리가 각지게 바뀌어 삭제 박스와
    // 이음매 없이 붙는다(닫혀 있을 때만 4모서리가 전부 둥글다). open=false면 기본(4모서리 둥긂).
    private fun cardBackground(open: Boolean): GradientDrawable {
        val r = dp(12).toFloat()
        return GradientDrawable().apply {
            setColor(Color.parseColor("#3B3B3E"))
            cornerRadii = if (open) {
                floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r)
            } else {
                floatArrayOf(r, r, r, r, r, r, r, r)
            }
        }
    }

    // 드래그 중인지(가로 스와이프) 아닌지를 터치 슬롭으로 구분해서, 탭은 기존 클릭 동작으로
    // 넘기고 가로 드래그일 때만 카드를 좌우로 민다. 다른 카드가 열려 있으면 먼저 닫는다.
    private fun attachSwipeToDelete(card: View, revealWidth: Int, onTap: () -> Unit) {
        var downX = 0f
        var downTransX = 0f
        var dragging = false
        val touchSlop = android.view.ViewConfiguration.get(this).scaledTouchSlop

        card.setOnClickListener { onTap() }
        card.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downTransX = v.translationX
                    dragging = false
                    if (openSwipeView != null && openSwipeView !== v) {
                        val previouslyOpen = openSwipeView
                        previouslyOpen?.animate()?.translationX(0f)?.setDuration(150)
                            ?.withEndAction { previouslyOpen.background = cardBackground(open = false) }
                            ?.start()
                        openSwipeView = null
                    }
                    true
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    if (!dragging && kotlin.math.abs(dx) > touchSlop) {
                        dragging = true
                        v.background = cardBackground(open = true)
                        v.parent.requestDisallowInterceptTouchEvent(true)
                    }
                    if (dragging) {
                        v.translationX = (downTransX + dx).coerceIn(-revealWidth.toFloat(), 0f)
                    }
                    true
                }
                android.view.MotionEvent.ACTION_UP, android.view.MotionEvent.ACTION_CANCEL -> {
                    v.parent.requestDisallowInterceptTouchEvent(false)
                    if (dragging) {
                        val shouldOpen = v.translationX < -revealWidth / 2f
                        val animator = v.animate().translationX(if (shouldOpen) -revealWidth.toFloat() else 0f).setDuration(150)
                        if (!shouldOpen) animator.withEndAction { v.background = cardBackground(open = false) }
                        animator.start()
                        openSwipeView = if (shouldOpen) v else null
                    } else {
                        v.performClick()
                    }
                    dragging = false
                    true
                }
                else -> false
            }
        }
    }

    private fun confirmDeleteHighlight(record: RecordRepository.HighlightRecord) {
        DeleteRecordDialog.show(this) { dismiss ->
            lifecycleScope.launch {
                val ok = RecordRepository.deleteHighlight(record.id)
                dismiss()
                if (ok) {
                    highlights = RecordRepository.getHighlights(contentId, contentTitle)
                    rebuildList()
                } else {
                    Toast.makeText(this@HighlightListActivity, "삭제에 실패했어요. 다시 시도해주세요.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun timeText(timeRange: String): TextView {
        val text = timeRange.ifEmpty { "00:00 - 00:00" }
        val startEnd = text.indexOf(" - ").let { if (it >= 0) it else text.length }
        val spannable = SpannableString(text).apply {
            setSpan(
                ForegroundColorSpan(Color.parseColor("#DAFF9E")),
                0, startEnd, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        return TextView(this).apply {
            setText(spannable, TextView.BufferType.SPANNABLE)
            setTextColor(Color.parseColor("#B7B7B8"))
            textSize = 16f
            includeFontPadding = false
        }
    }

    private fun buildHeader(headerH: Int): FrameLayout {
        return FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#212121"))

            addView(ImageView(this@HighlightListActivity).apply {
                setImageResource(R.drawable.ic_back)
                isClickable = true
                isFocusable = true
                setOnClickListener { finish() }
                expandTouchArea()
            }, FrameLayout.LayoutParams(dp(24), dp(24)).apply {
                gravity = Gravity.START or Gravity.BOTTOM
                leftMargin = dp(16)
                bottomMargin = dp(16)
            })

            addView(TextView(this@HighlightListActivity).apply {
                text = contentTitle.ifEmpty { "명장면" }
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 24f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                gravity = Gravity.CENTER
                includeFontPadding = false
            }, FrameLayout.LayoutParams(matchParent, dp(56)).apply {
                gravity = Gravity.BOTTOM
            })
        }
    }

    // 좋아요한/최근 본 콘텐츠 화면의 필터 드롭다운과 같은 디자인으로 맞춘다.
    private fun buildSortPill(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(4), dp(8), dp(4))
            background = GradientDrawable().apply {
                setColor(Color.argb(77, 59, 59, 62))
                cornerRadius = dp(32).toFloat()
                setStroke(1, Color.parseColor("#ABABAB"))
            }
            isClickable = true
            isFocusable = true

            sortLabel = TextView(this@HighlightListActivity).apply {
                text = if (explicitSortAscending == true) "과거순" else "최신순"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 12f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }
            addView(sortLabel, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { rightMargin = dp(4) })

            addView(ImageView(this@HighlightListActivity).apply {
                setImageResource(R.drawable.ic_arrow_down)
                setColorFilter(Color.parseColor("#E7E7E7"))
            }, LinearLayout.LayoutParams(dp(24), dp(24)))

            setOnClickListener {
                if (sortMenuViews != null) dismissSortMenu() else showSortMenu(this)
            }
        }
    }

    // 좋아요한/최근 본 콘텐츠 화면의 드롭다운 선택창과 같은 디자인(블러 배경 + #ACACAC 테두리)으로 맞춘다.
    private fun showSortMenu(anchor: View) {
        val anchorLoc = IntArray(2)
        anchor.getLocationInWindow(anchorLoc)
        val rootLoc = IntArray(2)
        root.getLocationInWindow(rootLoc)
        val menuTop = anchorLoc[1] - rootLoc[1] + anchor.height + dp(4)

        val touchBlocker = View(this).apply {
            isClickable = true
            setOnClickListener { dismissSortMenu() }
        }

        val options = listOf("최신순" to false, "과거순" to true)
        val menu = blurView(8f, Color.argb(51, 59, 59, 62)).apply {
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(12).toFloat())
                }
            }
            clipToOutline = true
            foreground = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                cornerRadius = dp(12).toFloat()
                setStroke(1, Color.parseColor("#ACACAC"))
            }
            addView(LinearLayout(this@HighlightListActivity).apply {
                orientation = LinearLayout.VERTICAL
                options.forEachIndexed { idx, (label, asc) ->
                    if (idx > 0) {
                        addView(View(this@HighlightListActivity).apply {
                            setBackgroundColor(Color.parseColor("#ACACAC"))
                        }, LinearLayout.LayoutParams(matchParent, 1))
                    }
                    addView(TextView(this@HighlightListActivity).apply {
                        text = label
                        setTextColor(Color.parseColor("#E7E7E7"))
                        textSize = 14f
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        includeFontPadding = false
                        gravity = Gravity.CENTER
                        setOnClickListener {
                            explicitSortAscending = asc
                            sortLabel.text = label
                            dismissSortMenu()
                            rebuildList()
                        }
                    }, LinearLayout.LayoutParams(matchParent, dp(40)))
                }
            }, FrameLayout.LayoutParams(matchParent, wrapContent))
        }

        root.addView(touchBlocker, FrameLayout.LayoutParams(matchParent, matchParent))
        root.addView(menu, FrameLayout.LayoutParams(dp(100), wrapContent).apply {
            gravity = Gravity.TOP or Gravity.END
            topMargin = menuTop
            rightMargin = dp(16)
        })
        sortMenuViews = Pair(touchBlocker, menu)
    }

    private fun blurView(radius: Float, overlayColor: Int): BlurView {
        return BlurView(this).apply {
            doOnAttach {
                val algorithm: BlurAlgorithm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    RenderEffectBlur()
                } else {
                    @Suppress("DEPRECATION")
                    RenderScriptBlur(this@HighlightListActivity)
                }
                setupWith(root, algorithm)
                    .setBlurRadius(radius)
                    .setBlurAutoUpdate(true)
                    .setOverlayColor(overlayColor)
            }
        }
    }

    private fun dismissSortMenu() {
        sortMenuViews?.let { (blocker, menu) ->
            root.removeView(blocker)
            root.removeView(menu)
        }
        sortMenuViews = null
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private val matchParent = ViewGroup.LayoutParams.MATCH_PARENT
    private val wrapContent = ViewGroup.LayoutParams.WRAP_CONTENT
}
