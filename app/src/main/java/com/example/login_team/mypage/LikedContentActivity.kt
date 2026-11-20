package com.example.login_team.mypage

import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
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
import androidx.core.view.doOnAttach
import androidx.lifecycle.lifecycleScope
import coil.load
import com.example.login_team.R
import com.example.login_team.common.expandTouchArea
import com.example.login_team.common.ContentType
import com.example.login_team.common.NavBarHelper
import com.example.login_team.home.detail.ContentDetailActivity
import com.example.login_team.home.detail.DramaDetailActivity
import com.example.login_team.network.ApiClient
import eightbitlab.com.blurview.BlurAlgorithm
import eightbitlab.com.blurview.BlurView
import eightbitlab.com.blurview.RenderEffectBlur
import eightbitlab.com.blurview.RenderScriptBlur
import kotlinx.coroutines.launch

class LikedContentActivity : AppCompatActivity() {

    private data class LikedItem(
        val contentId: Int,
        val title: String,
        val posterUrl: String?,
        val height: Int,
        val type: ContentType
    )

    // "최근 본 콘텐츠"는 GET /api/recent-contents, "좋아요한 콘텐츠"는 GET /api/favorites로
    // onCreate에서 받아온다.
    private var allItems: List<LikedItem> = emptyList()

    // 기본 필터는 "영화" (드롭다운은 영화/드라마만 선택 가능, "전체"는 없음)
    private var selectedFilter: ContentType? = ContentType.MOVIE
    private var dropdownOpen: Pair<View, View>? = null
    // 로딩이 끝나기 전엔(hasLoaded==false) 빈 상태 화면을 보여주지 않는다 — 서버 데이터가
    // 도착하기 전 "아직 없어요" 화면이 잠깐 잘못 보이는 깜빡임을 막기 위해서다.
    private var hasLoaded = false

    private val screenTitle: String by lazy { intent.getStringExtra("title") ?: "좋아요한 콘텐츠" }
    private val isRecentlyViewed: Boolean by lazy { screenTitle.contains("최근 본") }
    private val emptyMessage: String by lazy {
        if (isRecentlyViewed) "아직 최근 본\n콘텐츠가 없어요" else "아직 좋아요한\n콘텐츠가 없어요"
    }

