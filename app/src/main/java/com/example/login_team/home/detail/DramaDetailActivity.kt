package com.example.login_team.home.detail

import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.login_team.common.NavBarHelper
import com.example.login_team.R
import com.example.login_team.common.RecordRepository

class DramaDetailActivity : AppCompatActivity() {

    private var isFavorite = false
    private var contentTitle = ""
    private var releaseDate = ""
    private var selectedTab = "episode"   // "episode" | "review"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_drama_detail)

        val rootLayout = findViewById<FrameLayout>(R.id.rootLayout)
        NavBarHelper.attach(rootLayout, 0)

        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        contentTitle = intent.getStringExtra("title") ?: ""
        releaseDate  = intent.getStringExtra("releaseDate") ?: ""
        val description = intent.getStringExtra("description") ?: ""
        val cast = intent.getStringArrayListExtra("cast") ?: emptyList<String>()

        val title = contentTitle
        if (title.isNotEmpty()) {
            findViewById<TextView>(R.id.tvTitle).text = title
            findViewById<TextView>(R.id.tvDescription).text = description
            findViewById<TextView>(R.id.tvReleaseDate).text = releaseDate
            if (cast.size >= 1) findViewById<TextView>(R.id.tvCast1).text = cast[0]
            if (cast.size >= 2) findViewById<TextView>(R.id.tvCast2).text = cast[1]
            if (cast.size >= 3) findViewById<TextView>(R.id.tvCast3).text = cast[2]
            val videoTitle = "[$title] 공식 예고편"
            findViewById<TextView>(R.id.tvVideo1Title).text = videoTitle
            findViewById<TextView>(R.id.tvVideo2Title).text = videoTitle
        }

        val tvDesc = findViewById<TextView>(R.id.tvDescription)
        val tvMore = findViewById<TextView>(R.id.tvMoreDescription)
        val tvCollapse = findViewById<TextView>(R.id.tvCollapseDescription)
        tvMore.paintFlags = tvMore.paintFlags or Paint.UNDERLINE_TEXT_FLAG
        tvCollapse.paintFlags = tvCollapse.paintFlags or Paint.UNDERLINE_TEXT_FLAG
        tvMore.setOnClickListener {
            tvDesc.maxLines = Int.MAX_VALUE
            tvDesc.ellipsize = null
            tvMore.visibility = View.GONE
            tvCollapse.visibility = View.VISIBLE
        }
        tvCollapse.setOnClickListener {
            tvDesc.maxLines = 3
            tvDesc.ellipsize = TextUtils.TruncateAt.END
            tvCollapse.visibility = View.GONE
            tvMore.visibility = View.VISIBLE
        }

        val btnFavorite = findViewById<ImageView>(R.id.btnFavorite)
        btnFavorite.setOnClickListener {
            isFavorite = !isFavorite
            btnFavorite.setImageResource(
                if (isFavorite) R.drawable.ic_favorite_filled else R.drawable.ic_favorite
            )
        }

        val displayTitle = title.ifEmpty { "사랑의 불시착" }
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        // 명장면 더보기
        findViewById<View>(R.id.btnHighlightMore).setOnClickListener {
            startActivity(
                Intent(this, HighlightListActivity::class.java)
                    .putExtra("title", displayTitle)
            )
        }

        // 회차별/총평 더보기 — 선택된 탭에 따라 이동
        findViewById<View>(R.id.btnEpisodeMore).setOnClickListener {
            if (selectedTab == "episode") {
                startActivity(
                    Intent(this, EpisodeArchiveActivity::class.java)
                        .putExtra("title", displayTitle)
                        .putExtra("releaseDate", releaseDate)
                )
            } else {
                startActivity(
                    Intent(this, ReviewListActivity::class.java)
                        .putExtra("title", displayTitle)
                        .putExtra("releaseDate", releaseDate)
                        .putExtra("contentType", "drama")
                )
            }
        }

        // 탭 칩 클릭
        val tabEpisode = findViewById<TextView>(R.id.tabEpisode)
        val tabReview  = findViewById<TextView>(R.id.tabReview)

        tabEpisode.setOnClickListener {
            if (selectedTab != "episode") {
                selectedTab = "episode"
                applyTabStyle(tabEpisode, true)
                applyTabStyle(tabReview, false)
                refreshRecordCards()
            }
        }
        tabReview.setOnClickListener {
            if (selectedTab != "review") {
                selectedTab = "review"
                applyTabStyle(tabEpisode, false)
                applyTabStyle(tabReview, true)
                refreshRecordCards()
            }
        }

