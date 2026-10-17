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
            setPadding(dp(16), scrollPadTop, dp(16), dp(80))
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
    }

    private fun rebuildList() {
        listContainer.removeAllViews()
        val items = if (sortAscending) episodes.reversed() else episodes
        if (items.isEmpty()) {
            listContainer.addView(
                TextView(this).apply {
                    text = "아직 기록된 회차별 기록이 없습니다"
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
                LinearLayout.LayoutParams(matchParent, wrapContent).apply {
                    if (idx > 0) topMargin = dp(8)
                }
            )
        }
    }

    private fun buildCard(record: RecordRepository.EpisodeRecord): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(16), dp(16), dp(16), dp(16))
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

            // 날짜·화수 뱃지
            addView(buildDateBadge("${record.savedAt}ㆍ${record.episode}"),
                LinearLayout.LayoutParams(wrapContent, wrapContent))

            // 노트 텍스트 + 화살표
            addView(LinearLayout(this@EpisodeArchiveActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL

                addView(TextView(this@EpisodeArchiveActivity).apply {
                    text = record.note
                    setTextColor(Color.parseColor("#E7E7E7"))
                    textSize = 12f
                    includeFontPadding = false
                    maxLines = 2
                    ellipsize = android.text.TextUtils.TruncateAt.END
                }, LinearLayout.LayoutParams(0, wrapContent, 1f))

                addView(ImageView(this@EpisodeArchiveActivity).apply {
                    setImageResource(R.drawable.ic_chevron_right)
                    setColorFilter(Color.parseColor("#9F9FA1"))
                }, LinearLayout.LayoutParams(dp(20), dp(20)).apply {
                    leftMargin = dp(8)
                })
            }, LinearLayout.LayoutParams(matchParent, wrapContent).apply {
                topMargin = dp(10)
            })
        }
    }

    private fun buildDateBadge(text: String): View {
        return TextView(this).apply {
            this.text = text
            setTextColor(Color.parseColor("#3B3B3E"))
            textSize = 12f
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            setLineSpacing(0f, 1.5f)
            includeFontPadding = false
            setPadding(dp(8), dp(2), dp(8), dp(2))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#DAFF9E"))
                cornerRadius = dp(999).toFloat()
            }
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
