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
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.login_team.R
import com.example.login_team.common.UserPreferencesStore
import com.example.login_team.home.HomeActivity

// 회원가입 마지막 단계: "어떤 OTT를 이용하시나요?" 다중 선택 후 가입 완료
class OttSelectionActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0

    private val services = listOf(
        R.drawable.ott_netflix to "넷플릭스",
        R.drawable.ott_tving to "티빙",
        R.drawable.ott_coupangplay to "쿠팡플레이",
        R.drawable.ott_disneyplus to "디즈니+",
        R.drawable.ott_watcha to "왓챠",
        R.drawable.ott_wavve to "웨이브",
        R.drawable.ott_laftel to "라프텔",
        R.drawable.ott_appletv to "Apple TV",
        R.drawable.ott_amazonprime to "아마존 프라임"
    )

    private val selectedIndices = mutableSetOf<Int>()
    private val cellViews = mutableMapOf<Int, FrameLayout>()

    private lateinit var completeButton: TextView
    private val isEditMode: Boolean by lazy { intent.getBooleanExtra(EXTRA_EDIT_MODE, false) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (isEditMode) {
            val saved = UserPreferencesStore.getOtt(this).toSet()
            services.forEachIndexed { index, (_, label) -> if (label in saved) selectedIndices.add(index) }
        }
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
        contentCol.addView(serviceGrid(), lp(wrapContent, wrapContent).apply { topMargin = sdp(50) })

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
            }, FrameLayout.LayoutParams(sdp(24), sdp(24), Gravity.START or Gravity.CENTER_VERTICAL))

            addView(progressDots(activeIndex = 4, count = 5), FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.CENTER))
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
            services.chunked(3).forEachIndexed { rowIndex, rowItems ->
                val row = LinearLayout(this@OttSelectionActivity).apply { orientation = LinearLayout.HORIZONTAL }
                rowItems.forEachIndexed { colIndex, (logoRes, label) ->
                    val index = rowIndex * 3 + colIndex
                    val cell = serviceCell(logoRes, label)
                    cellViews[index] = cell
                    row.addView(cell, LinearLayout.LayoutParams(sdp(102), sdp(102)).apply {
                        if (colIndex > 0) leftMargin = sdp(11)
                    })
                }
                addView(row, lp(wrapContent, wrapContent).apply {
                    if (rowIndex > 0) topMargin = sdp(11)
                })
            }
        }
    }

    private fun serviceCell(logoRes: Int, label: String): FrameLayout {
        val index = services.indexOfFirst { it.second == label }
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
            col.addView(TextView(this@OttSelectionActivity).apply {
                text = label
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = ssp(12)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { topMargin = sdp(12) })

            addView(col, FrameLayout.LayoutParams(matchParent, matchParent))

            setOnClickListener {
                if (!selectedIndices.remove(index)) selectedIndices.add(index)
                refreshCellStyles()
                refreshCompleteButtonState()
            }
        }
    }

    private fun refreshCellStyles() {
        cellViews.forEach { (index, cell) ->
            val selected = selectedIndices.contains(index)
            cell.background = GradientDrawable().apply {
                cornerRadius = sdp(12).toFloat()
                setColor(Color.parseColor(if (selected) "#6B765B" else "#3B3B3E"))
                setStroke(sdp(2), Color.parseColor(if (selected) "#DAFF9E" else "#58585D"))
            }
        }
    }

    // ─── 회원가입 완료하기 버튼 ───
    private fun completeButtonView(): TextView {
        completeButton = TextView(this).apply {
            text = if (isEditMode) "저장" else "회원가입 완료하기"
            textSize = ssp(18)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER
            setPadding(sdp(10), sdp(16), sdp(10), sdp(16))
            background = GradientDrawable().apply { cornerRadius = sdp(12).toFloat() }
            setOnClickListener {
                if (selectedIndices.isNotEmpty()) {
                    if (isEditMode) {
                        UserPreferencesStore.saveOtt(this@OttSelectionActivity, selectedIndices.map { services[it].second })
                        finish()
                    } else {
                        completeSignUp()
                    }
                }
            }
        }
        return completeButton
    }

    // 회원가입 완료: 로그인 화면을 거치지 않고 바로 로그인된 상태로 홈 진입, 가입 플로우 백스택은 모두 정리
    private fun completeSignUp() {
        UserPreferencesStore.saveOtt(this, selectedIndices.map { services[it].second })
        val intent = Intent(this, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
    }

    private fun refreshCompleteButtonState() {
        val enabled = selectedIndices.isNotEmpty()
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
