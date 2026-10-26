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
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.example.login_team.LoginApp
import com.example.login_team.R
import com.example.login_team.auth.LoginActivity
import com.example.login_team.auth.SignUpActivity
import com.example.login_team.auth.SocialSignupActivity
import com.example.login_team.common.AuthRepository
import com.example.login_team.home.HomeActivity
import com.kakao.sdk.auth.model.OAuthToken
import com.kakao.sdk.common.model.ClientError
import com.kakao.sdk.common.model.ClientErrorCause
import com.kakao.sdk.user.UserApiClient
import kotlinx.coroutines.launch

class OnboardingActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "OnboardingActivity"
    }

    private lateinit var root: FrameLayout
    private var navigationBarInset = 0
    private var kakaoLoginInProgress = false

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

        // 피그마 node 1788:3521: 소셜 로그인 4종 버튼
        root.addView(
            socialButtonsColumn(),
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM).apply {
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

    private fun socialButtonsColumn(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL

            addView(
                socialButton("카카오로 시작하기", "#FEE500", Color.parseColor("#1C1C1C"), R.drawable.ic_kakao_logo, sdp(15)) {
                    onKakaoLoginClicked()
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, sdp(44))
            )
            addView(
                socialButton("네이버로 시작하기", "#03C75A", Color.WHITE, R.drawable.ic_naver_logo, sdp(13)) {
                    Toast.makeText(this@OnboardingActivity, "준비 중인 기능이에요", Toast.LENGTH_SHORT).show()
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, sdp(44)).apply { topMargin = sdp(10) }
            )
            addView(
                // login_entry_google.png는 G 마크 둘레에 흰 원 여백이 넓게 들어있어, 다른 로고와
                // 비슷한 "눈에 보이는 크기"로 맞추려면 아이콘 박스 자체를 더 키워야 한다(버튼
                // 배경이 같은 흰색이라 원 테두리는 어차피 티가 안 난다).
                socialButton("Google로 시작하기", "#FEFEFE", Color.parseColor("#1C1C1C"), R.drawable.login_entry_google, sdp(26)) {
                    Toast.makeText(this@OnboardingActivity, "준비 중인 기능이에요", Toast.LENGTH_SHORT).show()
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, sdp(44)).apply { topMargin = sdp(10) }
            )
            addView(
                socialButton("이메일로 시작하기", "#3B3B3E", Color.parseColor("#CFCFD0"), null, 0) {
                    goToSignUp()
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, sdp(44)).apply { topMargin = sdp(10) }
            )
        }
    }

    private fun socialButton(label: String, bgColor: String, textColor: Int, iconRes: Int?, iconSize: Int, onClick: () -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgColor))
                cornerRadius = sdp(12).toFloat()
            }
            isClickable = true
            isFocusable = true
            setOnClickListener { onClick() }

            if (iconRes != null) {
                addView(ImageView(this@OnboardingActivity).apply {
                    setImageResource(iconRes)
                }, LinearLayout.LayoutParams(iconSize, iconSize).apply { rightMargin = sdp(8) })
            }
            addView(TextView(this@OnboardingActivity).apply {
                text = label
                setTextColor(textColor)
                textSize = ssp(15)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
    }

    // ─── 카카오 로그인 (LoginActivity와 동일한 흐름) ───
    private fun onKakaoLoginClicked() {
        if (!LoginApp.isKakaoConfigured()) {
            Toast.makeText(this, "카카오 앱 키가 설정되지 않았습니다 (local.properties)", Toast.LENGTH_SHORT).show()
            return
        }
        if (kakaoLoginInProgress) return
        kakaoLoginInProgress = true

        val accountCallback: (OAuthToken?, Throwable?) -> Unit = { token, error ->
            onKakaoSdkResult(token, error)
        }
        val client = UserApiClient.instance
        if (client.isKakaoTalkLoginAvailable(this)) {
            client.loginWithKakaoTalk(this) { token, error ->
                when {
                    error is ClientError && error.reason == ClientErrorCause.Cancelled ->
                        onKakaoSdkResult(null, error)
                    error != null ->
                        client.loginWithKakaoAccount(this, callback = accountCallback)
                    else -> onKakaoSdkResult(token, null)
                }
            }
        } else {
            client.loginWithKakaoAccount(this, callback = accountCallback)
        }
    }

    private fun onKakaoSdkResult(token: OAuthToken?, error: Throwable?) {
        if (token != null) {
            handleKakaoAccessToken(token.accessToken)
            return
        }
        kakaoLoginInProgress = false
        val cancelled = error is ClientError && error.reason == ClientErrorCause.Cancelled
        if (!cancelled) {
            Log.w(TAG, "Kakao SDK login failed: ${error?.javaClass?.simpleName}")
            Toast.makeText(this, "카카오 로그인에 실패했습니다", Toast.LENGTH_SHORT).show()
        }
    }

    private fun handleKakaoAccessToken(kakaoAccessToken: String) {
        lifecycleScope.launch {
            val result = AuthRepository.kakaoLogin(kakaoAccessToken)
            kakaoLoginInProgress = false
            when (result) {
                is AuthRepository.AuthResult.Success -> when (val outcome = result.data) {
                    is AuthRepository.SocialLoginOutcome.LoggedIn ->
                        startActivity(Intent(this@OnboardingActivity, HomeActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                        })
                    is AuthRepository.SocialLoginOutcome.NeedsSignup ->
                        startActivity(Intent(this@OnboardingActivity, SocialSignupActivity::class.java).apply {
                            putExtra(SocialSignupActivity.EXTRA_SOCIAL_SIGNUP_TOKEN, outcome.info.socialSignupToken)
                            putExtra(SocialSignupActivity.EXTRA_EXPIRES_IN, outcome.info.expiresIn)
                        })
                }
                is AuthRepository.AuthResult.ApiError -> Toast.makeText(
                    this@OnboardingActivity, result.message ?: "로그인에 실패했습니다", Toast.LENGTH_SHORT
                ).show()
                is AuthRepository.AuthResult.NetworkError -> Toast.makeText(
                    this@OnboardingActivity, "네트워크 연결을 확인해 주세요", Toast.LENGTH_SHORT
                ).show()
            }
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
