package com.example.login_team.home.detail

import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
import android.view.WindowManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.login_team.common.EmotionIcons
import com.example.login_team.common.NavBarHelper
import com.example.login_team.R
import com.example.login_team.common.OttLogos
import com.example.login_team.common.RatingBadge
import com.example.login_team.common.RecordRepository
import com.example.login_team.common.expandTouchArea
import com.example.login_team.network.ApiClient
import com.example.login_team.network.CastDto
import com.example.login_team.network.ContentDetailVideoDto
import com.example.login_team.network.OttProviderDto
import com.example.login_team.network.UpdateFavoriteRequest
import coil.load
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class DramaDetailActivity : AppCompatActivity() {

    companion object {
        private const val EPISODE_TAB_COLOR = "#DAFF9E"
        private const val REVIEW_TAB_COLOR = "#C9E6FF"
        // 기록이 있을 때 카드 배경 — 피그마 node 2022:6378(회차별)/2455:5617(총평)의
        // rgba(218,255,158,0.1) / rgba(201,230,255,0.2)를 ARGB 헥스로 변환한 값
        private const val EPISODE_RECORD_BG = "#1ADAFF9E"
        private const val REVIEW_RECORD_BG = "#33C9E6FF"
    }

    private var isFavorite = false
    private var contentTitle = ""
    private var releaseDate = ""
    private var contentId = 0
    private var posterUrl: String? = null
    private var selectedTab = "episode"   // "episode" | "review"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_drama_detail)

        val rootLayout = findViewById<FrameLayout>(R.id.rootLayout)
        NavBarHelper.attach(rootLayout, 0)

        clipToCircle(findViewById(R.id.ivCast1))
        clipToCircle(findViewById(R.id.ivCast2))
        clipToCircle(findViewById(R.id.ivCast3))

        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        contentTitle = intent.getStringExtra("title") ?: ""
        releaseDate  = intent.getStringExtra("releaseDate") ?: ""
        contentId    = intent.getIntExtra("contentId", 0)
        val description = intent.getStringExtra("description") ?: ""
        val cast = intent.getStringArrayListExtra("cast") ?: emptyList<String>()
        val posterRes = intent.getIntExtra("posterRes", 0)
        posterUrl = intent.getStringExtra("posterUrl")

        if (posterUrl != null) {
            findViewById<ImageView>(R.id.imgHero).load(posterUrl) { crossfade(true); allowHardware(false) }
        } else if (posterRes != 0) {
            findViewById<ImageView>(R.id.imgHero).setImageResource(posterRes)
        }

        val title = contentTitle
        if (title.isNotEmpty()) {
            findViewById<TextView>(R.id.tvTitle).text = title
            findViewById<TextView>(R.id.tvDescription).text = description
            findViewById<TextView>(R.id.tvReleaseDate).text = releaseDate
            if (cast.isEmpty()) {
                findViewById<View>(R.id.castSection).visibility = View.GONE
            } else {
                if (cast.size >= 1) findViewById<TextView>(R.id.tvCast1).text = cast[0]
                if (cast.size >= 2) findViewById<TextView>(R.id.tvCast2).text = cast[1]
                if (cast.size >= 3) findViewById<TextView>(R.id.tvCast3).text = cast[2]
            }
        }

        val tvDesc = findViewById<TextView>(R.id.tvDescription)
        val tvMore = findViewById<TextView>(R.id.tvMoreDescription)
        val tvCollapse = findViewById<TextView>(R.id.tvCollapseDescription)
        tvMore.paintFlags = tvMore.paintFlags or Paint.UNDERLINE_TEXT_FLAG
        tvCollapse.paintFlags = tvCollapse.paintFlags or Paint.UNDERLINE_TEXT_FLAG
        tvMore.setOnClickListener {
            tvDesc.maxLines = Int.MAX_VALUE
            tvDesc.ellipsize = null
            tvMore.visibility = View.GONE
            tvCollapse.visibility = View.VISIBLE
        }
        tvCollapse.setOnClickListener {
            tvDesc.maxLines = 3
            tvDesc.ellipsize = TextUtils.TruncateAt.END
            tvCollapse.visibility = View.GONE
            tvMore.visibility = View.VISIBLE
        }

        val btnFavorite = findViewById<ImageView>(R.id.btnFavorite)
        btnFavorite.setOnClickListener { toggleFavorite(btnFavorite) }
        loadFavoriteState(btnFavorite)

        val displayTitle = title.ifEmpty { "사랑의 불시착" }
        findViewById<View>(R.id.btnBack).apply { setOnClickListener { finish() }; expandTouchArea() }

        // 명장면 더보기
        findViewById<View>(R.id.btnHighlightMore).setOnClickListener {
            startActivity(
                Intent(this, HighlightListActivity::class.java)
                    .putExtra("title", displayTitle)
                    .putExtra("contentType", "drama")
                    .putExtra("contentId", contentId)
            )
        }

        // 회차별/총평 더보기 — 선택된 탭에 따라 이동
        findViewById<View>(R.id.btnEpisodeMore).setOnClickListener {
            if (selectedTab == "episode") {
                startActivity(
                    Intent(this, EpisodeArchiveActivity::class.java)
                        .putExtra("title", displayTitle)
                        .putExtra("releaseDate", releaseDate)
                        .putExtra("contentId", contentId)
                        .putExtra("posterUrl", posterUrl)
                )
            } else {
                startActivity(
                    Intent(this, ReviewListActivity::class.java)
                        .putExtra("title", displayTitle)
                        .putExtra("releaseDate", releaseDate)
                        .putExtra("contentType", "drama")
                        .putExtra("contentId", contentId)
                        .putExtra("posterUrl", posterUrl)
                )
            }
        }

        // 탭 칩 클릭
        val tabEpisode = findViewById<TextView>(R.id.tabEpisode)
        val tabReview  = findViewById<TextView>(R.id.tabReview)

        tabEpisode.setOnClickListener {
            if (selectedTab != "episode") {
                selectedTab = "episode"
                applyTabStyle(tabEpisode, true, EPISODE_TAB_COLOR)
                applyTabStyle(tabReview, false, REVIEW_TAB_COLOR)
                lifecycleScope.launch { refreshRecordCards() }
            }
        }
        tabReview.setOnClickListener {
            if (selectedTab != "review") {
                selectedTab = "review"
                applyTabStyle(tabEpisode, false, EPISODE_TAB_COLOR)
                applyTabStyle(tabReview, true, REVIEW_TAB_COLOR)
                lifecycleScope.launch { refreshRecordCards() }
            }
        }

        // FAB
        findViewById<View>(R.id.fabRecord).setOnClickListener { showRecordTypeDialog(displayTitle) }

        loadContentDetail()
    }

    // GET /contents/{contentType}/{contentId}/detail 하나로 출연진과 예고편을 같이 받는다.
    // /api/videos(검색 모드)는 서버에서 에러가 나서, 이 응답의 videos(TMDB 연동)를 쓴다.
    private fun loadContentDetail() {
        if (contentId <= 0) return
        lifecycleScope.launch {
            val detail = try {
                val response = ApiClient.service.getContentDetailPage("DRAMA", contentId)
                if (response.isSuccessful) response.body() else null
            } catch (e: Exception) {
                Log.e("DramaDetailActivity", "content detail error: ${e.message}", e)
                null
            }

            // 진입 경로(좋아요한 콘텐츠 등)가 Intent extra로 줄거리·방영일을 안 줘도 항상 API 값으로
            // 채운다 — 어디서 들어오든 같은 값이 뜨게 하기 위해 여기서 덮어쓴다.
            val overview = detail?.content?.overview
            if (detail != null && overview.isNullOrBlank()) {
                findViewById<View>(R.id.tvDescription).visibility = View.GONE
                findViewById<View>(R.id.tvMoreDescription).visibility = View.GONE
                findViewById<View>(R.id.tvCollapseDescription).visibility = View.GONE
            } else {
                overview?.takeIf { it.isNotBlank() }?.let {
                    findViewById<TextView>(R.id.tvDescription).text = it
                }
            }
            detail?.content?.releaseDate?.takeIf { it.isNotBlank() }?.let {
                releaseDate = it
                findViewById<TextView>(R.id.tvReleaseDate).text = it
            }

            val casts = detail?.casts.orEmpty()
            if (casts.isNotEmpty()) {
                findViewById<View>(R.id.castSection).visibility = View.VISIBLE
                bindCast(R.id.ivCast1, R.id.tvCast1, casts.getOrNull(0))
                bindCast(R.id.ivCast2, R.id.tvCast2, casts.getOrNull(1))
                bindCast(R.id.ivCast3, R.id.tvCast3, casts.getOrNull(2))
            }

            val videos = detail?.videos.orEmpty()
            findViewById<View>(R.id.emptyVideoPlaceholder).visibility = if (videos.isEmpty()) View.VISIBLE else View.GONE
            bindVideoCard(R.id.cardVideo1, R.id.ivVideoThumb1, R.id.tvVideo1Title, R.id.tvVideo1Subtitle, videos.getOrNull(0))
            bindVideoCard(R.id.cardVideo2, R.id.ivVideoThumb2, R.id.tvVideo2Title, R.id.tvVideo2Subtitle, videos.getOrNull(1))

            // 연령 등급이 없는 콘텐츠(예: 더 사이클)는 뱃지와 구분점(·)을 같이 숨기고
            // 상영 날짜만 보여준다 — 뱃지만 숨기면 "· 2026-09-24"처럼 점만 남는다.
            val ratingDrawable = RatingBadge.drawableFor(detail?.content?.ageRating?.code)
            val ivRating = findViewById<ImageView>(R.id.ivRating)
            val tvRatingDot = findViewById<TextView>(R.id.tvRatingDot)
            if (ratingDrawable != null) {
                ivRating.setImageResource(ratingDrawable)
                ivRating.visibility = View.VISIBLE
                tvRatingDot.visibility = View.VISIBLE
            } else {
                ivRating.visibility = View.GONE
                tvRatingDot.visibility = View.GONE
            }

            bindOttProviders(detail?.ottProviders.orEmpty())

            if (detail != null) recordView()
        }
    }

    // 상세 화면 표시 성공 후 "최근 본 콘텐츠"에 반영되도록 열람 이력을 저장한다. 실패해도
    // 화면 기능에 영향 없는 부가 기록이라 조용히 무시한다.
    private fun recordView() {
        lifecycleScope.launch {
            try {
                ApiClient.service.recordContentView(contentId)
            } catch (e: Exception) {
                Log.e("DramaDetailActivity", "recordContentView error: ${e.message}", e)
            }
        }
    }

    // 로고는 온보딩 OTT 선택 화면과 같은 로컬 드로어블(OttLogos)을 쓴다. 매핑에 없는 제공처는
    // 건너뛴다. TMDB가 "Netflix"와 "Netflix Standard with Ads"처럼 같은 서비스를 여러 항목으로
    // 주기도 해서, 같은 로고로 매핑되면 하나만 보여준다(distinctBy). watchUrl은 항상 null이라
    // (공식 링크 매핑 없음) fallbackUrl(TMDB 시청 정보 페이지)로 연다.
    //
    // 왓챠/애플TV처럼 로고 배경이 거의 검정인 아이콘은 앱의 어두운 배경에 묻혀서 테두리가 안 보여
    // 다른(배경이 밝은 색인) 아이콘보다 작아 보인다(실제 픽셀 크기는 전부 24dp로 동일 — 에셋을
    // 픽셀 단위로 측정해서 확인함). 아이콘 바깥에 얇은 테두리를 둘러서 배경색과 무관하게 항상
    // 같은 경계가 보이게 한다.
    private fun bindOttProviders(providers: List<OttProviderDto>) {
        val row = findViewById<LinearLayout>(R.id.ottProviderRow)
        row.removeAllViews()
        val known = providers.mapNotNull { p -> OttLogos.logoFor(p.name)?.let { p to it } }
            .distinctBy { it.second }
        if (known.isEmpty()) {
            row.visibility = View.GONE
            return
        }
        row.visibility = View.VISIBLE
        known.forEachIndexed { index, (provider, logoRes) ->
            val chip = FrameLayout(this).apply {
                background = GradientDrawable().apply {
                    setColor(Color.TRANSPARENT)
                    cornerRadius = dp(6).toFloat()
                    setStroke(dp(1), Color.parseColor("#6F6F73"))
                }
                val link = provider.watchUrl ?: provider.fallbackUrl
                if (link != null) {
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                }
                addView(ImageView(this@DramaDetailActivity).apply {
                    contentDescription = provider.name
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setImageResource(logoRes)
                    clipToOutline = true
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(view: View, outline: Outline) {
                            outline.setRoundRect(0, 0, view.width, view.height, dp(5).toFloat())
                        }
                    }
                }, FrameLayout.LayoutParams(dp(28), dp(28), Gravity.CENTER))
            }
            row.addView(chip, LinearLayout.LayoutParams(dp(30), dp(30)).apply {
                if (index < known.lastIndex) marginEnd = dp(12)
            })
        }
    }

    private fun clipToCircle(view: View) {
        view.clipToOutline = true
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setOval(0, 0, v.width, v.height)
            }
        }
    }

    private fun bindCast(imageId: Int, textId: Int, cast: CastDto?) {
        if (cast == null) return
        findViewById<TextView>(textId).text = if (!cast.characterName.isNullOrBlank()) {
            "${cast.actorName} (${cast.characterName} 역)"
        } else {
            cast.actorName
        }
        cast.profileUrl?.let { url ->
            findViewById<ImageView>(imageId).load(url) { crossfade(true); allowHardware(false) }
        }
    }

    // 이 콘텐츠와 무관한 영상을 보여주지 않기 위해, 실제 TMDB 연동 영상이 있을 때만 카드를 보여주고
    // 클릭하면 그 영상으로 바로 이동한다. 영상이 없으면 카드 자체를 숨긴다(검색 결과로 대체하지 않음).
    private fun bindVideoCard(cardId: Int, thumbId: Int, titleId: Int, subtitleId: Int, video: ContentDetailVideoDto?) {
        val card = findViewById<View>(cardId)
        if (video != null) {
            card.visibility = View.VISIBLE
            findViewById<TextView>(titleId).text = video.title
            findViewById<TextView>(subtitleId).text = "YouTube"
            video.thumbnailUrl?.let { url ->
                findViewById<ImageView>(thumbId).load(url) { crossfade(true); allowHardware(false) }
            }
            card.setOnClickListener { openYoutubeVideo(video) }
        } else {
            card.visibility = View.GONE
        }
    }

    // YouTube 앱(vnd.youtube:{key})으로 먼저 열고, 앱이 없으면 webUrl(App Link라 앱이 있으면
    // 앱으로, 없으면 브라우저로 열린다)로 연다.
    private fun openYoutubeVideo(video: ContentDetailVideoDto) {
        val web = video.webUrl ?: "https://www.youtube.com/watch?v=${video.videoId}"
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(video.appUrlAndroid ?: "vnd.youtube:${video.videoId}")))
        } catch (e: ActivityNotFoundException) {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(web)))
        }
    }

    override fun onResume() {
        super.onResume()
        refreshRecords()
    }

    private fun refreshRecords() {
        if (contentTitle.isEmpty()) return
        lifecycleScope.launch {
            refreshHighlightCards()
            refreshRecordCards()
        }
    }

    // ── 명장면 카드 (스와이프형, ContentDetailActivity와 동일) ──
    private suspend fun refreshHighlightCards() {
        val container = findViewById<LinearLayout>(R.id.highlightCardContainer)
        container.removeAllViews()

        val highlights = RecordRepository.getHighlights(contentId, contentTitle)
        val cardLp = LinearLayout.LayoutParams(dp(102), LinearLayout.LayoutParams.MATCH_PARENT).apply {
            marginEnd = dp(12)
        }
        highlights.forEach { r ->
            container.addView(buildHighlightCard(r.sceneName, r.timeRange), cardLp)
        }
        container.addView(
            buildAddCard("drama"),
            LinearLayout.LayoutParams(dp(102), LinearLayout.LayoutParams.MATCH_PARENT)
        )
    }

    private fun buildHighlightCard(sceneName: String, timeRange: String): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(15), 0, dp(8), 0)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = dp(12).toFloat()
            }
            addView(TextView(this@DramaDetailActivity).apply {
                text = sceneName
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 12f
                typeface = Typeface.create(typeface, android.graphics.Typeface.BOLD)
                setLineSpacing(0f, 1.5f)
                includeFontPadding = false
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(TextView(this@DramaDetailActivity).apply {
                text = timeRange
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 11f
                includeFontPadding = false
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(4)
            })
        }
    }

    private fun buildAddCard(type: String): FrameLayout {
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = dp(12).toFloat()
            }
            isClickable = true
            isFocusable = true
            addView(ImageView(this@DramaDetailActivity).apply {
                setImageResource(R.drawable.ic_add)
            }, FrameLayout.LayoutParams(dp(24), dp(24)).apply {
                gravity = Gravity.CENTER
            })
            setOnClickListener {
                startActivity(
                    Intent(this@DramaDetailActivity, HighlightRecordActivity::class.java)
                        .putExtra("title", contentTitle.ifEmpty { "사랑의 불시착" })
                        .putExtra("contentType", type)
                        .putExtra("contentId", contentId)
                )
            }
        }
    }

    // ── 회차별/총평 카드 (탭에 따라 다르게, 최신 1건만 표시 — 기록이 없으면 명장면 섹션처럼 + 카드를 보여준다) ──
    private suspend fun refreshRecordCards() {
        val container = findViewById<LinearLayout>(R.id.recordCardContainer)
        container.removeAllViews()

        if (selectedTab == "episode") {
            val latest = RecordRepository.getEpisodes(contentId, contentTitle).getOrNull(0)
            if (latest != null) container.addView(buildEpisodeCard(latest))
            else container.addView(buildEmptyRecordCard { openEpisodeRecord() })
        } else {
            val latest = RecordRepository.getReviews(contentId, contentTitle).getOrNull(0)
            if (latest != null) container.addView(buildReviewCard(latest))
            else container.addView(buildEmptyRecordCard { openReviewRecord() })
        }
    }

    // 기록이 없을 때 — 피그마 node 2404:10667. 기록이 있을 때 보이는 174dp짜리 카드
    // (buildRecordMascotCard)와 같은 크기로 맞추고, 홈 화면과 같은 고스트 일러스트를 쓴다.
    private fun buildEmptyRecordCard(onClick: () -> Unit): FrameLayout {
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = dp(12).toFloat()
            }
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(12).toFloat())
                }
            }

            addView(ImageView(this@DramaDetailActivity).apply {
                setImageResource(R.drawable.home_empty_record_ghost)
            }, FrameLayout.LayoutParams(dp(200), dp(203)).apply {
                gravity = Gravity.TOP or Gravity.END
                topMargin = dp(-11)
                rightMargin = dp(-56)
            })

            addView(TextView(this@DramaDetailActivity).apply {
                text = "아직 기록이 없어요"
                setTextColor(Color.parseColor("#FEFEFE"))
                textSize = 18f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = dp(20)
                topMargin = dp(28)
            })

            addView(TextView(this@DramaDetailActivity).apply {
                text = "새로운 기록을 남겨보세요"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 12f
                includeFontPadding = false
            }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = dp(20)
                topMargin = dp(59)
            })

            addView(FrameLayout(this@DramaDetailActivity).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#FEFEFE"))
                }
                isClickable = true
                isFocusable = true
                setOnClickListener { onClick() }
                addView(ImageView(this@DramaDetailActivity).apply {
                    setImageResource(R.drawable.ic_arrow_forward)
                }, FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
            }, FrameLayout.LayoutParams(dp(32), dp(32)).apply {
                leftMargin = dp(20)
                topMargin = dp(110)
            })
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(174))
        }
    }

    private fun openEpisodeRecord() {
        startActivity(
            Intent(this, EpisodeRecordActivity::class.java)
                .putExtra("title", contentTitle)
                .putExtra("contentId", contentId)
                .putExtra("posterUrl", posterUrl)
        )
    }

    private fun openReviewRecord() {
        startActivity(
            Intent(this, ReviewRecordActivity::class.java)
                .putExtra("title", contentTitle)
                .putExtra("releaseDate", releaseDate)
                .putExtra("contentType", "drama")
                .putExtra("contentId", contentId)
                .putExtra("posterUrl", posterUrl)
        )
    }

    private fun buildEpisodeCard(r: RecordRepository.EpisodeRecord): FrameLayout {
        return buildRecordMascotCard(
            mainText = r.note,
            metaText = "${r.savedAt}ㆍ${r.episode}",
            mascotRes = EmotionIcons.resFor(r.emotionIndex),
            backgroundColor = EPISODE_RECORD_BG
        ) {
            startActivity(
                Intent(this@DramaDetailActivity, EpisodeDetailActivity::class.java)
                    .putExtra("contentTitle", contentTitle)
                    .putExtra("episode", r.episode)
                    .putExtra("note", r.note)
                    .putExtra("savedAt", r.savedAt)
                    .putExtra("releaseDate", releaseDate)
                    .putExtra("emotionIndex", r.emotionIndex)
                    .putExtra("contentId", contentId)
                    .putExtra("editRecordId", r.id)
                    .putExtra("posterUrl", posterUrl)
            )
        }
    }

    private fun buildReviewCard(r: RecordRepository.ReviewRecord): FrameLayout {
        return buildRecordMascotCard(
            mainText = r.reviewText,
            metaText = r.savedAt,
            mascotRes = EmotionIcons.resFor(r.emotionIndex),
            backgroundColor = REVIEW_RECORD_BG
        ) {
            startActivity(
                Intent(this@DramaDetailActivity, ReviewDetailActivity::class.java)
                    .putExtra("contentTitle", contentTitle)
                    .putExtra("reviewText", r.reviewText)
                    .putExtra("savedAt", r.savedAt)
                    .putExtra("releaseDate", releaseDate)
                    .putExtra("contentType", "drama")
                    .putExtra("emotionIndex", r.emotionIndex)
                    .putExtra("contentId", contentId)
                    .putExtra("editRecordId", r.id)
                    .putExtra("posterUrl", posterUrl)
            )
        }
    }

    private fun buildRecordMascotCard(mainText: String, metaText: String, mascotRes: Int, backgroundColor: String, onClick: () -> Unit): FrameLayout {
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor(backgroundColor))
                cornerRadius = dp(12).toFloat()
            }

            // 회차별 기록 더보기(EpisodeArchiveActivity) 카드와 같은 간격: 오른쪽 20dp에 맞춰 붙인다.
            addView(ImageView(this@DramaDetailActivity).apply {
                setImageResource(mascotRes)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }, FrameLayout.LayoutParams(dp(90), dp(90), Gravity.END or Gravity.CENTER_VERTICAL).apply {
                rightMargin = dp(20)
            })

            addView(TextView(this@DramaDetailActivity).apply {
                text = mainText
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 16f
                typeface = Typeface.create(typeface, android.graphics.Typeface.BOLD)
                maxLines = 2
                ellipsize = TextUtils.TruncateAt.END
                includeFontPadding = false
            }, FrameLayout.LayoutParams(dp(170), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = dp(20)
                topMargin = dp(28)
            })

            addView(TextView(this@DramaDetailActivity).apply {
                text = metaText
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 14f
                typeface = Typeface.create(typeface, android.graphics.Typeface.BOLD)
                includeFontPadding = false
            }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = dp(20)
                topMargin = dp(73)
            })

            addView(FrameLayout(this@DramaDetailActivity).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#FEFEFE"))
                }
                isClickable = true
                isFocusable = true
                setOnClickListener { onClick() }
                addView(ImageView(this@DramaDetailActivity).apply {
                    setImageResource(R.drawable.ic_arrow_forward)
                }, FrameLayout.LayoutParams(dp(20), dp(20), Gravity.CENTER))
            }, FrameLayout.LayoutParams(dp(32), dp(32)).apply {
                leftMargin = dp(20)
                topMargin = dp(114)
            })
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(174))
        }
    }

    // 탭별로 색을 구분한다(회차별=라임, 총평=블루) — 피그마 node 2022:6378 / 2455:5617
    private fun applyTabStyle(tab: TextView, active: Boolean, activeColor: String) {
        if (active) {
            tab.setTextColor(Color.parseColor("#3B3B3E"))
            tab.background = GradientDrawable().apply {
                setColor(Color.parseColor(activeColor))
                cornerRadius = dp(999).toFloat()
            }
        } else {
            tab.setTextColor(Color.parseColor("#9F9FA1"))
            tab.background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = dp(999).toFloat()
            }
        }
    }

    // GET/PUT /api/contents/{contentId}/user-state
    // XML의 android:tint가 setImageResource로 바뀐 드로어블 색을 계속 덮어써서 하트가 색이
    // 안 바뀌어 보였다. 영화 상세화면처럼 setColorFilter로 틴트 자체를 매번 덮어쓴다.
    private fun loadFavoriteState(heart: ImageView) {
        if (contentId <= 0) return
        lifecycleScope.launch {
            try {
                val response = ApiClient.service.getUserState(contentId)
                if (response.isSuccessful) {
                    isFavorite = response.body()?.isFavorite ?: false
                    applyFavoriteColor(heart)
                }
            } catch (e: Exception) {
                Log.e("DramaDetailActivity", "getUserState error: ${e.message}", e)
            }
        }
    }

    // 마이페이지 "좋아요한 콘텐츠"와 같은 코랄(#FF7C73)로 맞춘다.
    private fun applyFavoriteColor(heart: ImageView) {
        heart.setColorFilter(Color.parseColor(if (isFavorite) "#FF7C73" else "#9F9FA1"))
    }

    private fun toggleFavorite(heart: ImageView) {
        if (contentId <= 0) return
        val next = !isFavorite
        isFavorite = next
        applyFavoriteColor(heart)
        lifecycleScope.launch {
            try {
                val response = ApiClient.service.updateUserState(contentId, UpdateFavoriteRequest(next))
                if (!response.isSuccessful) {
                    isFavorite = !next
                    applyFavoriteColor(heart)
                }
            } catch (e: Exception) {
                Log.e("DramaDetailActivity", "updateUserState error: ${e.message}", e)
                isFavorite = !next
                applyFavoriteColor(heart)
                Toast.makeText(this@DramaDetailActivity, "좋아요 저장에 실패했어요", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun showRecordTypeDialog(title: String) {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_record_type_drama)
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            val lp = attributes
            lp.dimAmount = 0.49f
            attributes = lp
        }

        dialog.findViewById<View>(R.id.btnClose).setOnClickListener { dialog.dismiss() }
        dialog.findViewById<View>(R.id.optionHighlight).setOnClickListener {
            dialog.dismiss()
            startActivity(
                Intent(this, HighlightRecordActivity::class.java)
                    .putExtra("title", title)
                    .putExtra("contentType", "drama")
                    .putExtra("contentId", contentId)
            )
        }
        dialog.findViewById<View>(R.id.optionEpisode).setOnClickListener {
            dialog.dismiss()
            startActivity(
                Intent(this, EpisodeRecordActivity::class.java)
                    .putExtra("title", title)
                    .putExtra("contentId", contentId)
                    .putExtra("posterUrl", posterUrl)
            )
        }
        dialog.findViewById<View>(R.id.optionReview).setOnClickListener {
            dialog.dismiss()
            startActivity(
                Intent(this, ReviewRecordActivity::class.java)
                    .putExtra("title", title)
                    .putExtra("releaseDate", releaseDate)
                    .putExtra("contentType", "drama")
                    .putExtra("contentId", contentId)
                    .putExtra("posterUrl", posterUrl)
            )
        }

        dialog.show()
    }
}
