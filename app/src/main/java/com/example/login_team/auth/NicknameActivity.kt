package com.example.login_team.auth

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.login_team.R
import com.example.login_team.onboarding.OnboardingActivity
import com.example.login_team.tour.TourActivity

class NicknameActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0

    private lateinit var nicknameInput: EditText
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

        root.addView(topBar(), FrameLayout.LayoutParams(matchParent, wrapContent).apply {
            topMargin = statusBarInset + sdp(16)
            leftMargin = sdp(18)
            rightMargin = sdp(16)
        })

        root.addView(TextView(this).apply {
            text = "닉네임을 입력해주세요"
            setTextColor(Color.parseColor("#E7E7E7"))
            textSize = ssp(18)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER
        }, FrameLayout.LayoutParams(matchParent, wrapContent).apply { topMargin = sdp(232) })

        nicknameInput = EditText(this).apply {
            hint = "김슈니"
            setHintTextColor(Color.parseColor("#878789"))
            setTextColor(Color.parseColor("#DAFF9E"))
            textSize = ssp(32)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER
            background = null
            maxLines = 1
            addTextChangedListener(watcher())
        }
        root.addView(nicknameInput, FrameLayout.LayoutParams(matchParent, wrapContent).apply {
            topMargin = sdp(278)
            leftMargin = sdp(40)
            rightMargin = sdp(40)
        })

        nextButton = TextView(this).apply {
            text = "다음"
            textSize = ssp(14)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = sdp(12).toFloat() }
            setOnClickListener { if (isNicknameValid()) goToTour() }
        }
        root.addView(nextButton, FrameLayout.LayoutParams(matchParent, sdp(46), Gravity.BOTTOM).apply {
            leftMargin = sdp(18)
            rightMargin = sdp(16)
            bottomMargin = navigationBarInset + sdp(16)
        })

        refreshNextButtonState()
    }

    // ─── 상단: 진행 표시 + 홈으로 가기 ───
    private fun topBar(): FrameLayout {
        return FrameLayout(this).apply {
            addView(stepIndicator(), FrameLayout.LayoutParams(wrapContent, sdp(24), Gravity.CENTER_VERTICAL or Gravity.START))
            addView(TextView(this@NicknameActivity).apply {
                text = "홈으로 가기"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = ssp(12)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
                isClickable = true
                isFocusable = true
                setOnClickListener { goToOnboarding() }
            }, FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.CENTER_VERTICAL or Gravity.END))
        }
    }

    // 1단계 완료(체크) → 2단계 진행중(채워진 원) → 3단계 대기(빈 원)
    private fun stepIndicator(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL

            addView(FrameLayout(this@NicknameActivity).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#DAFF9E"))
                }
                addView(ImageView(this@NicknameActivity).apply {
                    setImageResource(R.drawable.ic_check)
                    setColorFilter(Color.parseColor("#212121"))
                }, FrameLayout.LayoutParams(sdp(14), sdp(14), Gravity.CENTER))
            }, LinearLayout.LayoutParams(sdp(24), sdp(24)))

            addView(dotSeparator(), LinearLayout.LayoutParams(sdp(12), sdp(2)).apply { leftMargin = sdp(6); rightMargin = sdp(6) })

            addView(TextView(this@NicknameActivity).apply {
                text = "2"
                setTextColor(Color.parseColor("#212121"))
                textSize = ssp(13)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                includeFontPadding = false
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#DAFF9E"))
                }
            }, LinearLayout.LayoutParams(sdp(24), sdp(24)))

            addView(dotSeparator(), LinearLayout.LayoutParams(sdp(12), sdp(2)).apply { leftMargin = sdp(6); rightMargin = sdp(6) })

            addView(View(this@NicknameActivity).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.TRANSPARENT)
                    setStroke(sdp(1), Color.parseColor("#58585D"))
                }
            }, LinearLayout.LayoutParams(sdp(12), sdp(12)))
        }
    }

    private fun dotSeparator(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            repeat(3) { i ->
                addView(View(this@NicknameActivity).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#58585D"))
                    }
                }, LinearLayout.LayoutParams(sdp(2), sdp(2)).apply { if (i > 0) leftMargin = sdp(3) })
            }
        }
    }

    private fun isNicknameValid(): Boolean = nicknameInput.text.isNotBlank()

    private fun refreshNextButtonState() {
        val valid = isNicknameValid()
        (nextButton.background as GradientDrawable).setColor(
            Color.parseColor(if (valid) "#DAFF9E" else "#58585D")
        )
        nextButton.setTextColor(Color.parseColor(if (valid) "#212121" else "#CFCFD0"))
    }

    private fun watcher() = object : TextWatcher {
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(s: Editable?) { refreshNextButtonState() }
    }

    private fun goToTour() {
        startActivity(Intent(this, TourActivity::class.java))
        finish()
    }

    private fun goToOnboarding() {
        startActivity(Intent(this, OnboardingActivity::class.java))
        finish()
    }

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
