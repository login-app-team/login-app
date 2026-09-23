package com.example.login_team.tour

import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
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
import com.example.login_team.home.HomeActivity

class TourActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0

    // 피그마 점 인디케이터가 총 5개라 5페이지로 기획된 것으로 보임. 현재 1~2페이지만 구현됨.
    private val totalPages = 5
    private val page: Int by lazy { intent.getIntExtra(EXTRA_PAGE, 0) }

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
                buildTour()
            }
            insets
        }
        buildTour()
    }

    private fun buildTour() {
        root.removeAllViews()
        root.setBackgroundColor(Color.parseColor("#212121"))

        when (page) {
            0 -> buildPage1()
            1 -> buildPage2()
            2 -> buildPage3()
            3 -> buildPage4()
            else -> buildPage5()
        }

        root.addView(
            pageDots(page, totalPages),
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = statusBarInset + sdp(18)
            }
        )

        // 마지막 페이지에는 Skip 링크가 없음
        if (page < totalPages - 1) {
            root.addView(TextView(this).apply {
                text = "Skip"
                setTextColor(Color.parseColor("#CFCFD0"))
                textSize = ssp(14)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                isClickable = true
                isFocusable = true
                setOnClickListener { goHome() }
            }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.END).apply {
                topMargin = statusBarInset + sdp(11)
                rightMargin = sdp(16)
            })
        }

        root.addView(
            nextButton(),
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, sdp(46), Gravity.BOTTOM).apply {
                leftMargin = sdp(17)
                rightMargin = sdp(17)
                bottomMargin = navigationBarInset + sdp(16)
            }
        )
    }

    // ─── 1페이지: 홈화면 지난 기록 확인 ───
    private fun buildPage1() {
        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.tour1_screenshot) },
            FrameLayout.LayoutParams(sdp(281), sdp(390)).apply {
                leftMargin = sdp(39)
                topMargin = sdp(246)
            }
        )
        root.addView(
            fadeOverlay(radiusDp = 0, stopFraction = 0.615f),
            FrameLayout.LayoutParams(sdp(281), sdp(390)).apply {
                leftMargin = sdp(39)
                topMargin = sdp(246)
            }
        )
        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.tour1_highlight_card) },
            FrameLayout.LayoutParams(sdp(311), sdp(171)).apply {
                leftMargin = sdp(24)
                topMargin = sdp(382)
            }
        )

        val headline = spannable(
            "홈화면에서\n" to false,
            "지난 기록을" to true,
            " 확인하세요" to false
        )
        root.addView(headlineText(headline), FrameLayout.LayoutParams(matchParent, wrapContent).apply {
            topMargin = sdp(153)
        })
    }

    // ─── 2페이지: 콘텐츠 화면 기록하기 ───
    private fun buildPage2() {
        // 기기별 하단 내비게이션 바 높이에 따라 "기록하기" 버튼과 "다음" 버튼이 너무 가까워 보이는 걸 막기 위해
        // 전체 구성을 원래 피그마 좌표보다 20dp 위로 올림 (내부 상대 간격은 그대로 유지)
        val lift = 20
        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.tour2_screenshot) },
            FrameLayout.LayoutParams(sdp(288), sdp(435)).apply {
                leftMargin = sdp(36)
                topMargin = sdp(247 - lift)
            }
        )
        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.tour2_popup) },
            FrameLayout.LayoutParams(sdp(249), sdp(323)).apply {
                leftMargin = sdp(55)
                topMargin = sdp(293 - lift)
            }
        )
        root.addView(
            fadeOverlay(radiusDp = 24, stopFraction = 0.39f),
            FrameLayout.LayoutParams(sdp(288), sdp(435)).apply {
                leftMargin = sdp(36)
                topMargin = sdp(247 - lift)
            }
        )
        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.tour2_record_pill) },
            FrameLayout.LayoutParams(sdp(124), sdp(47)).apply {
                leftMargin = sdp(118)
                topMargin = sdp(631 - lift)
            }
        )
        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.tour2_badge) },
            FrameLayout.LayoutParams(sdp(24), sdp(24)).apply {
                leftMargin = sdp(106)
                topMargin = sdp(629 - lift)
            }
        )
        // "명장면" 옵션 칸 모서리 오른쪽 위에 걸치는 "2" 뱃지 (팝업 기준 상대좌표라 lift 중복 적용 안 함)
        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.tour2_badge2) },
            FrameLayout.LayoutParams(sdp(24), sdp(24)).apply {
                leftMargin = sdp(271)
                topMargin = sdp(339)
            }
        )

        val headline = spannable(
            "콘텐츠 화면 속 " to false,
            "기록하기" to true,
            "를 누르면\n" to false,
            "드라마는 " to false,
            "명장면ㆍ회차별 ㆍ총평" to true,
            " 기록\n" to false,
            "영화는 " to false,
            "명장면ㆍ총평 " to true,
            "기록이 가능합니다" to false
        )
        root.addView(headlineText(headline), FrameLayout.LayoutParams(matchParent, wrapContent).apply {
            topMargin = sdp(148)
        })
    }

    // ─── 3페이지: 감정 아이콘 기록 ───
    private fun buildPage3() {
        val row1 = listOf(
            Triple(R.drawable.tour3_emotion_surprised, "놀란팝콘", sdp(52)),
            Triple(R.drawable.tour3_emotion_ambiguous, "애매팝콘", sdp(142)),
            Triple(R.drawable.tour3_emotion_excited, "설레팝콘", sdp(232))
        )
        row1.forEach { (res, label, left) ->
            root.addView(emotionItem(res, label), FrameLayout.LayoutParams(sdp(82), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = left
                topMargin = sdp(310)
            })
        }

        val row2 = listOf(
            Triple(R.drawable.tour3_emotion_angry, "화나팝콘", sdp(87)),
            Triple(R.drawable.tour3_emotion_sad, "슬퍼팝콘", sdp(193))
        )
        row2.forEach { (res, label, left) ->
            root.addView(emotionItem(res, label), FrameLayout.LayoutParams(sdp(82), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = left
                topMargin = sdp(449)
            })
        }

        val headline = spannable(
            "모든 기록은 아이콘을 통한 \n" to false,
            "감정 기록" to true,
            "을 함께할 수 있고" to false
        )
        root.addView(headlineText(headline), FrameLayout.LayoutParams(matchParent, wrapContent).apply {
            topMargin = sdp(151)
        })
    }

    private fun emotionItem(iconRes: Int, label: String): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL

            addView(ImageView(this@TourActivity).apply { setImageResource(iconRes) }, LinearLayout.LayoutParams(sdp(82), sdp(82)))

            addView(TextView(this@TourActivity).apply {
                text = label
                setTextColor(Color.parseColor("#CFCFD0"))
                textSize = ssp(12)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { topMargin = sdp(12) })
        }
    }

    // ─── 4페이지: 스와이프로 기록완료 ───
    private fun buildPage4() {
        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.tour4_archive_bg) },
            FrameLayout.LayoutParams(sdp(308), sdp(303)).apply {
                leftMargin = sdp(26)
                topMargin = sdp(235)
            }
        )
        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.tour4_card_peek) },
            FrameLayout.LayoutParams(sdp(318), sdp(60)).apply {
                leftMargin = sdp(21)
                topMargin = sdp(564)
            }
        )
        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.tour4_nav_highlight) },
            FrameLayout.LayoutParams(sdp(83), sdp(83)).apply {
                leftMargin = sdp(138)
                topMargin = sdp(554)
            }
        )
        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.tour4_swipe_card) },
            FrameLayout.LayoutParams(sdp(335), sdp(76)).apply {
                leftMargin = sdp(12)
                topMargin = sdp(382)
            }
        )
        root.addView(TextView(this).apply {
            text = "Swipe 해서\n기록완료로"
            setTextColor(Color.parseColor("#E7E7E7"))
            textSize = ssp(16)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            includeFontPadding = false
            gravity = Gravity.CENTER
        }, FrameLayout.LayoutParams(sdp(114), wrapContent).apply {
            leftMargin = sdp(149)
            topMargin = sdp(401)
        })
        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.tour4_swipe_icon) },
            FrameLayout.LayoutParams(sdp(63), sdp(63)).apply {
                leftMargin = sdp(249)
                topMargin = sdp(391)
            }
        )

        val headline = spannable(
            "작성한 기록들은\n" to false,
            "아카이빙 화면" to true,
            "에서 확인할 수 있습니다" to false
        )
        root.addView(headlineText(headline), FrameLayout.LayoutParams(matchParent, wrapContent).apply {
            topMargin = sdp(151)
        })
    }

    // ─── 5페이지: 세분화된 추천 (마지막) ───
    private fun buildPage5() {
        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.tour5_recommend_screen) },
            FrameLayout.LayoutParams(sdp(255), sdp(359)).apply {
                leftMargin = sdp(53)
                topMargin = sdp(235)
            }
        )
        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.tour5_card_peek) },
            FrameLayout.LayoutParams(sdp(308), sdp(58)).apply {
                leftMargin = sdp(35)
                topMargin = sdp(564)
            }
        )
        root.addView(
            ImageView(this).apply { setImageResource(R.drawable.tour5_nav_highlight) },
            FrameLayout.LayoutParams(sdp(76), sdp(76)).apply {
                leftMargin = sdp(216)
                topMargin = sdp(554)
            }
        )

        val headline = spannable(
            "릿컷은\n" to false,
            "세분화된 추천 " to true,
            "기능을 제공합니다." to false
        )
        root.addView(headlineText(headline), FrameLayout.LayoutParams(matchParent, wrapContent).apply {
            topMargin = sdp(151)
        })
    }

    private fun spannable(vararg parts: Pair<String, Boolean>): CharSequence {
        val builder = SpannableStringBuilder()
        for ((text, highlighted) in parts) {
            val start = builder.length
            builder.append(text)
            if (highlighted) {
                builder.setSpan(
                    ForegroundColorSpan(Color.parseColor("#DAFF9E")),
                    start, builder.length,
                    Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                )
            }
        }
        return builder
    }

    // radiusDp>0이면 배경 화면 스크린샷의 둥근 모서리에 맞춰 그라데이션도 둥글게 클립
    private fun fadeOverlay(radiusDp: Int, stopFraction: Float): View {
        return object : View(this) {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            override fun onDraw(canvas: Canvas) {
                paint.shader = LinearGradient(
                    0f, 0f, 0f, height.toFloat(),
                    intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.parseColor("#212121")),
                    floatArrayOf(0f, stopFraction, 1f),
                    Shader.TileMode.CLAMP
                )
                val r = sdp(radiusDp).toFloat()
                canvas.drawRoundRect(0f, 0f, width.toFloat(), height.toFloat(), r, r, paint)
            }
        }.apply { setWillNotDraw(false) }
    }

    private fun headlineText(content: CharSequence): TextView {
        return TextView(this).apply {
            text = content
            setTextColor(Color.parseColor("#E7E7E7"))
            textSize = ssp(16)
            typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
            includeFontPadding = false
            gravity = Gravity.CENTER
        }
    }

    private fun pageDots(activeIndex: Int, count: Int): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            repeat(count) { i ->
                addView(View(this@TourActivity).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor(if (i == activeIndex) "#DAFF9E" else "#58585D"))
                    }
                }, LinearLayout.LayoutParams(sdp(5), sdp(5)).apply { if (i > 0) leftMargin = sdp(8) })
            }
        }
    }

    private fun nextButton(): TextView {
        val isLastPage = page >= totalPages - 1
        return TextView(this).apply {
            text = if (isLastPage) "시작하기" else "다음"
            setTextColor(Color.parseColor("#212121"))
            textSize = ssp(14)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#DAFF9E"))
                cornerRadius = sdp(12).toFloat()
            }
            setOnClickListener {
                if (isLastPage) goHome() else goToPage(page + 1)
            }
        }
    }

    private fun goToPage(next: Int) {
        startActivity(Intent(this, TourActivity::class.java).putExtra(EXTRA_PAGE, next))
        finish()
    }

    private fun goHome() {
        startActivity(Intent(this, HomeActivity::class.java))
        finish()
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

    companion object {
        const val EXTRA_PAGE = "page"
    }
}
