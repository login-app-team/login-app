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
import coil.load
import com.example.login_team.R
import com.example.login_team.common.expandTouchArea
import com.example.login_team.common.OnboardingFlowState
import com.example.login_team.common.OnboardingRepository
import com.example.login_team.network.OnboardingContentOption
import kotlinx.coroutines.launch

// 온보딩 3단계: "좋아하는 작품을 선택해 주세요" — GET /api/onboarding/options의
// interestedContents(첫 페이지)를 3x3 포스터 그리드로 보여준다. 선택은 contentId로 저장한다.
// 이 화면은 마이페이지 수정 진입점이 없어 edit mode가 필요 없다(항상 신규 온보딩 흐름의 일부).
class InterestedTitlesActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0

    private var contentOptions: List<OnboardingContentOption> = emptyList()
    private val selectedIds = mutableSetOf<String>()
    private val cellViews = mutableMapOf<String, FrameLayout>()

    private lateinit var nextButton: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        selectedIds.addAll(OnboardingFlowState.interestedContentIds)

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
            contentOptions = cached.interestedContents.contents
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
                    contentOptions = result.data.interestedContents.contents
                    buildUI()
                }
                else -> Toast.makeText(this@InterestedTitlesActivity, "작품 목록을 불러오지 못했어요", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun buildUI() {
        root.removeAllViews()
        cellViews.clear()

        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, 0, 0, navigationBarInset + sdp(100))
        }
        val contentCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(sdp(16), statusBarInset + sdp(16), sdp(16), 0)
        }

        contentCol.addView(headerRow(), lp(matchParent, sdp(24)))
        contentCol.addView(headline(), lp(matchParent, wrapContent).apply { topMargin = sdp(20) })
        contentCol.addView(subcopy(), lp(matchParent, wrapContent).apply { topMargin = sdp(16) })

        if (contentOptions.isEmpty()) {
            contentCol.addView(TextView(this).apply {
                text = "선택할 수 있는 작품이 아직 없어요. 다음으로 넘어가 주세요."
                setTextColor(Color.parseColor("#9F9FA1"))
                textSize = ssp(13)
            }, lp(matchParent, wrapContent).apply { topMargin = sdp(40) })
        } else {
            contentCol.addView(posterGrid(), lp(wrapContent, wrapContent).apply { topMargin = sdp(20) })
        }

        refreshCellStyles()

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
            addView(ImageView(this@InterestedTitlesActivity).apply {
                setImageResource(R.drawable.ic_back)
                isClickable = true
                isFocusable = true
                setOnClickListener { onBackPressedDispatcher.onBackPressed() }
                expandTouchArea()
            }, FrameLayout.LayoutParams(sdp(24), sdp(24), Gravity.START or Gravity.CENTER_VERTICAL))

            addView(progressDots(activeIndex = 2, count = 5), FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.CENTER))
        }
    }

    private fun progressDots(activeIndex: Int, count: Int): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            repeat(count) { i ->
                addView(View(this@InterestedTitlesActivity).apply {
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
            text = "좋아하는 작품을 선택해 주세요"
            setTextColor(Color.parseColor("#E7E7E7"))
            textSize = ssp(24)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            includeFontPadding = false
        }
    }

    private fun subcopy(): TextView {
        return TextView(this).apply {
            text = "좋아하는 작품을 선택하면\n취향에 맞는 콘텐츠를 찾아드릴게요."
            setTextColor(Color.parseColor("#CFCFD0"))
            textSize = ssp(14)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
        }
    }

    // ─── 포스터 그리드 ───
    private fun posterGrid(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            contentOptions.chunked(3).forEachIndexed { rowIndex, rowItems ->
                val row = LinearLayout(this@InterestedTitlesActivity).apply { orientation = LinearLayout.HORIZONTAL }
                rowItems.forEach { option ->
                    val cell = posterCell(option)
                    cellViews[option.contentId] = cell
                    row.addView(cell, LinearLayout.LayoutParams(sdp(102), sdp(153)).apply {
                        if (row.childCount > 0) leftMargin = sdp(11)
                    })
                }
                addView(row, lp(wrapContent, wrapContent).apply {
                    if (rowIndex > 0) topMargin = sdp(11)
                })
            }
        }
    }

    private fun posterCell(option: OnboardingContentOption): FrameLayout {
        return FrameLayout(this).apply {
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, sdp(12).toFloat())
                }
            }
            clipToOutline = true
            isClickable = true
            isFocusable = true
            background = GradientDrawable().apply {
                cornerRadius = sdp(12).toFloat()
                setColor(Color.parseColor("#3B3B3E"))
            }
            addView(ImageView(this@InterestedTitlesActivity).apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                if (option.posterUrl != null) {
                    load(option.posterUrl) { crossfade(true); allowHardware(false) }
                }
            }, FrameLayout.LayoutParams(matchParent, matchParent))
            setOnClickListener {
                if (!selectedIds.remove(option.contentId)) selectedIds.add(option.contentId)
                refreshCellStyles()
                refreshNextButtonState()
            }
        }
    }

    private fun refreshCellStyles() {
        cellViews.forEach { (id, cell) ->
            val selected = selectedIds.contains(id)
            cell.foreground = GradientDrawable().apply {
                cornerRadius = sdp(12).toFloat()
                if (selected) {
                    setColor(Color.parseColor("#4DDAFF9E"))
                    setStroke(sdp(2), Color.parseColor("#DAFF9E"))
                } else {
                    setColor(Color.parseColor("#4D000000"))
                }
            }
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
            background = GradientDrawable().apply { cornerRadius = sdp(12).toFloat() }
            setOnClickListener {
                if (selectedIds.isNotEmpty()) {
                    OnboardingFlowState.interestedContentIds.clear()
                    OnboardingFlowState.interestedContentIds.addAll(selectedIds)
                    startActivity(Intent(this@InterestedTitlesActivity, TastePreferenceActivity::class.java))
                }
            }
        }
        return nextButton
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
}
