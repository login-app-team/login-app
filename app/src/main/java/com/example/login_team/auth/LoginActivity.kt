package com.example.login_team.auth

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.EditText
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
import com.example.login_team.common.AuthRepository
import com.example.login_team.home.HomeActivity
import com.example.login_team.onboarding.OnboardingActivity
import com.kakao.sdk.auth.model.OAuthToken
import com.kakao.sdk.common.model.ClientError
import com.kakao.sdk.common.model.ClientErrorCause
import com.kakao.sdk.user.UserApiClient
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "LoginActivity"
        const val EXTRA_SESSION_EXPIRED = "sessionExpired"
    }

    private lateinit var root: FrameLayout
    private var kakaoLoginInProgress = false
    private var statusBarInset = 0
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

        // 세션 만료로 넘어온 경우 한 번만 안내한다 (화면 회전 등으로 재생성될 때는 다시 띄우지 않음).
        if (savedInstanceState == null && intent.getBooleanExtra(EXTRA_SESSION_EXPIRED, false)) {
            Toast.makeText(this, "다시 로그인해 주세요", Toast.LENGTH_SHORT).show()
        }
    }

    private fun buildUI() {
        root.removeAllViews()

        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.login_entry_logo) },
            FrameLayout.LayoutParams(sdp(162), sdp(62)).apply {
                leftMargin = sdp(90)
                topMargin = sdp(71)
            }
        )

        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.login_entry_mascot) },
            FrameLayout.LayoutParams(sdp(276), sdp(243)).apply {
                leftMargin = sdp(47)
                topMargin = sdp(133)
            }
        )

        root.addView(
            loginForm(),
            FrameLayout.LayoutParams(sdp(328), wrapContent).apply {
                leftMargin = sdp(16)
                topMargin = sdp(392)
            }
        )

        root.addView(
            linksRow(),
            FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.CENTER_HORIZONTAL).apply {
                topMargin = sdp(601)
            }
        )

        root.addView(
            socialSection(),
            FrameLayout.LayoutParams(sdp(328), wrapContent, Gravity.CENTER_HORIZONTAL).apply {
                topMargin = sdp(646)
            }
        )
    }

    // ─── 로그인 폼 ───
    private fun loginForm(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL

            addView(fieldBox(styledField("이메일을 입력해 주세요")), lp())
            addView(
                fieldBox(styledField("비밀번호를 입력해 주세요", isPassword = true)),
                lp().apply { topMargin = sdp(8) }
            )

            addView(TextView(this@LoginActivity).apply {
                text = "로그인"
                setTextColor(Color.parseColor("#3B3B3E"))
                textSize = ssp(18)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#DAFF9E"))
                    cornerRadius = sdp(12).toFloat()
                }
            }, lp().apply { height = sdp(56); topMargin = sdp(16) })
        }
    }

    private fun styledField(hint: String, isPassword: Boolean = false): EditText {
        return EditText(this).apply {
            this.hint = hint
            setHintTextColor(Color.parseColor("#B7B7B8"))
            setTextColor(Color.parseColor("#E7E7E7"))
            textSize = ssp(12)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            background = null
            maxLines = 1
            setPadding(0, 0, 0, 0)
            inputType = if (isPassword) {
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            } else {
                InputType.TYPE_CLASS_TEXT
            }
        }
    }

    private fun fieldBox(field: EditText): FrameLayout {
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = sdp(12).toFloat()
            }
            setPadding(sdp(14), sdp(16), sdp(14), sdp(16))
            addView(field, FrameLayout.LayoutParams(matchParent, wrapContent))
        }
    }

    // ─── 회원가입 | 비밀번호 찾기 ───
    private fun linksRow(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL

            addView(TextView(this@LoginActivity).apply {
                text = "회원가입"
                setTextColor(Color.parseColor("#B7B7B8"))
                textSize = ssp(14)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
                isClickable = true
                isFocusable = true
                setOnClickListener { goToOnboarding() }
            }, LinearLayout.LayoutParams(wrapContent, wrapContent))

            addView(View(this@LoginActivity).apply {
                setBackgroundColor(Color.parseColor("#6F6F73"))
            }, LinearLayout.LayoutParams(sdp(1), sdp(12)).apply {
                leftMargin = sdp(12); rightMargin = sdp(12)
            })

            addView(TextView(this@LoginActivity).apply {
                text = "비밀번호 찾기"
                setTextColor(Color.parseColor("#B7B7B8"))
                textSize = ssp(14)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent))
        }
    }

    // ─── OR 구분선 + 소셜 로그인 ───
    private fun socialSection(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL

            addView(orDivider(), lp())
            addView(socialIconsRow(), lp().apply { topMargin = sdp(20); width = wrapContent })
        }
    }

    private fun orDivider(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL

            addView(View(this@LoginActivity).apply {
                setBackgroundColor(Color.parseColor("#6F6F73"))
            }, LinearLayout.LayoutParams(0, sdp(1), 1f))

            addView(TextView(this@LoginActivity).apply {
                text = "OR"
                setTextColor(Color.parseColor("#B7B7B8"))
                textSize = ssp(14)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                leftMargin = sdp(16); rightMargin = sdp(16)
            })

            addView(View(this@LoginActivity).apply {
                setBackgroundColor(Color.parseColor("#6F6F73"))
            }, LinearLayout.LayoutParams(0, sdp(1), 1f))
        }
    }

    private fun socialIconsRow(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL

            addView(socialCircle(Color.parseColor("#FEE500"), R.drawable.ic_kakao_logo, sdp(24)).apply {
                isClickable = true
                isFocusable = true
                setOnClickListener { onKakaoLoginClicked() }
            }, LinearLayout.LayoutParams(sdp(48), sdp(48)))
            addView(socialCircle(Color.parseColor("#03C75A"), R.drawable.ic_naver_logo, sdp(20)), LinearLayout.LayoutParams(sdp(48), sdp(48)).apply { leftMargin = sdp(24) })
            addView(ImageView(this@LoginActivity).apply {
                setImageResource(R.drawable.login_entry_google)
            }, LinearLayout.LayoutParams(sdp(48), sdp(48)).apply { leftMargin = sdp(24) })
        }
    }

    private fun socialCircle(bgColor: Int, iconRes: Int, iconSize: Int): FrameLayout {
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(bgColor)
            }
            addView(ImageView(this@LoginActivity).apply {
                setImageResource(iconRes)
            }, FrameLayout.LayoutParams(iconSize, iconSize, Gravity.CENTER))
        }
    }

    private fun goToOnboarding() {
        startActivity(Intent(this, OnboardingActivity::class.java))
    }

    // ─── 카카오 로그인 (KAKAO_LOGIN_SIGNUP_API_SPEC.md) ───
    // 카카오톡이 설치돼 있으면 카카오톡으로, 아니면(또는 실패하면) 카카오계정 웹 로그인으로 진행한다.
    // 카카오 access token은 서버 교환에만 쓰고 저장하거나 로그에 남기지 않는다.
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
                    is AuthRepository.KakaoLoginOutcome.LoggedIn -> goToHome()
                    is AuthRepository.KakaoLoginOutcome.NeedsSignup -> goToSocialSignup(outcome.info)
                }
                is AuthRepository.AuthResult.ApiError -> Toast.makeText(
                    this@LoginActivity, result.message ?: "로그인에 실패했습니다", Toast.LENGTH_SHORT
                ).show()
                is AuthRepository.AuthResult.NetworkError -> Toast.makeText(
                    this@LoginActivity, "네트워크 연결을 확인해 주세요", Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun goToHome() {
        startActivity(Intent(this, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
    }

    private fun goToSocialSignup(info: AuthRepository.SignupRequired) {
        startActivity(Intent(this, SocialSignupActivity::class.java).apply {
            putExtra(SocialSignupActivity.EXTRA_SOCIAL_SIGNUP_TOKEN, info.socialSignupToken)
            putExtra(SocialSignupActivity.EXTRA_EXPIRES_IN, info.expiresIn)
        })
    }

    private fun lp() = LinearLayout.LayoutParams(matchParent, wrapContent)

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
