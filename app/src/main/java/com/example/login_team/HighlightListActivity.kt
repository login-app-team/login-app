package com.example.login_team

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

class HighlightListActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_highlight_list)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootLayout)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(0, bars.top, 0, 0)
            insets
        }

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        val title = intent.getStringExtra("title") ?: "사랑의 불시착"
        findViewById<View>(R.id.btnEditHighlight).setOnClickListener {
            startActivity(
                Intent(this, HighlightRecordActivity::class.java)
                    .putExtra("title", title)
                    .putExtra("contentType", "drama")
            )
        }
    }
}
