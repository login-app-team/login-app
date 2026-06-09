package com.example.login_team.home.detail

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.example.login_team.R
import com.example.login_team.common.RecordRepository

class EpisodeRecordActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private lateinit var etNote: EditText
    private lateinit var tvEpisode: TextView

    private var statusBarInset = 0
    private var navBarInset = 0

    private var contentTitle = ""
    private var releaseDate = ""
    private var selectedEpisode = 1

    private var isEditMode = false
    private var originalEpisode = ""
    private var originalNote = ""
    private var originalSavedAt = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)

        contentTitle = intent.getStringExtra("title") ?: ""
        releaseDate  = intent.getStringExtra("releaseDate") ?: ""
        isEditMode   = intent.getBooleanExtra("editMode", false)

        if (isEditMode) {
            originalEpisode = intent.getStringExtra("editEpisode") ?: ""
            originalNote    = intent.getStringExtra("editNote") ?: ""
            originalSavedAt = intent.getStringExtra("editSavedAt") ?: ""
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
    }

    private fun buildUI() {
        root.removeAllViews()
        val headerH = statusBarInset + dp(64)
        val bottomH = dp(48) + dp(16) + dp(16) + navBarInset

        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, headerH, 0, bottomH)
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        // 포스터
        content.addView(buildPosterSection(), LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
            topMargin = dp(24)
        })

        // 에피소드 선택 pill
        content.addView(buildEpisodePill(), LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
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
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL

            addView(FrameLayout(this@EpisodeRecordActivity).apply {
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#3B3B3E"))
                    cornerRadius = dp(12).toFloat()
                }
                elevation = dp(6).toFloat()
            }, LinearLayout.LayoutParams(dp(116), dp(174)))

            addView(TextView(this@EpisodeRecordActivity).apply {
                text = contentTitle
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 18f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                gravity = Gravity.CENTER
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                topMargin = dp(16)
            })

            val year = releaseDate.take(4)
            val typeLabel = "드라마" + if (year.length == 4) " · $year" else ""
            addView(TextView(this@EpisodeRecordActivity).apply {
                text = typeLabel
                setTextColor(Color.parseColor("#9F9FA1"))
                textSize = 14f
                gravity = Gravity.CENTER
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply {
                topMargin = dp(4)
            })
        }
    }

    private fun buildEpisodePill(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(4), dp(8), dp(4))
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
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
                leftMargin = dp(4)
            })

            setOnClickListener { showEpisodePopup(it) }
        }
    }

    private fun buildEmotionSection(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), 0, dp(16), 0)

            addView(TextView(this@EpisodeRecordActivity).apply {
                text = "감정 기록"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 16f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent))

            addView(LinearLayout(this@EpisodeRecordActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                for (i in 0..4) {
                    if (i > 0) addView(Space(this@EpisodeRecordActivity), LinearLayout.LayoutParams(0, 1, 1f))
                    addView(android.view.View(this@EpisodeRecordActivity).apply {
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(Color.parseColor("#D9D9D9"))
                        }
                    }, LinearLayout.LayoutParams(dp(56), dp(56)))
                }
            }, LinearLayout.LayoutParams(matchParent, wrapContent).apply {
                topMargin = dp(8)
            })
        }
    }

    private fun buildNoteSection(): LinearLayout {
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

            addView(TextView(this@EpisodeRecordActivity).apply {
                text = "저장"
                setTextColor(Color.parseColor("#3B3B3E"))
                textSize = 14f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                gravity = Gravity.CENTER
                includeFontPadding = false
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#DAFF9E"))
                    cornerRadius = dp(12).toFloat()
                }
                isClickable = true
                isFocusable = true
                setOnClickListener { saveAndFinish() }
            }, LinearLayout.LayoutParams(0, matchParent, 1f).apply {
                leftMargin = dp(8)
            })
        }
    }

    private fun saveAndFinish() {
        val note = etNote.text.toString().trim()
        if (note.isEmpty()) {
            Toast.makeText(this, "내용을 입력해 주세요.", Toast.LENGTH_SHORT).show()
            return
        }
        hideKeyboard()
        if (isEditMode) {
            RecordRepository.updateEpisode(
                this,
                RecordRepository.EpisodeRecord(contentTitle, originalEpisode, originalNote, originalSavedAt),
                RecordRepository.EpisodeRecord(contentTitle, "${selectedEpisode}화", note, originalSavedAt)
            )
            startActivity(
                Intent(this, EpisodeArchiveActivity::class.java)
                    .putExtra("title", contentTitle)
                    .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP)
            )
        } else {
            RecordRepository.saveEpisode(
                this,
                RecordRepository.EpisodeRecord(contentTitle, "${selectedEpisode}화", note, RecordRepository.today())
            )
            Toast.makeText(this, "${selectedEpisode}화 기록이 저장됐어요!", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun showEpisodePopup(anchor: android.view.View) {
        val density = resources.displayMetrics.density
        val popupWidthPx = (104 * density).toInt()
        val hPad = (16 * density).toInt()
        val vPad = (8 * density).toInt()

        val popupView = LayoutInflater.from(this)
            .inflate(R.layout.popup_episode_selector, null)
        val container = popupView.findViewById<LinearLayout>(R.id.episodeContainer)

        var popup: PopupWindow? = null

        for (i in 1..16) {
            val item = TextView(this).apply {
                text = "${i}화"
                textSize = 16f
                setTextColor(Color.parseColor("#E7E7E7"))
                setPadding(hPad, vPad, hPad, vPad)
                setBackgroundColor(
                    if (i == selectedEpisode) Color.parseColor("#58585D")
                    else Color.parseColor("#3B3B3E")
                )
                setOnClickListener {
                    selectedEpisode = i
                    tvEpisode.text = "${i}화"
                    popup?.dismiss()
                }
            }
            container.addView(item)
        }

        popup = PopupWindow(
            popupView, popupWidthPx, ViewGroup.LayoutParams.WRAP_CONTENT, true
        ).apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            isOutsideTouchable = true
            elevation = 8f * density
        }
        popup.showAsDropDown(anchor, 0, (4 * density).toInt())
    }

    private fun hideKeyboard() {
        val imm = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        currentFocus?.let { imm.hideSoftInputFromWindow(it.windowToken, 0) }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private val matchParent = ViewGroup.LayoutParams.MATCH_PARENT
    private val wrapContent = ViewGroup.LayoutParams.WRAP_CONTENT
}
