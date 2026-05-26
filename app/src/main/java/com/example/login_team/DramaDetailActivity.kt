package com.example.login_team

import android.app.Dialog
import android.content.Intent
import android.graphics.Paint
import android.os.Bundle
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class DramaDetailActivity : AppCompatActivity() {

    private var isFavorite = false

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

        val btnFavorite = findViewById<ImageView>(R.id.btnFavorite)
        btnFavorite.setOnClickListener {
            isFavorite = !isFavorite
            btnFavorite.setImageResource(
                if (isFavorite) R.drawable.ic_favorite_filled else R.drawable.ic_favorite
            )
        }

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnHighlightMore).setOnClickListener {
            startActivity(
                Intent(this, HighlightListActivity::class.java)
                    .putExtra("title", "사랑의 불시착")
            )
        }
        findViewById<View>(R.id.btnEpisodeMore).setOnClickListener {
            startActivity(
                Intent(this, EpisodeArchiveActivity::class.java)
                    .putExtra("title", "사랑의 불시착")
            )
        }
        findViewById<View>(R.id.fabRecord).setOnClickListener { showRecordTypeDialog() }
    }

    private fun showRecordTypeDialog() {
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
            startActivity(Intent(this, HighlightRecordActivity::class.java)
                .putExtra("title", "사랑의 불시착")
                .putExtra("contentType", "drama"))
        }
        dialog.findViewById<View>(R.id.optionEpisode).setOnClickListener {
            dialog.dismiss()
            startActivity(Intent(this, EpisodeRecordActivity::class.java).putExtra("title", "사랑의 불시착"))
        }
        dialog.findViewById<View>(R.id.optionReview).setOnClickListener {
            dialog.dismiss()
            startActivity(Intent(this, ReviewRecordActivity::class.java).putExtra("title", "사랑의 불시착"))
        }

        dialog.show()
    }
}