        // FAB
        findViewById<View>(R.id.fabRecord).setOnClickListener { showRecordTypeDialog(displayTitle) }
    }

    override fun onResume() {
        super.onResume()
        refreshRecords()
    }

    private fun refreshRecords() {
        if (contentTitle.isEmpty()) return
        refreshHighlightCards()
        refreshRecordCards()
    }

    // ── 명장면 카드 (스와이프형, ContentDetailActivity와 동일) ──
    private fun refreshHighlightCards() {
        val container = findViewById<LinearLayout>(R.id.highlightCardContainer)
        container.removeAllViews()

        val highlights = RecordRepository.getHighlights(this, contentTitle)
        val cardLp = LinearLayout.LayoutParams(dp(102), LinearLayout.LayoutParams.MATCH_PARENT).apply {
            marginEnd = dp(12)
        }
        highlights.forEach { r ->
            container.addView(buildHighlightCard(r.sceneName, r.timeRange), cardLp)
        }
        container.addView(
            buildAddCard("drama"),
            LinearLayout.LayoutParams(dp(102), LinearLayout.LayoutParams.MATCH_PARENT)
        )
    }

    private fun buildHighlightCard(sceneName: String, timeRange: String): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(15), 0, dp(8), 0)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = dp(12).toFloat()
            }
            addView(TextView(this@DramaDetailActivity).apply {
                text = sceneName
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 12f
                typeface = Typeface.create(typeface, android.graphics.Typeface.BOLD)
                setLineSpacing(0f, 1.5f)
                includeFontPadding = false
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(TextView(this@DramaDetailActivity).apply {
                text = timeRange
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 11f
                includeFontPadding = false
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(4)
            })
        }
    }

    private fun buildAddCard(type: String): FrameLayout {
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = dp(12).toFloat()
            }
            isClickable = true
            isFocusable = true
            addView(ImageView(this@DramaDetailActivity).apply {
                setImageResource(R.drawable.ic_add)
            }, FrameLayout.LayoutParams(dp(24), dp(24)).apply {
                gravity = Gravity.CENTER
            })
            setOnClickListener {
                startActivity(
                    Intent(this@DramaDetailActivity, HighlightRecordActivity::class.java)
                        .putExtra("title", contentTitle.ifEmpty { "사랑의 불시착" })
                        .putExtra("contentType", type)
                )
            }
        }
    }

    // ── 회차별/총평 카드 (탭에 따라 다르게) ──
    private fun refreshRecordCards() {
        val container = findViewById<LinearLayout>(R.id.recordCardContainer)
        container.removeAllViews()

        if (selectedTab == "episode") {
            val episodes = RecordRepository.getEpisodes(this, contentTitle)
            episodes.take(2).forEachIndexed { idx, r ->
                if (idx > 0) container.addView(space(dp(8)))
                container.addView(buildEpisodeCard(r))
            }
            // 기록이 없을 때만 + 카드 표시
            if (episodes.isEmpty()) {
                container.addView(space(dp(8)))
                container.addView(buildRecordAddCard(isEpisode = true))
            }
        } else {
            val reviews = RecordRepository.getReviews(this, contentTitle)
            reviews.take(2).forEachIndexed { idx, r ->
                if (idx > 0) container.addView(space(dp(8)))
                container.addView(buildReviewCard(r))
            }
            // + 카드
            container.addView(space(dp(8)))
            container.addView(buildRecordAddCard(isEpisode = false))
        }
    }

    private fun buildEpisodeCard(r: RecordRepository.EpisodeRecord): LinearLayout {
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
                    Intent(this@DramaDetailActivity, EpisodeDetailActivity::class.java)
                        .putExtra("contentTitle", contentTitle)
                        .putExtra("episode", r.episode)
                        .putExtra("note", r.note)
                        .putExtra("savedAt", r.savedAt)
                        .putExtra("releaseDate", releaseDate)
                )
            }

            addView(buildDateBadge("${r.savedAt}ㆍ${r.episode}"),
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))

            addView(LinearLayout(this@DramaDetailActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(TextView(this@DramaDetailActivity).apply {
                    text = r.note
                    setTextColor(Color.parseColor("#E7E7E7"))
                    textSize = 12f
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    includeFontPadding = false
                }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                addView(ImageView(this@DramaDetailActivity).apply {
                    setImageResource(R.drawable.ic_chevron_right)
                    setColorFilter(Color.parseColor("#9F9FA1"))
                }, LinearLayout.LayoutParams(dp(20), dp(20)).apply { leftMargin = dp(8) })
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            })
        }
    }

    private fun buildReviewCard(r: RecordRepository.ReviewRecord): LinearLayout {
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
                    Intent(this@DramaDetailActivity, ReviewDetailActivity::class.java)
                        .putExtra("contentTitle", contentTitle)
                        .putExtra("reviewText", r.reviewText)
                        .putExtra("savedAt", r.savedAt)
                        .putExtra("releaseDate", releaseDate)
                        .putExtra("contentType", "drama")
                        .putExtra("emotionIndex", r.emotionIndex)
                )
            }

            addView(buildDateBadge(r.savedAt),
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))

            addView(LinearLayout(this@DramaDetailActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(TextView(this@DramaDetailActivity).apply {
                    text = r.reviewText
                    setTextColor(Color.parseColor("#E7E7E7"))
                    textSize = 12f
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                    includeFontPadding = false
                }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
                addView(ImageView(this@DramaDetailActivity).apply {
                    setImageResource(R.drawable.ic_chevron_right)
                    setColorFilter(Color.parseColor("#9F9FA1"))
                }, LinearLayout.LayoutParams(dp(20), dp(20)).apply { leftMargin = dp(8) })
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(10)
            })
        }
    }

    private fun buildRecordAddCard(isEpisode: Boolean): FrameLayout {
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = dp(12).toFloat()
            }
            isClickable = true
            isFocusable = true
            minimumHeight = dp(56)
            addView(ImageView(this@DramaDetailActivity).apply {
                setImageResource(R.drawable.ic_add)
            }, FrameLayout.LayoutParams(dp(24), dp(24)).apply {
                gravity = Gravity.CENTER
            })
            setOnClickListener {
                val displayTitle = contentTitle.ifEmpty { "사랑의 불시착" }
                if (isEpisode) {
                    startActivity(Intent(this@DramaDetailActivity, EpisodeRecordActivity::class.java).putExtra("title", displayTitle))
                } else {
                    startActivity(
                        Intent(this@DramaDetailActivity, ReviewRecordActivity::class.java)
                            .putExtra("title", displayTitle)
                            .putExtra("releaseDate", releaseDate)
                            .putExtra("contentType", "drama")
                    )
                }
            }
        }
    }

    private fun buildDateBadge(text: String): TextView {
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

    private fun applyTabStyle(tab: TextView, active: Boolean) {
        if (active) {
            tab.setTextColor(Color.parseColor("#3B3B3E"))
            tab.background = GradientDrawable().apply {
                setColor(Color.parseColor("#DAFF9E"))
                cornerRadius = dp(999).toFloat()
            }
        } else {
            tab.setTextColor(Color.parseColor("#9F9FA1"))
            tab.background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = dp(999).toFloat()
            }
        }
    }

    private fun space(height: Int): View {
        return View(this).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, height)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun showRecordTypeDialog(title: String) {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_record_type_drama)
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            val lp = attributes
            lp.dimAmount = 0.49f
            attributes = lp
        }

        dialog.findViewById<View>(R.id.btnClose).setOnClickListener { dialog.dismiss() }
        dialog.findViewById<View>(R.id.optionHighlight).setOnClickListener {
            dialog.dismiss()
            startActivity(Intent(this, HighlightRecordActivity::class.java).putExtra("title", title).putExtra("contentType", "drama"))
        }
        dialog.findViewById<View>(R.id.optionEpisode).setOnClickListener {
            dialog.dismiss()
            startActivity(Intent(this, EpisodeRecordActivity::class.java).putExtra("title", title))
        }
        dialog.findViewById<View>(R.id.optionReview).setOnClickListener {
            dialog.dismiss()
            startActivity(
                Intent(this, ReviewRecordActivity::class.java)
                    .putExtra("title", title)
                    .putExtra("releaseDate", releaseDate)
                    .putExtra("contentType", "drama")
            )
        }

        dialog.show()
    }
}
