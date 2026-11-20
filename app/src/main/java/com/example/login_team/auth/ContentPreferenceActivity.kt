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
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.example.login_team.R
import com.example.login_team.common.expandTouchArea
import com.example.login_team.common.OnboardingFlowState
import com.example.login_team.common.OnboardingRepository
import com.example.login_team.common.UserPreferencesStore
import kotlinx.coroutines.launch

// 온보딩 1단계(진입점): "어떤 콘텐츠를 주로 보시나요?" — GET /api/onboarding/options로 받은
// preferredContentTypes를 보여준다. 이 화면이 플로우의 시작이라 OnboardingFlowState를 초기화한다.
class ContentPreferenceActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0

    // 서버 응답 전까지 쓰는 자리표시자 (code는 실제 서버 값과 동일해야 선택이 유효하다).
    private val fallbackOptions = listOf("DRAMA" to "드라마", "MOVIE" to "영화", "BOTH" to "둘 다 즐겨봐요")
    private var contentTypeOptions: List<Pair<String, String>> = fallbackOptions

    private var selectedCode: String? = null
    private val optionCards = mutableMapOf<String, Pair<LinearLayout, TextView>>()

    private lateinit var nextButton: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        OnboardingFlowState.reset()
        // 온보딩 진행 중 앱이 죽었다가 다시 열려도(TourActivity) 홈으로 보내지 않고 이 화면으로
        // 돌아오게 하는 플래그. 마지막 단계(OttSelectionActivity) 저장 성공 시 false로 되돌린다.
        UserPreferencesStore.setOnboardingInProgress(this, true)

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
        buildUI()
        loadOptions()
    }

    // 이 화면이 플로우 시작이므로 여기서 한 번만 옵션을 받아 OnboardingFlowState에 캐시해 두고,
    // 뒤 단계 화면들은 다시 요청하지 않고 이 캐시를 읽는다.
    private fun loadOptions() {
        lifecycleScope.launch {
            when (val result = OnboardingRepository.getOptions()) {
                is OnboardingRepository.Result.Success -> {
                    OnboardingFlowState.options = result.data
                    if (result.data.preferredContentTypes.isNotEmpty()) {
                        contentTypeOptions = result.data.preferredContentTypes.map { it.code to it.displayName }
                    }
                    buildUI()
                }
                else -> { /* 실패하면 fallbackOptions로 계속 진행 (아래 화면들도 각자 fallback을 쓴다) */ }
            }
        }
    }

    private fun buildUI() {
        root.removeAllViews()
        optionCards.clear()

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

        contentTypeOptions.forEachIndexed { index, (code, label) ->
            val (card, text) = optionCard(code, label)
            optionCards[code] = card to text
            contentCol.addView(card, lp(matchParent, wrapContent).apply {
                topMargin = if (index == 0) sdp(50) else sdp(27)
            })
        }

        refreshOptionStyles()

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
            addView(ImageView(this@ContentPreferenceActivity).apply {
                setImageResource(R.drawable.ic_back)
                isClickable = true
                isFocusable = true
                setOnClickListener { onBackPressedDispatcher.onBackPressed() }
                expandTouchArea()
            }, FrameLayout.LayoutParams(sdp(24), sdp(24), Gravity.START or Gravity.CENTER_VERTICAL))

            addView(progressDots(activeIndex = 0, count = 5), FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.CENTER))
        }
    }

    private fun progressDots(activeIndex: Int, count: Int): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            repeat(count) { i ->
                addView(View(this@ContentPreferenceActivity).apply {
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
            text = "어떤 콘텐츠를 주로 보시나요?"
            setTextColor(Color.parseColor("#E7E7E7"))
            textSize = ssp(24)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            includeFontPadding = false
        }
    }

    private fun subcopy(): TextView {
        return TextView(this).apply {
            text = "영화와 드라마 중 자주 보는 콘텐츠를 선택해주세요."
            setTextColor(Color.parseColor("#CFCFD0"))
            textSize = ssp(14)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
        }
    }

    // ─── 선택 카드 ───
    private fun optionCard(code: String, label: String): Pair<LinearLayout, TextView> {
        lateinit var text: TextView
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(sdp(14), sdp(20), sdp(14), sdp(20))
            isClickable = true
            isFocusable = true
            text = TextView(this@ContentPreferenceActivity).apply {
                this.text = label
                textSize = ssp(18)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }
            addView(text, LinearLayout.LayoutParams(wrapContent, wrapContent))
            setOnClickListener {
                selectedCode = code
                refreshOptionStyles()
                refreshNextButtonState()
            }
        }
        return card to text
    }

    private fun refreshOptionStyles() {
        optionCards.forEach { (code, pair) ->
            val (card, text) = pair
            val selected = code == selectedCode
            card.background = GradientDrawable().apply {
                cornerRadius = sdp(12).toFloat()
                setColor(Color.parseColor(if (selected) "#6B765B" else "#3B3B3E"))
                setStroke(sdp(2), Color.parseColor(if (selected) "#DAFF9E" else "#58585D"))
            }
            text.setTextColor(Color.parseColor(if (selected) "#FEFEFE" else "#E7E7E7"))
        }
    }

    // ─── 다음 버튼 ───
    private fun nextButtonView(): TextView {
        nextButton = TextView(this).apply {
            text = "다음"
            textSize = ssp(18)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER
            setPadding(sdp(10), sdp(16), sdp(10), sdp(16))
            background = GradientDrawable().apply { cornerRadius = sdp(16).toFloat() }
            setOnClickListener {
                val code = selectedCode
                if (code != null) {
                    OnboardingFlowState.preferredContentType = code
                    startActivity(Intent(this@ContentPreferenceActivity, GenreSelectionActivity::class.java))
                }
            }
        }
        return nextButton
    }

    private fun refreshNextButtonState() {
        val enabled = selectedCode != null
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
}
