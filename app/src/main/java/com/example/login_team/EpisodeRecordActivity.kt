package com.example.login_team

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class EpisodeRecordActivity : AppCompatActivity() {

    private var selectedEpisode = 1
    private lateinit var tvEpisode: TextView
    private var contentTitle = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_episode_record)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootLayout)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        tvEpisode = findViewById(R.id.tvEpisode)

        contentTitle = intent.getStringExtra("title") ?: ""
        if (contentTitle.isNotEmpty()) {
            findViewById<TextView>(R.id.tvContentTitle).text = contentTitle
        }

        val etEpisodeNote = findViewById<EditText>(R.id.etEpisodeNote).apply {
            maxLines = Int.MAX_VALUE
            setOnTouchListener { v, event ->
                v.parent.requestDisallowInterceptTouchEvent(true)
                if (event.action == MotionEvent.ACTION_UP) {
                    v.parent.requestDisallowInterceptTouchEvent(false)
                }
                false
            }
        }

        findViewById<View>(R.id.episodeSelector).setOnClickListener { showEpisodePopup(it) }
        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnCancel).setOnClickListener { finish() }
        findViewById<View>(R.id.btnSave).setOnClickListener {
            val note = etEpisodeNote.text.toString().trim()
            if (note.isEmpty()) {
                Toast.makeText(this, "내용을 입력해 주세요.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            RecordRepository.saveEpisode(
                this,
                RecordRepository.EpisodeRecord(
                    contentTitle = contentTitle,
                    episode = "${selectedEpisode}화",
                    note = note,
                    savedAt = RecordRepository.today()
                )
            )
            Toast.makeText(this, "${selectedEpisode}화 기록이 저장됐어요!", Toast.LENGTH_SHORT).show()
            finish()
        }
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
            popupView, popupWidthPx, ViewGroup.LayoutParams.WRAP_CONTENT, true
        ).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable = true
            elevation = 8f * density
        }
        popup.showAsDropDown(anchor, anchor.width, (4 * density).toInt())
    }
}
