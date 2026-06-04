package com.example.login_team

import android.app.Dialog
import android.content.Intent
import android.graphics.Paint
import android.os.Bundle
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class ContentDetailActivity : AppCompatActivity() {

    private var contentTitle = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_content_detail)

        val rootLayout = findViewById<FrameLayout>(R.id.rootLayout)
        NavBarHelper.attach(rootLayout, 0)

        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        contentTitle = intent.getStringExtra("title") ?: ""
        val title = contentTitle
        val releaseDate = intent.getStringExtra("releaseDate") ?: ""
        val description = intent.getStringExtra("description") ?: ""
        val cast = intent.getStringArrayListExtra("cast") ?: emptyList<String>()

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
            tvDesc.ellipsize = android.text.TextUtils.TruncateAt.END
            tvCollapse.visibility = View.GONE
            tvMore.visibility = View.VISIBLE
        }

        val contentTitle = title.ifEmpty { "왕과사는남자" }
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.fabRecord).setOnClickListener { showRecordTypeDialog(contentTitle) }
    }

    override fun onResume() {
        super.onResume()
        refreshRecords()
    }

    private fun refreshRecords() {
        if (contentTitle.isEmpty()) return

        val highlights = RecordRepository.getHighlights(this, contentTitle)
        val card1 = findViewById<android.view.View>(R.id.cardHighlight1)
        val card2 = findViewById<android.view.View>(R.id.cardHighlight2)
        highlights.getOrNull(0)?.let { r ->
            card1.visibility = android.view.View.VISIBLE
            findViewById<TextView>(R.id.tvHighlight1Name).text = r.sceneName
            findViewById<TextView>(R.id.tvHighlight1Time).text = r.timeRange
        } ?: run { card1.visibility = android.view.View.GONE }
        highlights.getOrNull(1)?.let { r ->
            card2.visibility = android.view.View.VISIBLE
            findViewById<TextView>(R.id.tvHighlight2Name).text = r.sceneName
            findViewById<TextView>(R.id.tvHighlight2Time).text = r.timeRange
        } ?: run { card2.visibility = android.view.View.GONE }

        val reviews = RecordRepository.getReviews(this, contentTitle)
        val rCard1 = findViewById<android.view.View>(R.id.cardReview1)
        val rCard2 = findViewById<android.view.View>(R.id.cardReview2)
        reviews.getOrNull(0)?.let { r ->
            rCard1.visibility = android.view.View.VISIBLE
            findViewById<TextView>(R.id.tvReview1Date).text = r.savedAt
            findViewById<TextView>(R.id.tvReview1Text).text = r.reviewText
        } ?: run { rCard1.visibility = android.view.View.GONE }
        reviews.getOrNull(1)?.let { r ->
            rCard2.visibility = android.view.View.VISIBLE
            findViewById<TextView>(R.id.tvReview2Date).text = r.savedAt
            findViewById<TextView>(R.id.tvReview2Text).text = r.reviewText
        } ?: run { rCard2.visibility = android.view.View.GONE }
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
            startActivity(Intent(this, HighlightRecordActivity::class.java)
                .putExtra("title", title)
                .putExtra("contentType", "movie"))
        }
        dialog.findViewById<View>(R.id.optionReview).setOnClickListener {
            dialog.dismiss()
            startActivity(Intent(this, ReviewRecordActivity::class.java).putExtra("title", title))
        }

        dialog.show()
    }
}
