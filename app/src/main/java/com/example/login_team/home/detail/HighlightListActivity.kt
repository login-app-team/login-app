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
    private var sortAscending = false  // false = 최신순(기본), true = 과거순
    private lateinit var sortLabel: TextView
    private var sortMenuViews: Pair<View, View>? = null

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
        val items = if (sortAscending) highlights.reversed() else highlights
        items.forEachIndexed { idx, record ->
            listContainer.addView(
                buildCard(record),
                LinearLayout.LayoutParams(matchParent, dp(88)).apply { if (idx > 0) topMargin = dp(12) }
            )
        }
        listContainer.addView(
            buildAddCard(),
            LinearLayout.LayoutParams(matchParent, dp(88)).apply { if (items.isNotEmpty()) topMargin = dp(12) }
        )
    }

    private fun buildCard(record: RecordRepository.HighlightRecord): FrameLayout {
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = dp(12).toFloat()
            }
            isClickable = true
            isFocusable = true
            setOnClickListener {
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

            addView(ImageView(this@HighlightListActivity).apply {
                setImageResource(R.drawable.ic_drag_indicator)
            }, FrameLayout.LayoutParams(dp(24), dp(24)).apply {
                gravity = Gravity.CENTER_VERTICAL or Gravity.END
                rightMargin = dp(12)
            })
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

    private fun buildAddCard(): FrameLayout {
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                cornerRadius = dp(12).toFloat()
                setStroke(dp(1), Color.parseColor("#878789"), dp(6).toFloat(), dp(4).toFloat())
            }
            setLayerType(View.LAYER_TYPE_SOFTWARE, null)
            isClickable = true
            isFocusable = true
            setOnClickListener {
                startActivity(
                    Intent(this@HighlightListActivity, HighlightRecordActivity::class.java)
                        .putExtra("title", contentTitle)
                        .putExtra("contentType", contentType)
                        .putExtra("contentId", contentId)
                )
            }

            addView(LinearLayout(this@HighlightListActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL

                addView(TextView(this@HighlightListActivity).apply {
                    text = "명장면 기록 추가하기"
                    setTextColor(Color.parseColor("#878789"))
                    textSize = 16f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    includeFontPadding = false
                }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { rightMargin = dp(8) })

                addView(ImageView(this@HighlightListActivity).apply {
                    setImageResource(R.drawable.ic_add)
                    setColorFilter(Color.parseColor("#878789"))
                }, LinearLayout.LayoutParams(dp(20), dp(20)))
            }, FrameLayout.LayoutParams(wrapContent, wrapContent).apply { gravity = Gravity.CENTER })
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
                text = if (sortAscending) "과거순" else "최신순"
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
