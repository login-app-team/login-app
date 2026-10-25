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
import com.example.login_team.common.EmotionIcons
import com.example.login_team.common.RecordRepository
import androidx.lifecycle.lifecycleScope
import eightbitlab.com.blurview.BlurAlgorithm
import eightbitlab.com.blurview.BlurView
import eightbitlab.com.blurview.RenderEffectBlur
import eightbitlab.com.blurview.RenderScriptBlur
import kotlinx.coroutines.launch

class EpisodeArchiveActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private lateinit var listContainer: LinearLayout
    private var statusBarInset = 0
    private var contentTitle = ""
    private var releaseDate = ""
    private var contentId = 0
    private var posterUrl: String? = null
    private var episodes = listOf<RecordRepository.EpisodeRecord>()
    private var sortAscending = false  // false = 최신순(기본), true = 과거순
    private lateinit var sortLabel: TextView
    private var sortMenuViews: Pair<View, View>? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        contentTitle = intent.getStringExtra("title") ?: ""
        releaseDate  = intent.getStringExtra("releaseDate") ?: ""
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
            episodes = RecordRepository.getEpisodes(contentId, contentTitle)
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

        root.addView(buildRecordButton { openEpisodeRecord() }, FrameLayout.LayoutParams(wrapContent, dp(44)).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(96)
        })
    }

    private fun openEpisodeRecord() {
        startActivity(
            Intent(this, EpisodeRecordActivity::class.java)
                .putExtra("title", contentTitle)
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

            addView(ImageView(this@EpisodeArchiveActivity).apply {
                setImageResource(R.drawable.ic_edit)
            }, LinearLayout.LayoutParams(dp(20), dp(20)))

            addView(TextView(this@EpisodeArchiveActivity).apply {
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
        val items = if (sortAscending) episodes.reversed() else episodes
        if (items.isEmpty()) {
            listContainer.addView(
                TextView(this).apply {
                    text = "아직 기록된 회차별 기록이 없습니다."
                    setTextColor(Color.parseColor("#9F9FA1"))
                    textSize = 14f
                    gravity = Gravity.CENTER
                },
                LinearLayout.LayoutParams(matchParent, wrapContent).apply { topMargin = dp(40) }
            )
            return
        }

        val latestId = episodes.firstOrNull()?.id
        items.forEachIndexed { idx, record ->
            listContainer.addView(
                buildCard(record, isLatest = record.id == latestId),
                LinearLayout.LayoutParams(matchParent, wrapContent).apply {
                    if (idx > 0) topMargin = dp(8)
                }
            )
        }
    }

    // 피그마(node 2020:5346) 기준: 왼쪽은 노트 2줄 + 날짜ㆍ화수 + 흰 원형 화살표 버튼을 세로로
    // 쌓고, 오른쪽에 감정 마스코트(90x90)를 크게 둔다. DramaDetailActivity의 회차 카드와 같은
    // 마스코트를 쓰되, 여기서는 리스트 전용 레이아웃이라 별도로 구성한다.
    private fun buildCard(record: RecordRepository.EpisodeRecord, isLatest: Boolean): FrameLayout {
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = dp(12).toFloat()
                if (isLatest) setStroke(dp(1), Color.parseColor("#DAFF9E"))
            }
            setPadding(dp(20), dp(28), dp(20), dp(28))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                startActivity(
                    Intent(this@EpisodeArchiveActivity, EpisodeDetailActivity::class.java)
                        .putExtra("contentTitle", contentTitle)
                        .putExtra("episode", record.episode)
                        .putExtra("note", record.note)
                        .putExtra("savedAt", record.savedAt)
                        .putExtra("releaseDate", releaseDate)
                        .putExtra("emotionIndex", record.emotionIndex)
                        .putExtra("contentId", contentId)
                        .putExtra("editRecordId", record.id)
                        .putExtra("posterUrl", posterUrl)
                )
            }

            addView(LinearLayout(this@EpisodeArchiveActivity).apply {
                orientation = LinearLayout.VERTICAL

                addView(TextView(this@EpisodeArchiveActivity).apply {
                    text = record.note
                    setTextColor(Color.parseColor("#E7E7E7"))
                    textSize = 16f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    includeFontPadding = false
                    maxLines = 2
                    ellipsize = android.text.TextUtils.TruncateAt.END
                }, LinearLayout.LayoutParams(dp(170), wrapContent))

                addView(TextView(this@EpisodeArchiveActivity).apply {
                    text = "${record.savedAt}ㆍ${record.episode}"
                    setTextColor(Color.parseColor("#E7E7E7"))
                    textSize = 14f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    includeFontPadding = false
                }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                    topMargin = dp(8)
                })

                addView(FrameLayout(this@EpisodeArchiveActivity).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#FEFEFE"))
                    }
                    addView(ImageView(this@EpisodeArchiveActivity).apply {
                        setImageResource(R.drawable.ic_arrow_forward)
                    }, FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
                }, LinearLayout.LayoutParams(dp(32), dp(32)).apply {
                    topMargin = dp(24)
                })
            }, FrameLayout.LayoutParams(wrapContent, wrapContent).apply {
                gravity = Gravity.START or Gravity.CENTER_VERTICAL
            })

            addView(ImageView(this@EpisodeArchiveActivity).apply {
                setImageResource(EmotionIcons.resFor(record.emotionIndex))
                scaleType = ImageView.ScaleType.FIT_CENTER
            }, FrameLayout.LayoutParams(dp(90), dp(90)).apply {
                gravity = Gravity.END or Gravity.CENTER_VERTICAL
            })
        }
    }

    private fun buildHeader(headerH: Int): FrameLayout {
        return FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#212121"))

            addView(ImageView(this@EpisodeArchiveActivity).apply {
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

            addView(TextView(this@EpisodeArchiveActivity).apply {
                text = contentTitle.ifEmpty { "회차별 기록" }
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

            sortLabel = TextView(this@EpisodeArchiveActivity).apply {
                text = if (sortAscending) "과거순" else "최신순"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 12f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }
            addView(sortLabel, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { rightMargin = dp(4) })

            addView(ImageView(this@EpisodeArchiveActivity).apply {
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
            addView(LinearLayout(this@EpisodeArchiveActivity).apply {
                orientation = LinearLayout.VERTICAL
                options.forEachIndexed { idx, (label, asc) ->
                    if (idx > 0) {
                        addView(View(this@EpisodeArchiveActivity).apply {
                            setBackgroundColor(Color.parseColor("#ACACAC"))
                        }, LinearLayout.LayoutParams(matchParent, 1))
                    }
                    addView(TextView(this@EpisodeArchiveActivity).apply {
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
                    RenderScriptBlur(this@EpisodeArchiveActivity)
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
