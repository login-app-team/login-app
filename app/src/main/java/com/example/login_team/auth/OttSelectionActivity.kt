package com.example.login_team.auth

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
import com.example.login_team.common.OnboardingFlowState
import com.example.login_team.common.OnboardingRepository
import com.example.login_team.common.OttLogos
import com.example.login_team.common.UserPreferencesStore
import com.example.login_team.network.OnboardingNamedOption
import com.example.login_team.tour.TourActivity
import kotlinx.coroutines.launch

// 온보딩 5단계(마지막): "어떤 OTT를 이용하시나요?" — GET /api/onboarding/options의 ottProviders를
// 보여준다. 신규 가입 흐름에서는 여기서 PUT /api/onboarding으로 5개 필드를 한 번에 저장한다.
class OttSelectionActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0

    // 알려진 OTT는 로고를 쓰고, 서버가 모르는 이름이면 이니셜 원형으로 대체한다.
    // 로고 매핑은 콘텐츠 상세 화면(OTT 시청처 표시)과 공유한다 (OttLogos 참고).
    private fun logoFor(name: String): Int? = OttLogos.logoFor(name)

    // 서버 응답 전까지 쓰는 자리표시자. id는 실제 선택에 쓰이지 않고(서버 options를 받아야 선택 가능),
    // 네트워크 실패 시에도 화면이 비어 보이지 않도록 이름만 보여준다.
    private val fallbackNames = listOf(
        "넷플릭스", "티빙", "쿠팡플레이", "디즈니+", "왓챠", "웨이브", "라프텔", "Apple TV", "아마존 프라임"
    )

    private var ottOptions: List<OnboardingNamedOption> = emptyList()
    private val selectedIds = mutableSetOf<String>()
    private val cellViews = mutableMapOf<String, FrameLayout>()

    private lateinit var completeButton: TextView
    private val isEditMode: Boolean by lazy { intent.getBooleanExtra(EXTRA_EDIT_MODE, false) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selectedIds.addAll(OnboardingFlowState.ottIds)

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
        if (cached != null) {
            ottOptions = cached.ottProviders
        } else {
            loadOptions()
        }
        buildUI()
    }

    private fun loadOptions() {
        lifecycleScope.launch {
            when (val result = OnboardingRepository.getOptions()) {
                is OnboardingRepository.Result.Success -> {
                    OnboardingFlowState.options = result.data
                    ottOptions = result.data.ottProviders
                    buildUI()
                }
                else -> Toast.makeText(this@OttSelectionActivity, "OTT 목록을 불러오지 못했어요", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun buildUI() {
        root.removeAllViews()
        cellViews.clear()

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

        if (ottOptions.isEmpty()) {
            contentCol.addView(TextView(this).apply {
                text = fallbackNames.joinToString(", ") + " (목록을 불러오는 중)"
                setTextColor(Color.parseColor("#9F9FA1"))
                textSize = ssp(13)
            }, lp(matchParent, wrapContent).apply { topMargin = sdp(40) })
        } else {
            contentCol.addView(serviceGrid(), lp(wrapContent, wrapContent).apply { topMargin = sdp(50) })
        }

        refreshCellStyles()

        scroll.addView(contentCol, ViewGroup.LayoutParams(matchParent, wrapContent))
        root.addView(scroll, FrameLayout.LayoutParams(matchParent, matchParent))

        root.addView(
            completeButtonView(),
            FrameLayout.LayoutParams(matchParent, wrapContent, Gravity.BOTTOM).apply {
                leftMargin = sdp(16)
                rightMargin = sdp(16)
                bottomMargin = navigationBarInset + sdp(27)
            }
        )
        refreshCompleteButtonState()
    }

    // ─── 상단: 뒤로가기 + 진행 점 ───
    private fun headerRow(): FrameLayout {
        return FrameLayout(this).apply {
            addView(ImageView(this@OttSelectionActivity).apply {
                setImageResource(R.drawable.ic_back)
                isClickable = true
                isFocusable = true
                setOnClickListener { onBackPressedDispatcher.onBackPressed() }
                expandTouchArea()
            }, FrameLayout.LayoutParams(sdp(24), sdp(24), Gravity.START or Gravity.CENTER_VERTICAL))

            if (!isEditMode) {
                addView(progressDots(activeIndex = 4, count = 5), FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.CENTER))
            }
        }
    }

    private fun progressDots(activeIndex: Int, count: Int): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            repeat(count) { i ->
                addView(View(this@OttSelectionActivity).apply {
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
            text = "어떤 OTT를 이용하시나요?"
            setTextColor(Color.parseColor("#E7E7E7"))
            textSize = ssp(24)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            includeFontPadding = false
        }
    }

    private fun subcopy(): TextView {
        return TextView(this).apply {
            text = "이용 중인 서비스를 선택하면\n볼 수 있는 콘텐츠를 기준으로 추천해드릴게요."
            setTextColor(Color.parseColor("#CFCFD0"))
            textSize = ssp(14)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
        }
    }

    // ─── OTT 그리드 ───
    private fun serviceGrid(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            ottOptions.chunked(3).forEachIndexed { rowIndex, rowItems ->
                val row = LinearLayout(this@OttSelectionActivity).apply { orientation = LinearLayout.HORIZONTAL }
                rowItems.forEach { option ->
                    val cell = serviceCell(option)
                    cellViews[option.id] = cell
                    row.addView(cell, LinearLayout.LayoutParams(sdp(102), sdp(102)).apply {
                        if (row.childCount > 0) leftMargin = sdp(11)
                    })
                }
                addView(row, lp(wrapContent, wrapContent).apply {
                    if (rowIndex > 0) topMargin = sdp(11)
                })
            }
        }
    }

    private fun serviceCell(option: OnboardingNamedOption): FrameLayout {
        return FrameLayout(this).apply {
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, sdp(12).toFloat())
                }
            }
            clipToOutline = true
            isClickable = true
            isFocusable = true

            val col = LinearLayout(this@OttSelectionActivity).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER_HORIZONTAL
            }
            val logoRes = logoFor(option.name)
            if (logoRes != null) {
                col.addView(ImageView(this@OttSelectionActivity).apply {
                    setImageResource(logoRes)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    clipToOutline = true
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: Outline) {
                            outline.setRoundRect(0, 0, view.width, view.height, sdp(8).toFloat())
                        }
                    }
                }, LinearLayout.LayoutParams(sdp(40), sdp(40)).apply { topMargin = sdp(16) })
            } else {
                col.addView(FrameLayout(this@OttSelectionActivity).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#58585D"))
                    }
                    addView(TextView(this@OttSelectionActivity).apply {
                        text = option.displayName.take(1)
                        setTextColor(Color.parseColor("#E7E7E7"))
                        textSize = ssp(16)
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        gravity = Gravity.CENTER
                    }, FrameLayout.LayoutParams(matchParent, matchParent))
                }, LinearLayout.LayoutParams(sdp(40), sdp(40)).apply { topMargin = sdp(16) })
            }
            col.addView(TextView(this@OttSelectionActivity).apply {
                text = option.displayName
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = ssp(12)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                gravity = Gravity.CENTER
                maxLines = 1
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { topMargin = sdp(12) })

            addView(col, FrameLayout.LayoutParams(matchParent, matchParent))

            setOnClickListener {
                if (!selectedIds.remove(option.id)) selectedIds.add(option.id)
                refreshCellStyles()
                refreshCompleteButtonState()
            }
        }
    }

    private fun refreshCellStyles() {
        cellViews.forEach { (id, cell) ->
            val selected = selectedIds.contains(id)
            cell.background = GradientDrawable().apply {
                cornerRadius = sdp(12).toFloat()
                setColor(Color.parseColor(if (selected) "#6B765B" else "#3B3B3E"))
                setStroke(sdp(2), Color.parseColor(if (selected) "#DAFF9E" else "#58585D"))
            }
        }
    }

    // ─── 완료 버튼 ───
    private fun completeButtonView(): TextView {
        completeButton = TextView(this).apply {
            text = if (isEditMode) "저장" else "회원가입 완료하기"
            textSize = ssp(18)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER
            setPadding(sdp(10), sdp(16), sdp(10), sdp(16))
            background = GradientDrawable().apply { cornerRadius = sdp(16).toFloat() }
            setOnClickListener { onCompleteClicked() }
        }
        return completeButton
    }

    private fun onCompleteClicked() {
        if (selectedIds.isEmpty()) return
        OnboardingFlowState.ottIds.clear()
        OnboardingFlowState.ottIds.addAll(selectedIds)

        completeButton.isEnabled = false
        lifecycleScope.launch {
            when (val result = OnboardingRepository.saveFlowState()) {
                is OnboardingRepository.Result.Success -> {
                    UserPreferencesStore.setOnboardingInProgress(this@OttSelectionActivity, false)
                    if (isEditMode) {
                        finish()
                    } else {
                        // 회원가입 직후에는 홈으로 바로 보내지 않고, 앱 소개 온보딩(6페이지)을 먼저 보여준다.
                        startActivity(Intent(this@OttSelectionActivity, TourActivity::class.java).apply {
                            putExtra(TourActivity.EXTRA_FORCE_SHOW, true)
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        })
                    }
                }
                else -> {
                    completeButton.isEnabled = true
                    Toast.makeText(
                        this@OttSelectionActivity,
                        "저장에 실패했어요. 잠시 후 다시 시도해주세요.",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
    }

    private fun refreshCompleteButtonState() {
        val enabled = selectedIds.isNotEmpty()
        (completeButton.background as GradientDrawable).setColor(
            Color.parseColor(if (enabled) "#DAFF9E" else "#58585D")
        )
        completeButton.setTextColor(Color.parseColor(if (enabled) "#3B3B3E" else "#CFCFD0"))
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
