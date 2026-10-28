package com.example.login_team.home.detail

import android.content.Context
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import coil.load
import com.example.login_team.R
import com.example.login_team.common.expandTouchArea
import com.example.login_team.common.EmotionIcons
import com.example.login_team.common.GradientBlobView
import com.example.login_team.common.KeyboardUtils
import com.example.login_team.common.RecordRepository
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class ReviewRecordActivity : AppCompatActivity() {

    // 화면 아무 데나(EditText 바깥) 누르면 키보드가 내려가게.
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        KeyboardUtils.dismissIfTouchedOutside(this, ev)
        return super.dispatchTouchEvent(ev)
    }

    private lateinit var root: FrameLayout
    private lateinit var etReview: EditText
    private lateinit var btnSave: TextView

    private var statusBarInset = 0
    private var navBarInset = 0

    private var contentTitle = ""
    private var releaseDate = ""
    private var contentId = 0
    private var editRecordId = 0
    private var posterUrl: String? = null

    private var isEditMode = false
    private var originalReviewText = ""
    private var originalSavedAt = ""
    private var originalEmotionIndex = -1

    private val emotionDrawables = EmotionIcons.drawables
    private val emotionIcons = mutableListOf<ImageView>()
    private var selectedEmotionIndex = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        contentTitle = intent.getStringExtra("title") ?: ""
        releaseDate  = intent.getStringExtra("releaseDate") ?: ""
        contentId    = intent.getIntExtra("contentId", 0)
        isEditMode   = intent.getBooleanExtra("editMode", false)
        editRecordId = intent.getIntExtra("editRecordId", 0)
        posterUrl    = intent.getStringExtra("posterUrl")
        if (isEditMode) {
            originalReviewText = intent.getStringExtra("editReviewText") ?: ""
            originalSavedAt    = intent.getStringExtra("editSavedAt") ?: ""
            originalEmotionIndex = intent.getIntExtra("editEmotionIndex", -1)
            // 피그마 node 2222:7017: 수정 화면은 이모지를 비워둔 채로 시작해서 5개 중 다시
            // 고르게 한다(selectedEmotionIndex는 기본값 -1 그대로 둔다).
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

        // 배경 그라디언트 blob (피그마: 중심 x=calc(41.67%+6px)=156dp, top=-107px, 594x546dp)
        root.addView(GradientBlobView.create(this), FrameLayout.LayoutParams(dp(594), dp(546)).apply {
            gravity = Gravity.TOP
            topMargin = -dp(107)
            leftMargin = -dp(141)
        })

        // ── 스크롤 영역 ──
        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, headerH, 0, bottomH)
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        // 포스터
        content.addView(buildPosterSection(), LinearLayout.LayoutParams(matchParent, wrapContent).apply {
            topMargin = dp(16)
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

    private fun buildPosterSection(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), 0, dp(16), 0)

            val posterView: View = if (!posterUrl.isNullOrBlank()) {
                ImageView(this@ReviewRecordActivity).apply {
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
                FrameLayout(this@ReviewRecordActivity).apply {
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#3B3B3E"))
                        cornerRadius = dp(8).toFloat()
                    }
                }
            }
            addView(posterView, LinearLayout.LayoutParams(dp(80), dp(120)))

            // 제목 + 날짜
            addView(LinearLayout(this@ReviewRecordActivity).apply {
                orientation = LinearLayout.VERTICAL

                addView(TextView(this@ReviewRecordActivity).apply {
                    text = contentTitle
                    setTextColor(Color.parseColor("#E7E7E7"))
                    textSize = 24f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    includeFontPadding = false
                }, LinearLayout.LayoutParams(wrapContent, wrapContent))

                if (releaseDate.isNotEmpty()) {
                    addView(TextView(this@ReviewRecordActivity).apply {
                        text = releaseDate
                        setTextColor(Color.parseColor("#9F9FA1"))
                        textSize = 16f
                        includeFontPadding = false
                    }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                        topMargin = dp(8)
                    })
                }
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                leftMargin = dp(20)
            })
        }
    }

    private fun buildEmotionSection(): LinearLayout {
        emotionIcons.clear()
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, dp(16), 0)

            addView(TextView(this@ReviewRecordActivity).apply {
                text = "감정 이모지 선택"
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
                    val size = dp(if (selected) 60 else 50)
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
            val size = dp(if (selected) 60 else 50)
            icon.layoutParams = icon.layoutParams.apply {
                width = size
                height = size
            }
            icon.requestLayout()
        }
        refreshSaveButtonState()
    }

    private fun buildReviewSection(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL

            addView(TextView(this@ReviewRecordActivity).apply {
                text = "총평 기록 작성"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 16f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent))

            addView(buildReviewInputCard(), LinearLayout.LayoutParams(matchParent, wrapContent).apply {
                topMargin = dp(8)
            })
        }
    }

    private fun buildReviewInputCard(): LinearLayout {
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
                addTextChangedListener(object : android.text.TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                    override fun afterTextChanged(s: android.text.Editable?) { refreshSaveButtonState() }
                })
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
                expandTouchArea()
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
            btnSave = TextView(this@ReviewRecordActivity).apply {
                text = "저장"
                textSize = 14f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                gravity = Gravity.CENTER
                includeFontPadding = false
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                }
                isClickable = true
                isFocusable = true
                setOnClickListener { saveAndFinish() }
            }
            addView(btnSave, LinearLayout.LayoutParams(0, matchParent, 1f).apply {
                leftMargin = dp(8)
            })
            refreshSaveButtonState()
        }
    }

    // 수정 모드는 이모지를 비워둔 채로 시작하므로, 5개 중 하나를 다시 고르기 전까지 저장
    // 버튼을 비활성화한다(피그마 node 2222:7017). 새로 작성하는 경우에는 항상 활성 상태를 유지한다.
    private fun refreshSaveButtonState() {
        if (!::btnSave.isInitialized) return
        val enabled = !isEditMode || selectedEmotionIndex in emotionDrawables.indices
        btnSave.isEnabled = enabled
        (btnSave.background as GradientDrawable).setColor(
            Color.parseColor(if (enabled) "#DAFF9E" else "#58585D")
        )
        btnSave.setTextColor(Color.parseColor(if (enabled) "#3B3B3E" else "#CFCFD0"))
    }

    private fun saveAndFinish() {
        val reviewText = etReview.text.toString().trim()
        if (reviewText.isEmpty()) {
            Toast.makeText(this, "총평을 입력해 주세요.", Toast.LENGTH_SHORT).show()
            return
        }
        if (contentId <= 0) {
            Toast.makeText(this, "콘텐츠 정보를 불러오지 못했어요. 다시 시도해주세요.", Toast.LENGTH_SHORT).show()
            return
        }
        hideKeyboard()
        lifecycleScope.launch {
            val ok = if (isEditMode) {
                RecordRepository.updateReview(
                    editRecordId,
                    RecordRepository.ReviewRecord(contentTitle = contentTitle, reviewText = reviewText, savedAt = originalSavedAt, emotionIndex = selectedEmotionIndex),
                    originalEmotionIndex
                )
            } else {
                RecordRepository.saveReview(
                    contentId,
                    RecordRepository.ReviewRecord(contentTitle = contentTitle, reviewText = reviewText, savedAt = RecordRepository.today(), emotionIndex = selectedEmotionIndex)
                )
            }
            if (ok) {
                if (!isEditMode) {
                    Toast.makeText(this@ReviewRecordActivity, "총평이 저장됐어요!", Toast.LENGTH_SHORT).show()
                }
                finish()
            } else {
                Toast.makeText(this@ReviewRecordActivity, "저장에 실패했어요. 다시 시도해주세요.", Toast.LENGTH_SHORT).show()
            }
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
