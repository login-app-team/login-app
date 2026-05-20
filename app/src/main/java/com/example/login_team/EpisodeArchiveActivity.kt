package com.example.login_team

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

class EpisodeArchiveActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        setContentView(R.layout.activity_episode_archive)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootLayout)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(0, bars.top, 0, 0)
            insets
        }

        val title = intent.getStringExtra("title") ?: "사랑의 불시착"

        findViewById<View>(R.id.btnBack).setOnClickListener { finish() }

        val onCardClick = View.OnClickListener {
            startActivity(
                Intent(this, EpisodeRecordActivity::class.java)
                    .putExtra("title", title)
            )
        }

        listOf(
            R.id.cardEpisode1,
            R.id.cardEpisode2,
            R.id.cardEpisode3,
            R.id.cardEpisode4,
            R.id.cardEpisode5
        ).forEach { id -> findViewById<View>(id).setOnClickListener(onCardClick) }
    }
}
