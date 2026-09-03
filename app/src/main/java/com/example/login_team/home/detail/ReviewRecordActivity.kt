package com.example.login_team.home.detail

import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.example.login_team.R
import com.example.login_team.common.RecordRepository

class ReviewRecordActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private lateinit var etReview: EditText

    private var statusBarInset = 0
    private var navBarInset = 0

    private var contentTitle = ""
    private var releaseDate = ""
    private var contentType = ""

    private var isEditMode = false
    private var originalReviewText = ""
    private var originalSavedAt = ""
    private var originalEmotionIndex = -1

    private val emotionDrawables = listOf(
        R.drawable.emotion_happy,
        R.drawable.emotion_surprised,
        R.drawable.emotion_angry,
        R.drawable.emotion_sad,
        R.drawable.emotion_crying
    )
    private val emotionIcons = mutableListOf<ImageView>()
    private var selectedEmotionIndex = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        contentTitle = intent.getStringExtra("title") ?: ""
        releaseDate  = intent.getStringExtra("releaseDate") ?: ""
        contentType  = intent.getStringExtra("contentType") ?: ""
        isEditMode   = intent.getBooleanExtra("editMode", false)
        if (isEditMode) {
            originalReviewText = intent.getStringExtra("editReviewText") ?: ""
            originalSavedAt    = intent.getStringExtra("editSavedAt") ?: ""
            originalEmotionIndex = intent.getIntExtra("editEmotionIndex", -1)
            selectedEmotionIndex = originalEmotionIndex
        }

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

    private fun buildUI() {
        root.removeAllViews()
        val headerH = statusBarInset + dp(64)
        val bottomH = dp(48) + dp(16) + dp(16) + navBarInset  // buttons + margins + navBar

        // ── 스크롤 영역 ──
        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, headerH, 0, bottomH)
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        // 포스터
        content.addView(buildPosterSection(), LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
            topMargin = dp(24)
        })

        // 감정 기록
        content.addView(buildEmotionSection(), LinearLayout.LayoutParams(matchParent, wrapContent).apply {
            topMargin = dp(32)
        })

        // 총평 EditText
        content.addView(buildReviewSection(), LinearLayout.LayoutParams(matchParent, wrapContent).apply {
            topMargin = dp(16)
            leftMargin = dp(16)
            rightMargin = dp(16)
            bottomMargin = dp(16)
        })

        scroll.addView(content, ViewGroup.LayoutParams(matchParent, wrapContent))
        root.addView(scroll, FrameLayout.LayoutParams(matchParent, matchParent))

        // ── 고정 헤더 ──
        root.addView(buildHeader(headerH), FrameLayout.LayoutParams(matchParent, headerH))

        // ── 하단 버튼 ──
        root.addView(buildBottomButtons(), FrameLayout.LayoutParams(matchParent, dp(48)).apply {
            gravity = Gravity.BOTTOM
            bottomMargin = dp(16) + navBarInset
            leftMargin = dp(16)
            rightMargin = dp(16)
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
                ImageView(this@ReviewRecordActivity).apply {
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
                FrameLayout(this@ReviewRecordActivity).apply {
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#3B3B3E"))
                        cornerRadius = dp(12).toFloat()
                    }
                    elevation = dp(6).toFloat()
                }
            }
            val glowWrapper = FrameLayout(this@ReviewRecordActivity).apply {
                background = ContextCompat.getDrawable(this@ReviewRecordActivity, R.drawable.glow_poster)
                setPadding(dp(8), dp(8), dp(8), dp(8))
                addView(posterView, FrameLayout.LayoutParams(dp(116), dp(174)).apply {
                    gravity = Gravity.CENTER
                })
            }
            addView(glowWrapper, LinearLayout.LayoutParams(dp(116 + 16), dp(174 + 16)))

            // 콘텐츠 제목
            addView(TextView(this@ReviewRecordActivity).apply {
                text = contentTitle
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 18f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                gravity = Gravity.CENTER
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                topMargin = dp(16)
            })

            // 종류·연도
            val typeLabel = buildTypeLabel()
            if (typeLabel.isNotEmpty()) {
                addView(TextView(this@ReviewRecordActivity).apply {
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
        emotionIcons.clear()
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, dp(16), 0)

            addView(TextView(this@ReviewRecordActivity).apply {
                text = "감정 기록"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 16f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent))

            // 감정 이모지 5개 (justify-between, 선택 시 확대 + 강조)
            addView(LinearLayout(this@ReviewRecordActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.BOTTOM
                emotionDrawables.forEachIndexed { i, drawableRes ->
                    if (i > 0) addView(Space(this@ReviewRecordActivity), LinearLayout.LayoutParams(0, 1, 1f))
                    val selected = i == selectedEmotionIndex
                    val icon = ImageView(this@ReviewRecordActivity).apply {
                        setImageResource(drawableRes)
                        alpha = if (selected) 1f else 0.5f
                        setOnClickListener { selectEmotion(i) }
                    }
                    emotionIcons.add(icon)
                    val size = dp(if (selected) 56 else 48)
                    addView(icon, LinearLayout.LayoutParams(size, size))
                }
            }, LinearLayout.LayoutParams(matchParent, wrapContent).apply {
                topMargin = dp(16)
            })
        }
    }

    private fun selectEmotion(index: Int) {
        selectedEmotionIndex = index
        emotionIcons.forEachIndexed { i, icon ->
            val selected = i == index
            icon.alpha = if (selected) 1f else 0.5f
            val size = dp(if (selected) 56 else 48)
            icon.layoutParams = icon.layoutParams.apply {
                width = size
                height = size
            }
            icon.requestLayout()
        }
    }

    private fun buildReviewSection(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(16), dp(16), dp(16), dp(16))
            minimumHeight = dp(100)

            etReview = EditText(this@ReviewRecordActivity).apply {
                hint = "총평을 남겨주세요."
                setHintTextColor(Color.parseColor("#80E7E7E7"))
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 14f
                includeFontPadding = false
                setLineSpacing(0f, 1.5f)
                background = null
                maxLines = Int.MAX_VALUE
                inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                gravity = Gravity.TOP
                if (isEditMode) {
                    setText(originalReviewText)
                    setSelection(originalReviewText.length)
                }
                setOnTouchListener { v, event ->
                    v.parent.requestDisallowInterceptTouchEvent(true)
                    if (event.action == android.view.MotionEvent.ACTION_UP) {
                        v.parent.requestDisallowInterceptTouchEvent(false)
                    }
                    false
                }
            }
            addView(etReview, LinearLayout.LayoutParams(matchParent, wrapContent))
        }
    }

    private fun buildHeader(headerH: Int): FrameLayout {
        return FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#212121"))

            addView(ImageView(this@ReviewRecordActivity).apply {
                setImageResource(R.drawable.ic_back)
                isClickable = true
                isFocusable = true
                setOnClickListener { finish() }
            }, FrameLayout.LayoutParams(dp(24), dp(24)).apply {
                gravity = Gravity.START or Gravity.BOTTOM
                leftMargin = dp(16)
                bottomMargin = dp(16)
            })

            addView(TextView(this@ReviewRecordActivity).apply {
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

    private fun buildBottomButtons(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL

            // 취소 버튼
            addView(TextView(this@ReviewRecordActivity).apply {
                text = "취소"
                setTextColor(Color.parseColor("#9F9FA1"))
                textSize = 14f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                gravity = Gravity.CENTER
                includeFontPadding = false
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#3B3B3E"))
                    cornerRadius = dp(12).toFloat()
                }
                isClickable = true
                isFocusable = true
                setOnClickListener { finish() }
            }, LinearLayout.LayoutParams(0, matchParent, 1f).apply {
                rightMargin = dp(8)
            })

            // 저장 버튼
            addView(TextView(this@ReviewRecordActivity).apply {
                text = "저장"
                setTextColor(Color.parseColor("#3B3B3E"))
                textSize = 14f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                gravity = Gravity.CENTER
                includeFontPadding = false
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#DAFF9E"))
                    cornerRadius = dp(12).toFloat()
                }
                isClickable = true
                isFocusable = true
                setOnClickListener { saveAndFinish() }
            }, LinearLayout.LayoutParams(0, matchParent, 1f).apply {
                leftMargin = dp(8)
            })
        }
    }

    private fun saveAndFinish() {
        val reviewText = etReview.text.toString().trim()
        if (reviewText.isEmpty()) {
            Toast.makeText(this, "총평을 입력해 주세요.", Toast.LENGTH_SHORT).show()
            return
        }
        hideKeyboard()
        if (isEditMode) {
            RecordRepository.updateReview(
                this,
                RecordRepository.ReviewRecord(contentTitle, originalReviewText, originalSavedAt, originalEmotionIndex),
                RecordRepository.ReviewRecord(contentTitle, reviewText, originalSavedAt, selectedEmotionIndex)
            )
            finish()
        } else {
            RecordRepository.saveReview(
                this,
                RecordRepository.ReviewRecord(contentTitle, reviewText, RecordRepository.today(), selectedEmotionIndex)
            )
            Toast.makeText(this, "총평이 저장됐어요!", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        currentFocus?.let { imm.hideSoftInputFromWindow(it.windowToken, 0) }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private val matchParent = ViewGroup.LayoutParams.MATCH_PARENT
    private val wrapContent = ViewGroup.LayoutParams.WRAP_CONTENT
}
