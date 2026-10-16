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
import com.example.login_team.common.EmotionIcons
import com.example.login_team.common.RecordRepository
import androidx.lifecycle.lifecycleScope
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
        if (reviews.isEmpty()) {
            listContainer.addView(
                TextView(this).apply {
                    text = "아직 기록된 총평이 없습니다"
                    setTextColor(Color.parseColor("#9F9FA1"))
                    textSize = 14f
                    gravity = Gravity.CENTER
                },
                LinearLayout.LayoutParams(matchParent, wrapContent).apply { topMargin = dp(40) }
            )
            return
        }

        reviews.forEachIndexed { idx, record ->
            listContainer.addView(
                buildCard(record),
                LinearLayout.LayoutParams(matchParent, dp(174)).apply {
                    if (idx > 0) topMargin = dp(12)
                }
            )
        }
    }

    private fun buildCard(record: RecordRepository.ReviewRecord): FrameLayout {
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = dp(12).toFloat()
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
                addView(ImageView(this@ReviewListActivity).apply {
                    setImageResource(R.drawable.ic_arrow_forward)
                }, FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
            }, FrameLayout.LayoutParams(dp(32), dp(32)).apply {
                leftMargin = dp(20)
                topMargin = dp(114)
            })

            val emotionRes = emotionDrawables.getOrNull(record.emotionIndex)
            if (emotionRes != null) {
                addView(ImageView(this@ReviewListActivity).apply {
                    setImageResource(emotionRes)
                }, FrameLayout.LayoutParams(dp(90), dp(90), Gravity.CENTER_VERTICAL).apply {
                    leftMargin = dp(210)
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

            addView(TextView(this@ReviewListActivity).apply {
                text = "최신순"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 12f
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent))

            addView(ImageView(this@ReviewListActivity).apply {
                setImageResource(R.drawable.ic_arrow_down)
                setColorFilter(Color.parseColor("#E7E7E7"))
            }, LinearLayout.LayoutParams(dp(24), dp(24)))
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private val matchParent = ViewGroup.LayoutParams.MATCH_PARENT
    private val wrapContent = ViewGroup.LayoutParams.WRAP_CONTENT
}
