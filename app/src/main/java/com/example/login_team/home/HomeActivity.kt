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
import com.example.login_team.common.AvatarHelper
import com.example.login_team.common.ContentData
import com.example.login_team.common.TitleIdStore
import com.example.login_team.network.ApiClient
import com.example.login_team.network.HomeRecentRecord
import com.example.login_team.network.HomeRow
import com.example.login_team.home.detail.ContentDetailActivity
import com.example.login_team.common.ContentType
import com.example.login_team.home.detail.DramaDetailActivity
import com.example.login_team.home.detail.EpisodeArchiveActivity
import com.example.login_team.home.detail.HighlightListActivity
import com.example.login_team.home.detail.ReviewListActivity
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

    // setBlurAutoUpdate(true)는 root의 ViewTreeObserver에 붙어서, 화면에 떠 있는 동안 매 프레임
    // 블러를 다시 계산한다. onPause 없이 두면 다른 화면(추천/마이페이지 등)으로 나가는 전환
    // 애니메이션이 재생되는 동안에도 이 재계산이 계속 돌아 메인 스레드를 잡아먹는다 — 홈에서
    // 나갈 때만 버벅이던 원인. onPause에서 꺼서 전환 중 불필요한 작업을 막는다.
    private var blurOverlay: BlurView? = null

    // 인사말 닉네임: 로그인 시 캐시된 값으로 먼저 보여주고, onResume에서 GET /api/home으로 최신화한다.
    private var greetingNickname: String = AuthTokenStore.getNickname().orEmpty()

    // "지난 기록" 카드: GET /api/home의 recentRecord (최초 로드 전까지는 null → 빈 상태 표시).
    private var recentRecord: HomeRecentRecord? = null

    // onboardingStatus가 REQUIRED인 동안 홈을 그리면 바로 온보딩으로 다시 보내므로, 중복 이동만 막는다.
    private var redirectingToOnboarding = false

    // GET /api/home의 recommendedMovies/recommendedDramas. 최초 로드 전까지는 비어있고,
    // buildHome()이 이 상태를 "아직 추천 작품이 없어요" 빈 상태로 그린다(더미 포스터로 채우지 않음).
    private var recommendItems: List<ContentData> = emptyList()

    // ?layout=rows 응답의 홈 5줄(FRONT_HOME_EXPLORE.md). null이면 구버전 응답(rows 없음)이라
    // 위 recommendItems(합산 추천)로 그린다. 둘 다 null/비어있지 않게 유지되는 구버전 서버 대비다.
    private var homeRows: List<HomeRow>? = null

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

    override fun onPause() {
        super.onPause()
        // 다른 화면으로 넘어가는 전환 애니메이션 동안 블러 재계산이 계속 돌지 않도록 끈다.
        blurOverlay?.setBlurEnabled(false)
    }

    // 인사말·지난 기록·추천·온보딩 상태를 한 번의 호출로 받는다. 실패하면 마지막으로 받았던
    // 값(또는 최초 fallback 더미)을 그대로 유지한다.
    private fun loadHome() {
        lifecycleScope.launch {
            try {
                val prevTitleIds = TitleIdStore.getPrevTitleIds(this@HomeActivity)
                val response = ApiClient.service.getHome(
                    layout = "rows",
                    prevTitleIds = prevTitleIds.joinToString(",").ifBlank { null }
                )
                val data = if (response.isSuccessful) response.body()?.data else null
                if (data == null) {
                    Log.e("HomeActivity", "home API error: HTTP ${response.code()}")
                    return@launch
                }
                TitleIdStore.recordTitleIds(this@HomeActivity, data.rows.orEmpty().mapNotNull { it.titleId })

                // 신규/온보딩 미완료 사용자는 온보딩 플로우로 보내고 홈은 그리지 않는다.
                if (data.onboardingStatus == "REQUIRED" && !redirectingToOnboarding) {
                    redirectingToOnboarding = true
                    startActivity(Intent(this@HomeActivity, ContentPreferenceActivity::class.java))
                    finish()
                    return@launch
                }

                data.user?.nickname?.takeIf { it.isNotBlank() }?.let { greetingNickname = it }
                recentRecord = data.recentRecord
                // rows가 있으면(새 서버) 그것만 쓰고, 없으면(구버전 서버) 기존 합산 추천으로 그린다.
                homeRows = data.rows
                val items = (data.recommendedMovies + data.recommendedDramas).map { it.toContentData() }
                recommendItems = items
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

        val rows = homeRows
        if (rows != null) {
            // 새 서버(?layout=rows): status가 OK인 줄만 그린다. 줄 제목은 서버 문구를 그대로 쓴다
            // (닉네임·조사를 앱에서 붙이지 않는다). 홈 줄에는 엠티뷰가 없다.
            val okRows = rows.filter { it.status == "OK" && !it.title.isNullOrBlank() && it.items.isNotEmpty() }
            if (okRows.isEmpty()) {
                contentCol.addView(
                    sectionLabel("추천 콘텐츠", 16),
                    lpVertical(matchParent, wrapContent).apply { topMargin = sdp(24) }
                )
                contentCol.addView(
                    emptyRecommendSection(),
                    lpVertical(matchParent, sdp(120)).apply { topMargin = sdp(8) }
                )
            } else {
                okRows.forEach { row ->
                    contentCol.addView(
                        sectionLabel(row.title!!, 16),
                        lpVertical(matchParent, wrapContent).apply { topMargin = sdp(24) }
                    )
                    contentCol.addView(
                        recommendRow(row.items.map { it.toContentData() }, hasNavigation = true),
                        lpVertical(matchParent, wrapContent).apply { topMargin = sdp(8) }
                    )
                }
            }
        } else if (recommendItems.isEmpty()) {
            contentCol.addView(
                sectionLabel("추천 콘텐츠", 16),
                lpVertical(matchParent, wrapContent).apply { topMargin = sdp(24) }
            )
            contentCol.addView(
                emptyRecommendSection(),
                lpVertical(matchParent, sdp(120)).apply { topMargin = sdp(8) }
            )
        } else {
            contentCol.addView(
                sectionLabel("추천 콘텐츠", 16),
                lpVertical(matchParent, wrapContent).apply { topMargin = sdp(24) }
            )
            contentCol.addView(
                recommendRow(recommendItems, hasNavigation = true),
                lpVertical(matchParent, wrapContent).apply { topMargin = sdp(8) }
            )
        }
        scroll.addView(contentCol, ViewGroup.LayoutParams(matchParent, wrapContent))
        root.addView(scroll, FrameLayout.LayoutParams(matchParent, matchParent))

        // 블러 오버레이: 상태바 + 프로필 헤더 높이 전체
        // 기본은 INVISIBLE → 스크롤 시에만 등장 (1023-3030 디자인)
        val blurHeight = statusBarInset + sdp(9) + sdp(56)
        val overlay = statusBlurOverlay().apply { visibility = View.INVISIBLE }
        blurOverlay = overlay
        root.addView(
            overlay,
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
            overlay.visibility =
                if (scroll.scrollY > scrollThreshold) View.VISIBLE else View.INVISIBLE
        }

        NavBarHelper.attach(root, 0, navigationBarInset)

        // 플로팅 추가 버튼: 네비게이션 바 오른쪽 바로 위
        root.addView(addFab(), FrameLayout.LayoutParams(sdp(80), sdp(80), Gravity.BOTTOM or Gravity.END).apply {
            rightMargin = sdp(16)
            bottomMargin = navigationBarInset + sdp(104)
        })
    }

    // 피그마 node 2614:9472 / 1817:3962: 밝은 반투명 회색(#E7E7E7 70%) + 옅은 테두리(#E5E5E5) + 살짝 블러
    // 위에 구름 마스코트 아이콘(ic_chatbot_fab).
    private fun addFab(): View {
        val algorithm: BlurAlgorithm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RenderEffectBlur()
        } else {
            @Suppress("DEPRECATION")
            RenderScriptBlur(this)
        }
        return BlurView(this).apply {
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
            clipToOutline = true
            foreground = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.TRANSPARENT)
                setStroke(dpToPx(1), Color.parseColor("#E5E5E5"))
            }
            doOnAttach {
                setupWith(root, algorithm)
                    .setBlurRadius(2f)
                    .setBlurAutoUpdate(true)
                    .setOverlayColor(Color.argb(153, 231, 231, 231))
            }
            isClickable = true
            isFocusable = true
            addView(ImageView(this@HomeActivity).apply {
                setImageResource(R.drawable.ic_chatbot_fab)
            }, FrameLayout.LayoutParams(sdp(80), sdp(80), Gravity.CENTER))
            setOnClickListener {
                startActivity(Intent(this@HomeActivity, ChatbotActivity::class.java))
            }
        }
    }

    private fun dpToPx(v: Int) = (v * resources.displayMetrics.density).toInt()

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

            // 마이페이지와 같은 기본 프로필(AvatarHelper)을 쓴다 — 설정에서 사진을 고르거나
            // 소셜 로그인 사진이 오면 여기도 같은 캐시(AuthTokenStore.getDisplayAvatarUrl())를
            // 읽어 같이 바뀐다.
            addView(
                AvatarHelper.build(this@HomeActivity, sdp(48), sdp(2), AuthTokenStore.getDisplayAvatarUrl()),
                LinearLayout.LayoutParams(sdp(40), sdp(40)).apply { rightMargin = sdp(12) }
            )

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
        // 한줄평(총평)이 없으면 대체 문구 없이 그냥 숨긴다.
        val reviewText = content.description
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

    // TMDB·DB 추천이 모두 실패해 recommendedMovies/recommendedDramas가 둘 다 비어 온 경우에만
    // 보인다(정상 상황에서는 국내 인기작 폴백 덕분에 거의 발생하지 않음). emptyLastRecordCard()와
    // 같은 톤으로 맞춘다.
    private fun emptyRecommendSection(): View {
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
            }, FrameLayout.LayoutParams(sdp(110), sdp(112)).apply {
                gravity = Gravity.END
                rightMargin = sdp(8)
            })

            addView(TextView(this@HomeActivity).apply {
                text = "아직 추천할 작품이 없어요"
                setTextColor(Color.parseColor("#FEFEFE"))
                textSize = ssp(16)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }, FrameLayout.LayoutParams(wrapContent, wrapContent).apply {
                leftMargin = sdp(24)
                topMargin = sdp(24)
            })

            addView(TextView(this@HomeActivity).apply {
                text = "곧 취향에 맞는 작품을 준비할게요"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = ssp(12)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
            }, FrameLayout.LayoutParams(wrapContent, wrapContent).apply {
                leftMargin = sdp(24)
                topMargin = sdp(56)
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

            // 리뷰 텍스트 (2줄 말줄임, 피그마 h=25dp). 한줄평이 없으면 추가하지 않는다 — 다음
            // 요소(기록 보러가기 버튼)가 titleBlock 바로 아래 16dp로 자연스럽게 붙는다.
            if (reviewText.isNotBlank()) {
                addView(TextView(this@HomeActivity).apply {
                    text = reviewText
                    setTextColor(Color.parseColor("#E7E7E7"))
                    textSize = ssp(11)
                    typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                    includeFontPadding = false
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                }, lpVertical(matchParent, sdp(25)).apply { topMargin = sdp(16) })
            }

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
            setOnClickListener { goToMyRecord(content) }
        }
    }

    // "기록 보러가기"는 콘텐츠 상세가 아니라, 그 기록 종류의 더보기 목록 화면(회차별/총평/명장면)
    // 으로 바로 이동한다. recordType으로 어떤 더보기 화면인지만 판단한다.
    private fun goToMyRecord(content: HomeRecentRecord) {
        val lowerContentType = if (content.contentType == "MOVIE") "movie" else "drama"
        val releaseDateStr = content.releaseYear?.toString() ?: ""
        when (content.recordType) {
            "EPISODE" -> startActivity(Intent(this, EpisodeArchiveActivity::class.java).apply {
                putExtra("title", content.title)
                putExtra("releaseDate", releaseDateStr)
                putExtra("contentId", content.contentId)
                putExtra("posterUrl", content.posterUrl)
            })
            "OVERALL_REVIEW" -> startActivity(Intent(this, ReviewListActivity::class.java).apply {
                putExtra("title", content.title)
                putExtra("releaseDate", releaseDateStr)
                putExtra("contentType", lowerContentType)
                putExtra("contentId", content.contentId)
                putExtra("posterUrl", content.posterUrl)
            })
            "SCENE" -> startActivity(Intent(this, HighlightListActivity::class.java).apply {
                putExtra("title", content.title)
                putExtra("contentType", lowerContentType)
                putExtra("contentId", content.contentId)
            })
            else -> goToContentDetail(content)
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
            // 〈/〉 같은 전각 괄호가 안드로이드 기본 글꼴에서 오른쪽에 여백을 먹어서
            // "<작품명>을"처럼 조사 앞이 떨어져 보인다 — palt(없으면 halt)로 괄호 폭을 좁힌다.
            fontFeatureSettings = "palt"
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