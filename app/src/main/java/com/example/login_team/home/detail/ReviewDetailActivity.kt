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
import com.example.login_team.R
import com.example.login_team.common.expandTouchArea
import com.example.login_team.common.DeleteRecordDialog
import com.example.login_team.common.EmotionIcons
import com.example.login_team.common.GradientBlobView
import com.example.login_team.common.RecordRepository
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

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
    private var contentId = 0
    private var editRecordId = 0
    private var posterUrl: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        contentTitle = intent.getStringExtra("contentTitle") ?: ""
        reviewText   = intent.getStringExtra("reviewText") ?: ""
        savedAt      = intent.getStringExtra("savedAt") ?: ""
        releaseDate  = intent.getStringExtra("releaseDate") ?: ""
        contentType  = intent.getStringExtra("contentType") ?: ""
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
            val latest = RecordRepository.getReviews(contentId, contentTitle).find { it.id == editRecordId }
            if (latest != null && (latest.reviewText != reviewText || latest.emotionIndex != emotionIndex)) {
                reviewText = latest.reviewText
                emotionIndex = latest.emotionIndex
                buildUI()
            }
        }
    }

    private fun buildUI() {
        root.removeAllViews()
        val headerH = statusBarInset + dp(64)

        // 배경 그라디언트 blob (피그마: 중심 x=calc(41.67%+6px)=156dp, top=-107px, 594x546dp)
        // leftMargin = 156 - 594/2 = -141dp (홈 화면과 같은 계산)
        root.addView(GradientBlobView.create(this), FrameLayout.LayoutParams(dp(594), dp(546)).apply {
            gravity = Gravity.TOP
            topMargin = -dp(107)
            leftMargin = -dp(141)
        })

        // 스크롤 영역
        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, headerH, 0, dp(100))
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        // 포스터 + 제목 + 날짜 + 감정 이모지
        content.addView(buildPosterSection(), LinearLayout.LayoutParams(matchParent, wrapContent).apply {
            topMargin = dp(16)
        })

        // 총평 텍스트 카드
        content.addView(buildReviewSection(), LinearLayout.LayoutParams(matchParent, wrapContent).apply {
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

    private val emotionDrawables = EmotionIcons.drawables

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

            // 제목 + 날짜
            addView(LinearLayout(this@ReviewDetailActivity).apply {
                orientation = LinearLayout.VERTICAL

                addView(TextView(this@ReviewDetailActivity).apply {
                    text = contentTitle
                    setTextColor(Color.parseColor("#E7E7E7"))
                    textSize = 24f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    includeFontPadding = false
                }, LinearLayout.LayoutParams(wrapContent, wrapContent))

                if (releaseDate.isNotEmpty()) {
                    addView(TextView(this@ReviewDetailActivity).apply {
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
        // 기록 상세). row를 감싸는 이 FrameLayout은 badge의 margin까지 포함해 wrap_content
        // 높이를 계산하므로(133dp = 포스터 120dp보다 큼), clipChildren 설정 없이도 배지 전체가
        // 잘리지 않고 그려진다.
        return FrameLayout(this).apply {
            addView(row, FrameLayout.LayoutParams(matchParent, wrapContent))

            val emotionRes = emotionDrawables.getOrNull(emotionIndex)
            if (emotionRes != null) {
                addView(ImageView(this@ReviewDetailActivity).apply {
                    setImageResource(emotionRes)
                    elevation = dp(4).toFloat()
                }, FrameLayout.LayoutParams(dp(52), dp(52)).apply {
                    leftMargin = dp(16 + 56)
                    topMargin = dp(85)
                })
            }
        }
    }

    private fun buildReviewSection(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL

            addView(TextView(this@ReviewDetailActivity).apply {
                text = "내가 남긴 총평 기록"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 16f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent))

            addView(buildReviewCard(), LinearLayout.LayoutParams(matchParent, wrapContent).apply {
                topMargin = dp(8)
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
                textSize = 16f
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
                expandTouchArea()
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

            addView(ImageView(this@ReviewDetailActivity).apply {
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
                val ok = RecordRepository.deleteReview(editRecordId)
                dismiss()
                if (ok) {
                    finish()
                } else {
                    Toast.makeText(this@ReviewDetailActivity, "삭제에 실패했어요. 다시 시도해주세요.", Toast.LENGTH_SHORT).show()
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
                        .putExtra("contentId", contentId)
                        .putExtra("editMode", true)
                        .putExtra("editRecordId", editRecordId)
                        .putExtra("editReviewText", reviewText)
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
