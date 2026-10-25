package com.example.login_team.auth

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.example.login_team.R
import com.example.login_team.common.expandTouchArea
import com.example.login_team.common.FlowLayout
import com.example.login_team.common.OnboardingFlowState
import com.example.login_team.common.OnboardingRepository
import com.example.login_team.network.OnboardingNamedOption
import kotlinx.coroutines.launch

// 온보딩 2단계: "어떤 장르를 좋아하시나요?" — GET /api/onboarding/options의 genres(id 보유)를 보여준다.
// 선택은 id로 OnboardingFlowState.genreIds에 저장한다(라벨이 아니라 id로 저장).
class GenreSelectionActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0

    // 장르 이름은 보기 좋게 이모지를 붙이되, 서버가 모르는 이름이면 이모지 없이 보여준다.
    // 실제로는 서버의 name 필드가 "Action" 같은 영문이 아니라 displayName과 동일한 한글이라서
    // (로그로 확인: name=액션 displayName=액션), 한글 키로 먼저 찾고 영문 키는 혹시 모를 대비용으로 둔다.
    private val emojiByDisplayName = mapOf(
        "액션" to "⚔️", "로맨스" to "💕", "SF" to "🚀", "코미디" to "🤣",
        "애니메이션" to "🎨", "스릴러" to "🩸", "공포" to "👻", "판타지" to "🧙",
        "히어로" to "🦸‍♂️", "드라마" to "🎭", "미스터리" to "🔍", "범죄" to "🕵️",
        "다큐멘터리" to "🎥", "가족" to "👨‍👩‍👧", "모험" to "🧭", "전쟁" to "⚔️",
        "역사" to "📜", "음악" to "🎵", "서부" to "🤠", "TV 영화" to "📺"
    )
    private val emojiByName = mapOf(
        "Action" to "⚔️", "Romance" to "💕", "Science Fiction" to "🚀", "SF" to "🚀",
        "Comedy" to "🤣", "Animation" to "🎨", "Thriller" to "🩸", "Horror" to "👻",
        "Fantasy" to "🧙", "Drama" to "🎭", "Mystery" to "🔍", "Crime" to "🕵️",
        "Documentary" to "🎥", "Family" to "👨‍👩‍👧", "Adventure" to "🧭", "War" to "⚔️",
        "History" to "📜", "Music" to "🎵", "Western" to "🤠", "TV Movie" to "📺"
    )

    private var genreOptions: List<OnboardingNamedOption> = emptyList()
    private val selectedIds = mutableSetOf<String>()
    private val chipViews = mutableMapOf<String, Pair<LinearLayout, TextView>>()

    private lateinit var nextButton: TextView
    private val isEditMode: Boolean by lazy { intent.getBooleanExtra(EXTRA_EDIT_MODE, false) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selectedIds.addAll(OnboardingFlowState.genreIds)

        requestWindowFeature(Window.FEATURE_NO_TITLE)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            show(WindowInsetsCompat.Type.systemBars())
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        root = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#212121")) }
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            if (statusBarInset != bars.top || navigationBarInset != bars.bottom) {
                statusBarInset = bars.top
                navigationBarInset = bars.bottom
                buildUI()
            }
            insets
        }

        val cachedOptions = OnboardingFlowState.options
        if (cachedOptions != null) {
            genreOptions = cachedOptions.genres
        } else {
            // 플로우 캐시가 없는 상태로 이 화면이 열렸다면(예: 마이페이지 수정 진입 실패 복구) 직접 받아온다.
            loadOptions()
        }
        buildUI()
    }

    private fun loadOptions() {
        lifecycleScope.launch {
            when (val result = OnboardingRepository.getOptions()) {
                is OnboardingRepository.Result.Success -> {
                    OnboardingFlowState.options = result.data
                    genreOptions = result.data.genres
                    buildUI()
                }
                else -> Toast.makeText(this@GenreSelectionActivity, "장르 목록을 불러오지 못했어요", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun buildUI() {
        root.removeAllViews()
        chipViews.clear()

        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, 0, 0, navigationBarInset + sdp(78))
        }
        val contentCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(sdp(16), statusBarInset + sdp(16), sdp(16), 0)
        }

        contentCol.addView(headerRow(), lp(matchParent, sdp(24)))
        contentCol.addView(headline(), lp(matchParent, wrapContent).apply { topMargin = sdp(20) })
        contentCol.addView(subcopy(), lp(matchParent, wrapContent).apply { topMargin = sdp(16) })

        // 가로로 흐르는 flow 레이아웃: 한 줄에 다 안 들어가면 다음 줄로 넘긴다.
        contentCol.addView(genreFlow(), lp(matchParent, wrapContent).apply { topMargin = sdp(50) })

        refreshChipStyles()

        scroll.addView(contentCol, ViewGroup.LayoutParams(matchParent, wrapContent))
        root.addView(scroll, FrameLayout.LayoutParams(matchParent, matchParent))

        root.addView(
            nextButtonView(),
            FrameLayout.LayoutParams(matchParent, wrapContent, Gravity.BOTTOM).apply {
                leftMargin = sdp(16)
                rightMargin = sdp(16)
                bottomMargin = navigationBarInset + sdp(27)
            }
        )
        refreshNextButtonState()
    }

    // ─── 상단: 뒤로가기 + 진행 점 ───
    private fun headerRow(): FrameLayout {
        return FrameLayout(this).apply {
            addView(ImageView(this@GenreSelectionActivity).apply {
                setImageResource(R.drawable.ic_back)
                isClickable = true
                isFocusable = true
                setOnClickListener { onBackPressedDispatcher.onBackPressed() }
                expandTouchArea()
            }, FrameLayout.LayoutParams(sdp(24), sdp(24), Gravity.START or Gravity.CENTER_VERTICAL))

            if (!isEditMode) {
                addView(progressDots(activeIndex = 1, count = 5), FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.CENTER))
            }
        }
    }

    private fun progressDots(activeIndex: Int, count: Int): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            repeat(count) { i ->
                addView(View(this@GenreSelectionActivity).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor(if (i == activeIndex) "#DAFF9E" else "#58585D"))
                    }
                }, LinearLayout.LayoutParams(sdp(5), sdp(5)).apply { if (i > 0) leftMargin = sdp(8) })
            }
        }
    }

    // ─── 헤드라인 / 안내문구 ───
    private fun headline(): TextView {
        return TextView(this).apply {
            text = "어떤 장르를 좋아하시나요?"
            setTextColor(Color.parseColor("#E7E7E7"))
            textSize = ssp(24)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            includeFontPadding = false
        }
    }

    private fun subcopy(): TextView {
        return TextView(this).apply {
            text = "좋아하는 장르를 골라주세요. 여러 개 선택할 수 있어요."
            setTextColor(Color.parseColor("#CFCFD0"))
            textSize = ssp(14)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
        }
    }

    // ─── 장르 칩 (Figma의 flex-wrap과 동일하게 실제 측정 너비 기준으로 줄바꿈) ───
    private fun genreFlow(): FlowLayout {
        return FlowLayout(this).apply {
            horizontalGap = sdp(16)
            verticalGap = sdp(16)
            genreOptions.forEach { option ->
                val (chip, text) = genreChip(option)
                chipViews[option.id] = chip to text
                addView(chip, ViewGroup.LayoutParams(wrapContent, wrapContent))
            }
        }
    }

    private fun genreChip(option: OnboardingNamedOption): Pair<LinearLayout, TextView> {
        lateinit var text: TextView
        val emoji = emojiByDisplayName[option.displayName] ?: emojiByName[option.name]
        val chip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(sdp(14), sdp(10), sdp(14), sdp(10))
            isClickable = true
            isFocusable = true

            if (emoji != null) {
                addView(TextView(this@GenreSelectionActivity).apply {
                    this.text = emoji
                    textSize = ssp(18)
                    includeFontPadding = false
                }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { rightMargin = sdp(6) })
            }

            text = TextView(this@GenreSelectionActivity).apply {
                this.text = option.displayName
                textSize = ssp(16)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }
            addView(text, LinearLayout.LayoutParams(wrapContent, wrapContent))

            setOnClickListener {
                if (!selectedIds.remove(option.id)) selectedIds.add(option.id)
                refreshChipStyles()
                refreshNextButtonState()
            }
        }
        return chip to text
    }

    private fun refreshChipStyles() {
        chipViews.forEach { (id, pair) ->
            val (chip, text) = pair
            val selected = selectedIds.contains(id)
            chip.background = GradientDrawable().apply {
                cornerRadius = sdp(999).toFloat()
                setColor(Color.parseColor(if (selected) "#6B765B" else "#3B3B3E"))
                setStroke(sdp(1), Color.parseColor(if (selected) "#DAFF9E" else "#58585D"))
            }
            text.setTextColor(Color.parseColor(if (selected) "#FEFEFE" else "#E7E7E7"))
        }
    }

    // ─── 다음/저장 버튼 ───
    private fun nextButtonView(): TextView {
        nextButton = TextView(this).apply {
            text = if (isEditMode) "저장" else "다음"
            textSize = ssp(18)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER
            setPadding(sdp(10), sdp(16), sdp(10), sdp(16))
            background = GradientDrawable().apply { cornerRadius = sdp(12).toFloat() }
            setOnClickListener { onNextClicked() }
        }
        return nextButton
    }

    private fun onNextClicked() {
        if (selectedIds.isEmpty()) return
        OnboardingFlowState.genreIds.clear()
        OnboardingFlowState.genreIds.addAll(selectedIds)

        if (isEditMode) {
            nextButton.isEnabled = false
            lifecycleScope.launch {
                when (val result = OnboardingRepository.saveFlowState()) {
                    is OnboardingRepository.Result.Success -> finish()
                    else -> {
                        nextButton.isEnabled = true
                        Toast.makeText(this@GenreSelectionActivity, "저장에 실패했어요. 잠시 후 다시 시도해주세요.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        } else {
            startActivity(Intent(this, InterestedTitlesActivity::class.java))
        }
    }

    private fun refreshNextButtonState() {
        val enabled = selectedIds.isNotEmpty()
        (nextButton.background as GradientDrawable).setColor(
            Color.parseColor(if (enabled) "#DAFF9E" else "#58585D")
        )
        nextButton.setTextColor(Color.parseColor(if (enabled) "#3B3B3E" else "#CFCFD0"))
    }

    private fun lp(w: Int, h: Int) = LinearLayout.LayoutParams(w, h)

    private fun sdp(value: Int): Int {
        val dm = resources.displayMetrics
        val widthDp = dm.widthPixels / dm.density
        val scale = (widthDp / 360f).coerceIn(1f, 1.18f)
        return (value * scale * dm.density).toInt()
    }

    private fun ssp(value: Int): Float {
        val dm = resources.displayMetrics
        val widthDp = dm.widthPixels / dm.density
        val scale = (widthDp / 360f).coerceIn(1f, 1.12f)
        return value * scale
    }

    private val matchParent = ViewGroup.LayoutParams.MATCH_PARENT
    private val wrapContent = ViewGroup.LayoutParams.WRAP_CONTENT

    companion object {
        const val EXTRA_EDIT_MODE = "edit_mode"
    }
}
