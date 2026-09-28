package com.example.login_team.explore

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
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
import com.example.login_team.R
import com.example.login_team.common.NavBarHelper
import eightbitlab.com.blurview.BlurAlgorithm
import eightbitlab.com.blurview.BlurView
import eightbitlab.com.blurview.RenderEffectBlur
import eightbitlab.com.blurview.RenderScriptBlur

class ExploreActivity : AppCompatActivity() {

    private data class PosterItem(val posterRes: Int, val width: Int, val height: Int)

    private val heroPosterRes = R.drawable.archive_poster_05

    private val heroRow = listOf(
        PosterItem(R.drawable.archive_poster_04, 232, 332),
        PosterItem(heroPosterRes, 264, 378),
        PosterItem(R.drawable.archive_poster_06, 232, 332)
    )

    private val subRow = listOf(
        R.drawable.archive_watching_01,
        R.drawable.archive_watching_02,
        R.drawable.archive_watching_03,
        R.drawable.archive_watching_04
    )

    private lateinit var root: FrameLayout
    private lateinit var heroImageView: ImageView
    private lateinit var headerTitle: TextView
    private var statusBarInset = 0
    private var navigationBarInset = 0
    private var recommendMode = "나를 위한 추천"
    private var menuOverlay: Pair<View, View>? = null
    private val heroUpdateHandler = Handler(Looper.getMainLooper())
    private var pendingHeroRes: Int? = null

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
    }

    private fun buildUI() {
        root.removeAllViews()
        menuOverlay = null

        // 상단 블러 히어로 배경 (고정, 포커스된 포스터에 맞춰 교체됨)
        root.addView(heroBackground(), FrameLayout.LayoutParams(matchParent, sdp(515), Gravity.TOP))

        // 스크롤 콘텐츠
        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, statusBarInset + sdp(72), 0, navigationBarInset + sdp(96))
        }
        val contentCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        contentCol.addView(
            section("효림님이 좋아할 색감 예쁜 드라마", 18, heroRow, onFocusChange = ::scheduleHeroUpdate),
            lpVertical(matchParent, wrapContent)
        )
        contentCol.addView(section("서브병 유발", 16, subRow.map { PosterItem(it, 102, 153) }), lpVertical(matchParent, wrapContent).apply {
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

    private fun blurredBitmap(res: Int): Bitmap {
        blurredBitmapCache[res]?.let { return it }
        val src = BitmapFactory.decodeResource(resources, res)
        val targetWidth = 120
        val targetHeight = (src.height.toFloat() / src.width * targetWidth).toInt().coerceAtLeast(1)
        val down = Bitmap.createScaledBitmap(src, targetWidth, targetHeight, true)
        if (down !== src) src.recycle()
        val blurred = boxBlur(down, radius = 6, passes = 3)
        if (blurred !== down) down.recycle()
        blurredBitmapCache[res] = blurred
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
            setImageBitmap(blurredBitmap(heroPosterRes))
            tag = heroPosterRes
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

    private fun scheduleHeroUpdate(res: Int) {
        pendingHeroRes = res
        heroUpdateHandler.removeCallbacksAndMessages(null)
        heroUpdateHandler.postDelayed({
            pendingHeroRes?.let { updateHeroPoster(it) }
        }, 120)
    }

    private fun updateHeroPoster(res: Int) {
        if (!::heroImageView.isInitialized || heroImageView.tag == res) return
        heroImageView.tag = res
        heroImageView.animate().cancel()
        heroImageView.animate().alpha(0f).setDuration(150).withEndAction {
            heroImageView.setImageBitmap(blurredBitmap(res))
            heroImageView.animate().cancel()
            heroImageView.animate().alpha(1f).setDuration(150).start()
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

    private fun section(title: String, titleSp: Int, items: List<PosterItem>, onFocusChange: ((Int) -> Unit)? = null): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(sdp(16), 0, sdp(16), 0)
            addView(TextView(this@ExploreActivity).apply {
                text = title
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = ssp(titleSp)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }, lpVertical(matchParent, wrapContent))
            addView(posterRow(items, onFocusChange), lpVertical(matchParent, wrapContent).apply { topMargin = sdp(16) })
        }
    }

    private fun posterRow(items: List<PosterItem>, onFocusChange: ((Int) -> Unit)? = null): HorizontalScrollView {
        lateinit var row: LinearLayout
        val scrollView = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            row = LinearLayout(this@ExploreActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            items.forEachIndexed { idx, item ->
                row.addView(ImageView(this@ExploreActivity).apply {
                    setImageResource(item.posterRes)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    clipToOutline = true
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: Outline) {
                            outline.setRoundRect(0, 0, view.width, view.height, sdp(if (item.width >= 200) 18 else 12).toFloat())
                        }
                    }
                }, LinearLayout.LayoutParams(sdp(item.width), sdp(item.height)).apply {
                    if (idx > 0) leftMargin = sdp(if (item.width >= 200) 16 else 12)
                })
            }
            addView(row, ViewGroup.LayoutParams(wrapContent, wrapContent))
        }

        if (onFocusChange != null) {
            var lastIndex = -1
            scrollView.setOnScrollChangeListener { v, scrollX, _, _, _ ->
                val center = scrollX + v.width / 2
                var closestIdx = 0
                var closestDist = Int.MAX_VALUE
                for (i in 0 until row.childCount) {
                    val child = row.getChildAt(i)
                    val childCenter = child.left + child.width / 2
                    val dist = kotlin.math.abs(childCenter - center)
                    if (dist < closestDist) {
                        closestDist = dist
                        closestIdx = i
                    }
                }
                if (closestIdx != lastIndex) {
                    lastIndex = closestIdx
                    onFocusChange(items[closestIdx].posterRes)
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
