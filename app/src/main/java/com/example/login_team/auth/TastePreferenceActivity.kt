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
import com.example.login_team.network.OnboardingCodeOption
import kotlinx.coroutines.launch

// 온보딩 4단계: "어떤 분위기를 좋아하시나요?" — GET /api/onboarding/options의 moodCodes를 보여준다.
// 선택은 code로 OnboardingFlowState.moodCodes에 저장한다.
class TastePreferenceActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0

    // 서버 응답 전까지 쓰는 자리표시자 (code는 실제 서버 enum과 동일해야 한다).
    private val fallbackMoods = listOf(
        "IMMERSIVE" to "몰입감 있는", "MOVING" to "감동적인", "CHEERFUL" to "유쾌한",
        "SUSPENSEFUL" to "긴장감 넘치는", "CALM" to "잔잔한", "EXCITING" to "설레는",
        "THOUGHT_PROVOKING" to "생각할 거리가 있는", "WARM" to "따뜻한",
        "SATISFYING" to "통쾌한", "LINGERING" to "여운이 남는", "SPOOKY" to "오싹한",
        "UNPREDICTABLE" to "예측할 수 없는"
    )
    private var moodOptions: List<Pair<String, String>> = fallbackMoods

    private val selectedCodes = mutableSetOf<String>()
    private val chipViews = mutableMapOf<String, Pair<LinearLayout, TextView>>()

    private lateinit var nextButton: TextView
    private val isEditMode: Boolean by lazy { intent.getBooleanExtra(EXTRA_EDIT_MODE, false) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selectedCodes.addAll(OnboardingFlowState.moodCodes)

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

        val cached = OnboardingFlowState.options
        if (cached != null && cached.moodCodes.isNotEmpty()) {
            moodOptions = cached.moodCodes.map { it.code to it.displayName }
        } else if (cached == null) {
            loadOptions()
        }
        buildUI()
    }

    private fun loadOptions() {
        lifecycleScope.launch {
            when (val result = OnboardingRepository.getOptions()) {
                is OnboardingRepository.Result.Success -> {
                    OnboardingFlowState.options = result.data
                    if (result.data.moodCodes.isNotEmpty()) {
                        moodOptions = result.data.moodCodes.map { it.code to it.displayName }
                    }
                    buildUI()
                }
                else -> Toast.makeText(this@TastePreferenceActivity, "분위기 목록을 불러오지 못했어요", Toast.LENGTH_SHORT).show()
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
        contentCol.addView(moodFlow(), lp(matchParent, wrapContent).apply { topMargin = sdp(50) })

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
            addView(ImageView(this@TastePreferenceActivity).apply {
                setImageResource(R.drawable.ic_back)
                isClickable = true
                isFocusable = true
                setOnClickListener { onBackPressedDispatcher.onBackPressed() }
                expandTouchArea()
            }, FrameLayout.LayoutParams(sdp(24), sdp(24), Gravity.START or Gravity.CENTER_VERTICAL))

            if (!isEditMode) {
                addView(progressDots(activeIndex = 3, count = 5), FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.CENTER))
            }
        }
    }

    private fun progressDots(activeIndex: Int, count: Int): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            repeat(count) { i ->
                addView(View(this@TastePreferenceActivity).apply {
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
            text = "어떤 분위기를 좋아하시나요?"
            setTextColor(Color.parseColor("#E7E7E7"))
            textSize = ssp(24)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            includeFontPadding = false
        }
    }

    private fun subcopy(): TextView {
        return TextView(this).apply {
            text = "끌리는 분위기를 선택해주세요."
            setTextColor(Color.parseColor("#CFCFD0"))
            textSize = ssp(14)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
        }
    }

    // ─── 분위기 칩 (줄바꿈 흐름) ───
    // Figma의 flex-wrap과 동일하게 실제 측정 너비 기준으로 줄바꿈한다 (글자 수 추정 방식은 부정확해서 깨져 보였음).
    private fun moodFlow(): FlowLayout {
        return FlowLayout(this).apply {
            horizontalGap = sdp(16)
            verticalGap = sdp(16)
            moodOptions.forEach { (code, label) ->
                val (chip, text) = tasteChip(code, label)
                chipViews[code] = chip to text
                addView(chip, ViewGroup.LayoutParams(wrapContent, wrapContent))
            }
        }
    }

    private fun tasteChip(code: String, label: String): Pair<LinearLayout, TextView> {
        lateinit var text: TextView
        val chip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(sdp(14), sdp(10), sdp(14), sdp(10))
            isClickable = true
            isFocusable = true

            text = TextView(this@TastePreferenceActivity).apply {
                this.text = label
                textSize = ssp(16)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }
            addView(text, LinearLayout.LayoutParams(wrapContent, wrapContent))

            setOnClickListener {
                if (!selectedCodes.remove(code)) selectedCodes.add(code)
                refreshChipStyles()
                refreshNextButtonState()
            }
        }
        return chip to text
    }

    private fun refreshChipStyles() {
        chipViews.forEach { (code, pair) ->
            val (chip, text) = pair
            val selected = selectedCodes.contains(code)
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
        if (selectedCodes.isEmpty()) return
        OnboardingFlowState.moodCodes.clear()
        OnboardingFlowState.moodCodes.addAll(selectedCodes)

        if (isEditMode) {
            nextButton.isEnabled = false
            lifecycleScope.launch {
                when (val result = OnboardingRepository.saveFlowState()) {
                    is OnboardingRepository.Result.Success -> finish()
                    else -> {
                        nextButton.isEnabled = true
                        Toast.makeText(this@TastePreferenceActivity, "저장에 실패했어요. 잠시 후 다시 시도해주세요.", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        } else {
            startActivity(Intent(this, OttSelectionActivity::class.java))
        }
    }

    private fun refreshNextButtonState() {
        val enabled = selectedCodes.isNotEmpty()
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
