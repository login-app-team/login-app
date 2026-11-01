package com.example.login_team.home.detail

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import coil.load
import com.example.login_team.R
import com.example.login_team.common.expandTouchArea
import com.example.login_team.common.EmotionIcons
import com.example.login_team.common.EpisodeNumbering
import com.example.login_team.common.GradientBlobView
import com.example.login_team.common.KeyboardUtils
import com.example.login_team.common.RecordRepository
import com.example.login_team.network.ApiClient
import com.example.login_team.network.SeasonDto
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class EpisodeRecordActivity : AppCompatActivity() {

    // 화면 아무 데나(EditText 바깥) 누르면 키보드가 내려가게.
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        KeyboardUtils.dismissIfTouchedOutside(this, ev)
        return super.dispatchTouchEvent(ev)
    }

    private lateinit var root: FrameLayout
    private lateinit var etNote: EditText
    private lateinit var tvEpisode: TextView
    private lateinit var btnSave: TextView

    private var statusBarInset = 0
    private var navBarInset = 0

    private var contentTitle = ""
    private var releaseDate = ""
    private var contentId = 0
    private var editRecordId = 0
    private var selectedEpisode = 1
    private var posterUrl: String? = null
    private var totalEpisodes: Int? = null
    private var seasons: List<SeasonDto> = emptyList()

    private var isEditMode = false
    private var originalEpisode = ""
    private var originalNote = ""
    private var originalSavedAt = ""
    private var originalEmotionIndex = -1

    private val emotionDrawables = EmotionIcons.drawables
    private val emotionIcons = mutableListOf<ImageView>()
    private var selectedEmotionIndex = -1

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        contentTitle = intent.getStringExtra("title") ?: ""
        releaseDate  = intent.getStringExtra("releaseDate") ?: ""
        contentId    = intent.getIntExtra("contentId", 0)
        isEditMode   = intent.getBooleanExtra("editMode", false)
        editRecordId = intent.getIntExtra("editRecordId", 0)
        posterUrl    = intent.getStringExtra("posterUrl")

        if (isEditMode) {
            originalEpisode = intent.getStringExtra("editEpisode") ?: ""
            originalNote    = intent.getStringExtra("editNote") ?: ""
            originalSavedAt = intent.getStringExtra("editSavedAt") ?: ""
            originalEmotionIndex = intent.getIntExtra("editEmotionIndex", -1)
            // 피그마 node 2222:7017: 수정 화면은 이모지를 비워둔 채로 시작해서 5개 중 다시
            // 고르게 한다(selectedEmotionIndex는 기본값 -1 그대로 둔다).
            // "3화" → 3
            selectedEpisode = originalEpisode.replace("화", "").trim().toIntOrNull() ?: 1
        }

        root = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#212121")) }
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            if (statusBarInset != bars.top || navBarInset != bars.bottom) {
                statusBarInset = bars.top
                navBarInset    = bars.bottom
                buildUI()
            }
            insets
        }
        buildUI()
        if (contentId > 0) loadEpisodeInfo()
    }

    // 서버가 12시간 캐시하므로 화면 진입 때마다 불러도 부담이 작다.
    private fun loadEpisodeInfo() {
        lifecycleScope.launch {
            try {
                val response = ApiClient.service.getContentDetailPage("DRAMA", contentId)
                if (response.isSuccessful) {
                    val content = response.body()?.content
                    totalEpisodes = content?.totalEpisodes
                    seasons = content?.seasons.orEmpty()
                }
            } catch (e: Exception) {
                // 실패하면 totalEpisodes가 null로 남아 팝업에서 "회차 정보가 없어요"로 처리된다.
            }
        }
    }

    private fun buildUI() {
        root.removeAllViews()
        val headerH = statusBarInset + dp(64)
        val bottomH = dp(48) + dp(16) + dp(16) + navBarInset

        // 배경 그라디언트 blob (피그마: 중심 x=calc(41.67%+6px)=156dp, top=-107px, 594x546dp)
        root.addView(GradientBlobView.create(this), FrameLayout.LayoutParams(dp(594), dp(546)).apply {
            gravity = Gravity.TOP
            topMargin = -dp(107)
            leftMargin = -dp(141)
        })

        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, headerH, 0, bottomH)
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        // 포스터 + 제목 + 회차 + 날짜
        content.addView(buildPosterSection(), LinearLayout.LayoutParams(matchParent, wrapContent).apply {
            topMargin = dp(16)
        })

        // 감정 기록
        content.addView(buildEmotionSection(), LinearLayout.LayoutParams(matchParent, wrapContent).apply {
            topMargin = dp(32)
        })

        // 노트 EditText
        content.addView(buildNoteSection(), LinearLayout.LayoutParams(matchParent, wrapContent).apply {
            topMargin = dp(16)
            leftMargin = dp(16)
            rightMargin = dp(16)
            bottomMargin = dp(16)
        })

        scroll.addView(content, ViewGroup.LayoutParams(matchParent, wrapContent))
        root.addView(scroll, FrameLayout.LayoutParams(matchParent, matchParent))

        root.addView(buildHeader(headerH), FrameLayout.LayoutParams(matchParent, headerH))

        root.addView(buildBottomButtons(), FrameLayout.LayoutParams(matchParent, dp(48)).apply {
            gravity = Gravity.BOTTOM
            bottomMargin = dp(16) + navBarInset
            leftMargin = dp(16)
            rightMargin = dp(16)
        })
    }

    private fun buildPosterSection(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), 0, dp(16), 0)

            val posterView: View = if (!posterUrl.isNullOrBlank()) {
                ImageView(this@EpisodeRecordActivity).apply {
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    clipToOutline = true
                    outlineProvider = object : ViewOutlineProvider() {
                        override fun getOutline(v: View, outline: Outline) {
                            outline.setRoundRect(0, 0, v.width, v.height, dp(8).toFloat())
                        }
                    }
                    elevation = dp(4).toFloat()
                    load(posterUrl) { crossfade(true); allowHardware(false) }
                }
            } else {
                FrameLayout(this@EpisodeRecordActivity).apply {
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#3B3B3E"))
                        cornerRadius = dp(8).toFloat()
                    }
                }
            }
            addView(posterView, LinearLayout.LayoutParams(dp(80), dp(120)))

            // 제목 + 회차 + 날짜
            addView(LinearLayout(this@EpisodeRecordActivity).apply {
                orientation = LinearLayout.VERTICAL

                addView(TextView(this@EpisodeRecordActivity).apply {
                    text = contentTitle
                    setTextColor(Color.parseColor("#E7E7E7"))
                    textSize = 24f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    includeFontPadding = false
                }, LinearLayout.LayoutParams(wrapContent, wrapContent))

                addView(buildEpisodeChip(), LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                    topMargin = dp(8)
                })

                if (releaseDate.isNotEmpty()) {
                    addView(TextView(this@EpisodeRecordActivity).apply {
                        text = releaseDate
                        setTextColor(Color.parseColor("#9F9FA1"))
                        textSize = 16f
                        includeFontPadding = false
                    }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                        topMargin = dp(8)
                    })
                }
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                leftMargin = dp(20)
            })
        }
    }

    private fun buildEpisodeChip(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(4), dp(6), dp(4))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#58585D"))
                cornerRadius = dp(8).toFloat()
            }
            isClickable = true
            isFocusable = true

            tvEpisode = TextView(this@EpisodeRecordActivity).apply {
                text = "${selectedEpisode}화"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 12f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }
            addView(tvEpisode, LinearLayout.LayoutParams(wrapContent, wrapContent))

            addView(ImageView(this@EpisodeRecordActivity).apply {
                setImageResource(R.drawable.ic_arrow_down)
                setColorFilter(Color.parseColor("#E7E7E7"))
            }, LinearLayout.LayoutParams(dp(20), dp(20)).apply {
                leftMargin = dp(2)
            })

            setOnClickListener { showEpisodePopup(this) }
        }
    }

    private fun buildEmotionSection(): LinearLayout {
        emotionIcons.clear()
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, dp(16), 0)

            addView(TextView(this@EpisodeRecordActivity).apply {
                text = "감정 이모지 선택"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 16f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent))

            addView(LinearLayout(this@EpisodeRecordActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.BOTTOM
                emotionDrawables.forEachIndexed { i, drawableRes ->
                    if (i > 0) addView(Space(this@EpisodeRecordActivity), LinearLayout.LayoutParams(0, 1, 1f))
                    val selected = i == selectedEmotionIndex
                    val icon = ImageView(this@EpisodeRecordActivity).apply {
                        setImageResource(drawableRes)
                        alpha = if (selected) 1f else 0.5f
                        setOnClickListener { selectEmotion(i) }
                    }
                    emotionIcons.add(icon)
                    val size = dp(if (selected) 60 else 50)
                    addView(icon, LinearLayout.LayoutParams(size, size))
                }
            }, LinearLayout.LayoutParams(matchParent, wrapContent).apply {
                topMargin = dp(16)
            })
        }
    }

    private fun selectEmotion(index: Int) {
        selectedEmotionIndex = index
        emotionIcons.forEachIndexed { i, icon ->
            val selected = i == index
            icon.alpha = if (selected) 1f else 0.5f
            val size = dp(if (selected) 60 else 50)
            icon.layoutParams = icon.layoutParams.apply {
                width = size
                height = size
            }
            icon.requestLayout()
        }
        refreshSaveButtonState()
    }

    private fun buildNoteSection(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL

            addView(TextView(this@EpisodeRecordActivity).apply {
                text = "회차 기록 작성"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 16f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent))

            addView(buildNoteInputCard(), LinearLayout.LayoutParams(matchParent, wrapContent).apply {
                topMargin = dp(8)
            })
        }
    }

    private fun buildNoteInputCard(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(16), dp(16), dp(16), dp(16))
            minimumHeight = dp(100)

            etNote = EditText(this@EpisodeRecordActivity).apply {
                hint = "회차별 감상을 남겨주세요."
                setHintTextColor(Color.parseColor("#80E7E7E7"))
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 14f
                includeFontPadding = false
                setLineSpacing(0f, 1.5f)
                background = null
                maxLines = Int.MAX_VALUE
                inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_FLAG_MULTI_LINE
                gravity = Gravity.TOP
                if (isEditMode) {
                    setText(originalNote)
                    setSelection(originalNote.length)
                }
                addTextChangedListener(object : android.text.TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                    override fun afterTextChanged(s: android.text.Editable?) { refreshSaveButtonState() }
                })
                setOnTouchListener { v, event ->
                    v.parent.requestDisallowInterceptTouchEvent(true)
                    if (event.action == android.view.MotionEvent.ACTION_UP) {
                        v.parent.requestDisallowInterceptTouchEvent(false)
                    }
                    false
                }
            }
            addView(etNote, LinearLayout.LayoutParams(matchParent, wrapContent))
        }
    }

    private fun buildHeader(headerH: Int): FrameLayout {
        return FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#212121"))

            addView(ImageView(this@EpisodeRecordActivity).apply {
                setImageResource(R.drawable.ic_back)
                isClickable = true
                isFocusable = true
                setOnClickListener { finish() }
                expandTouchArea()
            }, FrameLayout.LayoutParams(dp(24), dp(24)).apply {
                gravity = Gravity.START or Gravity.BOTTOM
                leftMargin = dp(16)
                bottomMargin = dp(16)
            })

            addView(TextView(this@EpisodeRecordActivity).apply {
                text = "회차별 기록"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 24f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                gravity = Gravity.CENTER
                includeFontPadding = false
            }, FrameLayout.LayoutParams(matchParent, dp(56)).apply {
                gravity = Gravity.BOTTOM
            })
        }
    }

    private fun buildBottomButtons(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL

            addView(TextView(this@EpisodeRecordActivity).apply {
                text = "취소"
                setTextColor(Color.parseColor("#9F9FA1"))
                textSize = 14f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                gravity = Gravity.CENTER
                includeFontPadding = false
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#3B3B3E"))
                    cornerRadius = dp(12).toFloat()
                }
                isClickable = true
                isFocusable = true
                setOnClickListener { finish() }
            }, LinearLayout.LayoutParams(0, matchParent, 1f).apply {
                rightMargin = dp(8)
            })

            btnSave = TextView(this@EpisodeRecordActivity).apply {
                text = "저장"
                textSize = 14f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                gravity = Gravity.CENTER
                includeFontPadding = false
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                }
                isClickable = true
                isFocusable = true
                setOnClickListener { saveAndFinish() }
            }
            addView(btnSave, LinearLayout.LayoutParams(0, matchParent, 1f).apply {
                leftMargin = dp(8)
            })
            refreshSaveButtonState()
        }
    }

    // 수정 모드는 이모지를 비워둔 채로 시작하므로, 5개 중 하나를 다시 고르기 전까지 저장
    // 버튼을 비활성화한다(피그마 node 2222:7017). 새로 작성하는 경우에는 항상 활성 상태를 유지한다.
    private fun refreshSaveButtonState() {
        if (!::btnSave.isInitialized) return
        val enabled = !isEditMode || selectedEmotionIndex in emotionDrawables.indices
        btnSave.isEnabled = enabled
        (btnSave.background as GradientDrawable).setColor(
            Color.parseColor(if (enabled) "#DAFF9E" else "#58585D")
        )
        btnSave.setTextColor(Color.parseColor(if (enabled) "#3B3B3E" else "#CFCFD0"))
    }

    private fun saveAndFinish() {
        val note = etNote.text.toString().trim()
        if (note.isEmpty()) {
            Toast.makeText(this, "내용을 입력해 주세요.", Toast.LENGTH_SHORT).show()
            return
        }
        if (contentId <= 0) {
            Toast.makeText(this, "콘텐츠 정보를 불러오지 못했어요. 다시 시도해주세요.", Toast.LENGTH_SHORT).show()
            return
        }
        hideKeyboard()
        lifecycleScope.launch {
            val ok = if (isEditMode) {
                RecordRepository.updateEpisode(
                    editRecordId,
                    RecordRepository.EpisodeRecord(contentTitle = contentTitle, episode = "${selectedEpisode}화", note = note, savedAt = originalSavedAt, emotionIndex = selectedEmotionIndex)
                )
            } else {
                RecordRepository.saveEpisode(
                    contentId,
                    RecordRepository.EpisodeRecord(contentTitle = contentTitle, episode = "${selectedEpisode}화", note = note, savedAt = RecordRepository.today(), emotionIndex = selectedEmotionIndex)
                )
            }
            if (ok) {
                if (isEditMode) {
                    startActivity(
                        Intent(this@EpisodeRecordActivity, EpisodeArchiveActivity::class.java)
                            .putExtra("title", contentTitle)
                            .putExtra("contentId", contentId)
                            .putExtra("posterUrl", posterUrl)
                            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
                    )
                } else {
                    Toast.makeText(this@EpisodeRecordActivity, "${selectedEpisode}화 기록이 저장됐어요!", Toast.LENGTH_SHORT).show()
                    finish()
                }
            } else {
                Toast.makeText(this@EpisodeRecordActivity, "저장에 실패했어요. 다시 시도해주세요.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 피그마 node 2064:9693: 회차가 많아도 화면을 다 덮지 않게, 칩 바로 아래 고정 높이(5줄)
    // 드롭다운으로 띄우고 넘치는 회차는 스크롤로 본다.
    private fun showEpisodePopup(anchor: View) {
        val total = totalEpisodes
        if (total == null || total <= 0) {
            Toast.makeText(this, "회차 정보가 없어요", Toast.LENGTH_SHORT).show()
            return
        }

        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.popup_episode_selector)
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            // 액티비티 창과 같은 엣지투엣지 좌표계로 맞춘다 — 안 맞추면 다이얼로그 쪽만 상태바
            // 높이만큼 안으로 들어와서, 칩 바로 아래 계산한 좌표가 아래로 밀려 보인다.
            WindowCompat.setDecorFitsSystemWindows(this, false)
        }
        dialog.findViewById<View>(R.id.popupRoot).setOnClickListener { dialog.dismiss() }

        val anchorLoc = IntArray(2)
        anchor.getLocationInWindow(anchorLoc)
        val rootLoc = IntArray(2)
        root.getLocationInWindow(rootLoc)
        // 회차별 기록 화면은 칩과 더 붙어 보이도록 살짝 위로 당겨서 띄운다.
        val anchorTop = anchorLoc[1] - rootLoc[1] + anchor.height - dp(16)
        // 칩 바로 아래, 칩 중심에 맞춰서 뜨도록 — 화면 가장자리에 걸리면 안으로 당긴다.
        val cardWidth = dp(104)
        val anchorLeft = (anchorLoc[0] - rootLoc[0] + anchor.width / 2 - cardWidth / 2)
            .coerceIn(dp(8), (root.width - cardWidth - dp(8)).coerceAtLeast(dp(8)))

        val container = dialog.findViewById<LinearLayout>(R.id.episodeContainer)
        // 수정 모드에서 기존 선택값이 totalEpisodes 범위 밖이면(과거에 16화 기준으로 저장된 기록)
        // 그 값도 목록 끝에 남겨 선택이 사라지지 않게 한다.
        val lastEpisode = maxOf(total, selectedEpisode)
        val rowHeight = dp(40)
        for (i in 1..lastEpisode) {
            val label = EpisodeNumbering.seasonLabel(i, seasons)?.let { "$it (통산 ${i}화)" } ?: "${i}화"
            container.addView(TextView(this).apply {
                text = label
                textSize = 16f
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(16), 0, dp(16), 0)
                setTextColor(Color.parseColor("#E7E7E7"))
                setBackgroundColor(
                    if (i == selectedEpisode) Color.parseColor("#58585D")
                    else Color.parseColor("#3B3B3E")
                )
                setOnClickListener {
                    selectedEpisode = i
                    tvEpisode.text = "${i}화"
                    refreshSaveButtonState()
                    dialog.dismiss()
                }
            }, LinearLayout.LayoutParams(matchParent, rowHeight))
        }

        val card = dialog.findViewById<View>(R.id.episodeCard)
        card.layoutParams = (card.layoutParams as FrameLayout.LayoutParams).apply {
            topMargin = anchorTop
            leftMargin = anchorLeft
            height = rowHeight * minOf(lastEpisode, 5)
        }

        dialog.show()
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        currentFocus?.let { imm.hideSoftInputFromWindow(it.windowToken, 0) }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private val matchParent = ViewGroup.LayoutParams.MATCH_PARENT
    private val wrapContent = ViewGroup.LayoutParams.WRAP_CONTENT
}
