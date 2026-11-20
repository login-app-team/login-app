package com.example.login_team.home.detail

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.graphics.Outline
import android.os.Build
import android.os.Bundle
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
import com.example.login_team.common.EmotionIcons
import com.example.login_team.common.RecordRepository
import androidx.lifecycle.lifecycleScope
import eightbitlab.com.blurview.BlurAlgorithm
import eightbitlab.com.blurview.BlurView
import eightbitlab.com.blurview.RenderEffectBlur
import eightbitlab.com.blurview.RenderScriptBlur
import kotlinx.coroutines.launch

class ReviewListActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private lateinit var listContainer: LinearLayout
    private var statusBarInset = 0
    private var contentTitle = ""
    private var releaseDate = ""
    private var contentType = ""
    private var contentId = 0
    private var posterUrl: String? = null
    private var reviews = listOf<RecordRepository.ReviewRecord>()
    private var sortAscending = false  // false = 최신순(기본), true = 과거순
    private lateinit var sortLabel: TextView
    private var sortMenuViews: Pair<View, View>? = null
    private var openSwipeView: View? = null

    private val emotionDrawables = EmotionIcons.drawables

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        contentTitle = intent.getStringExtra("title") ?: ""
        releaseDate  = intent.getStringExtra("releaseDate") ?: ""
        contentType  = intent.getStringExtra("contentType") ?: ""
        contentId    = intent.getIntExtra("contentId", 0)
        posterUrl    = intent.getStringExtra("posterUrl")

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
            reviews = RecordRepository.getReviews(contentId, contentTitle)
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

        root.addView(buildRecordButton { openReviewRecord() }, FrameLayout.LayoutParams(wrapContent, dp(44)).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(96)
        })
    }

    private fun openReviewRecord() {
        startActivity(
            Intent(this, ReviewRecordActivity::class.java)
                .putExtra("title", contentTitle)
                .putExtra("releaseDate", releaseDate)
                .putExtra("contentType", contentType)
                .putExtra("contentId", contentId)
                .putExtra("posterUrl", posterUrl)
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

            addView(ImageView(this@ReviewListActivity).apply {
                setImageResource(R.drawable.ic_edit)
            }, LinearLayout.LayoutParams(dp(20), dp(20)))

            addView(TextView(this@ReviewListActivity).apply {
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
        val items = if (sortAscending) reviews.reversed() else reviews
        if (items.isEmpty()) {
            listContainer.addView(
                TextView(this).apply {
                    text = "아직 기록된 총평이 없습니다."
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
                buildRow(record),
                LinearLayout.LayoutParams(matchParent, dp(174)).apply {
                    if (idx > 0) topMargin = dp(12)
                }
            )
        }
    }

    // 피그마 node 2891:7874와 같은 패턴: 왼쪽으로 스와이프하면 카드 뒤에 고정된 원형 삭제
    // 버튼(빨강 #FF7C73, 42dp)이 간격을 두고 드러난다.
    private fun buildRow(record: RecordRepository.ReviewRecord): FrameLayout {
        val revealWidth = dp(58)
        val front = buildCard(record)

        val deleteCircle = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#FF7C73"))
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { confirmDeleteReview(record) }

            addView(ImageView(this@ReviewListActivity).apply {
                setImageResource(R.drawable.ic_delete)
                setColorFilter(Color.parseColor("#FEFEFE"))
                contentDescription = "기록 삭제"
            }, FrameLayout.LayoutParams(dp(22), dp(22), Gravity.CENTER))
        }

        attachSwipeToDelete(front, revealWidth)

        return FrameLayout(this).apply {
            addView(deleteCircle, FrameLayout.LayoutParams(dp(42), dp(42)).apply {
                gravity = Gravity.END or Gravity.CENTER_VERTICAL
            })
            addView(front, FrameLayout.LayoutParams(matchParent, matchParent))
        }
    }

    // 드래그 중인지(가로 스와이프) 아닌지를 터치 슬롭으로 구분해서, 탭은 기존 클릭 동작으로
    // 넘기고 가로 드래그일 때만 카드를 좌우로 민다. 다른 카드가 열려 있으면 먼저 닫는다.
    private fun attachSwipeToDelete(card: View, revealWidth: Int) {
        var downX = 0f
        var downTransX = 0f
        var dragging = false
        val touchSlop = android.view.ViewConfiguration.get(this).scaledTouchSlop

        card.setOnTouchListener { v, event ->
            when (event.actionMasked) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    downX = event.rawX
                    downTransX = v.translationX
                    dragging = false
                    if (openSwipeView != null && openSwipeView !== v) {
                        openSwipeView?.animate()?.translationX(0f)?.setDuration(150)?.start()
                        openSwipeView = null
                    }
                    false
                }
                android.view.MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - downX
                    if (!dragging && kotlin.math.abs(dx) > touchSlop) {
                        dragging = true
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
                        v.animate().translationX(if (shouldOpen) -revealWidth.toFloat() else 0f).setDuration(150).start()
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

    private fun confirmDeleteReview(record: RecordRepository.ReviewRecord) {
        DeleteRecordDialog.show(this) { dismiss ->
            lifecycleScope.launch {
                val ok = RecordRepository.deleteReview(record.id)
                dismiss()
                if (ok) {
                    reviews = RecordRepository.getReviews(contentId, contentTitle)
                    rebuildList()
                } else {
                    Toast.makeText(this@ReviewListActivity, "삭제에 실패했어요. 다시 시도해주세요.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun buildCard(record: RecordRepository.ReviewRecord): FrameLayout {
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = dp(12).toFloat()
            }
            addView(TextView(this@ReviewListActivity).apply {
                text = record.reviewText
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 16f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                maxLines = 2
                ellipsize = android.text.TextUtils.TruncateAt.END
            }, FrameLayout.LayoutParams(dp(170), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = dp(20)
                topMargin = dp(28)
            })

            addView(TextView(this@ReviewListActivity).apply {
                text = record.savedAt
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 14f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = dp(20)
                topMargin = dp(73)
            })

            addView(FrameLayout(this@ReviewListActivity).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#FEFEFE"))
                }
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    startActivity(
                        Intent(this@ReviewListActivity, ReviewDetailActivity::class.java)
                            .putExtra("contentTitle", contentTitle)
                            .putExtra("reviewText", record.reviewText)
                            .putExtra("savedAt", record.savedAt)
                            .putExtra("releaseDate", releaseDate)
                            .putExtra("contentType", contentType)
                            .putExtra("emotionIndex", record.emotionIndex)
                            .putExtra("contentId", contentId)
                            .putExtra("editRecordId", record.id)
                            .putExtra("posterUrl", posterUrl)
                    )
                }
                addView(ImageView(this@ReviewListActivity).apply {
                    setImageResource(R.drawable.ic_arrow_forward)
                }, FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
            }, FrameLayout.LayoutParams(dp(32), dp(32)).apply {
                leftMargin = dp(20)
                topMargin = dp(114)
            })

            val emotionRes = emotionDrawables.getOrNull(record.emotionIndex)
            if (emotionRes != null) {
                // 회차별 기록 더보기(EpisodeArchiveActivity) 카드와 같은 간격: 오른쪽 20dp에 맞춰 붙인다.
                addView(ImageView(this@ReviewListActivity).apply {
                    setImageResource(emotionRes)
                }, FrameLayout.LayoutParams(dp(90), dp(90), Gravity.END or Gravity.CENTER_VERTICAL).apply {
                    rightMargin = dp(20)
                })
            }
        }
    }

    private fun buildHeader(headerH: Int): FrameLayout {
        return FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#212121"))

            addView(ImageView(this@ReviewListActivity).apply {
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

            addView(TextView(this@ReviewListActivity).apply {
                text = contentTitle.ifEmpty { "총평" }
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

            sortLabel = TextView(this@ReviewListActivity).apply {
                text = if (sortAscending) "과거순" else "최신순"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 12f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }
            addView(sortLabel, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { rightMargin = dp(4) })

            addView(ImageView(this@ReviewListActivity).apply {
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
            addView(LinearLayout(this@ReviewListActivity).apply {
                orientation = LinearLayout.VERTICAL
                options.forEachIndexed { idx, (label, asc) ->
                    if (idx > 0) {
                        addView(View(this@ReviewListActivity).apply {
                            setBackgroundColor(Color.parseColor("#ACACAC"))
                        }, LinearLayout.LayoutParams(matchParent, 1))
                    }
                    addView(TextView(this@ReviewListActivity).apply {
                        text = label
                        setTextColor(Color.parseColor("#E7E7E7"))
                        textSize = 14f
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        includeFontPadding = false
                        gravity = Gravity.CENTER
                        setOnClickListener {
                            sortAscending = asc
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
                    RenderScriptBlur(this@ReviewListActivity)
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
