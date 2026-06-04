package com.example.login_team

import android.os.Bundle
import android.view.MotionEvent
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class ReviewRecordActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_review_record)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootLayout)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        val etReview = findViewById<EditText>(R.id.etReview).apply {
            maxLines = Int.MAX_VALUE
            setOnTouchListener { v, event ->
                v.parent.requestDisallowInterceptTouchEvent(true)
                if (event.action == MotionEvent.ACTION_UP) {
                    v.parent.requestDisallowInterceptTouchEvent(false)
                }
                false
            }
        }

        val contentTitle = intent.getStringExtra("title") ?: ""
        if (contentTitle.isNotEmpty()) {
            findViewById<TextView>(R.id.tvContentTitle).text = contentTitle
        }

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<View>(R.id.btnCancel).setOnClickListener { finish() }
        findViewById<View>(R.id.btnSave).setOnClickListener {
            val reviewText = etReview.text.toString().trim()
            if (reviewText.isEmpty()) {
                Toast.makeText(this, "총평을 입력해 주세요.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            RecordRepository.saveReview(
                this,
                RecordRepository.ReviewRecord(
                    contentTitle = contentTitle,
                    reviewText = reviewText,
                    savedAt = RecordRepository.today()
                )
            )
            Toast.makeText(this, "총평이 저장됐어요!", Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}
