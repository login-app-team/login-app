package com.example.login_team.home

import android.animation.ValueAnimator
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import coil.load
import com.example.login_team.R
import com.example.login_team.common.AuthTokenStore
import com.example.login_team.common.ContentType
import com.example.login_team.common.KeyboardUtils
import com.example.login_team.common.OttLogos
import com.example.login_team.common.expandTouchArea
import com.example.login_team.home.detail.ContentDetailActivity
import com.example.login_team.home.detail.DramaDetailActivity
import com.example.login_team.network.ApiClient
import com.example.login_team.network.ChatHistoryEntry
import com.example.login_team.network.ChatIntent
import com.example.login_team.network.ChatOttProvider
import com.example.login_team.network.ChatRecommendation
import com.example.login_team.network.ChatRequest
import com.example.login_team.network.contentIdOrNull
import com.example.login_team.network.toContentType
import com.example.login_team.network.toDisplayGenre
import com.example.login_team.network.toTypeLabel
import com.example.login_team.network.toContentSummary
import kotlinx.coroutines.launch

class ChatbotActivity : AppCompatActivity() {

    // 화면 아무 데나(EditText 바깥) 누르면 키보드가 내려가게.
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        KeyboardUtils.dismissIfTouchedOutside(this, ev)
        return super.dispatchTouchEvent(ev)
    }

    private lateinit var root: FrameLayout
    private lateinit var inputField: EditText
    private lateinit var inputRowView: LinearLayout
    private var resultScroll: ScrollView? = null
    private var introScroll: ScrollView? = null
    private var statusBarInset = 0
    private var navigationBarInset = 0
    private var imeInset = 0

    // 질문-답변 한 턴. 재질문해도 이전 턴이 사라지지 않도록 화면을 나가기 전까지 계속 쌓아서 보여준다.
    private class ChatTurn(val query: String) {
        var isSending = true
        var reply: String? = null
        var recommendations: List<ChatRecommendation> = emptyList()
        var intent: ChatIntent? = null
        var errorMessage: String? = null
    }

    private val chatTurns = mutableListOf<ChatTurn>()

    // POST /api/chat 응답 상태. isSending인 동안은 입력창·전송 버튼을 막고 로딩 표시를 보여준다.
    private val isSending: Boolean
        get() = chatTurns.lastOrNull()?.isSending == true

    private val suggestions = listOf(
        "😢 우울할 때 볼 영화 추천해줘",
        "🍚 주말에 가볍게 볼 드라마 추천해줘",
        "😲 반전 있는 영화 추천해줘"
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

        root = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#212121")) }
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            val ime = insets.getInsets(WindowInsetsCompat.Type.ime())
            val barsChanged = statusBarInset != bars.top || navigationBarInset != bars.bottom
            val imeChanged = imeInset != ime.bottom
            statusBarInset = bars.top
            navigationBarInset = bars.bottom
            imeInset = ime.bottom
            if (barsChanged) {
                // 상태바/네비게이션바 변화는 드물고(회전 등) 전체 레이아웃에 영향을 주므로 다시 그린다
                buildUI()
            } else if (imeChanged) {
                // 키보드는 여백만 조정 — 뷰를 새로 만들면 EditText가 포커스를 잃어 키보드가 바로 닫혀버린다
                applyKeyboardInset(animate = true)
            }
            insets
        }
        buildUI()
    }

    private fun buildUI() {
        root.removeAllViews()
        resultScroll = null
        introScroll = null

        val inputRowBottomMargin = sdp(20)

        // 뒤 배경과 이어지는 느낌을 주는 장식용 그라디언트 블롭 (홈 배경과 동일한 그래픽)
        root.addView(gradientBlob(), FrameLayout.LayoutParams(sdp(594), sdp(546)).apply {
            topMargin = -sdp(107)
            leftMargin = sdp(156) - sdp(297)
        })

        if (chatTurns.isEmpty()) {
            // 키보드가 올라오면 살짝 위로 올라와서 겹치지 않게 (applyKeyboardInset에서 조정)
            introScroll = introContent().also {
                root.addView(it, FrameLayout.LayoutParams(matchParent, matchParent))
            }
        } else {
            // 채팅 내용이 길어지면 입력창 위에서 스크롤되도록 ScrollView로 구성
            root.addView(resultContent(), FrameLayout.LayoutParams(matchParent, matchParent).apply {
                topMargin = statusBarInset + sdp(66)
            })
        }

        // 뒤로가기 버튼은 introScroll/resultContent보다 나중에 추가해야 한다 — 먼저 추가하면(이전
        // 코드) 전체 화면 크기인 introScroll이 위에 그려지면서 터치를 가로채 버튼이 눌리지 않았다.
        root.addView(ImageView(this).apply {
            setImageResource(R.drawable.ic_back)
            isClickable = true
            isFocusable = true
            setOnClickListener { finish() }
            expandTouchArea()
        }, FrameLayout.LayoutParams(sdp(24), sdp(24)).apply {
            leftMargin = sdp(16)
            topMargin = statusBarInset + sdp(16)
        })

        inputRowView = inputRow()
        root.addView(inputRowView, FrameLayout.LayoutParams(matchParent, wrapContent, Gravity.BOTTOM).apply {
            leftMargin = sdp(24)
            rightMargin = sdp(24)
            bottomMargin = navigationBarInset + inputRowBottomMargin
        })

        // 입력창/채팅 영역 여백을 현재 키보드 상태에 맞춰 바로 적용 (애니메이션 없이)
        applyKeyboardInset(animate = false)
    }

    // 키보드가 뜨거나 닫힐 때 기존 뷰는 새로 만들지 않고 여백만 조정한다 (EditText 포커스 유지)
    private fun applyKeyboardInset(animate: Boolean) {
        val bottomInset = maxOf(navigationBarInset, imeInset)
        val inputRowMargin = bottomInset + sdp(20)
        val reservedSpace = sdp(20) * 2 + sdp(48)

        if (animate) {
            animateBottomMargin(inputRowView, inputRowMargin)
        } else {
            setBottomMargin(inputRowView, inputRowMargin)
        }

        // 패딩만 다시 잡는다 — 여기서 fullScroll(FOCUS_DOWN)까지 같이 하면 resultContent()가
        // 막 정해둔 "새 답변 맨 위" 스크롤 위치를 buildUI() 직후에 곧바로 덮어써 버린다
        // (이 함수가 buildUI() 끝에서 항상 한 번 더 호출되기 때문).
        resultScroll?.let { sv ->
            sv.setPadding(sv.paddingLeft, sv.paddingTop, sv.paddingRight, bottomInset + reservedSpace)
        }

        // 인사말/추천 질문은 전체를 키보드 높이만큼 다 밀어 올리지 않고, 입력창 위 남은 공간 안에서만
        // 다시 중앙 정렬되도록 bottomMargin을 키운다 — 이전보다 조금만 덜 올라오게 키보드 몫을 줄였다.
        introScroll?.let { sv ->
            val imeLift = (imeInset - navigationBarInset).coerceAtLeast(0)
            val margin = navigationBarInset + reservedSpace + imeLift * 3 / 5
            if (animate) animateBottomMargin(sv, margin) else setBottomMargin(sv, margin)
        }
    }

    private fun setBottomMargin(view: View, margin: Int) {
        (view.layoutParams as? FrameLayout.LayoutParams)?.let {
            it.bottomMargin = margin
            view.layoutParams = it
        }
    }

    private fun animateBottomMargin(view: View, targetMargin: Int) {
        val params = view.layoutParams as? FrameLayout.LayoutParams ?: return
        if (params.bottomMargin == targetMargin) return
        ValueAnimator.ofInt(params.bottomMargin, targetMargin).apply {
            duration = 200
            addUpdateListener { anim ->
                params.bottomMargin = anim.animatedValue as Int
                view.layoutParams = params
            }
            start()
        }
    }

    // ─── 첫 화면: 인사말 + 추천 질문 ───
    // ScrollView + fillViewport로 감싸서, 키보드가 뜨면 bottomMargin이 커져 그 안에서
    // 살짝 위로 다시 중앙 정렬되고(겹치지 않음), 그래도 가려지면 직접 스크롤해서 볼 수 있다.
    private fun introContent(): ScrollView {
        return ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            isFillViewport = true

            val center = FrameLayout(this@ChatbotActivity)
            center.addView(introBody(), FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.CENTER))
            addView(center, ViewGroup.LayoutParams(matchParent, matchParent))
        }
    }

    private fun introBody(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL

            addView(TextView(this@ChatbotActivity).apply {
                val nickname = AuthTokenStore.getNickname().orEmpty()
                text = if (nickname.isBlank()) {
                    "안녕하세요!\n어떤 콘텐츠를\n추천해드릴까요?"
                } else {
                    "안녕하세요. ${nickname}님!\n어떤 콘텐츠를\n추천해드릴까요?"
                }
                setTextColor(Color.parseColor("#FEFEFE"))
                textSize = ssp(24)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                gravity = Gravity.CENTER_HORIZONTAL
                textAlignment = View.TEXT_ALIGNMENT_CENTER
            }, LinearLayout.LayoutParams(wrapContent, wrapContent))

            addView(suggestionColumn(), LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                topMargin = sdp(24)
            })
        }
    }

    private fun suggestionColumn(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            suggestions.forEachIndexed { index, label ->
                addView(suggestionChip(label), LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                    if (index > 0) topMargin = sdp(10)
                })
            }
        }
    }

    private fun suggestionChip(label: String): TextView {
        return TextView(this).apply {
            text = label
            setTextColor(Color.parseColor("#FEFEFE"))
            textSize = ssp(14)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            includeFontPadding = false
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = sdp(12).toFloat()
            }
            setPadding(sdp(16), sdp(10), sdp(16), sdp(10))
            isClickable = true
            isFocusable = true
            setOnClickListener { sendQuery(label) }
        }
    }

    // ─── 대화 결과 화면: 나간 적 없으면 지난 질문·답변이 전부 쌓여서 보인다 ───
    private fun resultContent(): ScrollView {
        lateinit var lastTurnView: View
        return ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            clipToPadding = false
            setPadding(sdp(24), sdp(26), sdp(24), sdp(48))

            val col = LinearLayout(this@ChatbotActivity).apply {
                orientation = LinearLayout.VERTICAL
            }

            chatTurns.forEachIndexed { index, turn ->
                val turnView = turnView(turn)
                col.addView(turnView, LinearLayout.LayoutParams(matchParent, wrapContent).apply {
                    if (index > 0) topMargin = sdp(32)
                })
                lastTurnView = turnView
            }

            addView(col, ViewGroup.LayoutParams(matchParent, wrapContent))

            resultScroll = this
            // 추천 카드가 여러 개라 내용이 길어지면, 맨 아래로 스크롤하면 사용자가 질문·답변을
            // 보려고 위로 스크롤해야 해서 불편하다. 답변이 새로 올 때는 그 턴의 맨 위(그 질문)가
            // 보이게 하고, 더 보고 싶으면 아래로 스크롤하게 한다. 이전 턴들은 그 위에 그대로 남는다.
            post { scrollTo(0, lastTurnView.top) }
        }
    }

    private fun turnView(turn: ChatTurn): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL

            addView(TextView(this@ChatbotActivity).apply {
                text = turn.query
                setTextColor(Color.parseColor("#212121"))
                textSize = ssp(16)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#DAFF9E"))
                    cornerRadius = sdp(12).toFloat()
                }
                setPadding(sdp(16), sdp(12), sdp(16), sdp(12))
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { gravity = Gravity.END })

            when {
                turn.isSending -> addView(botTextBubble("답변을 준비하고 있어요..."), LinearLayout.LayoutParams(matchParent, wrapContent).apply {
                    topMargin = sdp(24)
                })
                turn.errorMessage != null -> addView(botTextBubble(turn.errorMessage.orEmpty()), LinearLayout.LayoutParams(matchParent, wrapContent).apply {
                    topMargin = sdp(24)
                })
                else -> {
                    val reply = turn.reply
                    if (!reply.isNullOrBlank()) {
                        addView(botTextBubble(reply), LinearLayout.LayoutParams(matchParent, wrapContent).apply {
                            topMargin = sdp(24)
                        })
                    }
                    turn.recommendations.forEachIndexed { index, rec ->
                        addView(recommendationCard(rec), LinearLayout.LayoutParams(matchParent, wrapContent).apply {
                            topMargin = if (index == 0 && reply.isNullOrBlank()) sdp(24) else sdp(16)
                        })
                    }
                }
            }
        }
    }

    private fun botTextBubble(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            setTextColor(Color.parseColor("#FEFEFE"))
            textSize = ssp(15)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            includeFontPadding = false
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#2C2C2E"))
                cornerRadius = sdp(12).toFloat()
            }
            setPadding(sdp(16), sdp(12), sdp(16), sdp(12))
        }
    }

    private fun recommendationCard(rec: ChatRecommendation): LinearLayout {
        val summary = rec.toContentSummary()
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            isClickable = true
            isFocusable = true
            setOnClickListener { openContentDetail(rec) }

            addView(ImageView(this@ChatbotActivity).apply {
                if (rec.posterUrl != null) {
                    load(rec.posterUrl) { crossfade(true); allowHardware(false) }
                } else {
                    setImageResource(R.drawable.archive_poster_01)
                }
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = GradientDrawable().apply { cornerRadius = sdp(8).toFloat() }
                clipToOutline = true
                outlineProvider = object : android.view.ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: android.graphics.Outline) {
                        outline.setRoundRect(0, 0, view.width, view.height, sdp(8).toFloat())
                    }
                }
            }, LinearLayout.LayoutParams(sdp(102), sdp(153)))

            // 피그마 node 2024:6559: 포스터 바로 아래 OTT 아이콘, 그다음 장르, 그다음 추천 내용 순서.
            // 콘텐츠 상세 화면(DramaDetailActivity.bindOttProviders)과 같은 규칙: 로고는 TMDB가
            // 주는 원격 이미지 대신 앱의 로컬 드로어블(OttLogos)만 쓴다 — TMDB 로고는 제공처마다
            // 비율이 들쭉날쭉해서(정사각형이 아닌 것도 있음) CENTER_CROP 시 이상하게 잘려 보였다
            // (예: 왓챠). 매핑에 없는 제공처는 건너뛰고, 같은 로고로 매핑되면 하나만 보여준다.
            val knownOtt = rec.ottProviders.mapNotNull { p -> OttLogos.logoFor(p.name)?.let { p to it } }
                .distinctBy { it.second }
            if (knownOtt.isNotEmpty()) {
                addView(ottRow(knownOtt), LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                    topMargin = sdp(20)
                })
            }
            val hasOtt = knownOtt.isNotEmpty()

            addView(TextView(this@ChatbotActivity).apply {
                val genre = summary.toDisplayGenre()
                text = if (genre != null) "${summary.toTypeLabel()} · $genre" else summary.toTypeLabel()
                setTextColor(Color.parseColor("#B7B7B8"))
                textSize = ssp(13)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { topMargin = if (hasOtt) sdp(8) else sdp(20) })

            addView(TextView(this@ChatbotActivity).apply {
                text = rec.title
                setTextColor(Color.parseColor("#FEFEFE"))
                textSize = ssp(16)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { topMargin = sdp(8) })

            rec.reason?.takeIf { it.isNotBlank() }?.let { reason ->
                addView(TextView(this@ChatbotActivity).apply {
                    text = reason
                    setTextColor(Color.parseColor("#DAFF9E"))
                    textSize = ssp(14)
                    typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                    includeFontPadding = false
                }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { topMargin = sdp(8) })
            }

            rec.overview?.takeIf { it.isNotBlank() }?.let { overview ->
                addView(TextView(this@ChatbotActivity).apply {
                    text = overview
                    setTextColor(Color.parseColor("#E7E7E7"))
                    textSize = ssp(14)
                    typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                    includeFontPadding = false
                    maxLines = 3
                    ellipsize = android.text.TextUtils.TruncateAt.END
                }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { topMargin = sdp(8) })
            }
        }
    }

    // 콘텐츠 상세(DramaDetailActivity.bindOttProviders)와 같은 칩 스타일: 로고 바깥에 얇은
    // 테두리(#6F6F73)를 둘러서, 배경이 거의 검정인 로고(왓챠·애플TV 등)도 어두운 화면 배경에
    // 묻히지 않고 항상 같은 크기로 보이게 한다.
    private fun ottRow(known: List<Pair<ChatOttProvider, Int>>): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            known.forEachIndexed { index, (provider, logoRes) ->
                val chip = FrameLayout(this@ChatbotActivity).apply {
                    background = GradientDrawable().apply {
                        setColor(Color.TRANSPARENT)
                        cornerRadius = sdp(6).toFloat()
                        setStroke(sdp(1), Color.parseColor("#6F6F73"))
                    }
                    val link = provider.watchUrl
                    if (link != null) {
                        isClickable = true
                        isFocusable = true
                        setOnClickListener { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link))) }
                    }
                    addView(ImageView(this@ChatbotActivity).apply {
                        contentDescription = provider.name
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        setImageResource(logoRes)
                        clipToOutline = true
                        outlineProvider = object : android.view.ViewOutlineProvider() {
                            override fun getOutline(view: View, outline: android.graphics.Outline) {
                                outline.setRoundRect(0, 0, view.width, view.height, sdp(5).toFloat())
                            }
                        }
                    }, FrameLayout.LayoutParams(sdp(28), sdp(28), Gravity.CENTER))
                }
                addView(chip, LinearLayout.LayoutParams(sdp(30), sdp(30)).apply {
                    if (index < known.lastIndex) marginEnd = sdp(10)
                })
            }
        }
    }

    private fun openContentDetail(rec: ChatRecommendation) {
        val contentId = rec.contentIdOrNull() ?: return
        val target = if (rec.toContentSummary().toContentType() == ContentType.MOVIE) {
            ContentDetailActivity::class.java
        } else {
            DramaDetailActivity::class.java
        }
        startActivity(Intent(this, target).apply {
            putExtra("title", rec.title)
            putExtra("description", rec.overview.orEmpty())
            putExtra("posterUrl", rec.posterUrl)
            putExtra("contentId", contentId)
        })
    }

    private fun sendQuery(text: String) {
        if (isSending) return
        val trimmed = text.trim()
        if (trimmed.isBlank()) return
        if (trimmed.length > 2000) {
            Toast.makeText(this, "메시지는 2000자 이내로 입력해주세요", Toast.LENGTH_SHORT).show()
            return
        }

        val history = buildChatHistory()
        val turn = ChatTurn(trimmed)
        chatTurns.add(turn)
        inputField.setText("")
        buildUI()

        lifecycleScope.launch {
            try {
                val response = ApiClient.chatService.chat(
                    ChatRequest(message = trimmed, limit = 5, history = history)
                )
                if (response.isSuccessful) {
                    val body = response.body()
                    turn.reply = body?.reply.orEmpty()
                    turn.recommendations = body?.recommendations.orEmpty()
                    turn.intent = body?.intent
                } else {
                    turn.errorMessage = errorMessageFor(response.code())
                }
            } catch (e: Exception) {
                Log.e("ChatbotActivity", "chat API error: ${e.message}", e)
                turn.errorMessage = "네트워크 연결을 확인해주세요"
            } finally {
                turn.isSending = false
                buildUI()
            }
        }
    }

    // CHAT_API_SPEC.md 2.1: 지난 대화 중 성공한 턴만, 오래된 것부터 user/assistant 한 쌍씩 넣고
    // 최근 6개(3쌍)만 보낸다. 서버는 대화를 저장하지 않으므로 매 요청마다 앱이 다시 실어 보내야
    // 하고, 화면을 나가면(chatTurns가 사라지면) 자연히 새 대화로 시작된다.
    private fun buildChatHistory(): List<ChatHistoryEntry> {
        val entries = mutableListOf<ChatHistoryEntry>()
        for (turn in chatTurns) {
            if (turn.isSending || turn.errorMessage != null) continue
            // history의 user text 한도는 500자(지금 입력창 한도 2000자보다 작다) — 옛 턴이
            // 한도를 넘기면 그 턴 때문에 다음 질문까지 통째로 CHAT_HISTORY_LIMIT_EXCEEDED로
            // 막히니 여기서 미리 자른다. assistant text는 서버가 안 쓰므로(명세) 생략한다.
            entries += ChatHistoryEntry(role = "user", text = turn.query.take(500))
            entries += ChatHistoryEntry(
                role = "assistant",
                text = "",
                recommendedContentIds = turn.recommendations.map { it.contentId }.take(10),
                intent = turn.intent
            )
        }
        return entries.takeLast(6)
    }

    private fun errorMessageFor(code: Int): String = when (code) {
        429 -> "잠시 후 다시 시도해 주세요"
        503 -> "지금은 챗봇을 사용할 수 없어요"
        else -> "답변을 만들지 못했어요. 다시 시도해 주세요"
    }

    // ─── 배경 그라디언트 blob ───
    private fun gradientBlob(): View {
        return object : View(this@ChatbotActivity) {
            private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
            private val colorCenter = Color.argb(32, 0xDA, 0xFF, 0x9E)
            private val colorMid = Color.argb(16, 0xDA, 0xFF, 0x9E)
            private val colorEdge = Color.argb(0, 0x22, 0x22, 0x22)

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

    private fun inputRow(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL

            inputField = EditText(this@ChatbotActivity).apply {
                hint = "어떤 콘텐츠를 찾고 있나요?"
                setHintTextColor(Color.parseColor("#B7B7B8"))
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = ssp(16)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#3B3B3E"))
                    cornerRadius = sdp(12).toFloat()
                }
                setSingleLine(true)
                inputType = InputType.TYPE_CLASS_TEXT
                setPadding(sdp(16), 0, sdp(16), 0)
                isEnabled = !isSending
            }
            addView(inputField, LinearLayout.LayoutParams(0, sdp(48), 1f))

            addView(ImageView(this@ChatbotActivity).apply {
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#DAFF9E"))
                    shape = GradientDrawable.OVAL
                }
                setImageResource(R.drawable.ic_send)
                scaleType = ImageView.ScaleType.CENTER
                isClickable = !isSending
                isFocusable = !isSending
                alpha = if (isSending) 0.5f else 1f
                setOnClickListener { sendQuery(inputField.text.toString()) }
            }, LinearLayout.LayoutParams(sdp(48), sdp(48)).apply {
                leftMargin = sdp(12)
            })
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
