package com.example.login_team.onboarding

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Spannable
import android.text.SpannableString
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.login_team.R
import com.example.login_team.auth.LoginActivity
import com.example.login_team.auth.SignUpActivity

class OnboardingActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private var navigationBarInset = 0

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
        setContentView(R.layout.activity_main)

        root = findViewById(R.id.main)
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            if (navigationBarInset != bars.bottom) {
                navigationBarInset = bars.bottom
                buildOnboarding()
            }
            insets
        }
        buildOnboarding()
    }

    private fun buildOnboarding() {
        root.removeAllViews()
        root.setBackgroundColor(Color.parseColor("#212121"))

        // 배경 글로우: Figma export가 블러 번짐까지 포함해 360x405 캔버스로 내려받아짐.
        // 밝은 코어 중심(로컬 182,185)이 마스코트 하단(프레임 y≈285)에 오도록 배치
        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.onboarding_bg_glow) },
            FrameLayout.LayoutParams(sdp(360), sdp(405)).apply {
                leftMargin = 0
                topMargin = sdp(100)
            }
        )

        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.onboarding_mascot) },
            FrameLayout.LayoutParams(sdp(174), sdp(193)).apply {
                leftMargin = sdp(94)
                topMargin = sdp(88)
            }
        )

        // 로고: export 캔버스가 상하 대칭 여백(14dp)을 더해 180x96으로 내려받아짐
        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.onboarding_logo) },
            FrameLayout.LayoutParams(sdp(180), sdp(96)).apply {
                leftMargin = sdp(92)
                topMargin = sdp(284)
            }
        )

        root.addView(
            headlineText(),
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = sdp(395)
            }
        )

        // 로그인 화면이 아직 없어 "기존계정으로 로그인"은 임시로 홈으로 이동
        root.addView(
            startButton(),
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, sdp(49), Gravity.BOTTOM).apply {
                leftMargin = sdp(17)
                rightMargin = sdp(17)
                bottomMargin = sdp(76) + navigationBarInset
            }
        )

        root.addView(
            loginText(),
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
                bottomMargin = sdp(44) + navigationBarInset
            }
        )
    }

    private fun headlineText(): TextView {
        val prefix = "지금 Litcut과 \n"
        val highlight = "새로운 콘텐츠 라이프"
        val suffix = "를 \n시작하세요 !"
        val full = SpannableString(prefix + highlight + suffix).apply {
            setSpan(
                ForegroundColorSpan(Color.parseColor("#DAFF9E")),
                prefix.length, prefix.length + highlight.length,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        return TextView(this).apply {
            text = full
            setTextColor(Color.parseColor("#E7E7E7"))
            textSize = ssp(16)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            includeFontPadding = false
            gravity = Gravity.CENTER_HORIZONTAL
            textAlignment = View.TEXT_ALIGNMENT_CENTER
        }
    }

    private fun startButton(): TextView {
        return TextView(this).apply {
            text = "시작하기"
            setTextColor(Color.parseColor("#212121"))
            textSize = ssp(14)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#DAFF9E"))
                cornerRadius = sdp(12).toFloat()
            }
            setOnClickListener { goToSignUp() }
        }
    }

    private fun loginText(): TextView {
        val prefix = "기존계정으로 "
        val highlight = "로그인"
        val full = SpannableString(prefix + highlight).apply {
            setSpan(
                ForegroundColorSpan(Color.parseColor("#DAFF9E")),
                prefix.length, prefix.length + highlight.length,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
            setSpan(
                StyleSpan(Typeface.BOLD),
                prefix.length, prefix.length + highlight.length,
                Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        return TextView(this).apply {
            text = full
            setTextColor(Color.parseColor("#B7B7B8"))
            textSize = ssp(14)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER
            isClickable = true
            isFocusable = true
            setOnClickListener { goToLogin() }
        }
    }

    private fun goToSignUp() {
        startActivity(Intent(this, SignUpActivity::class.java))
    }

    private fun goToLogin() {
        startActivity(Intent(this, LoginActivity::class.java))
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
}
