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
import coil.imageLoader
import coil.load
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.login_team.R
import com.example.login_team.common.AuthRepository
import com.example.login_team.common.AuthTokenStore
import com.example.login_team.common.NavBarHelper
import com.example.login_team.home.ChatbotActivity
import com.example.login_team.home.detail.ContentDetailActivity
import com.example.login_team.home.detail.DramaDetailActivity
import com.example.login_team.network.ApiClient
import com.example.login_team.network.ContentSummary
import com.example.login_team.network.toFormattedReleaseDate
import eightbitlab.com.blurview.BlurAlgorithm
import eightbitlab.com.blurview.BlurView
import eightbitlab.com.blurview.RenderEffectBlur
import eightbitlab.com.blurview.RenderScriptBlur
import kotlin.math.abs
import kotlinx.coroutines.async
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

    override fun fling(velocityX: Int) {
        // 기본 관성 스크롤 비활성화: 스냅은 onTouchEvent의 ACTION_UP에서만 결정한다
    }

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        when (ev.actionMasked) {
            MotionEvent.ACTION_DOWN -> {
                downX = ev.x
                dragged = false
            }
            MotionEvent.ACTION_MOVE -> if (abs(ev.x - downX) > 10) dragged = true
        }
        val result = super.onTouchEvent(ev)
        if (ev.actionMasked == MotionEvent.ACTION_UP || ev.actionMasked == MotionEvent.ACTION_CANCEL) {
            var target = currentIndex
            if (dragged) {
                val dx = ev.x - downX
                if (dx < -20 && currentIndex < centers.size - 1) target = currentIndex + 1
                else if (dx > 20 && currentIndex > 0) target = currentIndex - 1
            }
            snapTo(target)
        }
        return result
    }

    fun snapTo(index: Int, animate: Boolean = true) {
        if (centers.isEmpty()) return
        val clamped = index.coerceIn(0, centers.size - 1)
        val changed = clamped != currentIndex
        currentIndex = clamped
        scrollToCenter(clamped, animate)
        if (changed || !animate) onIndexChanged?.invoke(clamped)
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
        val description: String = ""
    )

    private fun ContentSummary.toPosterItem(width: Int, height: Int) = PosterItem(
        posterRes = 0,
        width = width,
        height = height,
        posterUrl = posterUrl,
        contentId = contentId,
        contentType = contentType,
        title = title,
        releaseDate = toFormattedReleaseDate(),
        description = overview ?: ""
    )

    // API 응답이 없거나 실패할 때 쓰는 더미 데이터
    // 포커스된(가운데로 스냅된) 포스터만 posterRow에서 스케일을 키워 보여준다(크기 자체는 모두 동일).
    private val heroRowFallback = listOf(
        PosterItem(R.drawable.archive_poster_04, 232, 332),
        PosterItem(R.drawable.archive_poster_05, 232, 332),
        PosterItem(R.drawable.archive_poster_06, 232, 332)
    )
    private val subRowFallback = listOf(
        PosterItem(R.drawable.archive_watching_01, 102, 153),
        PosterItem(R.drawable.archive_watching_02, 102, 153),
        PosterItem(R.drawable.archive_watching_03, 102, 153),
        PosterItem(R.drawable.archive_watching_04, 102, 153)
    )

    // 서버 응답이 오기 전까지는 더미 포스터를 보여주지 않는다(빈 섹션으로 둔다).
    // 응답 실패/빈 목록일 때만 더미로 대체한다.
    private var heroRow: List<PosterItem> = emptyList()
    private var subRow: List<PosterItem> = emptyList()
    private var contentsLoaded = false

    private lateinit var root: FrameLayout
    private lateinit var heroImageView: ImageView
    private lateinit var headerTitle: TextView
    private var statusBarInset = 0
    private var navigationBarInset = 0
    private var recommendMode = "나를 위한 추천"
    // 인사말과 동일하게 로그인 시 캐시된 닉네임으로 먼저 보여주고, onResume에서 /auth/me로 최신화한다.
    private var greetingNickname: String = AuthTokenStore.getNickname().orEmpty()
    private var menuOverlay: Pair<View, View>? = null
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
    }

    override fun onResume() {
        super.onResume()
        refreshGreeting()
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
                // "색감 예쁜 드라마" / "서브병 유발"은 실제 필터가 없는 분위기성 제목이라
                // 인기순 드라마 / 평점순 전체 콘텐츠로 임시 매핑했습니다.
                // 두 요청은 서로 의존하지 않으므로 병렬로 보내 왕복 시간을 절반으로 줄인다
                // (순차로 기다리면 포스터가 뜨기까지 두 요청 지연시간이 그대로 더해졌다).
                val heroDeferred = async { ApiClient.service.getContents(contentType = "DRAMA", sort = "popularity", size = 3) }
                val subDeferred = async { ApiClient.service.getContents(sort = "rating", size = 4) }
                val heroResponse = heroDeferred.await()
                val subResponse = subDeferred.await()
                val heroContents = if (heroResponse.isSuccessful) heroResponse.body()?.contents.orEmpty() else emptyList()
                val subContents = if (subResponse.isSuccessful) subResponse.body()?.contents.orEmpty() else emptyList()

                heroRow = if (heroContents.isNotEmpty()) {
                    heroContents.map { it.toPosterItem(width = 232, height = 332) }
                } else {
                    heroRowFallback
                }
                subRow = if (subContents.isNotEmpty()) {
                    subContents.map { it.toPosterItem(width = 102, height = 153) }
                } else {
                    subRowFallback
                }
            } catch (e: Exception) {
                Log.e("ExploreActivity", "contents API error: ${e.message}", e)
                heroRow = heroRowFallback
                subRow = subRowFallback
            } finally {
                contentsLoaded = true
                if (::root.isInitialized) buildUI()
            }
        }
    }

    private fun buildUI() {
        root.removeAllViews()
        menuOverlay = null

        // 상단 블러 히어로 배경 (고정, 포커스된 포스터에 맞춰 교체됨)
        root.addView(heroBackground(), FrameLayout.LayoutParams(matchParent, sdp(515), Gravity.TOP))
        heroRow.getOrElse(1) { heroRow.firstOrNull() }?.let { updateHeroPoster(it) }

        // 스크롤 콘텐츠
        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, statusBarInset + sdp(72), 0, navigationBarInset + sdp(96))
        }
        val contentCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        val heroTitle = "${greetingNickname.ifBlank { "회원" }}님이 좋아할 색감 예쁜 콘텐츠"
        contentCol.addView(
            section(
                heroTitle, 18, heroRow,
                centerTitle = true, snap = true, initialIndex = 1,
                onFocusChange = ::scheduleHeroUpdate
            ),
            lpVertical(matchParent, wrapContent)
        )
        contentCol.addView(section("서브병 유발", 16, subRow), lpVertical(matchParent, wrapContent).apply {
            topMargin = sdp(31)
        })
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

    private fun chatbotFab(): View {
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#58585D"))
            }
            isClickable = true
            isFocusable = true
            addView(ImageView(this@ExploreActivity).apply {
                setImageResource(R.drawable.home_fab_mascot)
            }, FrameLayout.LayoutParams(sdp(70), sdp(71), Gravity.CENTER))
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

    private fun header(): FrameLayout {
        return FrameLayout(this).apply {
            isClickable = true
            isFocusable = true
            setOnClickListener { showRecommendMenu() }
            addView(LinearLayout(this@ExploreActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                headerTitle = TextView(this@ExploreActivity).apply {
                    text = recommendMode
                    setTextColor(Color.parseColor("#E7E7E7"))
                    textSize = ssp(24)
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    includeFontPadding = false
                }
                addView(headerTitle)
                addView(ImageView(this@ExploreActivity).apply {
                    setImageResource(R.drawable.ic_arrow_down)
                    setColorFilter(Color.parseColor("#E7E7E7"))
                }, LinearLayout.LayoutParams(sdp(24), sdp(24)))
            }, FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.CENTER))
        }
    }

    private fun showRecommendMenu() {
        if (menuOverlay != null) return

        val dim = View(this).apply {
            setBackgroundColor(Color.argb(125, 0, 0, 0))
            isClickable = true
            setOnClickListener { dismissRecommendMenu() }
        }

        fun option(label: String, textColor: String, fillColor: String, radii: FloatArray, showDivider: Boolean, onClick: () -> Unit): View {
            return FrameLayout(this).apply {
                background = GradientDrawable().apply {
                    setColor(Color.parseColor(fillColor))
                    cornerRadii = radii
                }
                isClickable = true
                isFocusable = true
                setOnClickListener { onClick() }
                addView(TextView(this@ExploreActivity).apply {
                    text = label
                    setTextColor(Color.parseColor(textColor))
                    textSize = ssp(16)
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    includeFontPadding = false
                }, FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.CENTER))
                if (showDivider) {
                    addView(View(this@ExploreActivity).apply {
                        setBackgroundColor(Color.parseColor("#58585D"))
                    }, FrameLayout.LayoutParams(matchParent, sdp(1), Gravity.BOTTOM))
                }
            }
        }

        val r18 = sdp(18).toFloat()
        val group = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(
                option("나를 위한 추천", "#E7E7E7", "#3B3B3E", floatArrayOf(r18, r18, r18, r18, 0f, 0f, 0f, 0f), true) {
                    setRecommendMode("나를 위한 추천")
                },
                LinearLayout.LayoutParams(matchParent, sdp(67))
            )
            addView(
                option("타인 기반 추천", "#E7E7E7", "#3B3B3E", floatArrayOf(0f, 0f, 0f, 0f, r18, r18, r18, r18), false) {
                    setRecommendMode("타인 기반 추천")
                },
                LinearLayout.LayoutParams(matchParent, sdp(67))
            )
        }

        val sheet = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(group, LinearLayout.LayoutParams(matchParent, wrapContent).apply {
                bottomMargin = sdp(4)
            })
            addView(
                option("취소", "#FF7C73", "#58585D", floatArrayOf(r18, r18, r18, r18, r18, r18, r18, r18), false) {
                    dismissRecommendMenu()
                },
                LinearLayout.LayoutParams(matchParent, sdp(67))
            )
        }

        root.addView(dim, FrameLayout.LayoutParams(matchParent, matchParent))
        root.addView(sheet, FrameLayout.LayoutParams(matchParent, wrapContent, Gravity.BOTTOM).apply {
            leftMargin = sdp(16)
            rightMargin = sdp(16)
            bottomMargin = sdp(16) + navigationBarInset
        })
        menuOverlay = Pair(dim, sheet)
    }

    private fun dismissRecommendMenu() {
        menuOverlay?.let { (dim, sheet) ->
            root.removeView(dim)
            root.removeView(sheet)
        }
        menuOverlay = null
    }

    private fun setRecommendMode(mode: String) {
        recommendMode = mode
        headerTitle.text = mode
        dismissRecommendMenu()
    }

    private fun section(
        title: String, titleSp: Int, items: List<PosterItem>,
        centerTitle: Boolean = false, snap: Boolean = false, initialIndex: Int = 0,
        onFocusChange: ((PosterItem) -> Unit)? = null
    ): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(sdp(16), 0, sdp(16), 0)
            addView(TextView(this@ExploreActivity).apply {
                text = title
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = ssp(titleSp)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                if (centerTitle) gravity = Gravity.CENTER_HORIZONTAL
            }, lpVertical(matchParent, wrapContent))
            addView(
                posterRow(items, snap = snap, initialIndex = initialIndex, onFocusChange = onFocusChange),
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

    private fun posterRow(
        items: List<PosterItem>,
        snap: Boolean = false,
        initialIndex: Int = 0,
        onFocusChange: ((PosterItem) -> Unit)? = null
    ): HorizontalScrollView {
        lateinit var row: LinearLayout
        val scrollView = if (snap) SnapHorizontalScrollView(this) else HorizontalScrollView(this)
        val childViews = mutableListOf<ImageView>()
        scrollView.apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            row = LinearLayout(this@ExploreActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            items.forEachIndexed { idx, item ->
                val iv = ImageView(this@ExploreActivity).apply {
                    val radius = sdp(if (item.width >= 200) 18 else 12).toFloat()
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
                    if (item.contentId > 0) {
                        isClickable = true
                        isFocusable = true
                        setOnClickListener { openContentDetail(item) }
                    }
                }
                childViews.add(iv)
                row.addView(iv, LinearLayout.LayoutParams(sdp(item.width), sdp(item.height)).apply {
                    if (idx > 0) leftMargin = sdp(if (item.width >= 200) 16 else 12)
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
            row.post {
                val sv = scrollView as SnapHorizontalScrollView
                sv.centers = (0 until row.childCount).map { i ->
                    val child = row.getChildAt(i)
                    child.left + child.width / 2
                }
                sv.recenterOnCurrent(animate = !isFirstFocus)
                isFirstFocus = false
            }
        }

        if (scrollView is SnapHorizontalScrollView) {
            scrollView.onIndexChanged = { idx ->
                applyFocusSize(idx)
                onFocusChange?.invoke(items[idx])
            }
            row.post {
                scrollView.centers = (0 until row.childCount).map { i ->
                    val child = row.getChildAt(i)
                    child.left + child.width / 2
                }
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
