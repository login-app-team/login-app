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
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.example.login_team.R
import com.example.login_team.common.RecordRepository

class ReviewDetailActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navBarInset = 0

    private var contentTitle = ""
    private var reviewText = ""
    private var savedAt = ""
    private var releaseDate = ""
    private var contentType = ""
    private var emotionIndex = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        contentTitle = intent.getStringExtra("contentTitle") ?: ""
        reviewText   = intent.getStringExtra("reviewText") ?: ""
        savedAt      = intent.getStringExtra("savedAt") ?: ""
        releaseDate  = intent.getStringExtra("releaseDate") ?: ""
        contentType  = intent.getStringExtra("contentType") ?: ""
        emotionIndex = intent.getIntExtra("emotionIndex", -1)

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
        val latest = RecordRepository.getReviews(this, contentTitle).find { it.savedAt == savedAt }
        if (latest != null && (latest.reviewText != reviewText || latest.emotionIndex != emotionIndex)) {
            reviewText = latest.reviewText
            emotionIndex = latest.emotionIndex
            buildUI()
        }
    }

    private fun buildUI() {
        root.removeAllViews()
        val headerH = statusBarInset + dp(64)

        // 스크롤 영역
        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, headerH, 0, dp(100))
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        // 포스터
        content.addView(buildPosterSection(), LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
            topMargin = dp(24)
        })

        // 감정 기록 섹션
        content.addView(buildEmotionSection(), LinearLayout.LayoutParams(matchParent, wrapContent).apply {
            topMargin = dp(32)
        })

        // 총평 텍스트 카드
        content.addView(buildReviewCard(), LinearLayout.LayoutParams(matchParent, wrapContent).apply {
            topMargin = dp(32)
            leftMargin = dp(16)
            rightMargin = dp(16)
        })

        scroll.addView(content, ViewGroup.LayoutParams(matchParent, wrapContent))
        root.addView(scroll, FrameLayout.LayoutParams(matchParent, matchParent))

        // 고정 헤더
        root.addView(buildHeader(headerH), FrameLayout.LayoutParams(matchParent, headerH))

        // 수정하기 버튼 (하단 고정)
        root.addView(buildEditButton(), FrameLayout.LayoutParams(wrapContent, dp(44)).apply {
            gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            bottomMargin = dp(53) + navBarInset
        })
    }

    private fun posterResFor(title: String): Int? = when (title) {
        "웰컴투 삼달리" -> R.drawable.archive_watching_01
        "구르미 그린 달빛" -> R.drawable.archive_poster_04
        "뷰티 인사이드" -> R.drawable.archive_watching_03
        "치즈인더트랩" -> R.drawable.archive_poster_06
        "도깨비" -> R.drawable.archive_poster_02
        "무빙" -> R.drawable.archive_poster_05
        "왕과사는남자" -> R.drawable.poster_wanggwa_sanun_namja
        "이태원 클라쓰" -> R.drawable.archive_poster_11
        "도도솔솔라라솔" -> R.drawable.archive_watching_04
        "사랑의 불시착" -> R.drawable.archive_poster_10
        "옷소매 붉은 끝동" -> R.drawable.archive_poster_08
        else -> null
    }

    private fun buildPosterSection(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL

            val posterRes = posterResFor(contentTitle)
            val posterView: View = if (posterRes != null) {
                ImageView(this@ReviewDetailActivity).apply {
                    setImageResource(posterRes)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    clipToOutline = true
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(v: View, outline: Outline) {
                            outline.setRoundRect(0, 0, v.width, v.height, dp(12).toFloat())
                        }
                    }
                    elevation = dp(6).toFloat()
                }
            } else {
                FrameLayout(this@ReviewDetailActivity).apply {
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#3B3B3E"))
                        cornerRadius = dp(12).toFloat()
                    }
                    elevation = dp(6).toFloat()
                }
            }
            val glowWrapper = FrameLayout(this@ReviewDetailActivity).apply {
                background = ContextCompat.getDrawable(this@ReviewDetailActivity, R.drawable.glow_poster)
                setPadding(dp(8), dp(8), dp(8), dp(8))
                addView(posterView, FrameLayout.LayoutParams(dp(116), dp(174)).apply {
                    gravity = Gravity.CENTER
                })
            }
            addView(glowWrapper, LinearLayout.LayoutParams(dp(116 + 16), dp(174 + 16)))

            // 콘텐츠 제목
            addView(TextView(this@ReviewDetailActivity).apply {
                text = contentTitle
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 18f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                gravity = Gravity.CENTER
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                topMargin = dp(16)
            })

            // 종류·연도 (있을 때만)
            val typeLabel = buildTypeLabel()
            if (typeLabel.isNotEmpty()) {
                addView(TextView(this@ReviewDetailActivity).apply {
                    text = typeLabel
                    setTextColor(Color.parseColor("#9F9FA1"))
                    textSize = 14f
                    gravity = Gravity.CENTER
                    includeFontPadding = false
                }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                    topMargin = dp(4)
                })
            }
        }
    }

    private fun buildTypeLabel(): String {
        val type = when (contentType) {
            "movie" -> "영화"
            "drama" -> "드라마"
            else -> ""
        }
        val year = releaseDate.take(4)
        return when {
            type.isNotEmpty() && year.length == 4 -> "$type · $year"
            type.isNotEmpty() -> type
            year.length == 4 -> year
            else -> ""
        }
    }

    private fun buildEmotionSection(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, dp(16), 0)

            addView(TextView(this@ReviewDetailActivity).apply {
                text = "감정 기록"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 16f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent))

            // 감정 이모지 5개 (justify-between, 읽기 전용)
            addView(LinearLayout(this@ReviewDetailActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL

                val emotionDrawables = listOf(
                    R.drawable.emotion_happy,
                    R.drawable.emotion_surprised,
                    R.drawable.emotion_angry,
                    R.drawable.emotion_sad,
                    R.drawable.emotion_crying
                )
                emotionDrawables.forEachIndexed { i, drawableRes ->
                    if (i > 0) {
                        addView(Space(this@ReviewDetailActivity),
                            LinearLayout.LayoutParams(0, 1, 1f))
                    }
                    val selected = i == emotionIndex
                    val size = dp(if (selected) 56 else 48)
                    addView(ImageView(this@ReviewDetailActivity).apply {
                        setImageResource(drawableRes)
                        alpha = if (selected || emotionIndex == -1) 1f else 0.5f
                    }, LinearLayout.LayoutParams(size, size))
                }
            }, LinearLayout.LayoutParams(matchParent, wrapContent).apply {
                topMargin = dp(16)
            })
        }
    }

    private fun buildReviewCard(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(16), dp(16), dp(16), dp(16))

            addView(TextView(this@ReviewDetailActivity).apply {
                text = reviewText
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 14f
                includeFontPadding = false
                setLineSpacing(0f, 1.5f)
            }, LinearLayout.LayoutParams(matchParent, wrapContent))
        }
    }

    private fun buildHeader(headerH: Int): FrameLayout {
        return FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#212121"))

            addView(ImageView(this@ReviewDetailActivity).apply {
                setImageResource(R.drawable.ic_back)
                isClickable = true
                isFocusable = true
                setOnClickListener { finish() }
            }, FrameLayout.LayoutParams(dp(24), dp(24)).apply {
                gravity = Gravity.START or Gravity.BOTTOM
                leftMargin = dp(16)
                bottomMargin = dp(16)
            })

            addView(TextView(this@ReviewDetailActivity).apply {
                text = "총평 기록"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 24f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                gravity = Gravity.CENTER
                includeFontPadding = false
            }, FrameLayout.LayoutParams(matchParent, dp(56)).apply {
                gravity = Gravity.BOTTOM
            })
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

            addView(ImageView(this@ReviewDetailActivity).apply {
                setImageResource(R.drawable.ic_edit)
                setColorFilter(Color.parseColor("#191919"))
            }, LinearLayout.LayoutParams(dp(20), dp(20)))

            addView(TextView(this@ReviewDetailActivity).apply {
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
                    Intent(this@ReviewDetailActivity, ReviewRecordActivity::class.java)
                        .putExtra("title", contentTitle)
                        .putExtra("releaseDate", releaseDate)
                        .putExtra("contentType", contentType)
                        .putExtra("editMode", true)
                        .putExtra("editReviewText", reviewText)
                        .putExtra("editSavedAt", savedAt)
                        .putExtra("editEmotionIndex", emotionIndex)
                )
            }
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private val matchParent = ViewGroup.LayoutParams.MATCH_PARENT
    private val wrapContent = ViewGroup.LayoutParams.WRAP_CONTENT
}
