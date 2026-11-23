package com.example.login_team.explore

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.VelocityTracker
import android.view.View
import android.view.ViewConfiguration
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
import androidx.core.view.doOnNextLayout
import androidx.lifecycle.lifecycleScope
import coil.imageLoader
import coil.load
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.login_team.R
import com.example.login_team.common.AuthRepository
import com.example.login_team.common.AuthTokenStore
import com.example.login_team.common.NavBarHelper
import com.example.login_team.common.OttLogos
import com.example.login_team.common.RecordRepository
import com.example.login_team.common.TitleIdStore
import com.example.login_team.home.ChatbotActivity
import com.example.login_team.home.detail.ContentDetailActivity
import com.example.login_team.home.detail.DramaDetailActivity
import com.example.login_team.network.ApiClient
import com.example.login_team.network.ExploreItem
import eightbitlab.com.blurview.BlurAlgorithm
import eightbitlab.com.blurview.BlurView
import eightbitlab.com.blurview.RenderEffectBlur
import eightbitlab.com.blurview.RenderScriptBlur
import kotlin.math.abs
import kotlinx.coroutines.launch

// 한 번에 한 칸씩만 넘어가는 스냅 캐러셀 (기본 HorizontalScrollView의 관성 스크롤을 끄고
// 터치를 뗄 때 드래그 방향으로 정확히 한 아이템만 이동시킨다)
private class SnapHorizontalScrollView(context: Context) : HorizontalScrollView(context) {
    var centers: List<Int> = emptyList()
    var onIndexChanged: ((Int) -> Unit)? = null
    var currentIndex = 0
        private set
    private var downX = 0f
    private var dragged = false
    private var velocityTracker: VelocityTracker? = null
    private val touchSlop = ViewConfiguration.get(context).scaledTouchSlop
    // 빠르게 휙 넘기면(fling) 손가락이 실제로 움직인 거리(dx)는 짧을 수 있다 — 관성 스크롤을
    // 꺼둬서 그 거리만 보면 "스와이프가 안 먹는다"고 느껴진다. 속도도 같이 봐서 짧고 빠른
    // 스와이프도 한 칸 넘어가게 한다. 기본 최소 플링 속도보다도 낮춰서(0.6배) 약하게 스와이프해도
    // (특히 엄지 각도상 더 약해지기 쉬운 방향도) 한 칸 넘어가게 한다.
    private val flingVelocity = ViewConfiguration.get(context).scaledMinimumFlingVelocity * 0.6f

    override fun fling(velocityX: Int) {
        // 기본 관성 스크롤 비활성화: 스냅은 onTouchEvent의 ACTION_UP에서만 결정한다
    }

