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

    private lateinit var nameInput: EditText
    private lateinit var phoneInput: EditText
    private lateinit var emailLocalInput: EditText
    private lateinit var emailDomainText: TextView
    private lateinit var yearText: TextView
    private lateinit var nextButton: TextView
    private lateinit var femalePill: LinearLayout
    private var selectedGender: String? = null
    private var activePicker: View? = null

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
        val contentCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(sdp(18), statusBarInset + sdp(16), sdp(16), 0)
        }

        contentCol.addView(topBar(), lp(matchParent, wrapContent))
        contentCol.addView(headline(), lp(wrapContent, wrapContent).apply { topMargin = sdp(101) })
        contentCol.addView(nameField(), lp(matchParent, wrapContent).apply { topMargin = sdp(65) })
        contentCol.addView(phoneField(), lp(matchParent, wrapContent).apply { topMargin = sdp(24) })
        contentCol.addView(emailField(), lp(matchParent, wrapContent).apply { topMargin = sdp(24) })
        contentCol.addView(genderField(), lp(matchParent, wrapContent).apply { topMargin = sdp(24) })
        contentCol.addView(yearField(), lp(matchParent, wrapContent).apply { topMargin = sdp(24) })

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

    // ─── 상단: 진행 표시 + 홈으로 가기 ───
    private fun topBar(): FrameLayout {
        return FrameLayout(this).apply {
            addView(stepIndicator(), FrameLayout.LayoutParams(wrapContent, sdp(24), Gravity.CENTER_VERTICAL or Gravity.START))
            addView(TextView(this@SignUpActivity).apply {
                text = "홈으로 가기"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = ssp(12)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
                isClickable = true
                isFocusable = true
                setOnClickListener { goToOnboarding() }
            }, FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.CENTER_VERTICAL or Gravity.END).apply {
                rightMargin = sdp(2)
            })
        }
    }

    private fun stepIndicator(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL

            addView(TextView(this@SignUpActivity).apply {
                text = "1"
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
            addView(stepCircle(), LinearLayout.LayoutParams(sdp(12), sdp(12)))
            addView(dotSeparator(), LinearLayout.LayoutParams(sdp(12), sdp(2)).apply { leftMargin = sdp(6); rightMargin = sdp(6) })
            addView(stepCircle(), LinearLayout.LayoutParams(sdp(12), sdp(12)))
        }
    }

    private fun dotSeparator(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            repeat(3) { i ->
                addView(View(this@SignUpActivity).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#58585D"))
                    }
                }, LinearLayout.LayoutParams(sdp(2), sdp(2)).apply { if (i > 0) leftMargin = sdp(3) })
            }
        }
    }

    private fun stepCircle(): View {
        return View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.TRANSPARENT)
                setStroke(sdp(1), Color.parseColor("#58585D"))
            }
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

    private fun styledEditText(hint: String, inputType: Int = InputType.TYPE_CLASS_TEXT): EditText {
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
        }
    }

    // ─── 이름 ───
    private fun nameField(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(fieldLabel("이름"), lp(matchParent, wrapContent))
            nameInput = styledEditText("이름을 입력해주세요")
            nameInput.addTextChangedListener(watcher())
            addView(FrameLayout(this@SignUpActivity).apply {
                background = boxBackground()
                setPadding(sdp(14), sdp(16), sdp(14), sdp(16))
                addView(nameInput, FrameLayout.LayoutParams(matchParent, wrapContent))
            }, lp(matchParent, wrapContent).apply { topMargin = sdp(12) })
        }
    }

    // ─── 전화번호 ───
    private fun phoneField(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(fieldLabel("전화번호"), lp(matchParent, wrapContent))
            phoneInput = styledEditText("ex) 01012341234", InputType.TYPE_CLASS_PHONE)
            phoneInput.addTextChangedListener(watcher())
            addView(FrameLayout(this@SignUpActivity).apply {
                background = boxBackground()
                setPadding(sdp(14), sdp(16), sdp(14), sdp(16))
                addView(phoneInput, FrameLayout.LayoutParams(matchParent, wrapContent))
            }, lp(matchParent, wrapContent).apply { topMargin = sdp(12) })
        }
    }

    // ─── 이메일 ───
    private val emailDomains = listOf("naver.com", "gmail.com", "daum.net", "kakao.com", "hanmail.net")

    private fun emailField(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(fieldLabel("이메일"), lp(matchParent, wrapContent))

            val row = LinearLayout(this@SignUpActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            emailLocalInput = styledEditText("이메일을 입력하세요")
            emailLocalInput.addTextChangedListener(watcher())
            row.addView(FrameLayout(this@SignUpActivity).apply {
                background = boxBackground()
                setPadding(sdp(14), sdp(16), sdp(14), sdp(16))
                addView(emailLocalInput, FrameLayout.LayoutParams(matchParent, wrapContent))
            }, LinearLayout.LayoutParams(0, wrapContent, 1f))

            row.addView(TextView(this@SignUpActivity).apply {
                text = "@"
                setTextColor(Color.parseColor("#CFCFD0"))
                textSize = ssp(14)
                includeFontPadding = false
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                leftMargin = sdp(8); rightMargin = sdp(8)
            })

            emailDomainText = TextView(this@SignUpActivity).apply {
                text = emailDomains.first()
                setTextColor(Color.parseColor("#CFCFD0"))
                textSize = ssp(16)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                maxLines = 1
            }
            // 도메인 길이에 따라 세로로 줄바꿈되지 않고 가로로 넓어지도록 wrap_content 사용
            row.addView(LinearLayout(this@SignUpActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = boxBackground()
                setPadding(sdp(13), sdp(15), sdp(13), sdp(15))
                minimumWidth = sdp(90)
                isClickable = true
                isFocusable = true
                addView(emailDomainText, LinearLayout.LayoutParams(wrapContent, wrapContent))
                addView(ImageView(this@SignUpActivity).apply {
                    setImageResource(R.drawable.ic_arrow_down)
                    setColorFilter(Color.parseColor("#CFCFD0"))
                }, LinearLayout.LayoutParams(sdp(14), sdp(14)).apply { leftMargin = sdp(6) })
                setOnClickListener { showDomainPicker() }
            }, LinearLayout.LayoutParams(wrapContent, wrapContent))

            addView(row, lp(matchParent, wrapContent).apply { topMargin = sdp(12) })
        }
    }

    private fun showDomainPicker() {
        showListPicker(emailDomains) { emailDomainText.text = it; refreshNextButtonState() }
    }

    // ─── 성별 ───
    private lateinit var malePill: LinearLayout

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

    private fun genderField(): LinearLayout {
        return LinearLayout(this).apply {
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
        }
    }

    private fun updateGenderSelection() {
        fun style(pill: LinearLayout, selected: Boolean) {
            (pill.background as GradientDrawable).apply {
                if (selected) setStroke(sdp(2), Color.parseColor("#DAFF9E")) else setStroke(0, Color.TRANSPARENT)
            }
        }
        style(femalePill, selectedGender == "F")
        style(malePill, selectedGender == "M")
        refreshNextButtonState()
    }

    // ─── 태어난 연도 ───
    private fun yearField(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(fieldLabel("태어난 연도"), lp(matchParent, wrapContent))

            yearText = TextView(this@SignUpActivity).apply {
                text = "연도를 선택해주세요"
                setTextColor(Color.parseColor("#CFCFD0"))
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
    }

    private fun showYearPicker() {
        val currentYear = Calendar.getInstance().get(Calendar.YEAR)
        val years = (currentYear downTo currentYear - 100).map { it.toString() }
        showListPicker(years) { yearText.text = it; yearText.setTextColor(Color.parseColor("#E7E7E7")); refreshNextButtonState() }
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

        // 항목이 적으면(예: 이메일 도메인 5개) 스크롤 없이 딱 맞는 높이로, 많으면(연도) 최대 6줄까지만 보이고 스크롤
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
            cornerRadiusBg()
            setOnClickListener {
                if (isFormValid()) goToNickname()
            }
        }
        return nextButton
    }

    private fun TextView.cornerRadiusBg() {
        background = GradientDrawable().apply { cornerRadius = sdp(12).toFloat() }
    }

    private fun isFormValid(): Boolean {
        return nameInput.text.isNotBlank() &&
            phoneInput.text.isNotBlank() &&
            emailLocalInput.text.isNotBlank() &&
            selectedGender != null &&
            yearText.text != "연도를 선택해주세요"
    }

    private fun refreshNextButtonState() {
        val valid = isFormValid()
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

    private fun goToOnboarding() {
        startActivity(Intent(this, OnboardingActivity::class.java))
        finish()
    }

    private fun goToNickname() {
        startActivity(Intent(this, NicknameActivity::class.java))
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
