package com.example.login_team.home

import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.TextUtils
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.view.doOnAttach
import androidx.lifecycle.lifecycleScope
import com.example.login_team.auth.ContentPreferenceActivity
import com.example.login_team.common.AuthTokenStore
import com.example.login_team.common.ContentData
import com.example.login_team.network.ApiClient
import com.example.login_team.network.HomeRecentRecord
import com.example.login_team.home.detail.ContentDetailActivity
import com.example.login_team.common.ContentType
import com.example.login_team.home.detail.DramaDetailActivity
import com.example.login_team.common.NavBarHelper
import com.example.login_team.common.RecordRepository
import com.example.login_team.explore.ExploreActivity
import com.example.login_team.network.toContentData
import com.example.login_team.R
import coil.load
import eightbitlab.com.blurview.BlurAlgorithm
import eightbitlab.com.blurview.BlurView
import eightbitlab.com.blurview.RenderEffectBlur
import eightbitlab.com.blurview.RenderScriptBlur
import kotlinx.coroutines.launch

class HomeActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0

    // 인사말 닉네임: 로그인 시 캐시된 값으로 먼저 보여주고, onResume에서 GET /api/home으로 최신화한다.
    private var greetingNickname: String = AuthTokenStore.getNickname().orEmpty()

    // "지난 기록" 카드: GET /api/home의 recentRecord (최초 로드 전까지는 null → 빈 상태 표시).
    private var recentRecord: HomeRecentRecord? = null

    // onboardingStatus가 REQUIRED인 동안 홈을 그리면 바로 온보딩으로 다시 보내므로, 중복 이동만 막는다.
    private var redirectingToOnboarding = false

    private val fallbackRecommendRows: List<List<ContentData>> = listOf(
        listOf(
            ContentData(
                "웰컴투 삼달리", "2023.12.02",
                "서울에서 성공한 사진작가 조삼달이 예상치 못한 사건으로 고향 제주 삼달리로 내려오며, 20년 전 자신을 위해 제주에 남은 첫사랑 엄용필과 다시 마주하게 되는 이야기",
                listOf("신혜선 (조삼달 역)", "지창욱 (엄용필 역)", "이봉련 (조영주 역)"),
                R.drawable.archive_watching_01, ContentType.TV
            ),
            ContentData(
                "구르미 그린 달빛", "2016.08.22",
                "여자의 몸으로 궁에 들어가 남장 내시가 된 홍라온이 세자 이영을 만나 금지된 사랑에 빠지는 달콤한 로맨스",
                listOf("박보검 (세자 이영 역)", "김유정 (홍라온 역)", "진영 (김윤성 역)"),
                R.drawable.archive_poster_04, ContentType.TV
            ),
            ContentData(
                "뷰티 인사이드", "2018.10.01",
                "매일 아침 자고 일어나면 나이·성별·국적이 모두 다른 사람으로 바뀌는 한세계가, 언제나 같은 얼굴로 자신을 알아봐 주는 노주한을 사랑하게 되는 이야기",
                listOf("이민기 (한세계 역)", "서현진 (노주한 역)", "이다희 (강사라 역)"),
                R.drawable.archive_watching_03, ContentType.TV
            ),
            ContentData(
                "웰컴투 삼달리", "2023.12.02",
                "서울에서 성공한 사진작가 조삼달이 예상치 못한 사건으로 고향 제주 삼달리로 내려오며, 20년 전 자신을 위해 제주에 남은 첫사랑 엄용필과 다시 마주하게 되는 이야기",
                listOf("신혜선 (조삼달 역)", "지창욱 (엄용필 역)", "이봉련 (조영주 역)"),
                R.drawable.archive_poster_01, ContentType.TV
            ),
            ContentData(
                "치즈인더트랩", "2016.01.04",
                "평범한 대학생 홍설과 완벽해 보이지만 알 수 없는 선배 유정의 달콤쌉싸름한 연애 이야기",
                listOf("박해진 (유정 역)", "김고은 (홍설 역)", "서강준 (백인호 역)"),
                R.drawable.archive_poster_06, ContentType.TV
            )
        ),
        listOf(
            ContentData(
                "도깨비", "2016.12.02",
                "죽지 못해 고통받는 도깨비와 죽었다가 살아난 신부, 기억을 잃은 저승사자의 기구하고 낭만적인 이야기",
                listOf("공유 (도깨비 역)", "김고은 (지은탁 역)", "이동욱 (저승사자 역)"),
                R.drawable.archive_poster_02, ContentType.TV
            ),
            ContentData(
                "무빙", "2023.08.09",
                "자신의 능력을 숨기고 살아온 초능력자 부모 밑에서 태어난 아이들의 성장과 사랑, 그 배경에 숨겨진 비밀",
                listOf("조인성 (장주원 역)", "한효주 (이미현 역)", "류승룡 (Frank 역)"),
                R.drawable.archive_poster_05, ContentType.TV
            ),
            ContentData(
                "왕과사는남자", "2026.03.04",
                "\"나는 이제 어디로 갑니까…\" 계유정난이 조선을 뒤흔들고 어린 왕 이홍위는 왕위에서 쫓겨나 유배길에 오른다. 한편, 강원도 영월 산골 마을 광천골의 촌장 엄흥도는 마을 사람들을 위해 노력하지만, 부푼 꿈으로 맞이한 이는 왕위에서 쫓겨난 이홍위였다. 1457년 청령포, 역사가 지우려 했던 이야기.",
                listOf("박지훈 (이홍위 역)", "유해진 (엄흥도 역)", "유지태 (한명회 역)"),
                R.drawable.poster_wanggwa_sanun_namja, ContentType.MOVIE
            ),
            ContentData(
                "이태원 클라쓰", "2020.01.31",
                "전과자 신분으로 이태원에 포차를 열고 복수와 성공을 향해 달려가는 청년의 뜨거운 반란 이야기",
                listOf("박서준 (박새로이 역)", "김다미 (조이서 역)", "유재명 (장가 역)"),
                R.drawable.archive_poster_11, ContentType.TV
            ),
            ContentData(
                "무빙", "2023.08.09",
                "자신의 능력을 숨기고 살아온 초능력자 부모 밑에서 태어난 아이들의 성장과 사랑, 그 배경에 숨겨진 비밀",
                listOf("조인성 (장주원 역)", "한효주 (이미현 역)", "류승룡 (Frank 역)"),
                R.drawable.archive_watching_02, ContentType.TV
            )
        ),
        listOf(
            ContentData(
                "뷰티 인사이드", "2018.10.01",
                "매일 아침 자고 일어나면 나이·성별·국적이 모두 다른 사람으로 바뀌는 한세계가, 언제나 같은 얼굴로 자신을 알아봐 주는 노주한을 사랑하게 되는 이야기",
                listOf("이민기 (한세계 역)", "서현진 (노주한 역)", "이다희 (강사라 역)"),
                R.drawable.archive_poster_07, ContentType.TV
            ),
            ContentData(
                "도도솔솔라라솔", "2020.09.28",
                "재능 있는 피아니스트와 낙천적인 청년의 웃고 울게 만드는 사랑 이야기",
                listOf("고아라 (구라라 역)", "이재욱 (선우준 역)", "김주헌 (최재필 역)"),
                R.drawable.archive_watching_04, ContentType.TV
            ),
            ContentData(
                "사랑의 불시착", "2019.12.14",
                "패러글라이딩 사고로 북한에 불시착한 재벌 상속녀와 그녀를 지키려다 사랑하게 된 북한 장교의 사랑이야기",
                listOf("현빈 (리정혁 역)", "손예진 (윤세리 역)", "서지혜 (서단 역)"),
                R.drawable.archive_poster_10, ContentType.TV
            ),
            ContentData(
                "옷소매 붉은 끝동", "2021.11.12",
                "궁녀로서 자신만의 삶을 살고자 했던 성덕임과, 그녀를 사랑한 조선의 임금 정조의 애달프고 아름다운 사랑 이야기",
                listOf("이준호 (이산/정조 역)", "이세영 (성덕임 역)", "강훈 (오대환 역)"),
                R.drawable.archive_poster_08, ContentType.TV
            ),
            ContentData(
                "사랑의 불시착", "2019.12.14",
                "패러글라이딩 사고로 북한에 불시착한 재벌 상속녀와 그녀를 지키려다 사랑하게 된 북한 장교의 사랑이야기",
                listOf("현빈 (리정혁 역)", "손예진 (윤세리 역)", "서지혜 (서단 역)"),
                R.drawable.archive_watching_05, ContentType.TV
            )
        )
    )

    private var recommendRows: List<List<ContentData>> = fallbackRecommendRows

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        // 에지-투-에지: 콘텐츠가 상태바·내비게이션바 뒤까지 연장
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
                buildHome()
            }
            insets
        }
        buildHome()
        loadHome()
    }

    override fun onResume() {
        super.onResume()
        if (::root.isInitialized) buildHome()
        loadHome()
    }

    // 인사말·지난 기록·추천·온보딩 상태를 한 번의 호출로 받는다. 실패하면 마지막으로 받았던
    // 값(또는 최초 fallback 더미)을 그대로 유지한다.
    private fun loadHome() {
        lifecycleScope.launch {
            try {
                val response = ApiClient.service.getHome()
                val data = if (response.isSuccessful) response.body()?.data else null
                if (data == null) {
                    Log.e("HomeActivity", "home API error: HTTP ${response.code()}")
                    return@launch
                }

                // 신규/온보딩 미완료 사용자는 온보딩 플로우로 보내고 홈은 그리지 않는다.
                if (data.onboardingStatus == "REQUIRED" && !redirectingToOnboarding) {
                    redirectingToOnboarding = true
                    startActivity(Intent(this@HomeActivity, ContentPreferenceActivity::class.java))
                    finish()
                    return@launch
                }

                data.user?.nickname?.takeIf { it.isNotBlank() }?.let { greetingNickname = it }
                recentRecord = data.recentRecord
                val items = (data.recommendedMovies + data.recommendedDramas).map { it.toContentData() }
                if (items.isNotEmpty()) {
                    recommendRows = items.chunked(5)
                }
                if (::root.isInitialized) buildHome()
            } catch (e: Exception) {
                Log.e("HomeActivity", "home API error: ${e.message}", e)
            }
        }
    }

    private fun buildHome() {
        root.removeAllViews()
        root.setBackgroundColor(Color.parseColor("#212121"))

        // 그라디언트 배경 blob
        // 피그마: left=calc(41.67%+6px)=156dp, -translate-x-1/2 → 중심이 x=156dp에 위치
        // leftMargin = 156 - (594/2) = -141dp (음수로 왼쪽 화면 밖에서 시작)
        root.addView(gradientBlob(), FrameLayout.LayoutParams(sdp(594), sdp(546)).apply {
            topMargin = -sdp(107)
            gravity = Gravity.TOP
            leftMargin = -sdp(141)
        })

        // 스크롤 콘텐츠 (프로필 헤더 아래부터 시작)
        val profileAreaHeight = statusBarInset + sdp(9) + sdp(56) + sdp(16)
        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, 0, 0, navigationBarInset + sdp(96))
        }
        val contentCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(sdp(15), profileAreaHeight, sdp(15), 0)
        }

        contentCol.addView(
            sectionLabel("지난 기록을 확인해보세요!", 18),
            lpVertical(matchParent, wrapContent)
        )
        contentCol.addView(
            lastRecordCard(),
            lpVertical(matchParent, sdp(181)).apply { topMargin = sdp(16) }
        )

        recommendRows.forEachIndexed { rowIndex, row ->
            contentCol.addView(
                sectionLabel("추천 콘텐츠", 16),
                lpVertical(matchParent, wrapContent).apply { topMargin = sdp(24) }
            )
            contentCol.addView(
                recommendRow(row, hasNavigation = true),
                lpVertical(matchParent, wrapContent).apply { topMargin = sdp(8) }
            )
        }
        scroll.addView(contentCol, ViewGroup.LayoutParams(matchParent, wrapContent))
        root.addView(scroll, FrameLayout.LayoutParams(matchParent, matchParent))

        // 블러 오버레이: 상태바 + 프로필 헤더 높이 전체
        // 기본은 INVISIBLE → 스크롤 시에만 등장 (1023-3030 디자인)
        val blurHeight = statusBarInset + sdp(9) + sdp(56)
        val blurOverlay = statusBlurOverlay()
        blurOverlay.visibility = View.INVISIBLE
        root.addView(
            blurOverlay,
            FrameLayout.LayoutParams(matchParent, blurHeight).apply {
                gravity = Gravity.TOP
            }
        )

        // 프로필 헤더: 블러 뒤에 추가되어 항상 선명하게 고정
        root.addView(
            profileHeader(),
            FrameLayout.LayoutParams(matchParent, sdp(56)).apply {
                gravity = Gravity.TOP
                topMargin = statusBarInset + sdp(9)
                leftMargin = sdp(15)
                rightMargin = sdp(15)
            }
        )

        // 스크롤 감지: 스크롤 시작 시 블러 표시, 최상단 복귀 시 숨김
        val scrollThreshold = sdp(8)
        scroll.viewTreeObserver.addOnScrollChangedListener {
            blurOverlay.visibility =
                if (scroll.scrollY > scrollThreshold) View.VISIBLE else View.INVISIBLE
        }

        NavBarHelper.attach(root, 0, navigationBarInset)

        // 플로팅 추가 버튼: 네비게이션 바 오른쪽 바로 위
        root.addView(addFab(), FrameLayout.LayoutParams(sdp(80), sdp(80), Gravity.BOTTOM or Gravity.END).apply {
            rightMargin = sdp(16)
            bottomMargin = navigationBarInset + sdp(104)
        })
    }

    private fun addFab(): View {
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#58585D"))
            }
            isClickable = true
            isFocusable = true
            addView(ImageView(this@HomeActivity).apply {
                setImageResource(R.drawable.home_fab_mascot)
            }, FrameLayout.LayoutParams(sdp(70), sdp(71), Gravity.CENTER))
            setOnClickListener {
                startActivity(Intent(this@HomeActivity, ChatbotActivity::class.java))
            }
        }
    }

    // ─── 배경 그라디언트 blob ───
    // 피그마 SVG 분석: 두 개의 원형 라디얼 그라디언트 (viewBox 594x546)
    // Ellipse 1: cx=208.5, cy=208.5, r=208.5
    // Ellipse 2: cx=396.5, cy=348.5, r=197.5
    // 둘 다 #DAFF9E → transparent, opacity 0.7 × fill-opacity 0.6 × stop-opacity 0.3 = 약 13%
    private fun gradientBlob(): View {
        return object : View(this@HomeActivity) {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            // 색상 정의: 총 opacity = circle_opacity(0.7) × fill-opacity(0.6) × stop-opacity
            private val colorCenter = Color.argb(32, 0xDA, 0xFF, 0x9E)  // 0.7×0.6×0.3×255≈32
            private val colorMid    = Color.argb(16, 0xDA, 0xFF, 0x9E)  // 0.7×0.6×0.15×255≈16
            private val colorEdge   = Color.argb(0, 0x22, 0x22, 0x22)

            override fun onDraw(canvas: Canvas) {
                val s = width / 594f  // SVG viewBox 594×546 → 뷰 크기에 맞는 스케일

                // Ellipse 1: cx=208.5, cy=208.5, r=208.5
                paint.shader = RadialGradient(
                    208.5f * s, 208.5f * s, 208.5f * s,
                    intArrayOf(colorCenter, colorMid, colorEdge),
                    floatArrayOf(0f, 0.5913f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(208.5f * s, 208.5f * s, 208.5f * s, paint)

                // Ellipse 2: cx=396.5, cy=348.5, r=197.5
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

    // ─── 상단 상태바 블러 오버레이 ───
    private fun statusBlurOverlay(): BlurView {
        val algorithm: BlurAlgorithm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RenderEffectBlur()
        } else {
            @Suppress("DEPRECATION")
            (RenderScriptBlur(this))
        }
        return BlurView(this).apply {
            doOnAttach {
                setupWith(root, algorithm)
                    .setBlurRadius(2f)
                    .setBlurAutoUpdate(true)
                    .setOverlayColor(Color.argb(204, 33, 33, 33)) // #CC212121 (80% opacity)
            }
        }
    }

    // ─── 프로필 헤더 ───
    private fun profileHeader(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL

            addView(View(this@HomeActivity).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#DAFF9E"))
                }
            }, LinearLayout.LayoutParams(sdp(40), sdp(40)).apply { rightMargin = sdp(12) })

            addView(TextView(this@HomeActivity).apply {
                text = if (greetingNickname.isBlank()) "안녕하세요!" else "안녕하세요, ${greetingNickname}님"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = ssp(24)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                includeFontPadding = false
            })
        }
    }

    // ─── 지난 기록 카드 ───
    // GET /api/home의 recentRecord를 보여준다. 아직 못 불러왔거나 기록이 하나도 없으면
    // 빈 상태 카드를 보여준다 (더미 샘플을 항상 띄우지 않는다).
    private fun lastRecordCard(): View {
        val content = recentRecord ?: return emptyLastRecordCard()
        val date = RecordRepository.formatSavedAt(content.recentRecordAt ?: content.createdAt)
        val reviewText = content.description.ifBlank { "명장면·회차 기록을 확인해보세요" }
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = sdp(16).toFloat()
            }
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, sdp(16).toFloat())
                }
            }
            clipToOutline = true
            isClickable = true
            isFocusable = true
            setOnClickListener { goToContentDetail(content) }

            // 포스터 이미지 (우측, left=76dp부터 카드 끝까지)
            addView(ImageView(this@HomeActivity).apply {
                if (content.posterUrl != null) {
                    load(content.posterUrl) { crossfade(true); allowHardware(false) }
                } else {
                    setImageResource(R.drawable.last_record_poster)
                }
                scaleType = ImageView.ScaleType.CENTER_CROP
            }, FrameLayout.LayoutParams(matchParent, sdp(181)).apply {
                leftMargin = sdp(76)
            })

            // 포스터 위 좌→우 그라디언트 오버레이
            // 투명 끝을 Color.TRANSPARENT(검정) 대신 #3B3B3E의 투명 버전으로 사용해야
            // 검은 밴딩 없이 깨끗하게 페이드됨
            addView(View(this@HomeActivity).apply {
                background = GradientDrawable(
                    GradientDrawable.Orientation.LEFT_RIGHT,
                    intArrayOf(
                        Color.parseColor("#3B3B3E"),
                        Color.argb(0, 0x3B, 0x3B, 0x3E) // rgba(59,59,62,0) — 피그마와 동일
                    )
                )
            }, FrameLayout.LayoutParams(sdp(254), sdp(181)).apply {
                leftMargin = sdp(76)
            })

            // 텍스트 컬럼 (left=24dp, top=29dp, width=172dp)
            addView(
                lastRecordTextColumn(content.title, date, reviewText, content),
                FrameLayout.LayoutParams(sdp(172), wrapContent).apply {
                    leftMargin = sdp(24)
                    topMargin = sdp(29)
                }
            )
        }
    }

    // Figma: LogIn_Design node 2251:7047 ("아직 기록이 없어요" 홈 카드)
    private fun emptyLastRecordCard(): View {
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = sdp(16).toFloat()
            }
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, sdp(16).toFloat())
                }
            }
            clipToOutline = true

            addView(ImageView(this@HomeActivity).apply {
                setImageResource(R.drawable.home_empty_record_ghost)
            }, FrameLayout.LayoutParams(sdp(200), sdp(203)).apply {
                leftMargin = sdp(184)
                topMargin = sdp(-11)
            })

            addView(TextView(this@HomeActivity).apply {
                text = "아직 기록이 없어요"
                setTextColor(Color.parseColor("#FEFEFE"))
                textSize = ssp(18)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }, FrameLayout.LayoutParams(wrapContent, wrapContent).apply {
                leftMargin = sdp(24)
                topMargin = sdp(29)
            })

            addView(TextView(this@HomeActivity).apply {
                text = "보고 있는 작품의 감상을 남겨보세요"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = ssp(12)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
            }, FrameLayout.LayoutParams(wrapContent, wrapContent).apply {
                leftMargin = sdp(24)
                topMargin = sdp(60)
            })

            addView(TextView(this@HomeActivity).apply {
                text = "기록 시작하기"
                setTextColor(Color.BLACK)
                textSize = ssp(11)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#DAFF9E"))
                    cornerRadius = sdp(999).toFloat()
                }
                setPadding(sdp(12), sdp(8), sdp(12), sdp(8))
                isClickable = true
                isFocusable = true
                // 버튼 클릭 시 추천View로 이동 (Figma 주석)
                setOnClickListener {
                    startActivity(Intent(this@HomeActivity, ExploreActivity::class.java))
                }
            }, FrameLayout.LayoutParams(wrapContent, wrapContent).apply {
                leftMargin = sdp(24)
                topMargin = sdp(124)
            })
        }
    }

    private fun goToContentDetail(content: HomeRecentRecord) {
        val target = if (content.contentType == "MOVIE") {
            ContentDetailActivity::class.java
        } else {
            DramaDetailActivity::class.java
        }
        startActivity(
            Intent(this, target).apply {
                putExtra("title", content.title)
                putExtra("releaseDate", content.releaseYear?.toString() ?: "")
                putExtra("posterUrl", content.posterUrl)
                putExtra("contentId", content.contentId)
            }
        )
    }

    private fun lastRecordTextColumn(
        title: String,
        date: String,
        reviewText: String,
        content: HomeRecentRecord
    ): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL

            // 제목 블록 (title + date, gap 4dp)
            val titleBlock = LinearLayout(this@HomeActivity).apply {
                orientation = LinearLayout.VERTICAL

                addView(TextView(this@HomeActivity).apply {
                    text = title
                    setTextColor(Color.parseColor("#E7E7E7"))
                    textSize = ssp(18)
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    includeFontPadding = false
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                }, lpVertical(matchParent, wrapContent))

                addView(
                    dateEpisodeRow(date, content),
                    lpVertical(wrapContent, wrapContent).apply { topMargin = sdp(4) }
                )
            }
            addView(titleBlock, lpVertical(matchParent, wrapContent))

            // 리뷰 텍스트 (2줄 말줄임, 피그마 h=25dp)
            addView(TextView(this@HomeActivity).apply {
                text = reviewText
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = ssp(11)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
            }, lpVertical(matchParent, sdp(25)).apply { topMargin = sdp(16) })

            // "기록 보러가기" 버튼
            addView(goRecordButton(content), lpVertical(wrapContent, wrapContent).apply { topMargin = sdp(16) })
        }
    }

    private fun goRecordButton(content: HomeRecentRecord): TextView {
        return TextView(this).apply {
            text = "기록 보러가기"
            setTextColor(Color.BLACK)
            textSize = ssp(11)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#DAFF9E"))
                cornerRadius = sdp(999).toFloat()
            }
            setPadding(sdp(12), sdp(8), sdp(12), sdp(8))
            isClickable = true
            isFocusable = true
            setOnClickListener { goToContentDetail(content) }
        }
    }

    // ─── 추천 콘텐츠 가로 스크롤 행 ───
    private fun recommendRow(items: List<ContentData>, hasNavigation: Boolean): HorizontalScrollView {
        return HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            val row = LinearLayout(this@HomeActivity).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            items.forEachIndexed { idx, content ->
                row.addView(ImageView(this@HomeActivity).apply {
                    if (content.posterUrl != null) {
                        load(content.posterUrl) { crossfade(true); allowHardware(false) }
                    } else {
                        setImageResource(content.posterRes)
                    }
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#303033"))
                        cornerRadius = sdp(12).toFloat()
                    }
                    clipToOutline = true
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: Outline) {
                            outline.setRoundRect(0, 0, view.width, view.height, sdp(12).toFloat())
                        }
                    }
                    if (hasNavigation) {
                        setOnClickListener {
                            val target = if (content.type == ContentType.MOVIE) {
                                ContentDetailActivity::class.java
                            } else {
                                DramaDetailActivity::class.java
                            }
                            startActivity(
                                Intent(this@HomeActivity, target).apply {
                                    putExtra("title", content.title)
                                    putExtra("releaseDate", content.releaseDate)
                                    putExtra("description", content.description)
                                    putStringArrayListExtra("cast", ArrayList(content.cast))
                                    putExtra("posterRes", content.posterRes)
                                    putExtra("posterUrl", content.posterUrl)
                                    putExtra("contentId", content.contentId)
                                }
                            )
                        }
                    }
                }, LinearLayout.LayoutParams(sdp(102), sdp(150)).apply {
                    if (idx > 0) leftMargin = sdp(12)
                })
            }
            addView(row, ViewGroup.LayoutParams(wrapContent, wrapContent))
        }
    }

    // ─── 섹션 제목 ───
    private fun sectionLabel(text: String, sp: Int): TextView {
        return TextView(this).apply {
            this.text = text
            setTextColor(Color.parseColor("#E7E7E7"))
            textSize = ssp(sp)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
        }
    }

    private fun label(text: String, sp: Int): TextView {
        return TextView(this).apply {
            this.text = text
            setTextColor(Color.parseColor("#E7E7E7"))
            textSize = ssp(sp)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            includeFontPadding = false
        }
    }

    // 드라마이고 회차 정보가 있으면 "날짜 ㆍ N화"로, 그 외(영화 등)에는 날짜만 보여준다.
    private fun dateEpisodeRow(date: String, content: HomeRecentRecord): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL

            addView(label(date, 11), lpVertical(wrapContent, wrapContent))

            val episodeNumber = content.episodeNumber
            if (content.contentType != "MOVIE" && episodeNumber != null) {
                addView(label("ㆍ", 10), lpVertical(wrapContent, wrapContent).apply {
                    leftMargin = sdp(2); rightMargin = sdp(2)
                })
                addView(label("${episodeNumber}화", 11), lpVertical(wrapContent, wrapContent))
            }
        }
    }

    private fun lpVertical(w: Int, h: Int) = LinearLayout.LayoutParams(w, h)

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