    private lateinit var root: FrameLayout
    private lateinit var gridContainer: FrameLayout
    private lateinit var filterLabel: TextView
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
        if (isRecentlyViewed) loadRecentlyViewed() else loadFavorites()
    }

    // 콘텐츠 상세에서 좋아요를 취소하고 돌아왔을 때 목록이 바로 반영되게 다시 불러온다
    // (onCreate에서만 불렀으면 이 화면이 백스택에 남아있는 동안은 재조회가 안 됨).
    override fun onResume() {
        super.onResume()
        if (isRecentlyViewed) loadRecentlyViewed() else loadFavorites()
    }

    private fun loadFavorites() {
        lifecycleScope.launch {
            try {
                val response = ApiClient.service.getFavorites()
                val contents = if (response.isSuccessful) response.body()?.contents.orEmpty() else emptyList()
                allItems = contents.map {
                    LikedItem(
                        contentId = it.contentId,
                        title = it.title,
                        posterUrl = it.posterUrl,
                        height = 150,
                        type = if (it.contentType == "MOVIE") ContentType.MOVIE else ContentType.TV
                    )
                }
                hasLoaded = true
                buildUI()
            } catch (e: Exception) {
                Log.e("LikedContentActivity", "getFavorites error: ${e.message}", e)
                hasLoaded = true
                buildUI()
            }
        }
    }

    // RECENT_CONTENT_ENABLED가 서버에서 꺼져 있으면 503(RECENT_CONTENT_DISABLED)일 수 있어서,
    // 실패해도 조용히 빈 목록(빈 상태 화면)으로 둔다.
    private fun loadRecentlyViewed() {
        lifecycleScope.launch {
            try {
                val response = ApiClient.service.getRecentContents()
                val contents = if (response.isSuccessful) response.body()?.contents.orEmpty() else emptyList()
                allItems = contents.mapNotNull { dto ->
                    val id = dto.contentId.toIntOrNull() ?: return@mapNotNull null
                    LikedItem(
                        contentId = id,
                        title = dto.title,
                        posterUrl = dto.posterUrl,
                        height = 150,
                        type = if (dto.contentType == "MOVIE") ContentType.MOVIE else ContentType.TV
                    )
                }
                hasLoaded = true
                buildUI()
            } catch (e: Exception) {
                Log.e("LikedContentActivity", "getRecentContents error: ${e.message}", e)
                hasLoaded = true
                buildUI()
            }
        }
    }

    private fun buildUI() {
        root.removeAllViews()
        dropdownOpen = null

        // hasLoaded가 false인 동안(로딩 중)에는 빈 상태도, 그리드+필터도 보여주지 않는다 —
        // 데이터가 있는 것처럼 필터 드롭다운이 잠깐 보였다가 빈 상태로 바뀌는 깜빡임을 막기 위해서다.
        val showEmptyState = hasLoaded && allItems.isEmpty()
        val showContent = hasLoaded && allItems.isNotEmpty()
        val headerTop = statusBarInset + sdp(12)
        val headerHeight = sdp(56)
        val filterRowTop = headerTop + headerHeight
        val topBarHeight = if (showContent) statusBarInset + sdp(124) else statusBarInset + sdp(68)

        if (showEmptyState) {
            root.addView(emptyState(statusBarInset), FrameLayout.LayoutParams(matchParent, matchParent))
        } else if (showContent) {
            val scroll = ScrollView(this).apply {
                clipToPadding = false
                isVerticalScrollBarEnabled = false
                setPadding(0, statusBarInset + sdp(124), 0, navigationBarInset + sdp(96))
            }
            gridContainer = FrameLayout(this).apply {
                setPadding(sdp(15), 0, sdp(15), 0)
                addView(grid(filteredItems()), FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.TOP or Gravity.START))
            }
            scroll.addView(gridContainer, ViewGroup.LayoutParams(matchParent, wrapContent))
            root.addView(scroll, FrameLayout.LayoutParams(matchParent, matchParent))
        }

        val topBarBlur = blurView(2f, Color.argb(204, 33, 33, 33))
        root.addView(topBarBlur, FrameLayout.LayoutParams(matchParent, topBarHeight))

        val topBar = FrameLayout(this).apply {
            addView(header(), FrameLayout.LayoutParams(matchParent, headerHeight).apply {
                topMargin = headerTop
            })
            if (showContent) {
                addView(filterPillRow(), FrameLayout.LayoutParams(matchParent, wrapContent).apply {
                    topMargin = filterRowTop
                })
            }
        }
        root.addView(topBar, FrameLayout.LayoutParams(matchParent, topBarHeight))

        NavBarHelper.attach(root, 4, navigationBarInset)
    }

    private fun emptyState(contentTop: Int): FrameLayout {
        return FrameLayout(this).apply {
            addView(ImageView(this@LikedContentActivity).apply {
                setImageResource(R.drawable.empty_state_illustration)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }, FrameLayout.LayoutParams(sdp(239), sdp(243), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = contentTop + sdp(245)
            })

            addView(TextView(this@LikedContentActivity).apply {
                text = emptyMessage
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = ssp(14)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                gravity = Gravity.CENTER
                setLineSpacing(0f, 1f)
            }, FrameLayout.LayoutParams(matchParent, wrapContent, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = contentTop + sdp(471)
            })

            // 마지막에 추가해 일러스트 위에 절대 가려지지 않도록 함
            addView(TextView(this@LikedContentActivity).apply {
                text = "텅"
                setTextColor(Color.parseColor("#DAFF9E"))
                textSize = ssp(32)
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                includeFontPadding = true
                gravity = Gravity.CENTER
            }, FrameLayout.LayoutParams(matchParent, wrapContent, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = contentTop + sdp(226)
            })
        }
    }

    private fun header(): FrameLayout {
        return FrameLayout(this).apply {
            addView(TextView(this@LikedContentActivity).apply {
                text = screenTitle
                setTextColor(Color.WHITE)
                textSize = ssp(24)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                gravity = Gravity.CENTER
            }, FrameLayout.LayoutParams(matchParent, matchParent, Gravity.CENTER))

            addView(ImageView(this@LikedContentActivity).apply {
                setImageResource(R.drawable.ic_back)
                setColorFilter(Color.parseColor("#E7E7E7"))
                isClickable = true
                isFocusable = true
                setOnClickListener { finish() }
                expandTouchArea()
            }, FrameLayout.LayoutParams(sdp(24), sdp(24), Gravity.CENTER_VERTICAL or Gravity.START).apply { leftMargin = sdp(16) })
        }
    }

    private fun filterPillRow(): FrameLayout {
        return FrameLayout(this).apply {
            addView(filterPill(), FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.END).apply {
                rightMargin = sdp(15)
            })
        }
    }

    private fun filterPill(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.argb(77, 59, 59, 62))
                cornerRadius = sdp(32).toFloat()
                setStroke(1, Color.parseColor("#ABABAB"))
            }
            setPadding(sdp(12), sdp(4), sdp(8), sdp(4))
            isClickable = true
            isFocusable = true
            filterLabel = TextView(this@LikedContentActivity).apply {
                text = filterLabelText()
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = ssp(12)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }
            addView(filterLabel, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { rightMargin = sdp(4) })
            addView(ImageView(this@LikedContentActivity).apply {
                setImageResource(R.drawable.ic_arrow_down)
            }, LinearLayout.LayoutParams(sdp(24), sdp(24)))
            setOnClickListener {
                if (dropdownOpen != null) dismissDropdown() else showDropdown(this)
            }
        }
    }

    private fun filterLabelText() = when (selectedFilter) {
        null -> "전체"
        ContentType.MOVIE -> "영화"
        ContentType.TV -> "드라마"
    }

    private fun showDropdown(anchor: View) {
        val anchorLoc = IntArray(2)
        anchor.getLocationInWindow(anchorLoc)
        val selfLoc = IntArray(2)
        root.getLocationInWindow(selfLoc)
        val menuTop = anchorLoc[1] - selfLoc[1] + anchor.height + sdp(4)

        val touchBlocker = View(this).apply {
            isClickable = true
            setOnClickListener { dismissDropdown() }
        }

        val options = listOf<Pair<String, ContentType?>>("영화" to ContentType.MOVIE, "드라마" to ContentType.TV)
        val menu = blurView(8f, Color.argb(51, 59, 59, 62)).apply {
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, sdp(12).toFloat())
                }
            }
            clipToOutline = true
            foreground = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                cornerRadius = sdp(12).toFloat()
                setStroke(1, Color.parseColor("#ACACAC"))
            }
            addView(LinearLayout(this@LikedContentActivity).apply {
                orientation = LinearLayout.VERTICAL
                options.forEachIndexed { idx, (label, type) ->
                    if (idx > 0) {
                        addView(View(this@LikedContentActivity).apply {
                            setBackgroundColor(Color.parseColor("#ACACAC"))
                        }, LinearLayout.LayoutParams(matchParent, 1))
                    }
                    addView(TextView(this@LikedContentActivity).apply {
                        text = label
                        setTextColor(Color.parseColor("#E7E7E7"))
                        textSize = ssp(14)
                        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                        includeFontPadding = false
                        gravity = Gravity.CENTER
                        setOnClickListener {
                            selectedFilter = type
                            filterLabel.text = filterLabelText()
                            dismissDropdown()
                            applyFilter()
                        }
                    }, LinearLayout.LayoutParams(matchParent, sdp(40)))
                }
            }, FrameLayout.LayoutParams(matchParent, wrapContent))
        }

        root.addView(touchBlocker, FrameLayout.LayoutParams(matchParent, matchParent))
        root.addView(menu, FrameLayout.LayoutParams(sdp(100), wrapContent).apply {
            gravity = Gravity.TOP or Gravity.END
            topMargin = menuTop
            rightMargin = sdp(15)
        })
        dropdownOpen = Pair(touchBlocker, menu)
    }

    private fun dismissDropdown() {
        dropdownOpen?.let { (blocker, menu) ->
            root.removeView(blocker)
            root.removeView(menu)
        }
        dropdownOpen = null
    }

    private fun filteredItems(): List<LikedItem> =
        selectedFilter?.let { f -> allItems.filter { it.type == f } } ?: allItems

    private fun applyFilter() {
        gridContainer.removeAllViews()
        gridContainer.addView(grid(filteredItems()), FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.TOP or Gravity.START))
    }

    private fun grid(items: List<LikedItem>): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            items.chunked(3).forEachIndexed { rowIdx, row ->
                addView(LinearLayout(this@LikedContentActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    row.forEachIndexed { colIdx, item ->
                        addView(ImageView(this@LikedContentActivity).apply {
                            scaleType = ImageView.ScaleType.CENTER_CROP
                            background = GradientDrawable().apply { setColor(Color.parseColor("#303033")) }
                            item.posterUrl?.let { url -> load(url) { crossfade(true); allowHardware(false) } }
                            clipToOutline = true
                            outlineProvider = object : ViewOutlineProvider() {
                                override fun getOutline(view: View, outline: Outline) {
                                    outline.setRoundRect(0, 0, view.width, view.height, sdp(12).toFloat())
                                }
                            }
                            isClickable = true
                            isFocusable = true
                            setOnClickListener { goToContentDetail(item) }
                        }, LinearLayout.LayoutParams(sdp(102), sdp(item.height)).apply {
                            if (colIdx > 0) leftMargin = sdp(12)
                        })
                    }
                }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                    if (rowIdx > 0) topMargin = sdp(12)
                })
            }
        }
    }

    private fun goToContentDetail(item: LikedItem) {
        val target = if (item.type == ContentType.MOVIE) ContentDetailActivity::class.java else DramaDetailActivity::class.java
        startActivity(
            Intent(this, target).apply {
                putExtra("title", item.title)
                putExtra("contentId", item.contentId)
                putExtra("posterUrl", item.posterUrl)
            }
        )
    }

    private fun blurView(radius: Float, overlayColor: Int, autoUpdate: Boolean = true): BlurView {
        return BlurView(this).apply {
            doOnAttach {
                val algorithm: BlurAlgorithm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    RenderEffectBlur()
                } else {
                    @Suppress("DEPRECATION")
                    RenderScriptBlur(this@LikedContentActivity)
                }
                setupWith(root, algorithm)
                    .setBlurRadius(radius)
                    .setBlurAutoUpdate(autoUpdate)
                    .setOverlayColor(overlayColor)
            }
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
