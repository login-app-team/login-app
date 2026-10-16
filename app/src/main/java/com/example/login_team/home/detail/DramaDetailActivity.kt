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
import com.example.login_team.common.EmotionIcons
import com.example.login_team.common.NavBarHelper
import com.example.login_team.R
import com.example.login_team.common.RecordRepository
import coil.load
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class DramaDetailActivity : AppCompatActivity() {

    private var isFavorite = false
    private var contentTitle = ""
    private var releaseDate = ""
    private var contentId = 0
    private var posterUrl: String? = null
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
        contentId    = intent.getIntExtra("contentId", 0)
        val description = intent.getStringExtra("description") ?: ""
        val cast = intent.getStringArrayListExtra("cast") ?: emptyList<String>()
        val posterRes = intent.getIntExtra("posterRes", 0)
        posterUrl = intent.getStringExtra("posterUrl")

        if (posterUrl != null) {
            findViewById<ImageView>(R.id.imgHero).load(posterUrl) { crossfade(true); allowHardware(false) }
        } else if (posterRes != 0) {
            findViewById<ImageView>(R.id.imgHero).setImageResource(posterRes)
        }

        val title = contentTitle
        if (title.isNotEmpty()) {
            findViewById<TextView>(R.id.tvTitle).text = title
            findViewById<TextView>(R.id.tvDescription).text = description
            findViewById<TextView>(R.id.tvReleaseDate).text = releaseDate
            if (cast.isEmpty()) {
                findViewById<View>(R.id.castSection).visibility = View.GONE
            } else {
                if (cast.size >= 1) findViewById<TextView>(R.id.tvCast1).text = cast[0]
                if (cast.size >= 2) findViewById<TextView>(R.id.tvCast2).text = cast[1]
                if (cast.size >= 3) findViewById<TextView>(R.id.tvCast3).text = cast[2]
            }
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
                    .putExtra("contentType", "drama")
                    .putExtra("contentId", contentId)
            )
        }

        // 회차별/총평 더보기 — 선택된 탭에 따라 이동
        findViewById<View>(R.id.btnEpisodeMore).setOnClickListener {
            if (selectedTab == "episode") {
                startActivity(
                    Intent(this, EpisodeArchiveActivity::class.java)
                        .putExtra("title", displayTitle)
                        .putExtra("releaseDate", releaseDate)
                        .putExtra("contentId", contentId)
                        .putExtra("posterUrl", posterUrl)
                )
            } else {
                startActivity(
                    Intent(this, ReviewListActivity::class.java)
                        .putExtra("title", displayTitle)
                        .putExtra("releaseDate", releaseDate)
                        .putExtra("contentType", "drama")
                        .putExtra("contentId", contentId)
                        .putExtra("posterUrl", posterUrl)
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
                lifecycleScope.launch { refreshRecordCards() }
            }
        }
        tabReview.setOnClickListener {
            if (selectedTab != "review") {
                selectedTab = "review"
                applyTabStyle(tabEpisode, false)
                applyTabStyle(tabReview, true)
                lifecycleScope.launch { refreshRecordCards() }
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
        lifecycleScope.launch {
            refreshHighlightCards()
            refreshRecordCards()
        }
    }

    // ── 명장면 카드 (스와이프형, ContentDetailActivity와 동일) ──
    private suspend fun refreshHighlightCards() {
        val container = findViewById<LinearLayout>(R.id.highlightCardContainer)
        container.removeAllViews()

        val highlights = RecordRepository.getHighlights(contentId, contentTitle)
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
                        .putExtra("contentId", contentId)
                )
            }
        }
    }

    // ── 회차별/총평 카드 (탭에 따라 다르게, 최신 1건만 표시 — 기록이 없으면 카드 자체를 숨김) ──
    private suspend fun refreshRecordCards() {
        val container = findViewById<LinearLayout>(R.id.recordCardContainer)
        container.removeAllViews()

        if (selectedTab == "episode") {
            RecordRepository.getEpisodes(contentId, contentTitle).getOrNull(0)?.let { r ->
                container.addView(buildEpisodeCard(r))
            }
        } else {
            RecordRepository.getReviews(contentId, contentTitle).getOrNull(0)?.let { r ->
                container.addView(buildReviewCard(r))
            }
        }
    }

    private fun buildEpisodeCard(r: RecordRepository.EpisodeRecord): FrameLayout {
        return buildRecordMascotCard(
            mainText = r.note,
            metaText = "${r.savedAt}ㆍ${r.episode}",
            mascotRes = EmotionIcons.resFor(r.emotionIndex)
        ) {
            startActivity(
                Intent(this@DramaDetailActivity, EpisodeDetailActivity::class.java)
                    .putExtra("contentTitle", contentTitle)
                    .putExtra("episode", r.episode)
                    .putExtra("note", r.note)
                    .putExtra("savedAt", r.savedAt)
                    .putExtra("releaseDate", releaseDate)
                    .putExtra("emotionIndex", r.emotionIndex)
                    .putExtra("contentId", contentId)
                    .putExtra("editRecordId", r.id)
                    .putExtra("posterUrl", posterUrl)
            )
        }
    }

    private fun buildReviewCard(r: RecordRepository.ReviewRecord): FrameLayout {
        return buildRecordMascotCard(
            mainText = r.reviewText,
            metaText = r.savedAt,
            mascotRes = EmotionIcons.resFor(r.emotionIndex)
        ) {
            startActivity(
                Intent(this@DramaDetailActivity, ReviewDetailActivity::class.java)
                    .putExtra("contentTitle", contentTitle)
                    .putExtra("reviewText", r.reviewText)
                    .putExtra("savedAt", r.savedAt)
                    .putExtra("releaseDate", releaseDate)
                    .putExtra("contentType", "drama")
                    .putExtra("emotionIndex", r.emotionIndex)
                    .putExtra("contentId", contentId)
                    .putExtra("editRecordId", r.id)
                    .putExtra("posterUrl", posterUrl)
            )
        }
    }

    private fun buildRecordMascotCard(mainText: String, metaText: String, mascotRes: Int, onClick: () -> Unit): FrameLayout {
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = dp(12).toFloat()
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }

            addView(ImageView(this@DramaDetailActivity).apply {
                setImageResource(mascotRes)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }, FrameLayout.LayoutParams(dp(90), dp(90), Gravity.CENTER_VERTICAL).apply {
                leftMargin = dp(210)
            })

            addView(TextView(this@DramaDetailActivity).apply {
                text = mainText
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 16f
                typeface = Typeface.create(typeface, android.graphics.Typeface.BOLD)
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                includeFontPadding = false
            }, FrameLayout.LayoutParams(dp(170), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = dp(20)
                topMargin = dp(28)
            })

            addView(TextView(this@DramaDetailActivity).apply {
                text = metaText
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 14f
                typeface = Typeface.create(typeface, android.graphics.Typeface.BOLD)
                includeFontPadding = false
            }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = dp(20)
                topMargin = dp(73)
            })

            addView(FrameLayout(this@DramaDetailActivity).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#FEFEFE"))
                }
                addView(ImageView(this@DramaDetailActivity).apply {
                    setImageResource(R.drawable.ic_arrow_forward)
                }, FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
            }, FrameLayout.LayoutParams(dp(32), dp(32)).apply {
                leftMargin = dp(20)
                topMargin = dp(114)
            })
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(174))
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
            startActivity(
                Intent(this, HighlightRecordActivity::class.java)
                    .putExtra("title", title)
                    .putExtra("contentType", "drama")
                    .putExtra("contentId", contentId)
            )
        }
        dialog.findViewById<View>(R.id.optionEpisode).setOnClickListener {
            dialog.dismiss()
            startActivity(
                Intent(this, EpisodeRecordActivity::class.java)
                    .putExtra("title", title)
                    .putExtra("contentId", contentId)
                    .putExtra("posterUrl", posterUrl)
            )
        }
        dialog.findViewById<View>(R.id.optionReview).setOnClickListener {
            dialog.dismiss()
            startActivity(
                Intent(this, ReviewRecordActivity::class.java)
                    .putExtra("title", title)
                    .putExtra("releaseDate", releaseDate)
                    .putExtra("contentType", "drama")
                    .putExtra("contentId", contentId)
                    .putExtra("posterUrl", posterUrl)
            )
        }

        dialog.show()
    }
}
