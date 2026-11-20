package com.example.login_team.tour

import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.Spannable
import android.text.SpannableStringBuilder
import android.text.style.ForegroundColorSpan
import android.view.GestureDetector
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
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
import androidx.core.view.doOnLayout
import com.example.login_team.R
import com.example.login_team.auth.ContentPreferenceActivity
import com.example.login_team.auth.LoginActivity
import com.example.login_team.common.AuthTokenStore
import com.example.login_team.common.UserPreferencesStore
import com.example.login_team.home.HomeActivity
import kotlin.math.abs

class TourActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0

    private val totalPages = 6
    private val page: Int by lazy { intent.getIntExtra(EXTRA_PAGE, 0) }
    // 회원가입(일반/카카오) 직후 OttSelectionActivity가 명시적으로 투어를 띄울 때 true로 넘어온다.
    // 이 경우 아래의 "앱 시작점" 분기(세션 유무 체크)를 건너뛰고 바로 1페이지를 보여준다.
    private val forceShow: Boolean by lazy { intent.getBooleanExtra(EXTRA_FORCE_SHOW, false) }
    private lateinit var gestureDetector: GestureDetector

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 앱을 처음 켤 때(런처 진입)만 분기한다: 세션이 있으면 홈, 없으면 로그인 화면으로 보낸다.
        // 회원가입 직후 forceShow로 들어온 경우는 이 분기를 거치지 않고 투어를 그대로 보여준다.
        if (page == 0 && !forceShow) {
            // 온보딩(콘텐츠 선호→장르→분위기→OTT) 진행 중 앱이 죽었다가 런처로 다시 열리면,
            // 세션이 있다는 이유만으로 홈으로 보내던 게 버그였다 — 온보딩을 끝내지 않았는데
            // 홈이 떠 버렸다. 온보딩 1단계로 돌려보낸다(정확히 하던 단계로 못 돌아가는 대신
            // 처음부터 다시 — 선택값은 서버에 아직 저장 전이라 어차피 다시 골라야 한다).
            if (AuthTokenStore.hasSession() && UserPreferencesStore.isOnboardingInProgress(this)) {
                startActivity(Intent(this, ContentPreferenceActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                })
                finish()
                return
            }
            val destination = startDestination(
                hasSession = AuthTokenStore.hasSession(),
                tourCompleted = UserPreferencesStore.hasCompletedTour(this)
            )
            if (destination != StartDestination.TOUR) {
                openDestination(destination)
                return
            }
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

        // 스와이프로 이전/다음 온보딩 페이지 이동 (왼쪽으로 스와이프 → 이전, 오른쪽으로 스와이프 → 다음)
        gestureDetector = GestureDetector(this, object : GestureDetector.SimpleOnGestureListener() {
            override fun onFling(e1: MotionEvent?, e2: MotionEvent, velocityX: Float, velocityY: Float): Boolean {
                if (e1 == null) return false
                val dx = e2.x - e1.x
                val dy = e2.y - e1.y
                if (abs(dx) > abs(dy) && abs(dx) > 80 && abs(velocityX) > 200) {
                    if (dx < 0) {
                        // 왼쪽으로 스와이프 → 다음 페이지
                        if (page < totalPages - 1) goToPage(page + 1)
                    } else {
                        // 오른쪽으로 스와이프 → 이전 페이지
                        if (page > 0) goToPage(page - 1)
                    }
                    return true
                }
                return false
            }
        })
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        gestureDetector.onTouchEvent(ev)
        return super.dispatchTouchEvent(ev)
    }

    private fun buildTour() {
        root.removeAllViews()
        root.setBackgroundColor(Color.parseColor("#212121"))

        when (page) {
            0 -> buildPage1()
            1 -> buildPage2()
            2 -> buildPage3()
            3 -> buildPage4()
            4 -> buildPage5()
            else -> buildPage6()
        }

        root.addView(
            pageDots(page, totalPages),
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = statusBarInset + sdp(18)
            }
        )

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
        // 피그마 디자인: 목업 위에 28% 불투명도의 어두운 틴트를 깔아 비활성 상태처럼 보이게 한다.
        root.addView(
            View(this).apply {
                background = GradientDrawable().apply {
                    setColor(Color.argb(71, 0x21, 0x21, 0x21))
                    cornerRadius = sdp(71).toFloat()
                }
            },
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
            navHighlightBadge(),
            FrameLayout.LayoutParams(sdp(76), sdp(76)).apply {
                leftMargin = sdp(216)
                topMargin = sdp(554)
            }
        )

        val headline = spannable(
            "릿컷의 " to false,
            "개인화된 추천 " to true,
            "기능은 \n" to false,
            "추천 페이지와" to false
        )
        root.addView(headlineText(headline), FrameLayout.LayoutParams(matchParent, wrapContent).apply {
            topMargin = sdp(129)
        })
    }

    // ─── 6페이지: 추천 챗봇 (마지막) ───
    private fun buildPage6() {
        // "시작하기" 버튼과 목업 스크린샷이 너무 붙어 보여서 전체 구성을 조금 위로 올린다
        // (내부 상대 간격은 그대로 유지 — buildPage2의 lift와 같은 패턴).
        val lift = 16
        // 원본 스크린샷(360x800)에서 상태바/뒤로가기 쪽은 잘라내고 인사말~입력창까지가
        // 보이도록 위로 당겨 크롭한다 (CENTER_CROP을 쓰면 아래쪽이 과하게 잘려 "시작하기"
        // 버튼과 입력창이 겹쳐 보이는 문제가 있었음)
        val mockupImage = ImageView(this).apply {
            setImageResource(R.drawable.tour6_chatbot_mockup)
            scaleType = ImageView.ScaleType.MATRIX
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, sdp(24).toFloat())
                }
            }
        }
        // 피그마 CSS(top: -25.17%)는 이미지 자체 높이가 아니라 "담는 틀"(이 뷰) 높이 기준이다.
        // 전에는 확대된 이미지 높이(800*scale) 기준으로 계산해서 실제보다 더 아래쪽을 보여줬고,
        // 그 결과 인사말 텍스트가 더 위로 당겨져 마스코트 배지와 겹쳐 보였다.
        mockupImage.doOnLayout { view ->
            val scale = view.width / 360f
            (view as ImageView).imageMatrix = Matrix().apply {
                setScale(scale, scale)
                postTranslate(0f, -0.2517f * view.height)
            }
        }
        root.addView(
            mockupImage,
            FrameLayout.LayoutParams(sdp(267), sdp(427)).apply {
                leftMargin = sdp(46)
                topMargin = sdp(288 - lift)
            }
        )
        root.addView(
            mascotBadge(),
            FrameLayout.LayoutParams(sdp(98), sdp(98)).apply {
                leftMargin = sdp(130)
                topMargin = sdp(227 - lift)
            }
        )

        val headline = spannable(
            "하단의" to false,
            " 추천 챗봇" to true,
            "을 통해 \n" to false,
            "경험하실 수 있습니다" to false
        )
        root.addView(headlineText(headline), FrameLayout.LayoutParams(matchParent, wrapContent).apply {
            topMargin = sdp(151 - lift)
        })
    }

    // 5페이지 하단 내비게이션 "추천" 아이콘 강조. 스크린샷 에셋 자체엔 테두리가 없어서
    // #DAFF9E 1dp 링을 코드에서 덧그린다(mascotBadge와 같은 패턴).
    private fun navHighlightBadge(): View {
        return FrameLayout(this).apply {
            addView(ImageView(this@TourActivity).apply {
                setImageResource(R.drawable.tour5_nav_highlight)
                clipToOutline = true
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        outline.setOval(0, 0, view.width, view.height)
                    }
                }
            }, FrameLayout.LayoutParams(sdp(76), sdp(76)))
            addView(View(this@TourActivity).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.TRANSPARENT)
                    setStroke(sdp(1), Color.parseColor("#DAFF9E"))
                }
            }, FrameLayout.LayoutParams(sdp(76), sdp(76)))
        }
    }

    // 피그마 node 2620:6501: 홈/추천 챗봇 FAB와 같은 구름 마스코트(ic_chatbot_badge, 배경 원 포함)를
    // #DAFF9E 1dp 테두리 링 안에 넣는다.
    private fun mascotBadge(): View {
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.TRANSPARENT)
                setStroke(sdp(1), Color.parseColor("#DAFF9E"))
            }
            addView(ImageView(this@TourActivity).apply {
                setImageResource(R.drawable.ic_chatbot_badge)
            }, FrameLayout.LayoutParams(sdp(94), sdp(94), Gravity.CENTER))
        }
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
        startActivity(
            Intent(this, TourActivity::class.java)
                .putExtra(EXTRA_PAGE, next)
                .putExtra(EXTRA_FORCE_SHOW, forceShow)
        )
        finish()
    }

    private fun goHome() {
        UserPreferencesStore.setTourCompleted(this)
        if (forceShow) {
            // 회원가입 직후 흐름: 세션 유무와 무관하게 항상 홈으로 보낸다.
            startActivity(Intent(this, HomeActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
            finish()
        } else {
            openDestination(startDestination(hasSession = AuthTokenStore.hasSession(), tourCompleted = true))
        }
    }

    private fun openDestination(destination: StartDestination) {
        val target = when (destination) {
            StartDestination.HOME -> HomeActivity::class.java
            StartDestination.LOGIN -> LoginActivity::class.java
            StartDestination.TOUR -> return
        }
        startActivity(Intent(this, target))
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
        const val EXTRA_FORCE_SHOW = "force_show"
    }
}

enum class StartDestination { HOME, LOGIN, TOUR }

// 앱 시작 분기. access token은 메모리에만 있으므로 세션 유무는 refresh token 기준이다.
// refresh token이 있으면 바로 홈으로 가고, 첫 보호 API 호출에서 TokenAuthenticator가 세션을 복구한다.
// 투어/온보딩 웰컴 화면은 더 이상 쓰지 않아 항상 건너뛴다(tourCompleted는 호환을 위해 남겨둠).
internal fun startDestination(hasSession: Boolean, tourCompleted: Boolean): StartDestination = when {
    hasSession -> StartDestination.HOME
    else -> StartDestination.LOGIN
}
