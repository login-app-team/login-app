package com.example.login_team.home.detail

import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import coil.load
import com.example.login_team.common.DeleteRecordDialog
import com.example.login_team.common.EmotionIcons
import com.example.login_team.common.GradientBlobView
import com.example.login_team.common.RecordRepository
import com.example.login_team.R
import com.example.login_team.common.expandTouchArea
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class EpisodeDetailActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navBarInset = 0

    private var contentTitle = ""
    private var episode = ""
    private var note = ""
    private var savedAt = ""
    private var releaseDate = ""
    private var emotionIndex = -1
    private var contentId = 0
    private var editRecordId = 0
    private var posterUrl: String? = null

    private val emotionDrawables = EmotionIcons.drawables

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        contentTitle = intent.getStringExtra("contentTitle") ?: ""
        episode      = intent.getStringExtra("episode") ?: ""
        note         = intent.getStringExtra("note") ?: ""
        savedAt      = intent.getStringExtra("savedAt") ?: ""
        releaseDate  = intent.getStringExtra("releaseDate") ?: ""
        emotionIndex = intent.getIntExtra("emotionIndex", -1)
        contentId    = intent.getIntExtra("contentId", 0)
        editRecordId = intent.getIntExtra("editRecordId", 0)
        posterUrl    = intent.getStringExtra("posterUrl")

        root = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#212121")) }
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            if (statusBarInset != bars.top || navBarInset != bars.bottom) {
                statusBarInset = bars.top
                navBarInset    = bars.bottom
                buildUI()
            }
            insets
        }
        buildUI()
    }

    override fun onResume() {
        super.onResume()
        if (!::root.isInitialized) return
        lifecycleScope.launch {
            val latest = RecordRepository.getEpisodes(contentId, contentTitle).find { it.id == editRecordId }
            if (latest != null && (latest.note != note || latest.emotionIndex != emotionIndex)) {
                note = latest.note
                emotionIndex = latest.emotionIndex
                buildUI()
            }
        }
    }

    private fun buildUI() {
        root.removeAllViews()
        val headerH = statusBarInset + dp(64)

        // 배경 그라디언트 blob (피그마: 중심 x=calc(41.67%+6px)=156dp, top=-107px, 594x546dp)
        root.addView(GradientBlobView.create(this), FrameLayout.LayoutParams(dp(594), dp(546)).apply {
            gravity = Gravity.TOP
            topMargin = -dp(107)
            leftMargin = -dp(141)
        })

        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, headerH, 0, dp(100))
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        content.addView(buildPosterSection(), LinearLayout.LayoutParams(matchParent, wrapContent).apply {
            topMargin = dp(16)
        })

        content.addView(buildNoteSection(), LinearLayout.LayoutParams(matchParent, wrapContent).apply {
            topMargin = dp(32)
            leftMargin = dp(16)
            rightMargin = dp(16)
            bottomMargin = dp(16)
        })

        scroll.addView(content, ViewGroup.LayoutParams(matchParent, wrapContent))
        root.addView(scroll, FrameLayout.LayoutParams(matchParent, matchParent))

        root.addView(buildHeader(headerH), FrameLayout.LayoutParams(matchParent, headerH))

        root.addView(buildEditButton(), FrameLayout.LayoutParams(wrapContent, dp(44)).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(53) + navBarInset
        })
    }

    private fun buildPosterSection(): FrameLayout {
        val posterView: View = if (!posterUrl.isNullOrBlank()) {
            ImageView(this).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                clipToOutline = true
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, outline: Outline) {
                        outline.setRoundRect(0, 0, v.width, v.height, dp(8).toFloat())
                    }
                }
                elevation = dp(4).toFloat()
                load(posterUrl) { crossfade(true); allowHardware(false) }
            }
        } else {
            FrameLayout(this).apply {
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#3B3B3E"))
                    cornerRadius = dp(8).toFloat()
                }
            }
        }

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), 0, dp(16), 0)

            addView(posterView, LinearLayout.LayoutParams(dp(80), dp(120)))

            // 제목 + 회차 + 날짜
            addView(LinearLayout(this@EpisodeDetailActivity).apply {
                orientation = LinearLayout.VERTICAL

                addView(TextView(this@EpisodeDetailActivity).apply {
                    text = contentTitle
                    setTextColor(Color.parseColor("#E7E7E7"))
                    textSize = 24f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    includeFontPadding = false
                }, LinearLayout.LayoutParams(wrapContent, wrapContent))

                if (episode.isNotEmpty()) {
                    addView(TextView(this@EpisodeDetailActivity).apply {
                        text = episode
                        setTextColor(Color.parseColor("#9F9FA1"))
                        textSize = 16f
                        includeFontPadding = false
                    }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                        topMargin = dp(8)
                    })
                }

                if (releaseDate.isNotEmpty()) {
                    addView(TextView(this@EpisodeDetailActivity).apply {
                        text = releaseDate
                        setTextColor(Color.parseColor("#9F9FA1"))
                        textSize = 16f
                        includeFontPadding = false
                    }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                        topMargin = dp(8)
                    })
                }
            }, LinearLayout.LayoutParams(0, wrapContent, 1f).apply {
                leftMargin = dp(20)
            })
        }

        // 감정 이모지를 포스터 오른쪽 아래 모서리에 배지처럼 겹쳐 올린다(피그마 총평/회차
        // 기록 상세와 동일한 위치: 포스터 기준 left=56, top=81). 회차별 화면은 회차 줄이 하나
        // 더 있어 총평과 같은 52dp 크기면 날짜 텍스트(제목 왼쪽 x=116부터 시작)와 겹치므로,
        // 같은 자리에서 40dp로 살짝 줄여 텍스트 영역과 안 겹치게 한다.
        return FrameLayout(this).apply {
            addView(row, FrameLayout.LayoutParams(matchParent, wrapContent))

            val emotionRes = emotionDrawables.getOrNull(emotionIndex)
            if (emotionRes != null) {
                addView(ImageView(this@EpisodeDetailActivity).apply {
                    setImageResource(emotionRes)
                    elevation = dp(4).toFloat()
                }, FrameLayout.LayoutParams(dp(40), dp(40)).apply {
                    leftMargin = dp(16 + 56)
                    topMargin = dp(85)
                })
            }
        }
    }

    private fun buildNoteSection(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL

            addView(TextView(this@EpisodeDetailActivity).apply {
                text = "내가 남긴 회차 기록"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 16f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent))

            addView(buildNoteCard(), LinearLayout.LayoutParams(matchParent, wrapContent).apply {
                topMargin = dp(8)
            })
        }
    }

    private fun buildNoteCard(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(16), dp(16), dp(16), dp(16))

            addView(TextView(this@EpisodeDetailActivity).apply {
                text = note
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 16f
                includeFontPadding = false
                setLineSpacing(0f, 1.5f)
            }, LinearLayout.LayoutParams(matchParent, wrapContent))
        }
    }

    private fun buildHeader(headerH: Int): FrameLayout {
        return FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#212121"))

            addView(ImageView(this@EpisodeDetailActivity).apply {
                setImageResource(R.drawable.ic_back)
                isClickable = true
                isFocusable = true
                setOnClickListener { finish() }
                expandTouchArea()
            }, FrameLayout.LayoutParams(dp(24), dp(24)).apply {
                gravity = Gravity.START or Gravity.BOTTOM
                leftMargin = dp(16)
                bottomMargin = dp(16)
            })

            addView(TextView(this@EpisodeDetailActivity).apply {
                text = "회차별 기록"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 24f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                gravity = Gravity.CENTER
                includeFontPadding = false
            }, FrameLayout.LayoutParams(matchParent, dp(56)).apply {
                gravity = Gravity.BOTTOM
            })

            addView(ImageView(this@EpisodeDetailActivity).apply {
                setImageResource(R.drawable.ic_delete)
                contentDescription = "기록 삭제"
                isClickable = true
                isFocusable = true
                setOnClickListener { showDeleteDialog() }
            }, FrameLayout.LayoutParams(dp(24), dp(24)).apply {
                gravity = Gravity.END or Gravity.BOTTOM
                rightMargin = dp(16)
                bottomMargin = dp(16)
            })
        }
    }

    private fun showDeleteDialog() {
        DeleteRecordDialog.show(this) { dismiss ->
            lifecycleScope.launch {
                val ok = RecordRepository.deleteEpisode(editRecordId)
                dismiss()
                if (ok) {
                    finish()
                } else {
                    Toast.makeText(this@EpisodeDetailActivity, "삭제에 실패했어요. 다시 시도해주세요.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun buildEditButton(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(8), dp(16), dp(8))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#DAFF9E"))
                cornerRadius = dp(999).toFloat()
            }
            isClickable = true
            isFocusable = true

            addView(ImageView(this@EpisodeDetailActivity).apply {
                setImageResource(R.drawable.ic_edit)
                setColorFilter(Color.parseColor("#191919"))
            }, LinearLayout.LayoutParams(dp(20), dp(20)))

            addView(TextView(this@EpisodeDetailActivity).apply {
                text = "수정하기"
                setTextColor(Color.parseColor("#191919"))
                textSize = 14f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                gravity = Gravity.CENTER
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                leftMargin = dp(4)
            })

            setOnClickListener {
                startActivity(
                    Intent(this@EpisodeDetailActivity, EpisodeRecordActivity::class.java)
                        .putExtra("title", contentTitle)
                        .putExtra("releaseDate", releaseDate)
                        .putExtra("contentId", contentId)
                        .putExtra("editMode", true)
                        .putExtra("editRecordId", editRecordId)
                        .putExtra("editEpisode", episode)
                        .putExtra("editNote", note)
                        .putExtra("editSavedAt", savedAt)
                        .putExtra("editEmotionIndex", emotionIndex)
                        .putExtra("posterUrl", posterUrl)
                )
                // 이 화면(기록 상세)은 수정 화면과 콘텐츠 상세 사이 경유지라 바로 닫는다 —
                // 그래야 수정 화면에서 뒤로가기를 눌렀을 때(저장하든 취소하든) 다시 이 화면을
                // 거치지 않고 콘텐츠 상세로 바로 돌아간다.
                finish()
            }
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private val matchParent = ViewGroup.LayoutParams.MATCH_PARENT
    private val wrapContent = ViewGroup.LayoutParams.WRAP_CONTENT
}
