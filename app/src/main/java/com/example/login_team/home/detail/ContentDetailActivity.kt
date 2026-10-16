package com.example.login_team.home.detail

import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.graphics.Paint
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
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

class ContentDetailActivity : AppCompatActivity() {

    private var contentTitle = ""
    private var releaseDate = ""
    private var contentId = 0
    private var isFavorite = false
    private var posterUrl: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_content_detail)

        val rootLayout = findViewById<FrameLayout>(R.id.rootLayout)
        NavBarHelper.attach(rootLayout, 0)

        clipToCircle(findViewById(R.id.ivCast1))
        clipToCircle(findViewById(R.id.ivCast2))
        clipToCircle(findViewById(R.id.ivCast3))
        clipToRoundRect(findViewById(R.id.ivVideoThumb1), dp(8))
        clipToRoundRect(findViewById(R.id.ivVideoThumb2), dp(8))

        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        contentTitle = intent.getStringExtra("title") ?: ""
        val title = contentTitle
        releaseDate = intent.getStringExtra("releaseDate") ?: ""
        contentId = intent.getIntExtra("contentId", 0)
        val description = intent.getStringExtra("description") ?: ""
        val cast = intent.getStringArrayListExtra("cast") ?: emptyList<String>()
        val posterRes = intent.getIntExtra("posterRes", 0)
        posterUrl = intent.getStringExtra("posterUrl")

        if (posterUrl != null) {
            findViewById<ImageView>(R.id.imgHero).load(posterUrl) { crossfade(true); allowHardware(false) }
        } else if (posterRes != 0) {
            findViewById<ImageView>(R.id.imgHero).setImageResource(posterRes)
        }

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

        val contentTitle = title.ifEmpty { "왕과사는남자" }
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<ImageView>(R.id.btnFavorite).setOnClickListener { toggleFavorite(it as ImageView) }
        findViewById<View>(R.id.btnHighlightMore).setOnClickListener {
            startActivity(
                Intent(this, HighlightListActivity::class.java)
                    .putExtra("title", contentTitle)
                    .putExtra("contentType", "movie")
                    .putExtra("contentId", contentId)
            )
        }
        findViewById<View>(R.id.btnReviewMore).setOnClickListener {
            startActivity(
                Intent(this, ReviewListActivity::class.java)
                    .putExtra("title", contentTitle)
                    .putExtra("releaseDate", releaseDate)
                    .putExtra("contentType", "movie")
                    .putExtra("contentId", contentId)
                    .putExtra("posterUrl", posterUrl)
            )
        }
        findViewById<View>(R.id.fabRecord).setOnClickListener { showRecordTypeDialog(contentTitle) }
    }

    override fun onResume() {
        super.onResume()
        refreshRecords()
    }

    private fun refreshRecords() {
        if (contentTitle.isEmpty()) return
        lifecycleScope.launch {
            refreshHighlightCards()

            val reviews = RecordRepository.getReviews(contentId, contentTitle)
            val rCard1 = findViewById<View>(R.id.cardReview1)
            reviews.getOrNull(0)?.let { r ->
                rCard1.visibility = View.VISIBLE
                findViewById<TextView>(R.id.tvReview1Date).text = r.savedAt
                findViewById<TextView>(R.id.tvReview1Text).text = r.reviewText
                findViewById<ImageView>(R.id.ivReviewMascot).setImageResource(EmotionIcons.resFor(r.emotionIndex))
                rCard1.setOnClickListener {
                    startActivity(
                        Intent(this@ContentDetailActivity, ReviewDetailActivity::class.java)
                            .putExtra("contentTitle", contentTitle)
                            .putExtra("reviewText", r.reviewText)
                            .putExtra("savedAt", r.savedAt)
                            .putExtra("releaseDate", releaseDate)
                            .putExtra("contentType", "movie")
                            .putExtra("emotionIndex", r.emotionIndex)
                            .putExtra("contentId", contentId)
                            .putExtra("editRecordId", r.id)
                            .putExtra("posterUrl", posterUrl)
                    )
                }
            } ?: run { rCard1.visibility = View.GONE }
        }
    }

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

        // + 추가 카드 (항상 마지막)
        container.addView(buildAddCard(), LinearLayout.LayoutParams(dp(102), LinearLayout.LayoutParams.MATCH_PARENT))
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

            addView(TextView(this@ContentDetailActivity).apply {
                text = sceneName
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 12f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setLineSpacing(0f, 1.5f)
                includeFontPadding = false
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

            addView(TextView(this@ContentDetailActivity).apply {
                text = timeRange
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 11f
                includeFontPadding = false
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(4)
            })
        }
    }

    private fun buildAddCard(): FrameLayout {
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = dp(12).toFloat()
            }
            isClickable = true
            isFocusable = true
            addView(ImageView(this@ContentDetailActivity).apply {
                setImageResource(R.drawable.ic_add)
            }, FrameLayout.LayoutParams(dp(24), dp(24)).apply {
                gravity = Gravity.CENTER
            })
            setOnClickListener {
                startActivity(
                    Intent(this@ContentDetailActivity, HighlightRecordActivity::class.java)
                        .putExtra("title", contentTitle)
                        .putExtra("contentType", "movie")
                        .putExtra("contentId", contentId)
                )
            }
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun toggleFavorite(heart: ImageView) {
        isFavorite = !isFavorite
        heart.setColorFilter(
            Color.parseColor(if (isFavorite) "#DAFF9E" else "#9F9FA1")
        )
    }

    private fun clipToCircle(view: View) {
        view.clipToOutline = true
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setOval(0, 0, v.width, v.height)
            }
        }
    }

    private fun clipToRoundRect(view: View, radiusPx: Int) {
        view.clipToOutline = true
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setRoundRect(0, 0, v.width, v.height, radiusPx.toFloat())
            }
        }
    }

    private fun showRecordTypeDialog(title: String) {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_record_type)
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
                    .putExtra("contentType", "movie")
                    .putExtra("contentId", contentId)
            )
        }
        dialog.findViewById<View>(R.id.optionReview).setOnClickListener {
            dialog.dismiss()
            startActivity(
                Intent(this, ReviewRecordActivity::class.java)
                    .putExtra("title", title)
                    .putExtra("releaseDate", releaseDate)
                    .putExtra("contentType", "movie")
                    .putExtra("contentId", contentId)
                    .putExtra("posterUrl", posterUrl)
            )
        }

        dialog.show()
    }
}