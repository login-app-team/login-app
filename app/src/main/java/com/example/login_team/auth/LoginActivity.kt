package com.example.login_team.auth

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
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
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.lifecycle.lifecycleScope
import com.example.login_team.BuildConfig
import com.example.login_team.LoginApp
import com.example.login_team.R
import com.example.login_team.common.AuthRepository
import com.example.login_team.common.KeyboardUtils
import com.example.login_team.home.HomeActivity
import com.example.login_team.onboarding.OnboardingActivity
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.kakao.sdk.auth.model.OAuthToken
import com.kakao.sdk.common.model.ClientError
import com.kakao.sdk.common.model.ClientErrorCause
import com.kakao.sdk.user.UserApiClient
import com.navercorp.nid.NaverIdLoginSDK
import com.navercorp.nid.oauth.NidOAuthErrorCode
import com.navercorp.nid.oauth.OAuthLoginCallback
import kotlinx.coroutines.launch

class LoginActivity : AppCompatActivity() {

    // 화면 아무 데나(EditText 바깥) 누르면 키보드가 내려가게.
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        KeyboardUtils.dismissIfTouchedOutside(this, ev)
        return super.dispatchTouchEvent(ev)
    }

    companion object {
        private const val TAG = "LoginActivity"
        const val EXTRA_SESSION_EXPIRED = "sessionExpired"
    }

    private lateinit var root: FrameLayout
    private var socialLoginInProgress = false
    private var emailLoginInProgress = false
    private var statusBarInset = 0
    private var navigationBarInset = 0
    private lateinit var emailInput: EditText
    private lateinit var passwordInput: EditText
    private val credentialManager by lazy { CredentialManager.create(this) }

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

            emailInput = styledField("이메일을 입력해 주세요")
            addView(fieldBox(emailInput), lp())
            passwordInput = styledField("비밀번호를 입력해 주세요", isPassword = true)
            addView(
                fieldBox(passwordInput),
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
                setOnClickListener { onEmailLoginClicked() }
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
                isClickable = true
                isFocusable = true
                setOnClickListener { goToForgotPassword() }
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
            addView(socialCircle(Color.parseColor("#03C75A"), R.drawable.ic_naver_logo, sdp(20)).apply {
                isClickable = true
                isFocusable = true
                setOnClickListener { onNaverLoginClicked() }
            }, LinearLayout.LayoutParams(sdp(48), sdp(48)).apply { leftMargin = sdp(24) })
            addView(ImageView(this@LoginActivity).apply {
                setImageResource(R.drawable.login_entry_google)
                isClickable = true
                isFocusable = true
                setOnClickListener { onGoogleLoginClicked() }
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

    private fun goToForgotPassword() {
        startActivity(Intent(this, ForgotPasswordActivity::class.java))
    }

    // ─── 카카오 로그인 (KAKAO_LOGIN_SIGNUP_API_SPEC.md) ───
    // 카카오톡이 설치돼 있으면 카카오톡으로, 아니면(또는 실패하면) 카카오계정 웹 로그인으로 진행한다.
    // 카카오 access token은 서버 교환에만 쓰고 저장하거나 로그에 남기지 않는다.
    private fun onKakaoLoginClicked() {
        if (!LoginApp.isKakaoConfigured()) {
            Toast.makeText(this, "카카오 앱 키가 설정되지 않았습니다 (local.properties)", Toast.LENGTH_SHORT).show()
            return
        }
        if (socialLoginInProgress) return
        socialLoginInProgress = true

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
            lifecycleScope.launch { handleSocialLoginResult(AuthRepository.kakaoLogin(token.accessToken), "카카오") }
            return
        }
        socialLoginInProgress = false
        val cancelled = error is ClientError && error.reason == ClientErrorCause.Cancelled
        if (!cancelled) {
            Log.w(TAG, "Kakao SDK login failed: ${error?.javaClass?.simpleName}")
            Toast.makeText(this, "카카오 로그인에 실패했습니다", Toast.LENGTH_SHORT).show()
        }
    }

    // ─── 구글 로그인 (FRONT_GOOGLE_LOGIN.md) ───
    // Credential Manager로 Google ID 토큰을 받아 그대로 서버에 보낸다. 토큰은 로그에 남기지 않는다.
    private fun onGoogleLoginClicked() {
        if (!LoginApp.isGoogleConfigured()) {
            Toast.makeText(this, "구글 클라이언트 ID가 설정되지 않았습니다 (local.properties)", Toast.LENGTH_SHORT).show()
            return
        }
        if (socialLoginInProgress) return
        socialLoginInProgress = true

        lifecycleScope.launch {
            try {
                val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID).build()
                val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
                val credential = credentialManager.getCredential(this@LoginActivity, request).credential
                if (credential is CustomCredential &&
                    credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) {
                    val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                    handleSocialLoginResult(AuthRepository.googleLogin(idToken), "구글")
                } else {
                    socialLoginInProgress = false
                    Toast.makeText(this@LoginActivity, "구글 로그인 정보를 받지 못했어요", Toast.LENGTH_SHORT).show()
                }
            } catch (e: GetCredentialCancellationException) {
                socialLoginInProgress = false
            } catch (e: NoCredentialException) {
                socialLoginInProgress = false
                Toast.makeText(this@LoginActivity, "기기에 구글 계정이 없거나 앱 등록(SHA-1)이 맞지 않아요", Toast.LENGTH_SHORT).show()
            } catch (e: GetCredentialException) {
                socialLoginInProgress = false
                Toast.makeText(this@LoginActivity, "구글 로그인에 실패했어요", Toast.LENGTH_SHORT).show()
            } catch (e: GoogleIdTokenParsingException) {
                socialLoginInProgress = false
                Toast.makeText(this@LoginActivity, "구글 로그인에 실패했어요", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ─── 네이버 로그인 (FRONT_NAVER_LOGIN.md) ───
    private fun onNaverLoginClicked() {
        if (!LoginApp.isNaverConfigured()) {
            Toast.makeText(this, "네이버 클라이언트 키가 설정되지 않았습니다 (local.properties)", Toast.LENGTH_SHORT).show()
            return
        }
        if (socialLoginInProgress) return
        socialLoginInProgress = true

        NaverIdLoginSDK.authenticate(this, object : OAuthLoginCallback {
            override fun onSuccess() {
                val accessToken = NaverIdLoginSDK.getAccessToken()
                if (accessToken.isNullOrBlank()) {
                    socialLoginInProgress = false
                    Toast.makeText(this@LoginActivity, "네이버 로그인 정보를 받지 못했어요", Toast.LENGTH_SHORT).show()
                } else {
                    lifecycleScope.launch { handleSocialLoginResult(AuthRepository.naverLogin(accessToken), "네이버") }
                }
            }
            override fun onFailure(httpStatus: Int, message: String) {
                socialLoginInProgress = false
                if (NaverIdLoginSDK.getLastErrorCode() != NidOAuthErrorCode.CLIENT_USER_CANCEL) {
                    Toast.makeText(this@LoginActivity, "네이버 로그인에 실패했어요", Toast.LENGTH_SHORT).show()
                }
            }
            override fun onError(errorCode: Int, message: String) = onFailure(errorCode, message)
        })
    }

    // ─── 이메일 로그인 (FRONT_EMAIL_LOGIN.md) ───
    private fun onEmailLoginClicked() {
        if (emailLoginInProgress) return
        val email = emailInput.text?.toString()?.trim().orEmpty()
        val password = passwordInput.text?.toString().orEmpty()
        if (email.isEmpty() || password.isEmpty()) {
            Toast.makeText(this, "이메일과 비밀번호를 입력해 주세요", Toast.LENGTH_SHORT).show()
            return
        }
        emailLoginInProgress = true

        lifecycleScope.launch {
            val result = AuthRepository.emailLogin(email, password)
            emailLoginInProgress = false
            when (result) {
                is AuthRepository.AuthResult.Success -> goToHome()
                is AuthRepository.AuthResult.ApiError -> when (result.code) {
                    "INVALID_LOGIN" -> Toast.makeText(this@LoginActivity, "이메일 또는 비밀번호가 맞지 않아요", Toast.LENGTH_SHORT).show()
                    "LOGIN_LOCKED" -> {
                        val minutes = ((result.retryAfterSeconds ?: 0) / 60).coerceAtLeast(1)
                        Toast.makeText(
                            this@LoginActivity,
                            "로그인 시도가 너무 많아요. ${minutes}분 뒤에 다시 시도하거나 비밀번호를 재설정해 주세요.",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                    else -> Toast.makeText(this@LoginActivity, result.message ?: "로그인에 실패했습니다", Toast.LENGTH_SHORT).show()
                }
                is AuthRepository.AuthResult.NetworkError -> Toast.makeText(
                    this@LoginActivity, "네트워크 연결을 확인해 주세요", Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    // 카카오/구글/네이버 공통 결과 처리.
    private fun handleSocialLoginResult(result: AuthRepository.AuthResult<AuthRepository.SocialLoginOutcome>, provider: String) {
        socialLoginInProgress = false
        when (result) {
            is AuthRepository.AuthResult.Success -> when (val outcome = result.data) {
                is AuthRepository.SocialLoginOutcome.LoggedIn -> goToHome()
                is AuthRepository.SocialLoginOutcome.NeedsSignup -> goToSocialSignup(outcome.info, provider)
            }
            is AuthRepository.AuthResult.ApiError -> if (result.code == "EMAIL_ALREADY_REGISTERED") {
                Toast.makeText(this, AuthRepository.existingLoginMethodsMessage(result.existingLoginMethods), Toast.LENGTH_LONG).show()
            } else {
                Toast.makeText(this, result.message ?: "로그인에 실패했습니다", Toast.LENGTH_SHORT).show()
            }
            is AuthRepository.AuthResult.NetworkError -> Toast.makeText(
                this, "네트워크 연결을 확인해 주세요", Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun goToHome() {
        startActivity(Intent(this, HomeActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
    }

    private fun goToSocialSignup(info: AuthRepository.SignupRequired, provider: String) {
        startActivity(Intent(this, SocialSignupActivity::class.java).apply {
            putExtra(SocialSignupActivity.EXTRA_SOCIAL_SIGNUP_TOKEN, info.socialSignupToken)
            putExtra(SocialSignupActivity.EXTRA_EXPIRES_IN, info.expiresIn)
            putExtra(SocialSignupActivity.EXTRA_PROVIDER, provider)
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
