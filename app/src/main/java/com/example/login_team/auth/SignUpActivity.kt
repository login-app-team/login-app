package com.example.login_team.auth

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.CountDownTimer
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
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
import com.example.login_team.common.nicknameLength
import kotlinx.coroutines.launch
import java.util.Calendar

class SignUpActivity : AppCompatActivity() {

    // 화면 아무 데나(EditText 바깥) 누르면 키보드가 내려가게.
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        KeyboardUtils.dismissIfTouchedOutside(this, ev)
        return super.dispatchTouchEvent(ev)
    }

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0

    // 단계별 공개: 1=이름, 2=+이메일, 3=+인증번호, 4=+비밀번호, 5=+성별, 6=+태어난 연도
    private var revealStep = 1

    private var nameValue = ""
    private var emailValue = ""
    private var codeValue = ""
    private var password1Value = ""
    private var password2Value = ""
    private var emailSent = false
    private var emailVerified = false
    private var selectedGender: String? = null
    private var selectedYear: String? = null
    private var activePicker: View? = null

    // 이메일 인증 완료 시 서버가 주는 토큰. /api/auth/email/signup에 그대로 실어 보낸다(FRONT_EMAIL_LOGIN.md).
    private var verificationToken: String = ""
    private var sendCodeInProgress = false
    private var verifyCodeInProgress = false
    private var isSubmitting = false

    // 재전송 대기(resendAfter)·인증번호 만료(expiresIn) 카운트다운 (피그마: 인증번호 입력칸 안에 mm:ss 표시)
    private var resendCountdownTimer: CountDownTimer? = null
    private var codeExpiryTimer: CountDownTimer? = null
    private lateinit var codeTimerText: TextView

    private lateinit var contentCol: LinearLayout
    private lateinit var emailSectionCol: LinearLayout

    private lateinit var nameInput: EditText
    private lateinit var emailInput: EditText
    private lateinit var sendCodeButton: TextView
    private lateinit var codeInput: EditText
    private lateinit var verifyCodeButton: TextView
    private lateinit var password1Input: EditText
    private lateinit var password2Input: EditText
    private lateinit var genderText: TextView
    private lateinit var yearText: TextView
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

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val picker = activePicker
                if (picker != null) {
                    root.removeView(picker)
                    activePicker = null
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        })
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
            setPadding(sdp(18), statusBarInset + sdp(16), sdp(16), 0)
        }

        contentCol.addView(topBar(), lp(wrapContent, wrapContent))
        contentCol.addView(headline(), lp(wrapContent, wrapContent).apply { topMargin = sdp(20) })
        contentCol.addView(nameField(), lp(matchParent, wrapContent).apply { topMargin = sdp(65) })

        // 뒤로가기/회전 등으로 다시 그릴 때 현재까지 공개된 단계만큼 순서대로 복원
        if (revealStep >= 2) appendEmailSection()
        if (revealStep >= 3) appendCodeRow()
        if (revealStep >= 4) appendPasswordSection()
        if (revealStep >= 5) appendGenderSection()
        if (revealStep >= 6) appendYearSection()

        scroll.addView(contentCol, ViewGroup.LayoutParams(matchParent, wrapContent))
        root.addView(scroll, FrameLayout.LayoutParams(matchParent, matchParent))

        root.addView(
            nextButtonView(),
            FrameLayout.LayoutParams(matchParent, sdp(46), Gravity.BOTTOM).apply {
                leftMargin = sdp(18)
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

    // ─── 헤드라인 ───
    private fun headline(): TextView {
        return TextView(this).apply {
            text = "가입을 위한\n정보를 입력해주세요"
            setTextColor(Color.parseColor("#E7E7E7"))
            textSize = ssp(24)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            includeFontPadding = false
        }
    }

    // ─── 필드 라벨 ───
    private fun fieldLabel(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            setTextColor(Color.parseColor("#E7E7E7"))
            textSize = ssp(14)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
        }
    }

    private fun boxBackground(): GradientDrawable = GradientDrawable().apply {
        setColor(Color.parseColor("#3B3B3E"))
        cornerRadius = sdp(12).toFloat()
    }

    private fun styledEditText(hint: String, initialText: String, inputType: Int = InputType.TYPE_CLASS_TEXT): EditText {
        return EditText(this).apply {
            this.hint = hint
            setHintTextColor(Color.parseColor("#CFCFD0"))
            setTextColor(Color.parseColor("#E7E7E7"))
            textSize = ssp(14)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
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
            background = boxBackground()
            setPadding(sdp(14), sdp(16), sdp(14), sdp(16))
            addView(input, FrameLayout.LayoutParams(matchParent, wrapContent))
        }
    }

    private fun inlineButton(initialText: String): TextView {
        return TextView(this).apply {
            text = initialText
            textSize = ssp(13)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = sdp(12).toFloat() }
            setPadding(sdp(12), 0, sdp(12), 0)
        }
    }

    private fun styleButton(button: TextView, enabled: Boolean) {
        (button.background as GradientDrawable).setColor(
            Color.parseColor(if (enabled) "#DAFF9E" else "#58585D")
        )
        button.setTextColor(Color.parseColor(if (enabled) "#212121" else "#CFCFD0"))
        button.isEnabled = enabled
    }

    // ─── 안내/에러 문구 (피그마: 아이콘 + 문구, 필드 아래 오른쪽 정렬) ───
    private fun errorHint(message: String, colorHex: String = "#878789"): TextView {
        return TextView(this).apply {
            text = message
            setTextColor(Color.parseColor(colorHex))
            textSize = ssp(12)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER_VERTICAL
            setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_error, 0, 0, 0)
            compoundDrawablePadding = sdp(4)
            compoundDrawableTintList = android.content.res.ColorStateList.valueOf(Color.parseColor(colorHex))
        }
    }

    private fun isPasswordValid(password: String): Boolean {
        // isLetter()는 한글도 통과시켜 서버 규칙(영문+숫자)과 어긋나므로 영문만 허용한다.
        return password.length >= 8 &&
            password.any { it in 'A'..'Z' || it in 'a'..'z' } &&
            password.any { it.isDigit() }
    }

    // ─── 이름 ───
    private lateinit var nameErrorHint: TextView

    private fun nameField(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(fieldLabel("이름"), lp(matchParent, wrapContent))
            nameInput = styledEditText("이름을 입력해 주세요", nameValue)
            nameInput.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    nameValue = s?.toString() ?: ""
                    nameErrorHint.visibility = if (nameValue.nicknameLength() > 6) View.VISIBLE else View.GONE
                    if (revealStep == 1 && nameValue.trim().length >= 2) {
                        revealStep = 2
                        appendEmailSection()
                    } else {
                        refreshNextButtonState()
                    }
                }
            })
            addView(inputBox(nameInput), lp(matchParent, wrapContent).apply { topMargin = sdp(12) })

            nameErrorHint = errorHint("6글자 이내로 입력해 주세요.").apply { visibility = View.GONE }
            addView(nameErrorHint, lp(wrapContent, wrapContent).apply {
                gravity = Gravity.END
                topMargin = sdp(8)
            })
        }
    }

    // ─── 이메일 (+ 인증) ───
    private fun appendEmailSection() {
        emailSectionCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(fieldLabel("이메일"), lp(matchParent, wrapContent))

            val emailRow = LinearLayout(this@SignUpActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            emailInput = styledEditText("이메일", emailValue, InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
            emailRow.addView(inputBox(emailInput), LinearLayout.LayoutParams(0, wrapContent, 1f))

            sendCodeButton = inlineButton("인증번호 전송").apply {
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    if (isEnabled && !sendCodeInProgress) onSendCodeClicked(this)
                }
            }
            emailRow.addView(sendCodeButton, LinearLayout.LayoutParams(wrapContent, sdp(48)).apply { leftMargin = sdp(8) })
            addView(emailRow, lp(matchParent, wrapContent).apply { topMargin = sdp(12) })

            emailInput.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    emailValue = s?.toString() ?: ""
                    styleButton(sendCodeButton, enabled = !emailSent && emailValue.isNotBlank())
                    refreshNextButtonState()
                }
            })
            styleButton(sendCodeButton, enabled = !emailSent && emailValue.isNotBlank())
        }
        contentCol.addView(emailSectionCol, lp(matchParent, wrapContent).apply { topMargin = sdp(24) })
    }

    // 인증번호 칸 오른쪽에 남은 시간(mm:ss)을 같이 보여준다(피그마: 인증번호 재전송 화면).
    private fun codeInputBox(input: EditText, timer: TextView): FrameLayout {
        return FrameLayout(this).apply {
            background = boxBackground()
            setPadding(sdp(14), sdp(16), sdp(14), sdp(16))
            addView(LinearLayout(this@SignUpActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                addView(input, LinearLayout.LayoutParams(0, wrapContent, 1f))
                addView(timer, LinearLayout.LayoutParams(wrapContent, wrapContent))
            }, FrameLayout.LayoutParams(matchParent, wrapContent))
        }
    }

    private fun appendCodeRow() {
        val codeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        codeInput = styledEditText("인증번호", codeValue, InputType.TYPE_CLASS_NUMBER)
        codeTimerText = TextView(this).apply {
            text = ""
            setTextColor(Color.parseColor("#DAFF9E"))
            textSize = ssp(13)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
        }
        codeRow.addView(codeInputBox(codeInput, codeTimerText), LinearLayout.LayoutParams(0, wrapContent, 1f))

        verifyCodeButton = inlineButton(if (emailVerified) "인증완료" else "인증하기").apply {
            isClickable = true
            isFocusable = true
            setOnClickListener {
                if (isEnabled && !emailVerified && !verifyCodeInProgress) onVerifyCodeClicked(this)
            }
        }
        codeRow.addView(verifyCodeButton, LinearLayout.LayoutParams(wrapContent, sdp(48)).apply { leftMargin = sdp(8) })
        emailSectionCol.addView(codeRow, lp(matchParent, wrapContent).apply { topMargin = sdp(8) })

        codeInput.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                codeValue = s?.toString() ?: ""
                styleButton(verifyCodeButton, enabled = !emailVerified && codeValue.isNotBlank())
                refreshNextButtonState()
            }
        })
        styleButton(verifyCodeButton, enabled = !emailVerified && codeValue.isNotBlank())
    }

    // ─── 이메일 인증번호 발송/확인 (FRONT_EMAIL_LOGIN.md 3-1) ───
    private fun onSendCodeClicked(button: TextView) {
        sendCodeInProgress = true
        styleButton(button, enabled = false)
        lifecycleScope.launch {
            val result = AuthRepository.emailSignupSendCode(emailValue)
            sendCodeInProgress = false
            when (result) {
                is AuthRepository.AuthResult.Success -> {
                    val firstSend = !emailSent
                    emailSent = true
                    button.text = "인증번호 재전송"
                    codeValue = ""
                    if (firstSend) {
                        revealStep = 3
                        appendCodeRow()
                    } else {
                        codeInput.setText("")
                    }
                    startResendCooldown(button, result.data.resendAfter)
                    startCodeExpiryTimer(result.data.expiresIn)
                }
                is AuthRepository.AuthResult.ApiError -> {
                    styleButton(button, enabled = !emailSent)
                    val message = when (result.code) {
                        "INVALID_EMAIL" -> "이메일 형식을 확인해 주세요"
                        "OTP_RESEND_LIMITED" -> "인증번호는 60초 뒤에 다시 보낼 수 있어요"
                        "MAIL_DELIVERY_FAILED" -> "인증 메일 발송에 실패했어요. 잠시 후 다시 시도해 주세요"
                        "MAIL_NOT_CONFIGURED" ->
                            "이메일 가입은 준비 중이에요. 카카오·구글·네이버로 로그인해 주세요"
                        else -> result.message ?: "인증번호 발송에 실패했어요"
                    }
                    Toast.makeText(this@SignUpActivity, message, Toast.LENGTH_SHORT).show()
                }
                is AuthRepository.AuthResult.NetworkError -> {
                    styleButton(button, enabled = !emailSent)
                    Toast.makeText(this@SignUpActivity, "네트워크 연결을 확인해 주세요", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    // 재전송 버튼은 resendAfter(기본 60초) 동안 비활성화했다가 다시 눌러 새 인증번호를 받을 수 있게 한다.
    private fun startResendCooldown(button: TextView, seconds: Int) {
        resendCountdownTimer?.cancel()
        resendCountdownTimer = object : CountDownTimer(seconds * 1000L, 1000L) {
            override fun onTick(millisUntilFinished: Long) {}
            override fun onFinish() {
                styleButton(button, enabled = true)
            }
        }.start()
    }

    // 인증번호 입력칸 오른쪽에 남은 유효시간(expiresIn, 기본 600초)을 mm:ss로 보여준다.
    private fun startCodeExpiryTimer(seconds: Int) {
        codeExpiryTimer?.cancel()
        if (!::codeTimerText.isInitialized) return
        codeTimerText.setTextColor(Color.parseColor("#DAFF9E"))
        codeExpiryTimer = object : CountDownTimer(seconds * 1000L, 1000L) {
            override fun onTick(millisUntilFinished: Long) {
                val remaining = (millisUntilFinished / 1000).toInt()
                codeTimerText.text = "%02d:%02d".format(remaining / 60, remaining % 60)
            }
            override fun onFinish() {
                codeTimerText.text = "00:00"
                codeTimerText.setTextColor(Color.parseColor("#FF7C73"))
            }
        }.start()
    }

    private fun onVerifyCodeClicked(button: TextView) {
        verifyCodeInProgress = true
        lifecycleScope.launch {
            val result = AuthRepository.emailSignupVerifyCode(emailValue, codeValue)
            verifyCodeInProgress = false
            when (result) {
                is AuthRepository.AuthResult.Success -> {
                    verificationToken = result.data.verificationToken
                    emailVerified = true
                    button.text = "인증완료"
                    styleButton(button, enabled = false)
                    codeExpiryTimer?.cancel()
                    codeTimerText.text = ""
                    revealStep = 4
                    appendPasswordSection()
                }
                is AuthRepository.AuthResult.ApiError -> {
                    val message = when (result.code) {
                        "INVALID_OR_EXPIRED_CODE" -> "인증번호가 틀렸거나 만료됐어요"
                        "EMAIL_ALREADY_REGISTERED" -> AuthRepository.existingLoginMethodsMessage(result.existingLoginMethods)
                        else -> result.message ?: "인증번호 확인에 실패했어요"
                    }
                    Toast.makeText(this@SignUpActivity, message, Toast.LENGTH_SHORT).show()
                }
                is AuthRepository.AuthResult.NetworkError ->
                    Toast.makeText(this@SignUpActivity, "네트워크 연결을 확인해 주세요", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ─── 비밀번호 ───
    private lateinit var passwordRuleHint: TextView
    private lateinit var passwordMismatchHint: TextView

    private fun appendPasswordSection() {
        val section = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(fieldLabel("비밀번호"), lp(matchParent, wrapContent))

            password1Input = styledEditText(
                "비밀번호를 입력해 주세요", password1Value,
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            )
            password1Input.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    password1Value = s?.toString() ?: ""
                    refreshPasswordHints()
                    advanceFromPasswordIfReady()
                }
            })
            addView(inputBox(password1Input), lp(matchParent, wrapContent).apply { topMargin = sdp(12) })

            password2Input = styledEditText(
                "비밀번호를 한번 더 입력해 주세요", password2Value,
                InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            )
            password2Input.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    password2Value = s?.toString() ?: ""
                    refreshPasswordHints()
                    advanceFromPasswordIfReady()
                }
            })
            addView(inputBox(password2Input), lp(matchParent, wrapContent).apply { topMargin = sdp(8) })

            passwordRuleHint = errorHint("영문과 숫자를 모두 포함해 8자 이상 입력해 주세요.").apply { visibility = View.GONE }
            addView(passwordRuleHint, lp(wrapContent, wrapContent).apply {
                gravity = Gravity.END
                topMargin = sdp(8)
            })

            passwordMismatchHint = errorHint("비밀번호가 일치 하지 않습니다", "#FF7C73").apply { visibility = View.GONE }
            addView(passwordMismatchHint, lp(wrapContent, wrapContent).apply {
                gravity = Gravity.END
                topMargin = sdp(4)
            })
        }
        contentCol.addView(section, lp(matchParent, wrapContent).apply { topMargin = sdp(24) })
        refreshPasswordHints()
    }

    // 둘 다 비어있지 않을 때만 안내: 입력 중(한쪽이 아직 빈칸)엔 보여줄 필요 없는 조건이라
    // 매 글자마다 깜빡이지 않는다.
    private fun refreshPasswordHints() {
        if (!::passwordRuleHint.isInitialized) return
        passwordRuleHint.visibility =
            if (password1Value.isNotEmpty() && !isPasswordValid(password1Value)) View.VISIBLE else View.GONE
        passwordMismatchHint.visibility =
            if (password1Value.isNotEmpty() && password2Value.isNotEmpty() && password1Value != password2Value) View.VISIBLE else View.GONE
    }

    private fun advanceFromPasswordIfReady() {
        if (revealStep == 4 && password1Value.isNotBlank() && password2Value.isNotBlank()) {
            revealStep = 5
            appendGenderSection()
        } else {
            refreshNextButtonState()
        }
    }

    // ─── 성별 ───
    private fun genderLabel(code: String?): String? = when (code) {
        "FEMALE" -> "여성"
        "MALE" -> "남성"
        else -> null
    }

    private fun appendGenderSection() {
        val section = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(fieldLabel("성별"), lp(matchParent, wrapContent))

            genderText = TextView(this@SignUpActivity).apply {
                text = genderLabel(selectedGender) ?: "성별을 선택해 주세요"
                setTextColor(Color.parseColor(if (selectedGender != null) "#E7E7E7" else "#B7B7B8"))
                textSize = ssp(14)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
            }
            addView(LinearLayout(this@SignUpActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = boxBackground()
                setPadding(sdp(14), sdp(16), sdp(14), sdp(16))
                isClickable = true
                isFocusable = true
                addView(genderText, LinearLayout.LayoutParams(0, wrapContent, 1f))
                addView(ImageView(this@SignUpActivity).apply {
                    setImageResource(R.drawable.ic_arrow_forward)
                    setColorFilter(Color.parseColor("#CFCFD0"))
                }, LinearLayout.LayoutParams(sdp(18), sdp(18)))
                setOnClickListener { showGenderPicker() }
            }, lp(matchParent, wrapContent).apply { topMargin = sdp(12) })
        }
        contentCol.addView(section, lp(matchParent, wrapContent).apply { topMargin = sdp(24) })
    }

    private fun showGenderPicker() {
        showListPicker(listOf("여성", "남성")) { picked ->
            // 서버는 성별로 MALE/FEMALE/OTHER/UNSPECIFIED만 받는다 — "F"/"M"처럼 줄여 보내면 INVALID_GENDER.
            selectedGender = if (picked == "여성") "FEMALE" else "MALE"
            genderText.text = picked
            genderText.setTextColor(Color.parseColor("#E7E7E7"))
            if (revealStep == 5) {
                revealStep = 6
                appendYearSection()
            } else {
                refreshNextButtonState()
            }
        }
    }

    // ─── 태어난 연도 ───
    private fun appendYearSection() {
        val section = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(fieldLabel("태어난 연도"), lp(matchParent, wrapContent))

            yearText = TextView(this@SignUpActivity).apply {
                text = selectedYear ?: "태어난 연도를 선택해 주세요"
                setTextColor(Color.parseColor(if (selectedYear != null) "#E7E7E7" else "#CFCFD0"))
                textSize = ssp(14)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
            }
            addView(LinearLayout(this@SignUpActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = boxBackground()
                setPadding(sdp(14), sdp(16), sdp(14), sdp(16))
                isClickable = true
                isFocusable = true
                addView(yearText, LinearLayout.LayoutParams(0, wrapContent, 1f))
                addView(ImageView(this@SignUpActivity).apply {
                    setImageResource(R.drawable.ic_arrow_down)
                    setColorFilter(Color.parseColor("#CFCFD0"))
                }, LinearLayout.LayoutParams(sdp(14), sdp(14)))
                setOnClickListener { showYearPicker() }
            }, lp(matchParent, wrapContent).apply { topMargin = sdp(12) })
        }
        contentCol.addView(section, lp(matchParent, wrapContent).apply { topMargin = sdp(24) })
    }

    private fun showYearPicker() {
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val years = (currentYear downTo currentYear - 100).map { it.toString() }
        showListPicker(years) {
            selectedYear = it
            yearText.text = it
            yearText.setTextColor(Color.parseColor("#E7E7E7"))
            refreshNextButtonState()
        }
    }

    // ─── 공용 리스트 선택 팝업 ───
    private fun showListPicker(items: List<String>, onPick: (String) -> Unit) {
        val scrim = FrameLayout(this).apply {
            setBackgroundColor(Color.argb(150, 0, 0, 0))
            isClickable = true
            setOnClickListener {
                root.removeView(this)
                activePicker = null
            }
        }

        val listCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        items.forEach { item ->
            listCol.addView(TextView(this@SignUpActivity).apply {
                text = item
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = ssp(15)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                gravity = Gravity.CENTER
                setPadding(0, sdp(14), 0, sdp(14))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    onPick(item)
                    root.removeView(scrim)
                    activePicker = null
                }
            }, LinearLayout.LayoutParams(matchParent, wrapContent))
        }

        val scroller = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(listCol, ViewGroup.LayoutParams(matchParent, wrapContent))
        }

        val maxVisibleRows = 6
        val scrollerHeight = if (items.size <= maxVisibleRows) wrapContent else sdp(46) * maxVisibleRows

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = sdp(16).toFloat()
            }
            setPadding(sdp(8), sdp(8), sdp(8), sdp(8))
            addView(scroller, LinearLayout.LayoutParams(matchParent, scrollerHeight))
        }

        scrim.addView(card, FrameLayout.LayoutParams(sdp(280), wrapContent, Gravity.CENTER))
        root.addView(scrim, FrameLayout.LayoutParams(matchParent, matchParent))
        activePicker = scrim
    }

    // ─── 다음 버튼 ───
    private fun nextButtonView(): TextView {
        nextButton = TextView(this).apply {
            text = "다음"
            textSize = ssp(14)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER
            background = GradientDrawable().apply { cornerRadius = sdp(12).toFloat() }
            setOnClickListener {
                if (isFormValid() && !isSubmitting) onSubmitClicked()
            }
        }
        return nextButton
    }

    // ─── 가입 완료 (FRONT_EMAIL_LOGIN.md 3-1) ───
    // "이름" 필드는 이 앱에서 nickname(닉네임)으로 쓰는 값이다(SocialSignupActivity와 동일한 관례).
    private fun onSubmitClicked() {
        isSubmitting = true
        nextButton.alpha = 0.5f
        lifecycleScope.launch {
            val result = AuthRepository.emailSignup(
                verificationToken = verificationToken,
                password = password1Value,
                passwordConfirm = password2Value,
                nickname = nameValue,
                birthDate = selectedYear?.let { "$it-01-01" },
                gender = selectedGender
            )
            isSubmitting = false
            nextButton.alpha = 1f
            when (result) {
                is AuthRepository.AuthResult.Success -> goToOnboardingAfterSignup()
                is AuthRepository.AuthResult.ApiError -> {
                    val message = when (result.code) {
                        "NICKNAME_UNAVAILABLE" -> "이미 사용 중인 이름입니다"
                        "INVALID_NICKNAME" -> "사용할 수 없는 이름입니다"
                        "INVALID_PASSWORD" -> "비밀번호는 영문과 숫자를 포함해 8자 이상이어야 해요"
                        "PASSWORD_MISMATCH" -> "비밀번호가 서로 달라요"
                        "EMAIL_VERIFICATION_REQUIRED" -> "인증이 만료됐어요. 이메일 인증부터 다시 해주세요"
                        "EMAIL_ALREADY_REGISTERED" -> AuthRepository.existingLoginMethodsMessage(result.existingLoginMethods)
                        else -> result.message ?: "가입에 실패했습니다. 잠시 후 다시 시도해 주세요"
                    }
                    Toast.makeText(this@SignUpActivity, message, Toast.LENGTH_SHORT).show()
                }
                is AuthRepository.AuthResult.NetworkError ->
                    Toast.makeText(this@SignUpActivity, "네트워크 연결을 확인해 주세요", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 방금 가입한 계정은 온보딩을 완료하지 않은 게 확실하므로 바로 온보딩 첫 화면으로 보낸다
    // (SocialSignupActivity.goToOnboarding()과 동일한 패턴).
    private fun goToOnboardingAfterSignup() {
        startActivity(Intent(this, ContentPreferenceActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        })
    }

    private fun isFormValid(): Boolean {
        return nameValue.isNotBlank() &&
            nameValue.nicknameLength() <= 6 &&
            emailVerified &&
            isPasswordValid(password1Value) &&
            password1Value == password2Value &&
            selectedGender != null &&
            selectedYear != null
    }

    private fun refreshNextButtonState() {
        val valid = isFormValid()
        (nextButton.background as GradientDrawable).setColor(
            Color.parseColor(if (valid) "#DAFF9E" else "#58585D")
        )
        nextButton.setTextColor(Color.parseColor(if (valid) "#212121" else "#CFCFD0"))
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

    override fun onDestroy() {
        super.onDestroy()
        resendCountdownTimer?.cancel()
        codeExpiryTimer?.cancel()
    }

    private val matchParent = ViewGroup.LayoutParams.MATCH_PARENT
    private val wrapContent = ViewGroup.LayoutParams.WRAP_CONTENT
}
