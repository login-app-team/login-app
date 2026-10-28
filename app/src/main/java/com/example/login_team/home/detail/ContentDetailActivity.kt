package com.example.login_team.home.detail

import android.app.Dialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.graphics.Paint
import android.net.Uri
import android.os.Bundle
import android.text.TextUtils
import android.util.Log
import android.view.Gravity
import android.view.View
import android.view.ViewOutlineProvider
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.example.login_team.common.EmotionIcons
import com.example.login_team.common.NavBarHelper
import com.example.login_team.R
import com.example.login_team.common.OttLogos
import com.example.login_team.common.expandTouchArea
import com.example.login_team.common.RatingBadge
import com.example.login_team.common.RecordRepository
import com.example.login_team.network.ApiClient
import com.example.login_team.network.CastDto
import com.example.login_team.network.ContentDetailVideoDto
import com.example.login_team.network.OttProviderDto
import com.example.login_team.network.UpdateFavoriteRequest
import coil.load
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class ContentDetailActivity : AppCompatActivity() {

    private var contentTitle = ""
    private var releaseDate = ""
    private var contentId = 0
    private var isFavorite = false
    private var posterUrl: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_content_detail)

        val rootLayout = findViewById<FrameLayout>(R.id.rootLayout)
        NavBarHelper.attach(rootLayout, 0)

        clipToCircle(findViewById(R.id.ivCast1))
        clipToCircle(findViewById(R.id.ivCast2))
        clipToCircle(findViewById(R.id.ivCast3))
        clipToRoundRect(findViewById(R.id.ivVideoThumb1), dp(8))
        clipToRoundRect(findViewById(R.id.ivVideoThumb2), dp(8))

        ViewCompat.setOnApplyWindowInsetsListener(rootLayout) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        contentTitle = intent.getStringExtra("title") ?: ""
        val title = contentTitle
        releaseDate = intent.getStringExtra("releaseDate") ?: ""
        contentId = intent.getIntExtra("contentId", 0)
        val description = intent.getStringExtra("description") ?: ""
        val cast = intent.getStringArrayListExtra("cast") ?: emptyList<String>()
        val posterRes = intent.getIntExtra("posterRes", 0)
        posterUrl = intent.getStringExtra("posterUrl")

        if (posterUrl != null) {
            findViewById<ImageView>(R.id.imgHero).load(posterUrl) { crossfade(true); allowHardware(false) }
        } else if (posterRes != 0) {
            findViewById<ImageView>(R.id.imgHero).setImageResource(posterRes)
        }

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

        val contentTitle = title.ifEmpty { "왕과사는남자" }
        findViewById<View>(R.id.btnBack).apply { setOnClickListener { finish() }; expandTouchArea() }
        findViewById<ImageView>(R.id.btnFavorite).setOnClickListener { toggleFavorite(it as ImageView) }
        loadFavoriteState()
        findViewById<View>(R.id.btnHighlightMore).setOnClickListener {
            startActivity(
                Intent(this, HighlightListActivity::class.java)
                    .putExtra("title", contentTitle)
                    .putExtra("contentType", "movie")
                    .putExtra("contentId", contentId)
            )
        }
        findViewById<View>(R.id.btnReviewMore).setOnClickListener {
            startActivity(
                Intent(this, ReviewListActivity::class.java)
                    .putExtra("title", contentTitle)
                    .putExtra("releaseDate", releaseDate)
                    .putExtra("contentType", "movie")
                    .putExtra("contentId", contentId)
                    .putExtra("posterUrl", posterUrl)
            )
        }
        findViewById<View>(R.id.fabRecord).setOnClickListener { showRecordTypeDialog(contentTitle) }

        loadContentDetail()
    }

    // GET /contents/{contentType}/{contentId}/detail 하나로 출연진과 예고편을 같이 받는다.
    // /api/videos(검색 모드)는 서버에서 에러가 나서, 이 응답의 videos(TMDB 연동)를 쓴다.
    private fun loadContentDetail() {
        if (contentId <= 0) return
        lifecycleScope.launch {
            val detail = try {
                val response = ApiClient.service.getContentDetailPage("MOVIE", contentId)
                if (response.isSuccessful) response.body() else null
            } catch (e: Exception) {
                Log.e("ContentDetailActivity", "content detail error: ${e.message}", e)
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
                Log.e("ContentDetailActivity", "recordContentView error: ${e.message}", e)
            }
        }
    }

    // 로고는 온보딩 OTT 선택 화면과 같은 로컬 드로어블(OttLogos)을 쓴다. 매핑에 없는 제공처는
    // 건너뛴다(원격 로고 대신 깨진 이미지를 보여주는 것보다 안전). TMDB가 "Netflix"와 "Netflix
    // Standard with Ads"처럼 같은 서비스를 여러 항목으로 주기도 해서, 같은 로고로 매핑되면
    // 하나만 보여준다(distinctBy). watchUrl은 항상 null이라(공식 링크 매핑 없음) fallbackUrl
    // (TMDB 시청 정보 페이지)로 연다.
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
                addView(ImageView(this@ContentDetailActivity).apply {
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

            val reviews = RecordRepository.getReviews(contentId, contentTitle)
            val rCard1 = findViewById<View>(R.id.cardReview1)
            val rCardAdd = findViewById<View>(R.id.cardReviewAdd)
            reviews.getOrNull(0)?.let { r ->
                rCard1.visibility = View.VISIBLE
                rCardAdd.visibility = View.GONE
                findViewById<TextView>(R.id.tvReview1Date).text = r.savedAt
                findViewById<TextView>(R.id.tvReview1Text).text = r.reviewText
                findViewById<ImageView>(R.id.ivReviewMascot).setImageResource(EmotionIcons.resFor(r.emotionIndex))
                findViewById<View>(R.id.btnReview1Arrow).setOnClickListener {
                    startActivity(
                        Intent(this@ContentDetailActivity, ReviewDetailActivity::class.java)
                            .putExtra("contentTitle", contentTitle)
                            .putExtra("reviewText", r.reviewText)
                            .putExtra("savedAt", r.savedAt)
                            .putExtra("releaseDate", releaseDate)
                            .putExtra("contentType", "movie")
                            .putExtra("emotionIndex", r.emotionIndex)
                            .putExtra("contentId", contentId)
                            .putExtra("editRecordId", r.id)
                            .putExtra("posterUrl", posterUrl)
                    )
                }
            } ?: run {
                rCard1.visibility = View.GONE
                rCardAdd.visibility = View.VISIBLE
                rCardAdd.setOnClickListener {
                    startActivity(
                        Intent(this@ContentDetailActivity, ReviewRecordActivity::class.java)
                            .putExtra("title", contentTitle)
                            .putExtra("releaseDate", releaseDate)
                            .putExtra("contentType", "movie")
                            .putExtra("contentId", contentId)
                            .putExtra("posterUrl", posterUrl)
                    )
                }
            }
        }
    }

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

        // + 추가 카드 (항상 마지막)
        container.addView(buildAddCard(), LinearLayout.LayoutParams(dp(102), LinearLayout.LayoutParams.MATCH_PARENT))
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

            addView(TextView(this@ContentDetailActivity).apply {
                text = sceneName
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 12f
                setTypeface(typeface, android.graphics.Typeface.BOLD)
                setLineSpacing(0f, 1.5f)
                includeFontPadding = false
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))

            addView(TextView(this@ContentDetailActivity).apply {
                text = timeRange
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 11f
                includeFontPadding = false
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(4)
            })
        }
    }

    private fun buildAddCard(): FrameLayout {
        return FrameLayout(this).apply {
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = dp(12).toFloat()
            }
            isClickable = true
            isFocusable = true
            addView(ImageView(this@ContentDetailActivity).apply {
                setImageResource(R.drawable.ic_add)
            }, FrameLayout.LayoutParams(dp(24), dp(24)).apply {
                gravity = Gravity.CENTER
            })
            setOnClickListener {
                startActivity(
                    Intent(this@ContentDetailActivity, HighlightRecordActivity::class.java)
                        .putExtra("title", contentTitle)
                        .putExtra("contentType", "movie")
                        .putExtra("contentId", contentId)
                )
            }
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    // GET/PUT /api/contents/{contentId}/user-state
    private fun loadFavoriteState() {
        if (contentId <= 0) return
        lifecycleScope.launch {
            try {
                val response = ApiClient.service.getUserState(contentId)
                if (response.isSuccessful) {
                    isFavorite = response.body()?.isFavorite ?: false
                    applyFavoriteIcon()
                }
            } catch (e: Exception) {
                Log.e("ContentDetailActivity", "getUserState error: ${e.message}", e)
            }
        }
    }

    // 마이페이지 "좋아요한 콘텐츠"와 같은 코랄(#FF7C73)로 맞춘다.
    private fun applyFavoriteColor(heart: ImageView) {
        heart.setColorFilter(Color.parseColor(if (isFavorite) "#FF7C73" else "#9F9FA1"))
    }

    private fun applyFavoriteIcon() {
        applyFavoriteColor(findViewById(R.id.btnFavorite))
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
                Log.e("ContentDetailActivity", "updateUserState error: ${e.message}", e)
                isFavorite = !next
                applyFavoriteColor(heart)
                Toast.makeText(this@ContentDetailActivity, "좋아요 저장에 실패했어요", Toast.LENGTH_SHORT).show()
            }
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

    private fun clipToRoundRect(view: View, radiusPx: Int) {
        view.clipToOutline = true
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setRoundRect(0, 0, v.width, v.height, radiusPx.toFloat())
            }
        }
    }

    private fun showRecordTypeDialog(title: String) {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_record_type)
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
                    .putExtra("contentType", "movie")
                    .putExtra("contentId", contentId)
            )
        }
        dialog.findViewById<View>(R.id.optionReview).setOnClickListener {
            dialog.dismiss()
            startActivity(
                Intent(this, ReviewRecordActivity::class.java)
                    .putExtra("title", title)
                    .putExtra("releaseDate", releaseDate)
                    .putExtra("contentType", "movie")
                    .putExtra("contentId", contentId)
                    .putExtra("posterUrl", posterUrl)
            )
        }

        dialog.show()
    }
}