package com.example.login_team.home.detail

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.SpannableString
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.example.login_team.R
import com.example.login_team.common.RecordRepository
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class HighlightListActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private lateinit var listContainer: LinearLayout
    private var statusBarInset = 0
    private var contentTitle = ""
    private var contentType = "movie"
    private var contentId = 0
    private var highlights = listOf<RecordRepository.HighlightRecord>()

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
        highlights.forEachIndexed { idx, record ->
            listContainer.addView(
                buildCard(record),
                LinearLayout.LayoutParams(matchParent, dp(88)).apply { if (idx > 0) topMargin = dp(12) }
            )
        }
        listContainer.addView(
            buildAddCard(),
            LinearLayout.LayoutParams(matchParent, dp(88)).apply { if (highlights.isNotEmpty()) topMargin = dp(12) }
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

    private fun buildSortPill(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(4), dp(4), dp(4))
            background = GradientDrawable().apply {
                setColor(Color.argb(51, 59, 59, 62))
                cornerRadius = dp(32).toFloat()
                setStroke(dp(1), Color.argb(51, 156, 156, 164))
            }

            addView(TextView(this@HighlightListActivity).apply {
                text = "최신순"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 12f
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent))

            addView(ImageView(this@HighlightListActivity).apply {
                setImageResource(R.drawable.ic_arrow_down)
                setColorFilter(Color.parseColor("#E7E7E7"))
            }, LinearLayout.LayoutParams(dp(24), dp(24)))
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private val matchParent = ViewGroup.LayoutParams.MATCH_PARENT
    private val wrapContent = ViewGroup.LayoutParams.WRAP_CONTENT
}
