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
import com.example.login_team.R
import com.example.login_team.common.UserPreferencesStore

// "콘텐츠 선택" 다음 단계: "어떤 장르를 좋아하시나요?" 여러 개 선택 가능한 장르 칩 화면
class GenreSelectionActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0

    // 피그마 레이아웃과 동일한 줄바꿈 순서
    private val genreRows = listOf(
        listOf("⚔️" to "액션", "💕" to "로맨스", "🚀" to "SF"),
        listOf("🤣" to "코미디", "🎨" to "애니메이션"),
        listOf("🩸" to "스릴러", "👻" to "공포", "🧙" to "판타지"),
        listOf("🦸" to "히어로")
    )

    private val selectedGenres = mutableSetOf<String>()
    private val chipViews = mutableMapOf<String, Pair<LinearLayout, TextView>>()

    private lateinit var nextButton: TextView
    private val isEditMode: Boolean by lazy { intent.getBooleanExtra(EXTRA_EDIT_MODE, false) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (isEditMode) selectedGenres.addAll(UserPreferencesStore.getGenres(this))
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

        genreRows.forEachIndexed { rowIndex, row ->
            val rowLayout = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.forEachIndexed { itemIndex, (emoji, label) ->
                val (chip, text) = genreChip(emoji, label)
                chipViews[label] = chip to text
                rowLayout.addView(chip, LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                    if (itemIndex > 0) leftMargin = sdp(16)
                })
            }
            contentCol.addView(rowLayout, lp(wrapContent, wrapContent).apply {
                topMargin = if (rowIndex == 0) sdp(50) else sdp(16)
            })
        }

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
            }, FrameLayout.LayoutParams(sdp(24), sdp(24), Gravity.START or Gravity.CENTER_VERTICAL))

            addView(progressDots(activeIndex = 1, count = 5), FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.CENTER))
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

    // ─── 장르 칩 ───
    private fun genreChip(emoji: String, label: String): Pair<LinearLayout, TextView> {
        lateinit var text: TextView
        val chip = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(sdp(14), sdp(10), sdp(14), sdp(10))
            isClickable = true
            isFocusable = true

            addView(TextView(this@GenreSelectionActivity).apply {
                this.text = emoji
                textSize = ssp(16)
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { rightMargin = sdp(6) })

            text = TextView(this@GenreSelectionActivity).apply {
                this.text = label
                textSize = ssp(16)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }
            addView(text, LinearLayout.LayoutParams(wrapContent, wrapContent))

            setOnClickListener {
                if (!selectedGenres.remove(label)) selectedGenres.add(label)
                refreshChipStyles()
                refreshNextButtonState()
            }
        }
        return chip to text
    }

    private fun refreshChipStyles() {
        chipViews.forEach { (label, pair) ->
            val (chip, text) = pair
            val selected = selectedGenres.contains(label)
            chip.background = GradientDrawable().apply {
                cornerRadius = sdp(999).toFloat()
                setColor(Color.parseColor(if (selected) "#6B765B" else "#3B3B3E"))
                setStroke(sdp(2), Color.parseColor(if (selected) "#DAFF9E" else "#58585D"))
            }
            text.setTextColor(Color.parseColor(if (selected) "#FEFEFE" else "#E7E7E7"))
        }
    }

    // ─── 다음 버튼 ───
    private fun nextButtonView(): TextView {
        nextButton = TextView(this).apply {
            text = if (isEditMode) "저장" else "다음"
            textSize = ssp(18)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER
            setPadding(sdp(10), sdp(16), sdp(10), sdp(16))
            background = GradientDrawable().apply { cornerRadius = sdp(12).toFloat() }
            setOnClickListener {
                if (selectedGenres.isNotEmpty()) {
                    UserPreferencesStore.saveGenres(this@GenreSelectionActivity, selectedGenres)
                    if (isEditMode) {
                        finish()
                    } else {
                        startActivity(Intent(this@GenreSelectionActivity, InterestedTitlesActivity::class.java))
                    }
                }
            }
        }
        return nextButton
    }

    private fun refreshNextButtonState() {
        val enabled = selectedGenres.isNotEmpty()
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
