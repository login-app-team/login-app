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
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.login_team.R
import com.example.login_team.onboarding.OnboardingActivity
import java.util.Calendar

class SignUpActivity : AppCompatActivity() {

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

    private lateinit var contentCol: LinearLayout
    private lateinit var emailSectionCol: LinearLayout

    private lateinit var nameInput: EditText
    private lateinit var emailInput: EditText
    private lateinit var sendCodeButton: TextView
    private lateinit var codeInput: EditText
    private lateinit var verifyCodeButton: TextView
    private lateinit var password1Input: EditText
    private lateinit var password2Input: EditText
    private lateinit var femalePill: LinearLayout
    private lateinit var malePill: LinearLayout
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

    // ─── 이름 ───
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
                    if (revealStep == 1 && nameValue.isNotBlank()) {
                        revealStep = 2
                        appendEmailSection()
                    } else {
                        refreshNextButtonState()
                    }
                }
            })
            addView(inputBox(nameInput), lp(matchParent, wrapContent).apply { topMargin = sdp(12) })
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
                    if (isEnabled && !emailSent) {
                        emailSent = true
                        styleButton(this, enabled = false)
                        revealStep = 3
                        appendCodeRow()
                    }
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
                if (isEnabled && !emailVerified) {
                    emailVerified = true
                    text = "인증완료"
                    styleButton(this, enabled = false)
                    revealStep = 4
                    appendPasswordSection()
                }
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

    // ─── 비밀번호 ───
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
                    advanceFromPasswordIfReady()
                }
            })
            addView(inputBox(password2Input), lp(matchParent, wrapContent).apply { topMargin = sdp(8) })
        }
        contentCol.addView(section, lp(matchParent, wrapContent).apply { topMargin = sdp(24) })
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
    private fun genderPill(label: String, iconTint: String): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = sdp(12).toFloat()
            }
            isClickable = true
            isFocusable = true
            addView(ImageView(this@SignUpActivity).apply {
                setImageResource(R.drawable.ic_person)
                setColorFilter(Color.parseColor(iconTint))
            }, LinearLayout.LayoutParams(sdp(20), sdp(22)))
            addView(TextView(this@SignUpActivity).apply {
                text = label
                setTextColor(Color.parseColor("#CFCFD0"))
                textSize = ssp(16)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { leftMargin = sdp(4) })
        }
    }

    private fun appendGenderSection() {
        val section = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(fieldLabel("성별"), lp(matchParent, wrapContent))

            femalePill = genderPill("여성", "#FF7C73")
            malePill = genderPill("남성", "#7EC8E3")
            femalePill.setOnClickListener { selectedGender = "F"; updateGenderSelection() }
            malePill.setOnClickListener { selectedGender = "M"; updateGenderSelection() }

            val row = LinearLayout(this@SignUpActivity).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(femalePill, LinearLayout.LayoutParams(sdp(81), sdp(37)))
            row.addView(malePill, LinearLayout.LayoutParams(sdp(81), sdp(37)).apply { leftMargin = sdp(8) })
            addView(row, lp(wrapContent, wrapContent).apply { topMargin = sdp(12) })

            updateGenderSelection(advance = false)
        }
        contentCol.addView(section, lp(matchParent, wrapContent).apply { topMargin = sdp(24) })
    }

    private fun updateGenderSelection(advance: Boolean = true) {
        fun style(pill: LinearLayout, selected: Boolean) {
            (pill.background as GradientDrawable).apply {
                if (selected) setStroke(sdp(2), Color.parseColor("#DAFF9E")) else setStroke(0, Color.TRANSPARENT)
            }
        }
        style(femalePill, selectedGender == "F")
        style(malePill, selectedGender == "M")
        if (advance && revealStep == 5 && selectedGender != null) {
            revealStep = 6
            appendYearSection()
        } else {
            refreshNextButtonState()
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
                // 다음 화면 연결은 추후 작업
            }
        }
        return nextButton
    }

    private fun isFormValid(): Boolean {
        return nameValue.isNotBlank() &&
            emailVerified &&
            password1Value.isNotBlank() &&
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

    private fun goToOnboarding() {
        startActivity(Intent(this, OnboardingActivity::class.java))
        finish()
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