    // 포스터 카드가 클릭 가능해서, 스와이프 시작 지점이 카드 위(화면 대부분)면 ACTION_DOWN을
    // 그 카드가 먼저 가져가 버려 이 뷰의 onTouchEvent가 DOWN을 못 받는 경우가 있었다 — 그러면
    // downX가 초기화되지 않아 드래그 거리(dx)가 "이동 거리"가 아니라 "뗀 지점의 좌표" 자체가
    // 돼버려서, 카드 사이 좁은 여백에서 시작할 때만 "운 좋게" 스와이프가 먹혔다. dispatchTouchEvent는
    // 어떤 자식이 가져가든 상관없이 항상 호출되므로 위치/속도 추적을 여기서 한다.
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                dragged = false
                velocityTracker?.recycle()
                velocityTracker = VelocityTracker.obtain()
                // 이 캐러셀이 세로 ScrollView 안에 있어서, 이걸 안 해두면 빠른 스와이프 중간에
                // 바깥 세로 스크롤이 터치를 가로채 제스처가 둘로 쪼개진다 — 한 번 스와이프했는데
                // 쪼개진 각 조각이 따로 ACTION_UP으로 끝나 한 칸씩 두세 번 넘어가 버렸다.
                requestDisallowParentIntercept(true)
            }
            MotionEvent.ACTION_MOVE -> if (!dragged && abs(ev.x - downX) > touchSlop) dragged = true
        }
        velocityTracker?.addMovement(ev)
        return super.dispatchTouchEvent(ev)
    }

    override fun onInterceptTouchEvent(ev: MotionEvent): Boolean {
        // 가로로 끌었다고 확정되면(dragged) 카드의 클릭 처리보다 이 캐러셀이 제스처를 가져간다.
        // 그래야 스와이프 시작 지점이 카드 위여도 항상 스와이프로 인식된다.
        if (dragged) return true
        return super.onInterceptTouchEvent(ev)
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        val result = super.onTouchEvent(ev)
        if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
            requestDisallowParentIntercept(false)
            var target = currentIndex
            var wrapped = false
            if (dragged) {
                velocityTracker?.computeCurrentVelocity(1000)
                val vx = velocityTracker?.xVelocity ?: 0f
                val dx = ev.x - downX
                val forward = dx < -10 || vx < -flingVelocity
                val backward = dx > 10 || vx > flingVelocity
                // 마지막 카드에서 더 넘기면 처음으로, 첫 카드에서 반대로 넘기면 마지막으로 — 끝에서
                // "더 안 넘어가는" 느낌 대신 계속 도는 캐러셀처럼 보이게 한다.
                if (forward) {
                    if (currentIndex < centers.size - 1) {
                        target = currentIndex + 1
                    } else {
                        target = 0
                        wrapped = true
                    }
                } else if (backward) {
                    if (currentIndex > 0) {
                        target = currentIndex - 1
                    } else {
                        target = centers.size - 1
                        wrapped = true
                    }
                }
            }
            velocityTracker?.recycle()
            velocityTracker = null
            // 끝에서 처음으로(또는 그 반대로) 되돌아갈 땐 전체 줄을 가로질러 스크롤하는 대신
            // 바로 그 자리로 이동시켜 "루프"처럼 보이게 한다.
            snapTo(target, animate = !wrapped)
        }
        return result
    }

    fun snapTo(index: Int, animate: Boolean = true) {
        if (centers.isEmpty()) return
        val clamped = index.coerceIn(0, centers.size - 1)
        val changed = clamped != currentIndex
        currentIndex = clamped
        val willRefocus = changed || !animate
        // 포커스가 바뀌면(willRefocus) 곧바로 onIndexChanged → applyFocusSize가 카드 크기를
        // 바꾸고 재중앙정렬(recenterOnCurrent)까지 한 번 더 애니메이션으로 움직인다. 그런데 지금
        // scrollToCenter는 아직 리사이즈 전 좌표라 "맞는 자리"가 아니다 — 이걸 애니메이션으로
        // 보여주면 "틀린 자리로 한 번 움직였다가 바로 또 움직이는" 이중 점프가 생겨서 카드가
        // 두세 개 건너뛰는 것처럼 보였다. 바뀔 때는 여기서 즉시 이동만 해두고, 눈에 보이는
        // 애니메이션은 뒤이은 재중앙정렬 쪽에서 한 번만 하게 한다. 스와이프가 기준에 못 미쳐
        // 제자리로 되돌아가는 경우(willRefocus=false)만 지금 애니메이션을 보여준다.
        scrollToCenter(clamped, animate = animate && !willRefocus)
        if (willRefocus) onIndexChanged?.invoke(clamped)
    }

    // 포커스된 포스터가 실제로 커져서(centers) 레이아웃이 바뀐 뒤 스크롤 위치만 다시 맞춘다.
    // currentIndex를 바꾸지 않고 콜백도 부르지 않아서, onIndexChanged 안에서 호출해도
    // 재귀/중복 호출이 생기지 않는다.
    fun recenterOnCurrent(animate: Boolean) {
        if (centers.isEmpty()) return
        scrollToCenter(currentIndex, animate)
    }

    private fun scrollToCenter(index: Int, animate: Boolean) {
        val maxScroll = ((getChildAt(0)?.width ?: 0) - width).coerceAtLeast(0)
        val target = (centers[index] - width / 2).coerceIn(0, maxScroll)
        if (animate) smoothScrollTo(target, 0) else scrollTo(target, 0)
    }

    private fun requestDisallowParentIntercept(disallow: Boolean) {
        var p = parent
        while (p != null) {
            p.requestDisallowInterceptTouchEvent(disallow)
            p = p.parent
        }
    }
}

class ExploreActivity : AppCompatActivity() {

    private data class PosterItem(
        val posterRes: Int,
        val width: Int,
        val height: Int,
        val posterUrl: String? = null,
        val contentId: Int = 0,
        val contentType: String? = null,
        val title: String = "",
        val releaseDate: String = "",
        val description: String = "",
        val reason: String? = null,
        // AVAILABLE / UNKNOWN / null(ottFilterApplied=false일 때 배지 없음)
        val ottStatus: String? = null,
        val ottNames: List<String> = emptyList()
    )

    private fun ExploreItem.toPosterItem(width: Int, height: Int) = PosterItem(
        posterRes = 0,
        width = width,
        height = height,
        posterUrl = posterUrl,
        contentId = contentId,
        contentType = contentType,
        title = title,
        releaseDate = releaseDate?.replace("-", ".") ?: releaseYear?.toString() ?: "",
        description = overview ?: "",
        reason = reason,
        ottStatus = ottStatus,
        ottNames = ottNames
    )

