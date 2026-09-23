package com.example.login_team.auth

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.login_team.R

class LoginActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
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
        setContentView(R.layout.activity_main)

        root = findViewById(R.id.main)
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            if (statusBarInset != bars.top || navigationBarInset != bars.bottom) {
                statusBarInset = bars.top
                navigationBarInset = bars.bottom
                buildLogin()
            }
            insets
        }
        buildLogin()
    }

    private fun buildLogin() {
        root.removeAllViews()
        root.setBackgroundColor(Color.parseColor("#212121"))

        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.login_logo) },
            FrameLayout.LayoutParams(sdp(162), sdp(91)).apply {
                leftMargin = sdp(90)
                topMargin = sdp(101)
            }
        )

        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.login_mascot) },
            FrameLayout.LayoutParams(sdp(276), sdp(243)).apply {
                leftMargin = sdp(47)
                topMargin = sdp(177)
            }
        )

        root.addView(
            loginForm(),
            FrameLayout.LayoutParams(sdp(326), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = sdp(17)
                topMargin = sdp(420)
            }
        )

        root.addView(
            orDivider(),
            FrameLayout.LayoutParams(sdp(313), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = sdp(23)
                topMargin = sdp(618)
            }
        )

        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.login_social_icons) },
            FrameLayout.LayoutParams(sdp(118), sdp(34), Gravity.TOP).apply {
                leftMargin = sdp(121)
                topMargin = sdp(659)
            }
        )
    }

    private fun loginForm(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL

            addView(TextView(this@LoginActivity).apply {
                text = "로그인"
                setTextColor(Color.parseColor("#FEFEFE"))
                textSize = ssp(14)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                includeFontPadding = false
                setPadding(sdp(12), 0, sdp(12), 0)
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT))

            addView(fieldBox(styledField("ID")), lp().apply { topMargin = sdp(25) })
            addView(fieldBox(styledField("PASSWORD", isPassword = true)), lp().apply { topMargin = sdp(7) })

            addView(TextView(this@LoginActivity).apply {
                text = "아이디 ㆍ 비밀번호 찾기"
                setTextColor(Color.parseColor("#B7B7B8"))
                textSize = ssp(12)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                gravity = Gravity.CENTER
            }, lp().apply { topMargin = sdp(20) })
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
            addView(field, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        }
    }

    private fun orDivider(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL

            addView(View(this@LoginActivity).apply {
                setBackgroundColor(Color.parseColor("#6F6F73"))
            }, LinearLayout.LayoutParams(sdp(135), sdp(1)))

            addView(TextView(this@LoginActivity).apply {
                text = "OR"
                setTextColor(Color.parseColor("#B7B7B8"))
                textSize = ssp(11)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = sdp(14); rightMargin = sdp(14)
            })

            addView(View(this@LoginActivity).apply {
                setBackgroundColor(Color.parseColor("#6F6F73"))
            }, LinearLayout.LayoutParams(sdp(135), sdp(1)))
        }
    }

    private fun lp() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)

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
