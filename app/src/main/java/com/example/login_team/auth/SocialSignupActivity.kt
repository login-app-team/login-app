package com.example.login_team.auth

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.Window
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.example.login_team.common.AuthRepository
import com.example.login_team.common.KeyboardUtils
import com.example.login_team.common.nicknameLength
import kotlinx.coroutines.launch

// 카카오 로그인 결과가 requiresSignup=true일 때 들어오는 이름(서버 필드명은 nickname) 입력 화면
// (KAKAO_LOGIN_SIGNUP_API_SPEC.md 4, 5, 11번). 이 화면에 있는 동안은 로그인이 완료된
// 상태가 아니므로, 뒤로 가기로 홈에 진입하지 않도록 뒤로 가기는 로그인 화면으로 되돌린다.
class SocialSignupActivity : AppCompatActivity() {

    // 화면 아무 데나(EditText 바깥) 누르면 키보드가 내려가게.
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        KeyboardUtils.dismissIfTouchedOutside(this, ev)
        return super.dispatchTouchEvent(ev)
    }

    companion object {
        const val EXTRA_SOCIAL_SIGNUP_TOKEN = "extra_social_signup_token"
        const val EXTRA_EXPIRES_IN = "extra_expires_in"
        const val EXTRA_PROVIDER = "extra_provider"
    }

    private lateinit var root: FrameLayout
    private lateinit var nicknameInput: EditText
    private lateinit var errorText: TextView
    private lateinit var submitButton: TextView
    private var statusBarInset = 0
    private var navigationBarInset = 0
    private var isSubmitting = false

    private var socialSignupToken: String = ""
    // 로그인에 쓴 소셜 제공자(카카오/구글/네이버) — 안내 문구에 그대로 쓴다. 값이 없으면(예상 밖
    // 경로로 들어온 경우) 과거 기본값이던 "카카오"로 둔다.
    private var provider: String = "카카오"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        socialSignupToken = intent.getStringExtra(EXTRA_SOCIAL_SIGNUP_TOKEN).orEmpty()
        provider = intent.getStringExtra(EXTRA_PROVIDER)?.takeIf { it.isNotBlank() } ?: provider
        if (socialSignupToken.isBlank()) {
            // 가입 토큰 없이는 /social/signup을 호출할 수 없다. 카카오 로그인부터 다시 시작한다.
            finish()
            return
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

        root.addView(
            TextView(this).apply {
                text = "이름을 입력해 주세요"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = ssp(20)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            },
            FrameLayout.LayoutParams(wrapContent, wrapContent).apply {
                leftMargin = sdp(24)
                topMargin = sdp(80) + statusBarInset
            }
        )

        root.addView(
            TextView(this).apply {
                text = "${provider} 계정으로 처음 로그인하셨네요.\n릿컷에서 사용할 이름을 정해주세요."
                setTextColor(Color.parseColor("#B7B7B8"))
                textSize = ssp(13)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
            },
            FrameLayout.LayoutParams(sdp(328), wrapContent).apply {
                leftMargin = sdp(24)
                topMargin = sdp(120) + statusBarInset
            }
        )

        nicknameInput = EditText(this).apply {
            hint = "이름 (1~100자)"
            setHintTextColor(Color.parseColor("#B7B7B8"))
            setTextColor(Color.parseColor("#E7E7E7"))
            textSize = ssp(14)
            includeFontPadding = false
            background = null
            maxLines = 1
            inputType = InputType.TYPE_CLASS_TEXT
        }

        root.addView(
            FrameLayout(this).apply {
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#3B3B3E"))
                    cornerRadius = sdp(12).toFloat()
                }
                setPadding(sdp(14), sdp(16), sdp(14), sdp(16))
                addView(nicknameInput, FrameLayout.LayoutParams(matchParent, wrapContent))
            },
            FrameLayout.LayoutParams(sdp(328), wrapContent).apply {
                leftMargin = sdp(24)
                topMargin = sdp(176) + statusBarInset
            }
        )

        errorText = TextView(this).apply {
            setTextColor(Color.parseColor("#FF6B6B"))
            textSize = ssp(12)
            includeFontPadding = false
            text = ""
        }
        root.addView(
            errorText,
            FrameLayout.LayoutParams(sdp(328), wrapContent).apply {
                leftMargin = sdp(24)
                topMargin = sdp(224) + statusBarInset
            }
        )

        submitButton = TextView(this).apply {
            text = "시작하기"
            setTextColor(Color.parseColor("#3B3B3E"))
            textSize = ssp(18)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#DAFF9E"))
                cornerRadius = sdp(12).toFloat()
            }
            setOnClickListener { onSubmit() }
        }
        root.addView(
            submitButton,
            FrameLayout.LayoutParams(sdp(328), sdp(56)).apply {
                leftMargin = sdp(24)
                topMargin = sdp(260) + statusBarInset
            }
        )
    }

    private fun onSubmit() {
        if (isSubmitting) return
        val nickname = nicknameInput.text?.toString()?.trim().orEmpty()
        if (nickname.isEmpty() || nickname.nicknameLength() > 6) {
            errorText.text = "이름은 1~6자로 입력해 주세요"
            return
        }

        errorText.text = ""
        isSubmitting = true
        submitButton.alpha = 0.5f

        lifecycleScope.launch {
            val result = AuthRepository.socialSignup(socialSignupToken, nickname)
            isSubmitting = false
            submitButton.alpha = 1f

            when (result) {
                is AuthRepository.AuthResult.Success -> goToOnboarding()

                is AuthRepository.AuthResult.ApiError -> when (result.code) {
                    "NICKNAME_UNAVAILABLE" -> errorText.text = "이미 사용 중인 이름입니다"
                    "INVALID_NICKNAME" -> errorText.text = "사용할 수 없는 이름입니다"
                    "INVALID_TOKEN", "INVALID_SOCIAL_GRANT" -> {
                        Toast.makeText(
                            this@SocialSignupActivity,
                            "가입 세션이 만료되었습니다. 카카오 로그인을 다시 시도해 주세요.",
                            Toast.LENGTH_LONG
                        ).show()
                        backToLogin()
                    }
                    "ACCOUNT_CONFLICT" -> errorText.text = "가입 처리 중 오류가 발생했습니다. 잠시 후 다시 시도해 주세요"
                    "EMAIL_ALREADY_REGISTERED" ->
                        errorText.text = AuthRepository.existingLoginMethodsMessage(result.existingLoginMethods)
                    else -> errorText.text = "가입에 실패했습니다. 잠시 후 다시 시도해 주세요"
                }

                is AuthRepository.AuthResult.NetworkError ->
                    errorText.text = "네트워크 연결을 확인해 주세요"
            }
        }
    }

    // 방금 가입한 계정은 온보딩을 아직 완료하지 않은 게 확실하므로, HomeActivity를 거쳐
    // 온보딩으로 리다이렉트되길 기다리지 않고(홈 화면이 잠깐 비쳤다 넘어가는 버그) 바로 온보딩
    // 첫 화면으로 보낸다.
    private fun goToOnboarding() {
        val intent = Intent(this, ContentPreferenceActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
    }

    private fun backToLogin() {
        val intent = Intent(this, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        startActivity(intent)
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
