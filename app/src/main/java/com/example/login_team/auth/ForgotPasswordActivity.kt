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

// 피그마 node 2611:9188 → 2611:9246 → 2611:9296 (LogIn_Design "비밀번호 찾기"): 이메일 입력 →
// 인증번호 전송 → 인증 완료까지를 한 화면 안에서 단계적으로 공개한다
// (SignUpActivity의 이메일 인증 섹션과 동일한 패턴). 인증 완료 후 "다음"을 누르면 새 비밀번호를
// 입력하는 ResetPasswordActivity(node 2611:9412)로 이동한다.
class ForgotPasswordActivity : AppCompatActivity() {

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        KeyboardUtils.dismissIfTouchedOutside(this, ev)
        return super.dispatchTouchEvent(ev)
    }

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0

    private var emailValue = ""
    private var codeValue = ""
    private var emailSent = false
    private var emailVerified = false
    private var verificationToken = ""
    private var sendCodeInProgress = false
    private var verifyCodeInProgress = false
    private var codeRowAdded = false

    private lateinit var contentCol: LinearLayout
    private lateinit var emailInput: EditText
    private lateinit var sendCodeButton: TextView
    private lateinit var codeInput: EditText
    private lateinit var verifyCodeButton: TextView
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
        contentCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(sdp(16), statusBarInset + sdp(34), sdp(16), 0)
        }

        contentCol.addView(topBar(), lp(wrapContent, wrapContent))
        contentCol.addView(headline(), lp(matchParent, wrapContent).apply { topMargin = sdp(28) })
        contentCol.addView(emailLabel(), lp(matchParent, wrapContent).apply { topMargin = sdp(48) })
        contentCol.addView(emailRow(), lp(matchParent, wrapContent).apply { topMargin = sdp(12) })

        if (codeRowAdded) appendCodeRow()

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

    // ─── 상단: 뒤로가기 ───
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
            addView(TextView(this@ForgotPasswordActivity).apply {
                text = "비밀번호 찾기"
                setTextColor(Color.parseColor("#FEFEFE"))
                textSize = ssp(24)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                includeFontPadding = false
            }, lp(matchParent, wrapContent))
            addView(TextView(this@ForgotPasswordActivity).apply {
                text = "가입 시 사용한 이메일을 입력하고 인증을 진행해 주세요"
                setTextColor(Color.parseColor("#9F9FA1"))
                textSize = ssp(14)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
            }, lp(matchParent, wrapContent).apply { topMargin = sdp(12) })
        }
    }

    private fun emailLabel(): TextView {
        return TextView(this).apply {
            text = "이메일"
            setTextColor(Color.parseColor("#FEFEFE"))
            textSize = ssp(16)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
        }
    }

    private fun emailRow(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL

            emailInput = styledEditText("이메일을 입력해 주세요", emailValue, InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
            addView(inputBox(emailInput), LinearLayout.LayoutParams(0, wrapContent, 1f))

            // 피그마 node 2611:9188은 빈 상태 버튼 라벨이 "인증하기"지만, 실제 동작은 인증번호
            // 발송이라 node 2611:9246과 동일하게 "인증번호 전송"으로 통일한다.
            sendCodeButton = inlineButton("인증번호 전송").apply {
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    if (isEnabled && !emailSent && !sendCodeInProgress) onSendCodeClicked(this)
                }
            }
            addView(sendCodeButton, LinearLayout.LayoutParams(wrapContent, sdp(46)).apply { leftMargin = sdp(12) })

            emailInput.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    emailValue = s?.toString() ?: ""
                    styleInlineButton(sendCodeButton, enabled = !emailSent && emailValue.isNotBlank())
                }
            })
            styleInlineButton(sendCodeButton, enabled = !emailSent && emailValue.isNotBlank())
        }
    }

    private fun appendCodeRow() {
        val codeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        codeInput = styledEditText("인증번호", codeValue, InputType.TYPE_CLASS_NUMBER)
        codeRow.addView(inputBox(codeInput), LinearLayout.LayoutParams(0, wrapContent, 1f))

        verifyCodeButton = inlineButton(if (emailVerified) "인증완료" else "인증하기").apply {
            isClickable = true
            isFocusable = true
            setOnClickListener {
                if (isEnabled && !emailVerified && !verifyCodeInProgress) onVerifyCodeClicked(this)
            }
        }
        codeRow.addView(verifyCodeButton, LinearLayout.LayoutParams(wrapContent, sdp(46)).apply { leftMargin = sdp(12) })
        contentCol.addView(codeRow, lp(matchParent, wrapContent).apply { topMargin = sdp(8) })

        codeInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                codeValue = s?.toString() ?: ""
                styleInlineButton(verifyCodeButton, enabled = !emailVerified && codeValue.isNotBlank())
            }
        })
        styleInlineButton(verifyCodeButton, enabled = !emailVerified && codeValue.isNotBlank())
    }

    private fun styledEditText(hint: String, initialText: String, inputType: Int = InputType.TYPE_CLASS_TEXT): EditText {
        return EditText(this).apply {
            this.hint = hint
            setHintTextColor(Color.parseColor("#B7B7B8"))
            setTextColor(Color.parseColor("#E7E7E7"))
            textSize = ssp(12)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            background = null
            this.inputType = inputType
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

    private fun inlineButton(initialText: String): TextView {
        return TextView(this).apply {
            text = initialText
            textSize = ssp(12)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = sdp(12).toFloat() }
            setPadding(sdp(16), 0, sdp(16), 0)
        }
    }

    private fun styleInlineButton(button: TextView, enabled: Boolean) {
        (button.background as GradientDrawable).setColor(Color.parseColor(if (enabled) "#DAFF9E" else "#6F6F73"))
        button.setTextColor(Color.parseColor(if (enabled) "#3B3B3E" else "#B7B7B8"))
        button.isEnabled = enabled
    }

    // ─── 비밀번호 재설정용 인증번호 발송/확인 ───
    private fun onSendCodeClicked(button: TextView) {
        sendCodeInProgress = true
        lifecycleScope.launch {
            val result = AuthRepository.emailPasswordSendCode(emailValue)
            sendCodeInProgress = false
            when (result) {
                is AuthRepository.AuthResult.Success -> {
                    emailSent = true
                    styleInlineButton(button, enabled = false)
                    if (!codeRowAdded) {
                        codeRowAdded = true
                        appendCodeRow()
                    }
                }
                is AuthRepository.AuthResult.ApiError -> {
                    val message = when (result.code) {
                        "INVALID_EMAIL" -> "이메일 형식을 확인해 주세요"
                        "OTP_RESEND_LIMITED" -> "인증번호는 60초 뒤에 다시 보낼 수 있어요"
                        "MAIL_DELIVERY_FAILED" -> "인증 메일 발송에 실패했어요. 잠시 후 다시 시도해 주세요"
                        "EMAIL_NOT_FOUND" -> "가입되지 않은 이메일이에요"
                        else -> result.message ?: "인증번호 발송에 실패했어요"
                    }
                    Toast.makeText(this@ForgotPasswordActivity, message, Toast.LENGTH_SHORT).show()
                }
                is AuthRepository.AuthResult.NetworkError ->
                    Toast.makeText(this@ForgotPasswordActivity, "네트워크 연결을 확인해 주세요", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun onVerifyCodeClicked(button: TextView) {
        verifyCodeInProgress = true
        lifecycleScope.launch {
            val result = AuthRepository.emailPasswordVerifyCode(emailValue, codeValue)
            verifyCodeInProgress = false
            when (result) {
                is AuthRepository.AuthResult.Success -> {
                    verificationToken = result.data.verificationToken
                    emailVerified = true
                    button.text = "인증완료"
                    styleInlineButton(button, enabled = false)
                    refreshNextButtonState()
                }
                is AuthRepository.AuthResult.ApiError -> {
                    val message = when (result.code) {
                        "INVALID_OR_EXPIRED_CODE" -> "인증번호가 틀렸거나 만료됐어요"
                        else -> result.message ?: "인증번호 확인에 실패했어요"
                    }
                    Toast.makeText(this@ForgotPasswordActivity, message, Toast.LENGTH_SHORT).show()
                }
                is AuthRepository.AuthResult.NetworkError ->
                    Toast.makeText(this@ForgotPasswordActivity, "네트워크 연결을 확인해 주세요", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ─── 다음 버튼: 인증 완료 후에만 활성화 ───
    private fun nextButtonView(): TextView {
        nextButton = TextView(this).apply {
            text = "다음"
            textSize = ssp(18)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = sdp(12).toFloat() }
            setOnClickListener { if (emailVerified) goToResetPassword() }
        }
        return nextButton
    }

    private fun refreshNextButtonState() {
        (nextButton.background as GradientDrawable).setColor(
            Color.parseColor(if (emailVerified) "#DAFF9E" else "#58585D")
        )
        nextButton.setTextColor(Color.parseColor(if (emailVerified) "#212121" else "#CFCFD0"))
    }

    private fun goToResetPassword() {
        startActivity(Intent(this, ResetPasswordActivity::class.java).apply {
            putExtra(ResetPasswordActivity.EXTRA_VERIFICATION_TOKEN, verificationToken)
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
