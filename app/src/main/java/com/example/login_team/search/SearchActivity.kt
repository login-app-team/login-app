package com.example.login_team.search

import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
import android.view.inputmethod.EditorInfo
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
import androidx.core.view.doOnAttach
import com.example.login_team.R
import com.example.login_team.common.ContentType
import com.example.login_team.common.NavBarHelper
import com.example.login_team.home.detail.ContentDetailActivity
import com.example.login_team.home.detail.DramaDetailActivity
import eightbitlab.com.blurview.BlurAlgorithm
import eightbitlab.com.blurview.BlurView
import eightbitlab.com.blurview.RenderEffectBlur
import eightbitlab.com.blurview.RenderScriptBlur

class SearchActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private lateinit var listContainer: LinearLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0
    private var currentQuery = ""

    private val contents = listOf(
        SearchItem("웰컴투 삼달리", ContentType.TV, "2023", "로맨스", R.drawable.archive_watching_01),
        SearchItem("무빙", ContentType.TV, "2023", "액션", R.drawable.archive_poster_05),
        SearchItem("뷰티 인사이드", ContentType.TV, "2018", "로맨스", R.drawable.archive_watching_03),
        SearchItem("도도솔솔라라솔", ContentType.TV, "2020", "로맨스", R.drawable.archive_watching_04),
        SearchItem("사랑의 불시착", ContentType.TV, "2019", "로맨스", R.drawable.archive_poster_10),
        SearchItem("이태원 클라쓰", ContentType.TV, "2020", "드라마", R.drawable.archive_poster_11),
        SearchItem("왕과사는남자", ContentType.MOVIE, "2026", "사극", R.drawable.poster_wanggwa_sanun_namja),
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

        root = FrameLayout(this)
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            if (statusBarInset != bars.top || navigationBarInset != bars.bottom) {
                statusBarInset = bars.top
                navigationBarInset = bars.bottom
                buildSearch()
            }
            insets
        }
        buildSearch()
    }

    private fun buildSearch() {
        root.removeAllViews()
        root.setBackgroundColor(Color.parseColor("#212121"))

        val searchBarTop = statusBarInset + sdp(16)
        val searchBarHeight = sdp(14) + sdp(20) + sdp(14)
        val contentPaddingTop = searchBarTop + searchBarHeight + sdp(12)

        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(sdp(15), contentPaddingTop, sdp(15), navigationBarInset + sdp(96))
        }

        val contentCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        listContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        renderList(currentQuery)
        contentCol.addView(listContainer, lpVertical(matchParent, wrapContent))

        scroll.addView(contentCol, ViewGroup.LayoutParams(matchParent, wrapContent))
        root.addView(scroll, FrameLayout.LayoutParams(matchParent, matchParent))

        // 블러 오버레이 — 상태바 + 서치바 영역 커버, 항상 표시
        val blurHeight = searchBarTop + searchBarHeight + sdp(8)
        root.addView(
            buildBlurOverlay(),
            FrameLayout.LayoutParams(matchParent, blurHeight).apply { gravity = Gravity.TOP }
        )

        // 서치바 — 블러 위 고정
        root.addView(
            buildSearchBar(),
            FrameLayout.LayoutParams(matchParent, wrapContent).apply {
                gravity = Gravity.TOP
                topMargin = searchBarTop
                leftMargin = sdp(16)
                rightMargin = sdp(16)
            }
        )

        NavBarHelper.attach(root, 1, navigationBarInset)
    }

    private fun renderList(query: String) {
        listContainer.removeAllViews()

        if (query.isBlank()) {
            // 기본 상태: 섹션 레이블 + 포스터+제목+칩 리스트
            listContainer.addView(sectionLabel("추천 콘텐츠"), lpVertical(matchParent, wrapContent))
            val itemsLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
            contents.forEachIndexed { idx, item ->
                itemsLayout.addView(
                    contentRow(item),
                    lpVertical(matchParent, wrapContent).apply { if (idx > 0) topMargin = sdp(12) }
                )
            }
            listContainer.addView(itemsLayout, lpVertical(matchParent, wrapContent).apply { topMargin = sdp(12) })
        } else {
            // 검색 중: 매칭된 포스터만 3열 그리드
            val filtered = contents.filter { it.title.contains(query, ignoreCase = true) }
            if (filtered.isNotEmpty()) {
                listContainer.addView(posterGrid(filtered), lpVertical(matchParent, wrapContent))
            }
        }
    }

    // 3열 포스터 그리드 (피그마: 102×149dp, gap 12dp)
    private fun posterGrid(items: List<SearchItem>): LinearLayout {
        val dm = resources.displayMetrics
        val screenWidth = dm.widthPixels
        val sidePad = sdp(15)
        val gap = sdp(12)
        val itemWidth = (screenWidth - sidePad * 2 - gap * 2) / 3
        val itemHeight = (itemWidth * 149f / 102f).toInt()

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            items.chunked(3).forEachIndexed { rowIdx, row ->
                addView(
                    LinearLayout(this@SearchActivity).apply {
                        orientation = LinearLayout.HORIZONTAL
                        row.forEachIndexed { colIdx, item ->
                            addView(posterCard(item), LinearLayout.LayoutParams(itemWidth, itemHeight).apply {
                                if (colIdx > 0) leftMargin = gap
                            })
                        }
                    },
                    lpVertical(wrapContent, wrapContent).apply { if (rowIdx > 0) topMargin = gap }
                )
            }
        }
    }

    private fun posterCard(item: SearchItem): ImageView {
        return ImageView(this).apply {
            setImageResource(item.posterRes)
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
            setOnClickListener {
                val target = if (item.type == ContentType.MOVIE) ContentDetailActivity::class.java
                             else DramaDetailActivity::class.java
                startActivity(Intent(this@SearchActivity, target).apply {
                    putExtra("title", item.title)
                })
            }
        }
    }

    private fun contentRow(item: SearchItem): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL

            addView(posterCard(item), LinearLayout.LayoutParams(sdp(114), sdp(76)).apply { rightMargin = sdp(20) })
            addView(textSection(item), LinearLayout.LayoutParams(0, wrapContent, 1f))
        }
    }

    private fun textSection(item: SearchItem): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL

            addView(TextView(this@SearchActivity).apply {
                text = item.title
                setTextColor(Color.WHITE)
                textSize = ssp(16)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }, lpVertical(matchParent, wrapContent))

            addView(chipRow(item), lpVertical(wrapContent, wrapContent).apply { topMargin = sdp(12) })
        }
    }

    private fun chipRow(item: SearchItem): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(chip(item.type.label, "#DAFF9E"), LinearLayout.LayoutParams(sdp(40), sdp(16)).apply { rightMargin = sdp(4) })
            addView(chip(item.year, "#FFEF9E"), LinearLayout.LayoutParams(sdp(40), sdp(16)).apply { rightMargin = sdp(4) })
            addView(chip(item.genre, "#C9E6FF"), LinearLayout.LayoutParams(sdp(40), sdp(16)))
        }
    }

    private fun chip(text: String, bgColor: String): TextView {
        return TextView(this).apply {
            this.text = text
            setTextColor(Color.BLACK)
            textSize = ssp(8)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor(bgColor))
                cornerRadius = sdp(999).toFloat()
            }
        }
    }

    private fun sectionLabel(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            setTextColor(Color.parseColor("#E7E7E7"))
            textSize = ssp(12)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
        }
    }

    private fun buildBlurOverlay(): BlurView {
        val algorithm: BlurAlgorithm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RenderEffectBlur()
        } else {
            @Suppress("DEPRECATION")
            RenderScriptBlur(this)
        }
        return BlurView(this).apply {
            doOnAttach {
                setupWith(root, algorithm)
                    .setBlurRadius(2f)
                    .setBlurAutoUpdate(true)
                    .setOverlayColor(Color.argb(204, 33, 33, 33))
            }
        }
    }

    private fun buildSearchBar(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.argb(153, 59, 59, 62))
                cornerRadius = sdp(12).toFloat()
            }
            setPadding(sdp(14), sdp(14), sdp(14), sdp(14))

            addView(ImageView(this@SearchActivity).apply {
                setImageResource(R.drawable.ic_search)
                setColorFilter(Color.parseColor("#B7B7B8"))
            }, LinearLayout.LayoutParams(sdp(20), sdp(20)).apply { rightMargin = sdp(8) })

            addView(EditText(this@SearchActivity).apply {
                hint = "Search"
                setHintTextColor(Color.parseColor("#B7B7B8"))
                setTextColor(Color.WHITE)
                textSize = ssp(15)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
                background = null
                setPadding(0, 0, 0, 0)
                imeOptions = EditorInfo.IME_ACTION_SEARCH
                isSingleLine = true
                if (currentQuery.isNotEmpty()) setText(currentQuery)
                addTextChangedListener(object : TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                    override fun afterTextChanged(s: Editable?) {
                        currentQuery = s?.toString() ?: ""
                        renderList(currentQuery)
                    }
                })
            }, LinearLayout.LayoutParams(0, wrapContent, 1f))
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

    data class SearchItem(
        val title: String,
        val type: ContentType,
        val year: String,
        val genre: String,
        val posterRes: Int
    )
}
