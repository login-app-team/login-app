package com.example.login_team.home.detail

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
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

class EpisodeArchiveActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private lateinit var listContainer: LinearLayout
    private var statusBarInset = 0
    private var contentTitle = ""
    private var releaseDate = ""
    private var contentId = 0
    private var posterUrl: String? = null
    private var episodes = listOf<RecordRepository.EpisodeRecord>()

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
        if (episodes.isEmpty()) {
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

        episodes.forEachIndexed { idx, record ->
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

            addView(TextView(this@EpisodeArchiveActivity).apply {
                text = "최신순"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 12f
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent))

            addView(ImageView(this@EpisodeArchiveActivity).apply {
                setImageResource(R.drawable.ic_arrow_down)
                setColorFilter(Color.parseColor("#E7E7E7"))
            }, LinearLayout.LayoutParams(dp(24), dp(24)))
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private val matchParent = ViewGroup.LayoutParams.MATCH_PARENT
    private val wrapContent = ViewGroup.LayoutParams.WRAP_CONTENT
}
