package com.example.login_team.auth

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.ViewGroup
import android.view.Window
import android.widget.EditText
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
import com.example.login_team.R
import com.example.login_team.common.AuthRepository
import com.example.login_team.common.KeyboardUtils
import com.example.login_team.common.expandTouchArea
import kotlinx.coroutines.launch

// 피그마 node 2611:9412 (LogIn_Design "비밀번호 재설정"): ForgotPasswordActivity에서 이메일 인증을
// 마친 뒤 받은 verificationToken으로 새 비밀번호를 설정한다.
class ResetPasswordActivity : AppCompatActivity() {

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        KeyboardUtils.dismissIfTouchedOutside(this, ev)
        return super.dispatchTouchEvent(ev)
    }

    companion object {
        const val EXTRA_VERIFICATION_TOKEN = "verificationToken"
    }

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0

    private val verificationToken: String by lazy { intent.getStringExtra(EXTRA_VERIFICATION_TOKEN).orEmpty() }
    private var password1Value = ""
    private var password2Value = ""
    private var isSubmitting = false

    private lateinit var password1Input: EditText
    private lateinit var password2Input: EditText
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

        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, 0, 0, navigationBarInset + sdp(78))
        }
        val contentCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(sdp(16), statusBarInset + sdp(34), sdp(16), 0)
        }

        contentCol.addView(topBar(), lp(wrapContent, wrapContent))
        contentCol.addView(headline(), lp(matchParent, wrapContent).apply { topMargin = sdp(28) })
        contentCol.addView(passwordLabel(), lp(matchParent, wrapContent).apply { topMargin = sdp(48) })

        password1Input = styledEditText("새 비밀번호를 입력해 주세요", password1Value)
        contentCol.addView(inputBox(password1Input), lp(matchParent, wrapContent).apply { topMargin = sdp(12) })
        password1Input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                password1Value = s?.toString() ?: ""
                refreshNextButtonState()
            }
        })

        password2Input = styledEditText("새 비밀번호를 한번 더 입력해 주세요", password2Value)
        contentCol.addView(inputBox(password2Input), lp(matchParent, wrapContent).apply { topMargin = sdp(8) })
        password2Input.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                password2Value = s?.toString() ?: ""
                refreshNextButtonState()
            }
        })

        scroll.addView(contentCol, ViewGroup.LayoutParams(matchParent, wrapContent))
        root.addView(scroll, FrameLayout.LayoutParams(matchParent, matchParent))

        root.addView(
            nextButtonView(),
            FrameLayout.LayoutParams(matchParent, sdp(46), Gravity.BOTTOM).apply {
                leftMargin = sdp(16)
                rightMargin = sdp(16)
                bottomMargin = navigationBarInset + sdp(16)
            }
        )
        refreshNextButtonState()
    }

    private fun topBar(): ImageView {
        return ImageView(this).apply {
            setImageResource(R.drawable.ic_back)
            isClickable = true
            isFocusable = true
            setOnClickListener { onBackPressedDispatcher.onBackPressed() }
            expandTouchArea()
        }
    }

    private fun headline(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(TextView(this@ResetPasswordActivity).apply {
                text = "비밀번호 재설정"
                setTextColor(Color.parseColor("#FEFEFE"))
                textSize = ssp(24)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                includeFontPadding = false
            }, lp(matchParent, wrapContent))
            addView(TextView(this@ResetPasswordActivity).apply {
                text = "새로운 비밀번호를 입력하고 변경을 완료해 주세요"
                setTextColor(Color.parseColor("#9F9FA1"))
                textSize = ssp(14)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
            }, lp(matchParent, wrapContent).apply { topMargin = sdp(12) })
        }
    }

    private fun passwordLabel(): TextView {
        return TextView(this).apply {
            text = "비밀번호"
            setTextColor(Color.parseColor("#FEFEFE"))
            textSize = ssp(16)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
        }
    }

    private fun styledEditText(hint: String, initialText: String): EditText {
        return EditText(this).apply {
            this.hint = hint
            setHintTextColor(Color.parseColor("#B7B7B8"))
            setTextColor(Color.parseColor("#E7E7E7"))
            textSize = ssp(12)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            background = null
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setPadding(0, 0, 0, 0)
            maxLines = 1
            if (initialText.isNotEmpty()) {
                setText(initialText)
                setSelection(initialText.length)
            }
        }
    }

    private fun inputBox(input: EditText): FrameLayout {
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = sdp(12).toFloat()
            }
            setPadding(sdp(14), sdp(16), sdp(14), sdp(16))
            addView(input, FrameLayout.LayoutParams(matchParent, wrapContent))
        }
    }

    private fun nextButtonView(): TextView {
        nextButton = TextView(this).apply {
            text = "다음"
            textSize = ssp(18)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = sdp(12).toFloat() }
            setOnClickListener { if (isFormValid() && !isSubmitting) onSubmitClicked() }
        }
        return nextButton
    }

    private fun isPasswordValid(password: String): Boolean {
        return password.length >= 8 &&
            password.any { it in 'A'..'Z' || it in 'a'..'z' } &&
            password.any { it.isDigit() }
    }

    private fun isFormValid(): Boolean =
        isPasswordValid(password1Value) && password1Value == password2Value

    private fun refreshNextButtonState() {
        val valid = isFormValid()
        (nextButton.background as GradientDrawable).setColor(
            Color.parseColor(if (valid) "#DAFF9E" else "#58585D")
        )
        nextButton.setTextColor(Color.parseColor(if (valid) "#212121" else "#CFCFD0"))
    }

    // ─── 비밀번호 재설정 완료 ───
    private fun onSubmitClicked() {
        isSubmitting = true
        nextButton.alpha = 0.5f
        lifecycleScope.launch {
            val result = AuthRepository.emailPasswordReset(
                verificationToken = verificationToken,
                password = password1Value,
                passwordConfirm = password2Value
            )
            isSubmitting = false
            nextButton.alpha = 1f
            when (result) {
                is AuthRepository.AuthResult.Success -> {
                    Toast.makeText(this@ResetPasswordActivity, "비밀번호가 변경됐어요. 다시 로그인해 주세요", Toast.LENGTH_LONG).show()
                    goToLogin()
                }
                is AuthRepository.AuthResult.ApiError -> {
                    val message = when (result.code) {
                        "INVALID_PASSWORD" -> "비밀번호는 영문과 숫자를 포함해 8자 이상이어야 해요"
                        "PASSWORD_MISMATCH" -> "비밀번호가 서로 달라요"
                        "INVALID_OR_EXPIRED_TOKEN" -> "인증이 만료됐어요. 이메일 인증부터 다시 해주세요"
                        else -> result.message ?: "비밀번호 변경에 실패했습니다. 잠시 후 다시 시도해 주세요"
                    }
                    Toast.makeText(this@ResetPasswordActivity, message, Toast.LENGTH_SHORT).show()
                }
                is AuthRepository.AuthResult.NetworkError ->
                    Toast.makeText(this@ResetPasswordActivity, "네트워크 연결을 확인해 주세요", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun goToLogin() {
        startActivity(Intent(this, LoginActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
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
