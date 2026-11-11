package com.example.login_team.home

import android.animation.ValueAnimator
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.InputType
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
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.login_team.R
import com.example.login_team.common.KeyboardUtils
import com.example.login_team.common.expandTouchArea

class ChatbotActivity : AppCompatActivity() {

    // 화면 아무 데나(EditText 바깥) 누르면 키보드가 내려가게.
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        KeyboardUtils.dismissIfTouchedOutside(this, ev)
        return super.dispatchTouchEvent(ev)
    }

    private lateinit var root: FrameLayout
    private lateinit var inputField: EditText
    private lateinit var inputRowView: LinearLayout
    private var resultScroll: ScrollView? = null
    private var introScroll: ScrollView? = null
    private var statusBarInset = 0
    private var navigationBarInset = 0
    private var imeInset = 0

    // 보낸 질문이 있으면 대화 결과 화면, 없으면 첫 화면(인사말 + 추천 질문)
    private var selectedQuery: String? = null

    private val suggestions = listOf(
        "😢 우울할 때 볼 영화 추천해줘",
        "🍚 주말에 가볍게 볼 드라마 추천해줘",
        "😲 반전 있는 영화 추천해줘"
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

        root = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#212121")) }
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val barsChanged = statusBarInset != bars.top || navigationBarInset != bars.bottom
            val imeChanged = imeInset != ime.bottom
            statusBarInset = bars.top
            navigationBarInset = bars.bottom
            imeInset = ime.bottom
            if (barsChanged) {
                // 상태바/네비게이션바 변화는 드물고(회전 등) 전체 레이아웃에 영향을 주므로 다시 그린다
                buildUI()
            } else if (imeChanged) {
                // 키보드는 여백만 조정 — 뷰를 새로 만들면 EditText가 포커스를 잃어 키보드가 바로 닫혀버린다
                applyKeyboardInset(animate = true)
            }
            insets
        }
        buildUI()
    }

    private fun buildUI() {
        root.removeAllViews()
        resultScroll = null
        introScroll = null

        val inputRowBottomMargin = sdp(20)

        // 뒤 배경과 이어지는 느낌을 주는 장식용 그라디언트 블롭 (홈 배경과 동일한 그래픽)
        root.addView(gradientBlob(), FrameLayout.LayoutParams(sdp(594), sdp(546)).apply {
            topMargin = -sdp(107)
            leftMargin = sdp(156) - sdp(297)
        })

        val query = selectedQuery
        if (query == null) {
            // 키보드가 올라오면 살짝 위로 올라와서 겹치지 않게 (applyKeyboardInset에서 조정)
            introScroll = introContent().also {
                root.addView(it, FrameLayout.LayoutParams(matchParent, matchParent))
            }
        } else {
            // 채팅 내용이 길어지면 입력창 위에서 스크롤되도록 ScrollView로 구성
            root.addView(resultContent(query), FrameLayout.LayoutParams(matchParent, matchParent).apply {
                topMargin = statusBarInset + sdp(66)
            })
        }

        // 뒤로가기 버튼은 introScroll/resultContent보다 나중에 추가해야 한다 — 먼저 추가하면(이전
        // 코드) 전체 화면 크기인 introScroll이 위에 그려지면서 터치를 가로채 버튼이 눌리지 않았다.
        root.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_back)
            isClickable = true
            isFocusable = true
            setOnClickListener { finish() }
            expandTouchArea()
        }, FrameLayout.LayoutParams(sdp(24), sdp(24)).apply {
            leftMargin = sdp(16)
            topMargin = statusBarInset + sdp(16)
        })

        inputRowView = inputRow()
        root.addView(inputRowView, FrameLayout.LayoutParams(matchParent, wrapContent, Gravity.BOTTOM).apply {
            leftMargin = sdp(24)
            rightMargin = sdp(24)
            bottomMargin = navigationBarInset + inputRowBottomMargin
        })

        // 입력창/채팅 영역 여백을 현재 키보드 상태에 맞춰 바로 적용 (애니메이션 없이)
        applyKeyboardInset(animate = false)
    }

    // 키보드가 뜨거나 닫힐 때 기존 뷰는 새로 만들지 않고 여백만 조정한다 (EditText 포커스 유지)
    private fun applyKeyboardInset(animate: Boolean) {
        val bottomInset = maxOf(navigationBarInset, imeInset)
        val inputRowMargin = bottomInset + sdp(20)
        val reservedSpace = sdp(20) * 2 + sdp(48)

        if (animate) {
            animateBottomMargin(inputRowView, inputRowMargin)
        } else {
            setBottomMargin(inputRowView, inputRowMargin)
        }

        resultScroll?.let { sv ->
            sv.setPadding(sv.paddingLeft, sv.paddingTop, sv.paddingRight, bottomInset + reservedSpace)
            sv.post { sv.fullScroll(View.FOCUS_DOWN) }
        }

        // 인사말/추천 질문은 전체를 키보드 높이만큼 다 밀어 올리지 않고, 입력창 위 남은 공간 안에서만
        // 다시 중앙 정렬되도록 bottomMargin을 키운다 — 이전보다 조금만 덜 올라오게 키보드 몫을 줄였다.
        introScroll?.let { sv ->
            val imeLift = (imeInset - navigationBarInset).coerceAtLeast(0)
            val margin = navigationBarInset + reservedSpace + imeLift * 3 / 5
            if (animate) animateBottomMargin(sv, margin) else setBottomMargin(sv, margin)
        }
    }

    private fun setBottomMargin(view: View, margin: Int) {
        (view.layoutParams as? FrameLayout.LayoutParams)?.let {
            it.bottomMargin = margin
            view.layoutParams = it
        }
    }

    private fun animateBottomMargin(view: View, targetMargin: Int) {
        val params = view.layoutParams as? FrameLayout.LayoutParams ?: return
        if (params.bottomMargin == targetMargin) return
        ValueAnimator.ofInt(params.bottomMargin, targetMargin).apply {
            duration = 200
            addUpdateListener { anim ->
                params.bottomMargin = anim.animatedValue as Int
                view.layoutParams = params
            }
            start()
        }
    }

    // ─── 첫 화면: 인사말 + 추천 질문 ───
    // ScrollView + fillViewport로 감싸서, 키보드가 뜨면 bottomMargin이 커져 그 안에서
    // 살짝 위로 다시 중앙 정렬되고(겹치지 않음), 그래도 가려지면 직접 스크롤해서 볼 수 있다.
    private fun introContent(): ScrollView {
        return ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            isFillViewport = true

            val center = FrameLayout(this@ChatbotActivity)
            center.addView(introBody(), FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.CENTER))
            addView(center, ViewGroup.LayoutParams(matchParent, matchParent))
        }
    }

    private fun introBody(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL

            addView(TextView(this@ChatbotActivity).apply {
                text = "안녕하세요. 정윤님!\n어떤 콘텐츠를\n추천해드릴까요?"
                setTextColor(Color.parseColor("#FEFEFE"))
                textSize = ssp(24)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                gravity = Gravity.CENTER_HORIZONTAL
                textAlignment = View.TEXT_ALIGNMENT_CENTER
            }, LinearLayout.LayoutParams(wrapContent, wrapContent))

            addView(suggestionColumn(), LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                topMargin = sdp(24)
            })
        }
    }

    private fun suggestionColumn(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            suggestions.forEachIndexed { index, label ->
                addView(suggestionChip(label), LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                    if (index > 0) topMargin = sdp(10)
                })
            }
        }
    }

    private fun suggestionChip(label: String): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.parseColor("#FEFEFE"))
            textSize = ssp(14)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            includeFontPadding = false
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = sdp(12).toFloat()
            }
            setPadding(sdp(16), sdp(10), sdp(16), sdp(10))
            isClickable = true
            isFocusable = true
            setOnClickListener { sendQuery(label) }
        }
    }

    // ─── 대화 결과 화면: 내 질문 + (더미) 추천 응답 ───
    private fun resultContent(query: String): ScrollView {
        return ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            setPadding(sdp(24), sdp(26), sdp(24), sdp(48))

            val col = LinearLayout(this@ChatbotActivity).apply {
                orientation = LinearLayout.VERTICAL
            }

            col.addView(TextView(this@ChatbotActivity).apply {
                text = query
                setTextColor(Color.parseColor("#212121"))
                textSize = ssp(16)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#DAFF9E"))
                    cornerRadius = sdp(12).toFloat()
                }
                setPadding(sdp(16), sdp(12), sdp(16), sdp(12))
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { gravity = Gravity.END })

            // TODO: 실제 추천 API 연결 전까지는 더미 응답으로 고정
            col.addView(recommendationCard(), LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                topMargin = sdp(75)
            })

            addView(col, ViewGroup.LayoutParams(matchParent, wrapContent))

            resultScroll = this
            post { fullScroll(View.FOCUS_DOWN) }
        }
    }

    private fun recommendationCard(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL

            addView(ImageView(this@ChatbotActivity).apply {
                setImageResource(R.drawable.archive_poster_01)
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = GradientDrawable().apply { cornerRadius = sdp(8).toFloat() }
                clipToOutline = true
                outlineProvider = object : android.view.ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: android.graphics.Outline) {
                        outline.setRoundRect(0, 0, view.width, view.height, sdp(8).toFloat())
                    }
                }
            }, LinearLayout.LayoutParams(sdp(102), sdp(153)))

            addView(TextView(this@ChatbotActivity).apply {
                text = "드라마, 코미디 영화\n\"포레스트 검프\" 추천드립니다."
                setTextColor(Color.parseColor("#FEFEFE"))
                textSize = ssp(16)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { topMargin = sdp(20) })
        }
    }

    private fun sendQuery(text: String) {
        if (text.isBlank()) return
        selectedQuery = text
        inputField.setText("")
        buildUI()
    }

    // ─── 배경 그라디언트 blob ───
    private fun gradientBlob(): View {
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
                setOnClickListener { sendQuery(inputField.text.toString()) }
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