    private data class SectionUi(val title: String, val items: List<PosterItem>, val isHero: Boolean)

    // 서버 응답이 오기 전까지는 더미 포스터를 보여주지 않는다(빈 섹션으로 둔다).
    // status가 OK인 섹션만 담는다(FRONT_HOME_EXPLORE.md 3-1). 첫 번째가 히어로 캐러셀.
    private var displaySections: List<SectionUi> = emptyList()
    private var contentsLoaded = false
    // 기록이 하나도 없을 때만 하단 엠티뷰를 보여준다. 확인 전엔 true로 둬서(엠티뷰 숨김)
    // 기록이 있는 사용자 화면에 잠깐 떴다 사라지는 깜빡임을 막는다.
    private var hasAnyRecords = true

    private lateinit var root: FrameLayout
    private lateinit var heroImageView: ImageView
    private var statusBarInset = 0
    private var navigationBarInset = 0
    // 인사말과 동일하게 로그인 시 캐시된 닉네임으로 먼저 보여주고, onResume에서 /auth/me로 최신화한다.
    private var greetingNickname: String = AuthTokenStore.getNickname().orEmpty()
    private val heroUpdateHandler = Handler(Looper.getMainLooper())
    private var pendingHeroItem: PosterItem? = null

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
        loadRecommendedContents()
        loadHasAnyRecords()
    }

    // 명장면/총평/회차 기록이 하나라도 있는 콘텐츠가 있는지 확인한다. getRecordedContents()는
    // 이미 아카이빙 화면에서 쓰는, 기록이 있는 콘텐츠만 모아 주는 API라 이걸로 판단한다
    // (추천 응답의 recordStatus는 취향 선택만으로도 섹션이 채워져 신뢰할 수 없었다).
    private fun loadHasAnyRecords() {
        lifecycleScope.launch {
            hasAnyRecords = RecordRepository.getRecordedContents().isNotEmpty()
            if (::root.isInitialized) buildUI()
        }
    }

    override fun onResume() {
        super.onResume()
        refreshGreeting()
        // 기록 화면에서 돌아왔을 때 방금 남긴 기록이 바로 반영되게(엠티뷰가 안 사라지는 문제 방지).
        loadHasAnyRecords()
        // 마이페이지에서 자주 쓰는 OTT를 바꾸고 돌아왔을 때도 그 선택이 바로 반영되게
        // (onCreate에서만 불렀으면 이 화면이 백스택에 남아있는 동안은 재조회가 안 됨).
        loadRecommendedContents()
    }

    // 실패하면 마지막 값(로그인 시 캐시된 닉네임)을 그대로 유지한다.
    private fun refreshGreeting() {
        lifecycleScope.launch {
            val result = AuthRepository.getMe()
            if (result is AuthRepository.AuthResult.Success) {
                result.data.nickname?.takeIf { it.isNotBlank() }?.let {
                    if (it != greetingNickname) {
                        greetingNickname = it
                        if (::root.isInitialized) buildUI()
                    }
                }
            }
        }
    }

    private fun loadRecommendedContents() {
        lifecycleScope.launch {
            try {
                val prevTitleIds = TitleIdStore.getPrevTitleIds(this@ExploreActivity)
                val response = ApiClient.service.getExploreRecommendations(
                    prevTitleIds = prevTitleIds.joinToString(",").ifBlank { null }
                )
                val data = if (response.isSuccessful) response.body()?.data else null
                if (data == null) {
                    Log.e("ExploreActivity", "explore API error: HTTP ${response.code()}")
                    displaySections = emptyList()
                    return@launch
                }
                val newTitleIds = data.sections.mapNotNull { it.titleId } + listOfNotNull(data.header?.titleId)
                TitleIdStore.recordTitleIds(this@ExploreActivity, newTitleIds)

                // status가 OK인 섹션만, 순서 그대로 그린다. 첫 섹션은 히어로 캐러셀(큰 포스터),
                // 나머지는 가로 줄(작은 포스터)이다.
                val okSections = data.sections.filter {
                    it.status == "OK" && !it.title.isNullOrBlank() && it.items.isNotEmpty()
                }
                displaySections = okSections.mapIndexed { idx, s ->
                    val isHero = idx == 0
                    SectionUi(
                        title = s.title!!,
                        items = s.items.map {
                            if (isHero) it.toPosterItem(width = 232, height = 332)
                            else it.toPosterItem(width = 102, height = 153)
                        },
                        isHero = isHero
                    )
                }
            } catch (e: Exception) {
                Log.e("ExploreActivity", "explore API error: ${e.message}", e)
                displaySections = emptyList()
            } finally {
                contentsLoaded = true
                if (::root.isInitialized) buildUI()
            }
        }
    }

    private fun buildUI() {
        root.removeAllViews()

        // 상단 블러 히어로 배경 (고정, 포커스된 포스터에 맞춰 교체됨)
        root.addView(heroBackground(), FrameLayout.LayoutParams(matchParent, sdp(515), Gravity.TOP))
        val heroItems = displaySections.firstOrNull { it.isHero }?.items.orEmpty()
        heroItems.getOrElse(1) { heroItems.firstOrNull() }?.let { updateHeroPoster(it) }

        // 스크롤 콘텐츠
        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, statusBarInset + sdp(72), 0, navigationBarInset + sdp(96))
        }
        val contentCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        displaySections.forEachIndexed { idx, sec ->
            contentCol.addView(
                section(
                    sec.title, if (sec.isHero) 18 else 16, sec.items,
                    centerTitle = sec.isHero, snap = sec.isHero, initialIndex = if (sec.isHero) 1 else 0,
                    onFocusChange = if (sec.isHero) ::scheduleHeroUpdate else null
                ),
                lpVertical(matchParent, wrapContent).apply {
                    topMargin = if (idx == 0) 0 else sdp(31)
                }
            )
        }

        // 기록이 하나도 없을 때만 페이지 맨 아래에 보여준다.
        if (!hasAnyRecords) {
            contentCol.addView(
                recordRequiredCard(),
                lpVertical(matchParent, wrapContent).apply {
                    topMargin = if (displaySections.isEmpty()) 0 else sdp(31)
                    leftMargin = sdp(16); rightMargin = sdp(16)
                }
            )
        }

        scroll.addView(contentCol, ViewGroup.LayoutParams(matchParent, wrapContent))
        root.addView(scroll, FrameLayout.LayoutParams(matchParent, matchParent))

        // 헤더 뒤 블러: 홈 화면처럼 스크롤이 헤더 아래를 지나갈 때만 나타나 항상 선명하게 고정된 것처럼 보이게 함
        val headerBlurHeight = statusBarInset + sdp(56)
        val headerBlur = headerBlurOverlay()
        headerBlur.visibility = View.INVISIBLE
        root.addView(headerBlur, FrameLayout.LayoutParams(matchParent, headerBlurHeight, Gravity.TOP))

        // 헤더 (고정, 블러 위에 항상 선명하게)
        root.addView(header(), FrameLayout.LayoutParams(matchParent, sdp(56), Gravity.TOP).apply {
            topMargin = statusBarInset
        })

        val scrollThreshold = sdp(8)
        scroll.viewTreeObserver.addOnScrollChangedListener {
            headerBlur.visibility = if (scroll.scrollY > scrollThreshold) View.VISIBLE else View.INVISIBLE
        }

        NavBarHelper.attach(root, 3, navigationBarInset)

        // 플로팅 챗봇 버튼: 홈 화면과 동일한 위치/동작
        root.addView(chatbotFab(), FrameLayout.LayoutParams(sdp(80), sdp(80), Gravity.BOTTOM or Gravity.END).apply {
            rightMargin = sdp(16)
            bottomMargin = navigationBarInset + sdp(104)
        })
    }

    // 피그마 node 2614:9472 / 1817:3962: 밝은 반투명 회색(#E7E7E7 70%) + 옅은 테두리(#E5E5E5) + 살짝 블러
    // 위에 구름 마스코트 아이콘(ic_chatbot_fab).
    private fun chatbotFab(): View {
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
                setStroke(sdp(1), Color.parseColor("#E5E5E5"))
            }
            doOnAttach {
                val algorithm: BlurAlgorithm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    RenderEffectBlur()
                } else {
                    @Suppress("DEPRECATION")
                    RenderScriptBlur(this@ExploreActivity)
                }
                setupWith(root, algorithm)
                    .setBlurRadius(2f)
                    .setBlurAutoUpdate(true)
                    .setOverlayColor(Color.argb(153, 231, 231, 231))
            }
            isClickable = true
            isFocusable = true
            addView(ImageView(this@ExploreActivity).apply {
                setImageResource(R.drawable.ic_chatbot_fab)
            }, FrameLayout.LayoutParams(sdp(80), sdp(80), Gravity.CENTER))
            setOnClickListener {
                startActivity(Intent(this@ExploreActivity, ChatbotActivity::class.java))
            }
        }
    }

    private fun headerBlurOverlay(): BlurView {
        return BlurView(this).apply {
            doOnAttach {
                val algorithm: BlurAlgorithm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    RenderEffectBlur()
                } else {
                    @Suppress("DEPRECATION")
                    RenderScriptBlur(this@ExploreActivity)
                }
                setupWith(root, algorithm)
                    .setBlurRadius(2f)
                    .setBlurAutoUpdate(true)
                    .setOverlayColor(Color.argb(204, 33, 33, 33))
            }
        }
    }

    // 리소스별로 미리 블러 처리한 비트맵 캐시 — 실시간 블러 합성 중 원본이 잠깐 선명하게
    // 비치는 프레임이 생기지 않도록, 애초에 흐린 비트맵만 ImageView에 올린다.
    private val blurredBitmapCache = mutableMapOf<Int, Bitmap>()
    private val blurredUrlCache = mutableMapOf<String, Bitmap>()

    private fun blurredBitmap(res: Int): Bitmap {
        blurredBitmapCache[res]?.let { return it }
        val src = BitmapFactory.decodeResource(resources, res)
        // 로컬 리소스에서 직접 디코드한 비트맵이라 우리가 전적으로 소유함 -> 다운스케일 후 즉시 회수 가능
        val blurred = downscaleAndBlur(src, recycleSrc = true)
        blurredBitmapCache[res] = blurred
        return blurred
    }

    private suspend fun blurredBitmapFromUrl(url: String): Bitmap? {
        blurredUrlCache[url]?.let { return it }
        return try {
            val request = ImageRequest.Builder(this).data(url).allowHardware(false).build()
            val result = imageLoader.execute(request)
            // Coil 메모리 캐시가 소유한 비트맵이라 recycle 하면 안 됨
            val src = ((result as? SuccessResult)?.drawable as? BitmapDrawable)?.bitmap ?: return null
            val blurred = downscaleAndBlur(src, recycleSrc = false)
            blurredUrlCache[url] = blurred
            blurred
        } catch (e: Exception) {
            Log.e("ExploreActivity", "blur url error: ${e.message}", e)
            null
        }
    }

    private fun downscaleAndBlur(src: Bitmap, recycleSrc: Boolean): Bitmap {
        val targetWidth = 120
        val targetHeight = (src.height.toFloat() / src.width * targetWidth).toInt().coerceAtLeast(1)
        val down = Bitmap.createScaledBitmap(src, targetWidth, targetHeight, true)
        if (recycleSrc && down !== src) src.recycle()
        val blurred = boxBlur(down, radius = 6, passes = 3)
        if (blurred !== down) down.recycle()
        return blurred
    }

    private fun boxBlur(src: Bitmap, radius: Int, passes: Int): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        repeat(passes) {
            boxBlurPass(pixels, w, h, radius, horizontal = true)
            boxBlurPass(pixels, w, h, radius, horizontal = false)
        }
        return Bitmap.createBitmap(pixels, w, h, Bitmap.Config.ARGB_8888)
    }

    private fun boxBlurPass(pixels: IntArray, w: Int, h: Int, radius: Int, horizontal: Boolean) {
        val temp = pixels.copyOf()
        val outerLimit = if (horizontal) h else w
        val innerLimit = if (horizontal) w else h
        for (outer in 0 until outerLimit) {
            for (inner in 0 until innerLimit) {
                var a = 0; var r = 0; var g = 0; var b = 0; var count = 0
                for (d in -radius..radius) {
                    val sample = (inner + d).coerceIn(0, innerLimit - 1)
                    val index = if (horizontal) outer * w + sample else sample * w + outer
                    val p = temp[index]
                    a += (p ushr 24) and 0xFF
                    r += (p ushr 16) and 0xFF
                    g += (p ushr 8) and 0xFF
                    b += p and 0xFF
                    count++
                }
                val index = if (horizontal) outer * w + inner else inner * w + outer
                pixels[index] = ((a / count) shl 24) or ((r / count) shl 16) or ((g / count) shl 8) or (b / count)
            }
        }
    }

    private fun heroBackground(): View {
        heroImageView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        val tint = View(this).apply {
            setBackgroundColor(Color.argb(90, 33, 33, 33))
        }
        // 아래로 갈수록 배경색(#212121)에 자연스럽게 섞여 경계선이 보이지 않도록 페이드 처리
        val fade = View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TOP_BOTTOM,
                intArrayOf(Color.TRANSPARENT, Color.parseColor("#212121"))
            )
        }
        return FrameLayout(this).apply {
            addView(heroImageView, FrameLayout.LayoutParams(matchParent, matchParent))
            addView(tint, FrameLayout.LayoutParams(matchParent, matchParent))
            addView(fade, FrameLayout.LayoutParams(matchParent, matchParent))
        }
    }

    private fun scheduleHeroUpdate(item: PosterItem) {
        pendingHeroItem = item
        heroUpdateHandler.removeCallbacksAndMessages(null)
        heroUpdateHandler.postDelayed({
            pendingHeroItem?.let { updateHeroPoster(it) }
        }, 120)
    }

    private fun updateHeroPoster(item: PosterItem) {
        if (!::heroImageView.isInitialized) return
        val key: Any = item.posterUrl ?: item.posterRes
        if (heroImageView.tag == key) return
        heroImageView.tag = key
        heroImageView.animate().cancel()
        heroImageView.animate().alpha(0f).setDuration(150).withEndAction {
            if (item.posterUrl != null) {
                lifecycleScope.launch {
                    val bitmap = blurredBitmapFromUrl(item.posterUrl)
                    if (bitmap != null && heroImageView.tag == key) {
                        heroImageView.setImageBitmap(bitmap)
                    }
                    heroImageView.animate().cancel()
                    heroImageView.animate().alpha(1f).setDuration(150).start()
                }
            } else {
                heroImageView.setImageBitmap(blurredBitmap(item.posterRes))
                heroImageView.animate().cancel()
                heroImageView.animate().alpha(1f).setDuration(150).start()
            }
        }.start()
    }

    // 피그마 node 1125:4990: 타인 기반 추천 선택지를 없애고 "나를 위한 추천" 고정 타이틀만 보여준다.
    private fun header(): FrameLayout {
        return FrameLayout(this).apply {
            addView(TextView(this@ExploreActivity).apply {
                text = "나를 위한 추천"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = ssp(24)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }, FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.CENTER))
        }
    }

    // 기록이 하나도 없을 때(hasAnyRecords == false) 페이지 맨 아래 보여주는 엠티뷰.
    // 피그마 node 2573:6199(Frame 2137078077): 328x135 카드, 우상단에 고스트 일러스트가 살짝 넘치게 걸린다.
    private fun recordRequiredCard(): View {
        return FrameLayout(this).apply {
            minimumHeight = sdp(135)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = sdp(12).toFloat()
            }
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, sdp(12).toFloat())
                }
            }

            addView(ImageView(this@ExploreActivity).apply {
                setImageResource(R.drawable.home_empty_record_ghost)
            }, FrameLayout.LayoutParams(sdp(168), sdp(170), Gravity.TOP or Gravity.END).apply {
                topMargin = -sdp(17)
                rightMargin = -sdp(43)
            })

            addView(LinearLayout(this@ExploreActivity).apply {
                orientation = LinearLayout.VERTICAL
                addView(TextView(this@ExploreActivity).apply {
                    text = "아직 기록이 없어요"
                    setTextColor(Color.parseColor("#FEFEFE"))
                    textSize = ssp(18)
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    includeFontPadding = false
                }, LinearLayout.LayoutParams(wrapContent, wrapContent))
                addView(TextView(this@ExploreActivity).apply {
                    text = "기록을 남겨주시면 취향에 맞는\n작품을 추천해 드릴게요."
                    setTextColor(Color.parseColor("#E7E7E7"))
                    textSize = ssp(12)
                    includeFontPadding = false
                }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { topMargin = sdp(12) })
            }, FrameLayout.LayoutParams(sdp(168), wrapContent, Gravity.START or Gravity.CENTER_VERTICAL).apply {
                leftMargin = sdp(20)
            })
        }
    }

    private fun section(
        title: String, titleSp: Int, items: List<PosterItem>,
        centerTitle: Boolean = false, snap: Boolean = false, initialIndex: Int = 0,
        onFocusChange: ((PosterItem) -> Unit)? = null
    ): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // 히어로(snap) 캐러셀은 옆 포스터가 화면 양 끝까지 차야 해서(피그마 node 2573:6203)
            // 섹션 전체에 좌우 여백을 주지 않는다 — 제목에만 margin으로 넣고, 캐러셀은
            // posterRow 안에서 스크롤 패딩(clipToPadding=false)으로 처리한다.
            if (!snap) setPadding(sdp(16), 0, sdp(16), 0)
            addView(TextView(this@ExploreActivity).apply {
                text = title
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = ssp(titleSp)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                // 〈/〉 같은 전각 괄호가 안드로이드 기본 글꼴에서 오른쪽에 여백을 먹어서
                // "<작품명>을"처럼 조사 앞이 떨어져 보인다 — palt(없으면 halt)로 괄호 폭을 좁힌다.
                fontFeatureSettings = "palt"
                if (centerTitle) gravity = Gravity.CENTER_HORIZONTAL
            }, lpVertical(matchParent, wrapContent).apply {
                if (snap) {
                    leftMargin = sdp(16)
                    rightMargin = sdp(16)
                }
            })
            addView(
                posterRow(
                    items, snap = snap, initialIndex = initialIndex, onFocusChange = onFocusChange,
                    edgeInset = if (snap) sdp(16) else 0
                ),
                lpVertical(matchParent, wrapContent).apply { topMargin = sdp(16) }
            )
        }
    }

    private fun openContentDetail(item: PosterItem) {
        val target = if (item.contentType == "MOVIE") ContentDetailActivity::class.java else DramaDetailActivity::class.java
        startActivity(
            Intent(this, target).apply {
                putExtra("title", item.title)
                putExtra("releaseDate", item.releaseDate)
                putExtra("description", item.description)
                putExtra("posterUrl", item.posterUrl)
                putExtra("contentId", item.contentId)
            }
        )
    }

    // FRONT_HOME_EXPLORE.md 3-2: AVAILABLE(사용자가 고른 OTT에서 볼 수 있음)이면 그 OTT 로고를
    // 보여주고(이름이 로고 매핑에 없거나 빈 배열이면 배지 생략), UNKNOWN(아직 확인 전)이면
    // "확인 중" 배지, null(ottFilterApplied=false)이면 배지를 아예 넣지 않는다.
    private fun addOttBadge(parent: FrameLayout, item: PosterItem) {
        when (item.ottStatus) {
            "AVAILABLE" -> {
                val logoRes = item.ottNames.mapNotNull { OttLogos.logoFor(it) }.firstOrNull() ?: return
                parent.addView(ImageView(this).apply {
                    setImageResource(logoRes)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    alpha = 0.9f
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#020202"))
                        cornerRadius = sdp(6).toFloat()
                    }
                    clipToOutline = true
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: Outline) {
                            outline.setRoundRect(0, 0, view.width, view.height, sdp(6).toFloat())
                        }
                    }
                }, FrameLayout.LayoutParams(sdp(24), sdp(24), Gravity.BOTTOM or Gravity.START).apply {
                    leftMargin = sdp(8)
                    bottomMargin = sdp(8)
                })
            }
            "UNKNOWN" -> {
                parent.addView(TextView(this).apply {
                    text = "확인 중"
                    setTextColor(Color.parseColor("#E7E7E7"))
                    textSize = ssp(9)
                    includeFontPadding = false
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#020202"))
                        cornerRadius = sdp(6).toFloat()
                    }
                    alpha = 0.9f
                    setPadding(sdp(6), sdp(3), sdp(6), sdp(3))
                }, FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.BOTTOM or Gravity.START).apply {
                    leftMargin = sdp(8)
                    bottomMargin = sdp(8)
                })
            }
        }
    }

    private fun posterRow(
        items: List<PosterItem>,
        snap: Boolean = false,
        initialIndex: Int = 0,
        onFocusChange: ((PosterItem) -> Unit)? = null,
        edgeInset: Int = 0
    ): HorizontalScrollView {
        lateinit var row: LinearLayout
        val scrollView = if (snap) SnapHorizontalScrollView(this) else HorizontalScrollView(this)
        val childViews = mutableListOf<View>()
        val itemColumns = mutableListOf<View>()

        // 피그마 요청대로 "무한 루프"처럼 보이게: 맨 앞에 마지막 포스터의, 맨 뒤에 첫 포스터의
        // 미리보기(클릭 불가, 장식용)를 하나씩 더 둔다. 이 덕에 ① 마지막/첫 포스터가 가운데로
        // 포커스돼도 그 옆(바깥쪽)에 실제로 보여줄 포스터가 있어서 평소 카드처럼 자연스럽게
        // 가운데 정렬되고(이전엔 빈 공간이라 한쪽으로 쏠려 "끊겨" 보였다), ② 끝에서 반대쪽
        // 끝 포스터가 살짝 미리 보인다.
        fun buildPosterStack(item: PosterItem, interactive: Boolean): FrameLayout {
            val radius = sdp(if (item.width >= 200) 18 else 12).toFloat()
            val iv = ImageView(this@ExploreActivity).apply {
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#303033"))
                    cornerRadius = radius
                }
                if (item.posterUrl != null) {
                    load(item.posterUrl) { crossfade(true); allowHardware(false) }
                } else {
                    setImageResource(item.posterRes)
                }
                scaleType = ImageView.ScaleType.CENTER_CROP
                clipToOutline = true
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        outline.setRoundRect(0, 0, view.width, view.height, radius)
                    }
                }
            }
            // 피그마 node 2573:6753: 그리드(히어로가 아닌) 포스터 왼쪽 하단에 작은 OTT 정보
            // 배지. 히어로 캐러셀(item.width>=200)과 장식용 미리보기에는 배지를 넣지 않는다.
            return FrameLayout(this@ExploreActivity).apply {
                addView(iv, FrameLayout.LayoutParams(matchParent, matchParent))
                if (interactive && item.contentId > 0) {
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { openContentDetail(item) }
                }
                if (interactive && item.width < 200) addOttBadge(this, item)
            }
        }

        fun peekColumn(item: PosterItem): LinearLayout = LinearLayout(this@ExploreActivity).apply {
            orientation = LinearLayout.VERTICAL
            addView(buildPosterStack(item, interactive = false), LinearLayout.LayoutParams(sdp(item.width), sdp(item.height)))
        }

        val wraps = snap && items.size > 1
        scrollView.apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            setPadding(edgeInset, 0, edgeInset, 0)
            row = LinearLayout(this@ExploreActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            if (wraps) row.addView(peekColumn(items.last()), LinearLayout.LayoutParams(wrapContent, wrapContent))
            items.forEachIndexed { idx, item ->
                val posterStack = buildPosterStack(item, interactive = true)
                // 포스터만 보여준다 — 아래 장르/추천 사유 캡션은 넣지 않는다.
                val itemColumn = LinearLayout(this@ExploreActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(posterStack, LinearLayout.LayoutParams(sdp(item.width), sdp(item.height)))
                }
                childViews.add(posterStack)
                itemColumns.add(itemColumn)
                row.addView(itemColumn, LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                    if (idx > 0 || wraps) leftMargin = sdp(if (item.width >= 200) 16 else 12)
                })
            }
            if (wraps) {
                row.addView(peekColumn(items.first()), LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                    leftMargin = sdp(if (items.first().width >= 200) 16 else 12)
                })
            }
            addView(row, ViewGroup.LayoutParams(wrapContent, wrapContent))
        }

        // 가운데로 스냅된 포스터만 피그마 크기(+32/+46dp)로 실제로 커지고 나머지는 원래
        // 크기로 돌아간다. 스케일 변환이 아니라 실제 레이아웃 크기를 바꾸는 거라(그래야 피그마처럼
        // 옆 포스터와 겹치지 않는다), 바뀐 뒤 스냅 좌표(centers)를 다시 계산하고 스크롤 위치도
        // 다시 맞춰야 한다.
        var isFirstFocus = true
        fun applyFocusSize(focusedIndex: Int) {
            items.forEachIndexed { i, item ->
                val featured = i == focusedIndex
                val lp = childViews[i].layoutParams as LinearLayout.LayoutParams
                lp.width = sdp(if (featured) item.width + 32 else item.width)
                lp.height = sdp(if (featured) item.height + 46 else item.height)
                childViews[i].layoutParams = lp
            }
            row.requestLayout()
            // post{}는 requestLayout()이 예약한 실제 측정/배치 패스보다 먼저 실행될 때가 있어서
            // (레이아웃 패스는 Choreographer 프레임 콜백으로 도는데, 그 타이밍이 보장되지 않음)
            // .left/.width를 리사이즈 전 값으로 읽어 가운데 정렬이 한쪽으로 쏠리는 경우가 있었다.
            // doOnNextLayout은 실제로 onLayout이 한 번 더 불린 뒤에만 실행되어 항상 최신 좌표를 본다.
            row.doOnNextLayout {
                val sv = scrollView as SnapHorizontalScrollView
                sv.centers = itemColumns.map { it.left + it.width / 2 }
                sv.recenterOnCurrent(animate = !isFirstFocus)
                isFirstFocus = false
            }
        }

        if (scrollView is SnapHorizontalScrollView) {
            scrollView.onIndexChanged = { idx ->
                applyFocusSize(idx)
                onFocusChange?.invoke(items[idx])
            }
            row.doOnNextLayout {
                scrollView.centers = itemColumns.map { it.left + it.width / 2 }
                scrollView.snapTo(initialIndex, animate = false)
            }
        } else if (onFocusChange != null) {
            var lastIndex = -1
            scrollView.setOnScrollChangeListener { v, scrollX, _, _, _ ->
                val center = scrollX + v.width / 2
                var closestIdx = 0
                var closestDist = Int.MAX_VALUE
                for (i in 0 until row.childCount) {
                    val child = row.getChildAt(i)
                    val childCenter = child.left + child.width / 2
                    val dist = abs(childCenter - center)
                    if (dist < closestDist) {
                        closestDist = dist
                        closestIdx = i
                    }
                }
                if (closestIdx != lastIndex) {
                    lastIndex = closestIdx
                    onFocusChange(items[closestIdx])
                }
            }
        }

        return scrollView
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
