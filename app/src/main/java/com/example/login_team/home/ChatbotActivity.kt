package com.example.login_team.home

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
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

class ChatbotActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private lateinit var inputField: EditText
    private var navigationBarInset = 0

    private val suggestions = listOf(
        "우울할 때 볼 영화 추천해줘",
        "주말에 가볍게 볼 드라마 추천해줘",
        "반전 있는 영화 추천해줘"
    )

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

        root = FrameLayout(this)
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            if (navigationBarInset != bars.bottom) {
                navigationBarInset = bars.bottom
                buildUI()
            }
            insets
        }
        buildUI()
    }

    private fun buildUI() {
        root.removeAllViews()

        root.addView(View(this).apply {
            setBackgroundColor(Color.argb(125, 0, 0, 0)) // rgba(0,0,0,0.49)
            isClickable = true
            setOnClickListener { finish() }
        }, FrameLayout.LayoutParams(matchParent, matchParent))

        root.addView(sheet(), FrameLayout.LayoutParams(matchParent, sdp(640) + navigationBarInset, Gravity.BOTTOM))
    }

    private fun sheet(): FrameLayout {
        return FrameLayout(this).apply {
            isClickable = true
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#212121"))
                cornerRadii = floatArrayOf(
                    sdp(16).toFloat(), sdp(16).toFloat(),
                    sdp(16).toFloat(), sdp(16).toFloat(),
                    0f, 0f,
                    0f, 0f
                )
            }
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    val r = sdp(16).toFloat()
                    val path = Path().apply {
                        addRoundRect(
                            RectF(0f, 0f, view.width.toFloat(), view.height.toFloat()),
                            floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f),
                            Path.Direction.CW
                        )
                    }
                    outline.setConvexPath(path)
                }
            }

            // 뒤 화면과 이어지는 느낌을 주는 장식용 그라디언트 블롭 (홈 배경과 동일한 그래픽)
            addView(sheetGradientBlob(), FrameLayout.LayoutParams(sdp(594), sdp(546)).apply {
                topMargin = -sdp(98)
                leftMargin = -sdp(141)
            })

            addView(View(this@ChatbotActivity).apply {
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#878789"))
                    cornerRadius = sdp(999).toFloat()
                }
            }, FrameLayout.LayoutParams(sdp(40), sdp(2), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = sdp(12)
            })

            addView(TextView(this@ChatbotActivity).apply {
                text = "안녕하세요. 00님!\n무엇을 도와드릴까요?"
                setTextColor(Color.parseColor("#FEFEFE"))
                textSize = ssp(24)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                includeFontPadding = false
            }, FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.TOP or Gravity.START).apply {
                topMargin = sdp(46)
                leftMargin = sdp(24)
            })

            addView(suggestionColumn(), FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.TOP or Gravity.START).apply {
                topMargin = sdp(132)
                leftMargin = sdp(24)
            })

            addView(inputRow(), FrameLayout.LayoutParams(matchParent, wrapContent, Gravity.BOTTOM).apply {
                leftMargin = sdp(24)
                rightMargin = sdp(24)
                bottomMargin = sdp(20) + navigationBarInset
            })
        }
    }

    private fun sheetGradientBlob(): View {
        return object : View(this@ChatbotActivity) {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            private val colorCenter = Color.argb(32, 0xDA, 0xFF, 0x9E)
            private val colorMid = Color.argb(16, 0xDA, 0xFF, 0x9E)
            private val colorEdge = Color.argb(0, 0x22, 0x22, 0x22)

            override fun onDraw(canvas: Canvas) {
                val s = width / 594f
                paint.shader = RadialGradient(
                    208.5f * s, 208.5f * s, 208.5f * s,
                    intArrayOf(colorCenter, colorMid, colorEdge),
                    floatArrayOf(0f, 0.5913f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(208.5f * s, 208.5f * s, 208.5f * s, paint)

                paint.shader = RadialGradient(
                    396.5f * s, 348.5f * s, 197.5f * s,
                    intArrayOf(colorCenter, colorMid, colorEdge),
                    floatArrayOf(0f, 0.5913f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(396.5f * s, 348.5f * s, 197.5f * s, paint)
            }
        }.apply { setWillNotDraw(false) }
    }

    private fun suggestionColumn(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            suggestions.forEachIndexed { index, label ->
                addView(suggestionChip(label), LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                    if (index > 0) topMargin = sdp(16)
                })
            }
        }
    }

    private fun suggestionChip(label: String): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.parseColor("#FEFEFE"))
            textSize = ssp(16)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            includeFontPadding = false
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#58585D"))
                cornerRadii = floatArrayOf(
                    0f, 0f,
                    sdp(20).toFloat(), sdp(20).toFloat(),
                    sdp(20).toFloat(), sdp(20).toFloat(),
                    sdp(20).toFloat(), sdp(20).toFloat()
                )
            }
            setPadding(sdp(16), sdp(10), sdp(16), sdp(10))
            isClickable = true
            isFocusable = true
            setOnClickListener {
                inputField.setText(label)
                inputField.setSelection(label.length)
            }
        }
    }

    private fun inputRow(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL

            inputField = EditText(this@ChatbotActivity).apply {
                hint = "어떤 콘텐츠를 찾고 있나요?"
                setHintTextColor(Color.parseColor("#B7B7B8"))
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = ssp(16)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#3B3B3E"))
                    cornerRadius = sdp(12).toFloat()
                }
                setSingleLine(true)
                inputType = InputType.TYPE_CLASS_TEXT
                setPadding(sdp(16), 0, sdp(16), 0)
            }
            addView(inputField, LinearLayout.LayoutParams(0, sdp(48), 1f))

            addView(ImageView(this@ChatbotActivity).apply {
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#DAFF9E"))
                    shape = GradientDrawable.OVAL
                }
                setImageResource(R.drawable.ic_send)
                scaleType = ImageView.ScaleType.CENTER
                isClickable = true
                isFocusable = true
                setOnClickListener { inputField.text.clear() }
            }, LinearLayout.LayoutParams(sdp(48), sdp(48)).apply {
                leftMargin = sdp(12)
            })
        }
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
