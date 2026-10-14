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

// "장르 선택" 다음 단계: "좋아하는 작품을 선택해 주세요" 3x3 포스터 그리드 다중 선택 화면
class InterestedTitlesActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0

    // TODO: 실제 API 연결 시 추천 작품 포스터로 교체
    private val posterResIds = listOf(
        R.drawable.archive_poster_01,
        R.drawable.archive_poster_02,
        R.drawable.archive_poster_03,
        R.drawable.archive_poster_04,
        R.drawable.archive_poster_05,
        R.drawable.archive_poster_06,
        R.drawable.archive_poster_07,
        R.drawable.archive_poster_08,
        R.drawable.archive_poster_09
    )

    private val selectedIndices = mutableSetOf<Int>()
    private val cellViews = mutableMapOf<Int, FrameLayout>()

    private lateinit var nextButton: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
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
            setPadding(0, 0, 0, navigationBarInset + sdp(100))
        }
        val contentCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(sdp(16), statusBarInset + sdp(16), sdp(16), 0)
        }

        contentCol.addView(headerRow(), lp(matchParent, sdp(24)))
        contentCol.addView(headline(), lp(matchParent, wrapContent).apply { topMargin = sdp(20) })
        contentCol.addView(subcopy(), lp(matchParent, wrapContent).apply { topMargin = sdp(16) })
        contentCol.addView(posterGrid(), lp(wrapContent, wrapContent).apply { topMargin = sdp(20) })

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
            posterResIds.chunked(3).forEachIndexed { rowIndex, rowResIds ->
                val row = LinearLayout(this@InterestedTitlesActivity).apply { orientation = LinearLayout.HORIZONTAL }
                rowResIds.forEachIndexed { colIndex, resId ->
                    val index = rowIndex * 3 + colIndex
                    val cell = posterCell(index, resId)
                    cellViews[index] = cell
                    row.addView(cell, LinearLayout.LayoutParams(sdp(102), sdp(153)).apply {
                        if (colIndex > 0) leftMargin = sdp(11)
                    })
                }
                addView(row, lp(wrapContent, wrapContent).apply {
                    if (rowIndex > 0) topMargin = sdp(11)
                })
            }
        }
    }

    private fun posterCell(index: Int, resId: Int): FrameLayout {
        return FrameLayout(this).apply {
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, sdp(12).toFloat())
                }
            }
            clipToOutline = true
            isClickable = true
            isFocusable = true
            addView(ImageView(this@InterestedTitlesActivity).apply {
                setImageResource(resId)
                scaleType = ImageView.ScaleType.CENTER_CROP
            }, FrameLayout.LayoutParams(matchParent, matchParent))
            setOnClickListener {
                if (!selectedIndices.remove(index)) selectedIndices.add(index)
                refreshCellStyles()
                refreshNextButtonState()
            }
        }
    }

    private fun refreshCellStyles() {
        cellViews.forEach { (index, cell) ->
            val selected = selectedIndices.contains(index)
            cell.foreground = GradientDrawable().apply {
                cornerRadius = sdp(12).toFloat()
                if (selected) {
                    setColor(Color.parseColor("#4DDAFF9E"))
                    setStroke(sdp(2), Color.parseColor("#DAFF9E"))
                } else {
                    setColor(Color.parseColor("#80000000"))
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
                if (selectedIndices.isNotEmpty()) {
                    startActivity(Intent(this@InterestedTitlesActivity, TastePreferenceActivity::class.java))
                }
            }
        }
        return nextButton
    }

    private fun refreshNextButtonState() {
        val enabled = selectedIndices.isNotEmpty()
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
