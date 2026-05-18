package com.example.login_team

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class HighlightRecordActivity : AppCompatActivity() {

    private var selectedEpisode = 1
    private lateinit var tvEpisode: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_highlight_record)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootLayout)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        tvEpisode = findViewById(R.id.tvEpisode)

        intent.getStringExtra("title")?.let {
            findViewById<TextView>(R.id.tvContentTitle).text = it
        }

        val isDrama = intent.getStringExtra("contentType") == "drama"
        findViewById<View>(R.id.episodeChipRow).visibility =
            if (isDrama) View.VISIBLE else View.GONE

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnCancel).setOnClickListener { finish() }
        findViewById<View>(R.id.btnSave).setOnClickListener { finish() }
        findViewById<View>(R.id.photoArea).setOnClickListener { showPhotoSourceDialog() }

        val episodeChip = findViewById<View>(R.id.episodeChip)
        episodeChip.setOnClickListener { showEpisodePopup(it) }
    }

    private fun showEpisodePopup(anchor: View) {
        val density = resources.displayMetrics.density
        val popupWidthPx = (104 * density).toInt()
        val hPad = (16 * density).toInt()
        val vPad = (8 * density).toInt()

        val popupView = LayoutInflater.from(this)
            .inflate(R.layout.popup_episode_selector, null)
        val container = popupView.findViewById<LinearLayout>(R.id.episodeContainer)

        var popup: PopupWindow? = null

        for (i in 1..16) {
            val item = TextView(this).apply {
                text = "${i}화"
                textSize = 16f
                setTextColor(Color.parseColor("#E7E7E7"))
                setPadding(hPad, vPad, hPad, vPad)
                setBackgroundColor(
                    if (i == selectedEpisode) Color.parseColor("#58585D")
                    else Color.parseColor("#3B3B3E")
                )
                setOnClickListener {
                    selectedEpisode = i
                    tvEpisode.text = "${i}화"
                    popup?.dismiss()
                }
            }
            container.addView(item)
        }

        popup = PopupWindow(
            popupView,
            popupWidthPx,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            true
        ).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable = true
            elevation = 8f * density
        }

        // 팝업 왼쪽을 칩 오른쪽에 붙여서 표시
        popup.showAsDropDown(anchor, anchor.width, (4 * density).toInt())
    }

    private fun showPhotoSourceDialog() {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.popup_photo_source)
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            setDimAmount(0f)
        }
        dialog.setCanceledOnTouchOutside(true)

        dialog.findViewById<View>(R.id.btnCamera).setOnClickListener { dialog.dismiss() }
        dialog.findViewById<View>(R.id.btnGallery).setOnClickListener { dialog.dismiss() }

        dialog.show()
    }
}
