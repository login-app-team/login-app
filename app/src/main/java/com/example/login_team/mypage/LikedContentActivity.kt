package com.example.login_team.mypage

import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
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
import com.example.login_team.R
import com.example.login_team.common.ContentType
import com.example.login_team.common.NavBarHelper
import eightbitlab.com.blurview.BlurAlgorithm
import eightbitlab.com.blurview.BlurView
import eightbitlab.com.blurview.RenderEffectBlur
import eightbitlab.com.blurview.RenderScriptBlur

class LikedContentActivity : AppCompatActivity() {

    private data class LikedItem(val posterRes: Int, val height: Int, val type: ContentType)

    private val allItems = listOf(
        LikedItem(R.drawable.archive_poster_01, 149, ContentType.TV),
        LikedItem(R.drawable.archive_poster_02, 147, ContentType.TV),
        LikedItem(R.drawable.archive_poster_03, 143, ContentType.MOVIE),
        LikedItem(R.drawable.archive_poster_04, 146, ContentType.TV),
        LikedItem(R.drawable.archive_poster_05, 146, ContentType.TV),
        LikedItem(R.drawable.archive_poster_06, 147, ContentType.MOVIE),
        LikedItem(R.drawable.archive_poster_07, 146, ContentType.TV),
        LikedItem(R.drawable.archive_poster_08, 146, ContentType.MOVIE),
        LikedItem(R.drawable.archive_poster_09, 147, ContentType.TV),
        LikedItem(R.drawable.archive_poster_10, 143, ContentType.TV),
        LikedItem(R.drawable.archive_poster_11, 145, ContentType.MOVIE),
        LikedItem(R.drawable.archive_poster_12, 147, ContentType.TV)
    )

    private var selectedFilter: ContentType? = null
    private var dropdownOpen: Pair<View, View>? = null

    private val screenTitle: String by lazy { intent.getStringExtra("title") ?: "좋아요한 콘텐츠" }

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
    }

    private fun buildUI() {
        root.removeAllViews()
        dropdownOpen = null

        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, statusBarInset + sdp(124), 0, navigationBarInset + sdp(96))
        }
        gridContainer = FrameLayout(this).apply {
            setPadding(sdp(15), 0, sdp(15), 0)
            addView(grid(allItems), FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
        }
        scroll.addView(gridContainer, ViewGroup.LayoutParams(matchParent, wrapContent))
        root.addView(scroll, FrameLayout.LayoutParams(matchParent, matchParent))

        val headerTop = statusBarInset + sdp(12)
        val headerHeight = sdp(56)
        val filterRowTop = headerTop + headerHeight
        val topBarHeight = statusBarInset + sdp(124)

        val topBarBlur = blurView(2f, Color.argb(204, 33, 33, 33))
        root.addView(topBarBlur, FrameLayout.LayoutParams(matchParent, topBarHeight))

        val topBar = FrameLayout(this).apply {
            addView(header(), FrameLayout.LayoutParams(matchParent, headerHeight).apply {
                topMargin = headerTop
            })
            addView(filterPillRow(), FrameLayout.LayoutParams(matchParent, wrapContent).apply {
                topMargin = filterRowTop
            })
        }
        root.addView(topBar, FrameLayout.LayoutParams(matchParent, topBarHeight))

        NavBarHelper.attach(root, 4, navigationBarInset)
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

    private fun applyFilter() {
        val filtered = selectedFilter?.let { f -> allItems.filter { it.type == f } } ?: allItems
        gridContainer.removeAllViews()
        gridContainer.addView(grid(filtered), FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.TOP or Gravity.CENTER_HORIZONTAL))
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
                            setImageResource(item.posterRes)
                            clipToOutline = true
                            outlineProvider = object : ViewOutlineProvider() {
                                override fun getOutline(view: View, outline: Outline) {
                                    outline.setRoundRect(0, 0, view.width, view.height, sdp(12).toFloat())
                                }
                            }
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
