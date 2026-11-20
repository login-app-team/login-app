package com.example.login_team.search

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
import android.util.Log
import android.text.Editable
import android.text.TextUtils
import android.text.TextWatcher
import android.view.Gravity
import android.view.MotionEvent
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
import com.example.login_team.common.KeyboardUtils
import com.example.login_team.common.NavBarHelper
import com.example.login_team.common.TransparentAsset
import com.example.login_team.home.detail.ContentDetailActivity
import com.example.login_team.home.detail.DramaDetailActivity
import com.example.login_team.network.ApiClient
import com.example.login_team.network.ContentSummary
import com.example.login_team.network.toContentType
import com.example.login_team.network.toDisplayGenre
import com.example.login_team.network.toFormattedReleaseDate
import com.example.login_team.network.toTypeLabel
import coil.load
import eightbitlab.com.blurview.BlurAlgorithm
import eightbitlab.com.blurview.BlurView
import eightbitlab.com.blurview.RenderEffectBlur
import eightbitlab.com.blurview.RenderScriptBlur
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class SearchActivity : AppCompatActivity() {

    // 화면 아무 데나(EditText 바깥) 누르면 키보드가 내려가게.
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        KeyboardUtils.dismissIfTouchedOutside(this, ev)
        return super.dispatchTouchEvent(ev)
    }

    private lateinit var root: FrameLayout
    private lateinit var listContainer: LinearLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0
    private var currentQuery = ""
    private var recommendedItems: List<SearchItem> = emptyList()
    private var searchResults: List<SearchItem> = emptyList()
    private var searchJob: Job? = null
    private var contentPaddingTop = 0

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
        loadRecommended()
    }

    private fun loadRecommended() {
        lifecycleScope.launch {
            try {
                val response = ApiClient.service.getContents(sort = "latest", size = 20)
                if (response.isSuccessful) {
                    recommendedItems = response.body()?.contents.orEmpty().map { it.toSearchItem() }
                    if (currentQuery.isBlank() && ::listContainer.isInitialized) renderList(currentQuery)
                } else {
                    Log.e("SearchActivity", "contents API failed (${response.code()})")
                }
            } catch (e: Exception) {
                Log.e("SearchActivity", "contents API error: ${e.message}", e)
            }
        }
    }

    private fun onQueryChanged(query: String) {
        currentQuery = query
        searchJob?.cancel()
        if (query.isBlank()) {
            renderList(query)
            return
        }
        searchJob = lifecycleScope.launch {
            delay(300)
            try {
                val response = ApiClient.service.getContents(query = query, size = 30)
                searchResults = if (response.isSuccessful) {
                    response.body()?.contents.orEmpty().map { it.toSearchItem() }
                } else {
                    emptyList()
                }
            } catch (e: Exception) {
                Log.e("SearchActivity", "search error: ${e.message}", e)
                searchResults = emptyList()
            }
            if (currentQuery == query) renderList(query)
        }
    }

    private fun ContentSummary.toSearchItem(): SearchItem = SearchItem(
        title = title,
        type = toContentType(),
        typeLabel = toTypeLabel(),
        year = releaseYear?.toString() ?: "",
        genre = toDisplayGenre() ?: "",
        posterRes = 0,
        releaseDate = toFormattedReleaseDate(),
        description = overview ?: "",
        cast = emptyList(),
        posterUrl = posterUrl,
        contentId = contentId
    )

    private fun buildSearch() {
        root.removeAllViews()
        root.setBackgroundColor(Color.parseColor("#212121"))

        root.addView(gradientBlob(), FrameLayout.LayoutParams(sdp(594), sdp(546)).apply {
            topMargin = -sdp(107)
            gravity = Gravity.TOP
            leftMargin = -sdp(141)
        })

        val searchBarTop = statusBarInset + sdp(16)
        val searchBarHeight = sdp(14) + sdp(20) + sdp(14)
        contentPaddingTop = searchBarTop + searchBarHeight + sdp(12)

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

        // 블러 오버레이 — 상태바 + 서치바 영역 커버, 기본은 숨김 → 스크롤 시에만 등장 (홈과 동일)
        val blurHeight = searchBarTop + searchBarHeight + sdp(8)
        val blurOverlay = buildBlurOverlay()
        blurOverlay.visibility = View.INVISIBLE
        root.addView(
            blurOverlay,
            FrameLayout.LayoutParams(matchParent, blurHeight).apply { gravity = Gravity.TOP }
        )

        val scrollThreshold = sdp(8)
        scroll.viewTreeObserver.addOnScrollChangedListener {
            blurOverlay.visibility =
                if (scroll.scrollY > scrollThreshold) View.VISIBLE else View.INVISIBLE
        }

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
            recommendedItems.forEachIndexed { idx, item ->
                itemsLayout.addView(
                    contentRow(item),
                    lpVertical(matchParent, wrapContent).apply { if (idx > 0) topMargin = sdp(12) }
                )
            }
            listContainer.addView(itemsLayout, lpVertical(matchParent, wrapContent).apply { topMargin = sdp(12) })
        } else {
            // 검색 중: API 검색 결과 포스터만 3열 그리드, 결과 없으면 엠티뷰(피그마 node 2891:6885)
            if (searchResults.isNotEmpty()) {
                listContainer.addView(posterGrid(searchResults), lpVertical(matchParent, wrapContent))
            } else {
                listContainer.addView(emptySearchState(), lpVertical(matchParent, emptySearchStateHeight()))
            }
        }
    }

    // 서치바 아래 실제로 보이는 영역(화면 높이 - 서치바 - 하단 내비게이션) 전체를 기준으로 높이를
    // 잡아서, 그 안에서 엠티뷰 묶음을 가운데 정렬한다 — 고정 margin을 썼더니 서치바 바로 아래
    // 붙어 보이던 문제(부자연스러움) 수정.
    private fun emptySearchStateHeight(): Int {
        val screenHeightPx = resources.displayMetrics.heightPixels
        val bottomReserved = navigationBarInset + sdp(96)
        return (screenHeightPx - contentPaddingTop - bottomReserved).coerceAtLeast(sdp(320))
    }

    // 피그마 node 2891:6885: 아카이빙 빈 상태와 같은 "텅" + 고스트 일러스트 + 안내 문구 조합을
    // 가운데 정렬. 묶음 내부 간격은 피그마 그대로: "텅"이 일러스트 위쪽에 19dp 겹치고, 안내
    // 문구는 일러스트 상단에서 226dp 아래(일러스트 하단과 약간 겹침)에 온다.
    //
    // empty_state_illustration.png는 투명 배경이 아니라 앱 배경색(#212121)으로 꽉 채워진
    // 정사각형 에셋이다(아카이빙 빈 화면처럼 배경이 단색일 때만 자연스럽게 섞인다). 이 화면은
    // 뒤에 그라디언트 블롭을 그대로 보여줘야 해서(요청: 흐린 배경 유지) 그 배경색을 깔아 가리는
    // 대신, TransparentAsset으로 그 배경색만 실제로 투명하게 걷어낸 비트맵을 쓴다. "텅"보다
    // 일러스트를 먼저 그려서 겹치는 부분(위쪽 19dp)에서도 텍스트가 항상 보이게 한다.
    private fun emptySearchState(): FrameLayout {
        return FrameLayout(this).apply {
            val cluster = FrameLayout(this@SearchActivity).apply {
                addView(ImageView(this@SearchActivity).apply {
                    setImageBitmap(TransparentAsset.keyedOut(this@SearchActivity, R.drawable.empty_state_illustration))
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }, FrameLayout.LayoutParams(sdp(239), sdp(243), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                    topMargin = sdp(19)
                })

                addView(TextView(this@SearchActivity).apply {
                    text = "텅"
                    setTextColor(Color.parseColor("#DAFF9E"))
                    textSize = ssp(32)
                    typeface = Typeface.create("sans-serif", Typeface.BOLD)
                    gravity = Gravity.CENTER
                    includeFontPadding = false
                }, FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.TOP or Gravity.CENTER_HORIZONTAL))

                addView(TextView(this@SearchActivity).apply {
                    text = "검색 결과가 없어요"
                    setTextColor(Color.parseColor("#E7E7E7"))
                    textSize = ssp(14)
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    gravity = Gravity.CENTER
                    includeFontPadding = false
                }, FrameLayout.LayoutParams(matchParent, wrapContent, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                    topMargin = sdp(19 + 226)
                })
            }
            addView(cluster, FrameLayout.LayoutParams(matchParent, wrapContent, Gravity.CENTER))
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
            if (item.posterUrl != null) {
                load(item.posterUrl) { crossfade(true); allowHardware(false) }
            } else {
                setImageResource(item.posterRes)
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
            setOnClickListener { openDetail(item) }
        }
    }

    private fun openDetail(item: SearchItem) {
        val target = if (item.type == ContentType.MOVIE) ContentDetailActivity::class.java
                     else DramaDetailActivity::class.java
        startActivity(Intent(this, target).apply {
            putExtra("title", item.title)
            putExtra("releaseDate", item.releaseDate)
            putExtra("description", item.description)
            putStringArrayListExtra("cast", ArrayList(item.cast))
            putExtra("posterRes", item.posterRes)
            putExtra("posterUrl", item.posterUrl)
            putExtra("contentId", item.contentId)
        })
    }

    // 포스터뿐 아니라 옆 제목·칩을 눌러도 같은 콘텐츠로 이동하도록 행 전체를 클릭 가능하게 둔다.
    private fun contentRow(item: SearchItem): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            isClickable = true
            isFocusable = true
            setOnClickListener { openDetail(item) }

            addView(posterCard(item), LinearLayout.LayoutParams(sdp(80), sdp(120)).apply { rightMargin = sdp(24) })
            addView(textSection(item), LinearLayout.LayoutParams(0, wrapContent, 1f))
        }
    }

    // 피그마 node 2404:5973: 제목 아래 줄거리 한두 줄이 먼저 오고, 그다음 칩 묶음.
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

            if (item.description.isNotBlank()) {
                addView(TextView(this@SearchActivity).apply {
                    text = item.description
                    setTextColor(Color.parseColor("#E7E7E7"))
                    textSize = ssp(12)
                    typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                    includeFontPadding = false
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                }, lpVertical(matchParent, wrapContent).apply { topMargin = sdp(8) })
            }

            addView(chipRow(item), lpVertical(wrapContent, wrapContent).apply {
                topMargin = if (item.description.isNotBlank()) sdp(16) else sdp(12)
            })
        }
    }

    private fun chipRow(item: SearchItem): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(chip(item.typeLabel, "#DAFF9E"), LinearLayout.LayoutParams(wrapContent, wrapContent).apply { rightMargin = sdp(4) })
            if (item.year.isNotBlank()) {
                addView(chip(item.year, "#FFEF9E"), LinearLayout.LayoutParams(wrapContent, wrapContent).apply { rightMargin = sdp(4) })
            }
            if (item.genre.isNotBlank()) {
                addView(chip(item.genre, "#C9E6FF"), LinearLayout.LayoutParams(wrapContent, wrapContent))
            }
        }
    }

    private fun chip(text: String, bgColor: String): TextView {
        return TextView(this).apply {
            this.text = text
            setTextColor(Color.BLACK)
            textSize = ssp(11)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER
            setPadding(sdp(10), sdp(4), sdp(10), sdp(4))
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

    private fun gradientBlob(): View {
        return object : View(this@SearchActivity) {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            private val colorCenter = Color.argb(32, 0xDA, 0xFF, 0x9E)
            private val colorMid    = Color.argb(16, 0xDA, 0xFF, 0x9E)
            private val colorEdge   = Color.argb(0, 0x22, 0x22, 0x22)

            override fun onDraw(canvas: Canvas) {
                val s = width / 594f

                paint.shader = RadialGradient(
                    208.5f * s, 208.5f * s, 208.5f * s,
                    intArrayOf(colorCenter, colorMid, colorEdge),
                    floatArrayOf(0f, 0.5913f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(208.5f * s, 208.5f * s, 208.5f * s, paint)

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
                        onQueryChanged(s?.toString() ?: "")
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
        val typeLabel: String,
        val year: String,
        val genre: String,
        val posterRes: Int,
        val releaseDate: String = "",
        val description: String = "",
        val cast: List<String> = emptyList(),
        val posterUrl: String? = null,
        val contentId: Int = 0
    )
}
