package com.example.login_team.home.detail

import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.example.login_team.R
import com.example.login_team.common.RecordRepository

class HighlightListActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private lateinit var timelineContainer: LinearLayout
    private var statusBarInset = 0
    private var contentTitle = ""
    private var selectedIdx = -1
    private var highlights = listOf<RecordRepository.HighlightRecord>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        contentTitle = intent.getStringExtra("title") ?: ""

        root = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#212121")) }
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val top = insets.getInsets(WindowInsetsCompat.Type.systemBars()).top
            if (statusBarInset != top) {
                statusBarInset = top
                buildUI()
            }
            insets
        }
        buildUI()
    }

    override fun onResume() {
        super.onResume()
        highlights = RecordRepository.getHighlights(this, contentTitle)
        if (::timelineContainer.isInitialized) rebuildTimeline()
    }

    private fun buildUI() {
        root.removeAllViews()
        val headerH = statusBarInset + dp(64)
        // header + sort pill (32dp) + gap (24dp)
        val scrollPadTop = headerH + dp(32) + dp(24)

        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, scrollPadTop, 0, dp(80))
        }
        timelineContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        rebuildTimeline()
        scroll.addView(timelineContainer, ViewGroup.LayoutParams(matchParent, wrapContent))
        root.addView(scroll, FrameLayout.LayoutParams(matchParent, matchParent))

        root.addView(buildHeader(headerH), FrameLayout.LayoutParams(matchParent, headerH))

        root.addView(buildSortPill(), FrameLayout.LayoutParams(wrapContent, dp(32)).apply {
            gravity = Gravity.TOP or Gravity.END
            topMargin = headerH
            rightMargin = dp(16)
        })
    }

    private fun rebuildTimeline() {
        timelineContainer.removeAllViews()
        if (highlights.isEmpty()) {
            timelineContainer.addView(
                TextView(this).apply {
                    text = "아직 기록된 명장면이 없습니다"
                    setTextColor(Color.parseColor("#9F9FA1"))
                    textSize = 14f
                    gravity = Gravity.CENTER
                },
                LinearLayout.LayoutParams(matchParent, wrapContent).apply { topMargin = dp(40) }
            )
            return
        }

        highlights.forEachIndexed { idx, record ->
            val isSelected = idx == selectedIdx
            timelineContainer.addView(
                buildRow(record, idx, isSelected),
                LinearLayout.LayoutParams(matchParent, wrapContent)
            )
            if (idx < highlights.lastIndex) {
                timelineContainer.addView(buildConnector(), LinearLayout.LayoutParams(matchParent, dp(20)))
            }
        }
    }

    private fun buildRow(record: RecordRepository.HighlightRecord, idx: Int, isSelected: Boolean): FrameLayout {
        return FrameLayout(this).apply {
            // Dot (active = outer ring + inner, normal = solid 12dp)
            if (isSelected) {
                addView(FrameLayout(this@HighlightListActivity).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.argb(128, 218, 255, 158))
                    }
                    addView(View(this@HighlightListActivity).apply {
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(Color.parseColor("#DAFF9E"))
                        }
                    }, FrameLayout.LayoutParams(dp(12), dp(12)).apply { gravity = Gravity.CENTER })
                }, FrameLayout.LayoutParams(dp(20), dp(20)).apply { leftMargin = dp(16) })
            } else {
                addView(View(this@HighlightListActivity).apply {
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.OVAL
                        setColor(Color.parseColor("#DAFF9E"))
                    }
                }, FrameLayout.LayoutParams(dp(12), dp(12)).apply { leftMargin = dp(20) })
            }

            // Vertical line from dot bottom to card bottom
            addView(View(this@HighlightListActivity).apply {
                setBackgroundColor(Color.parseColor("#DAFF9E"))
                alpha = 0.3f
            }, FrameLayout.LayoutParams(dp(1), matchParent).apply {
                leftMargin = dp(25)
                topMargin = if (isSelected) dp(28) else dp(20)
            })

            // Card
            val card = buildCard(record, isSelected)
            card.setOnClickListener {
                selectedIdx = if (isSelected) -1 else idx
                rebuildTimeline()
            }
            addView(card, FrameLayout.LayoutParams(matchParent, wrapContent).apply {
                leftMargin = dp(52)
                rightMargin = dp(16)
            })
        }
    }

    private fun buildConnector(): FrameLayout {
        return FrameLayout(this).apply {
            addView(View(this@HighlightListActivity).apply {
                setBackgroundColor(Color.parseColor("#DAFF9E"))
                alpha = 0.3f
            }, FrameLayout.LayoutParams(dp(1), matchParent).apply { leftMargin = dp(25) })
        }
    }

    private fun buildCard(record: RecordRepository.HighlightRecord, isSelected: Boolean): LinearLayout {
        val bgColor = if (isSelected) Color.parseColor("#DAFF9E") else Color.parseColor("#3B3B3E")
        val textColor = if (isSelected) Color.parseColor("#191919") else Color.parseColor("#E7E7E7")

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(bgColor)
                cornerRadius = dp(12).toFloat()
            }
            minimumHeight = dp(58)

            if (!isSelected) {
                setPadding(dp(20), dp(9), dp(20), dp(9))
                gravity = Gravity.CENTER_VERTICAL

                addView(timeText(record.timeRange, textColor), LinearLayout.LayoutParams(matchParent, wrapContent))
                addView(sceneNameText(record.sceneName, textColor),
                    LinearLayout.LayoutParams(matchParent, wrapContent).apply { topMargin = dp(4) })
            } else {
                setPadding(dp(20), dp(16), dp(20), dp(12))

                addView(timeText(record.timeRange, textColor), LinearLayout.LayoutParams(matchParent, wrapContent))
                addView(sceneNameText(record.sceneName, textColor),
                    LinearLayout.LayoutParams(matchParent, wrapContent).apply { topMargin = dp(4) })

                if (record.comment.isNotEmpty()) {
                    addView(TextView(this@HighlightListActivity).apply {
                        text = record.comment
                        setTextColor(textColor)
                        textSize = 12f
                        includeFontPadding = false
                        maxLines = 2
                        ellipsize = TextUtils.TruncateAt.END
                    }, LinearLayout.LayoutParams(matchParent, wrapContent).apply { topMargin = dp(8) })
                }

                // Date + edit button
                addView(LinearLayout(this@HighlightListActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL

                    addView(TextView(this@HighlightListActivity).apply {
                        text = record.savedAt
                        setTextColor(textColor)
                        textSize = 12f
                        includeFontPadding = false
                    }, LinearLayout.LayoutParams(0, wrapContent, 1f))

                    addView(FrameLayout(this@HighlightListActivity).apply {
                        background = GradientDrawable().apply {
                            setColor(Color.parseColor("#E7E7E7"))
                            cornerRadius = dp(8).toFloat()
                        }
                        isClickable = true
                        isFocusable = true
                        addView(ImageView(this@HighlightListActivity).apply {
                            setImageResource(R.drawable.ic_edit)
                        }, FrameLayout.LayoutParams(dp(16), dp(16)).apply { gravity = Gravity.CENTER })
                        setOnClickListener {
                            val contentType = if (record.episode.isNotEmpty()) "drama" else "movie"
                            startActivity(
                                Intent(this@HighlightListActivity, HighlightRecordActivity::class.java)
                                    .putExtra("title", contentTitle)
                                    .putExtra("contentType", contentType)
                                    .putExtra("editMode", true)
                                    .putExtra("editSceneName", record.sceneName)
                                    .putExtra("editTimeRange", record.timeRange)
                                    .putExtra("editComment", record.comment)
                                    .putExtra("editEpisode", record.episode)
                                    .putExtra("editSavedAt", record.savedAt)
                            )
                        }
                    }, LinearLayout.LayoutParams(dp(24), dp(24)))
                }, LinearLayout.LayoutParams(matchParent, wrapContent).apply { topMargin = dp(12) })
            }
        }
    }

    private fun timeText(time: String, color: Int) = TextView(this).apply {
        text = time.ifEmpty { "00:00 - 00:00" }
        setTextColor(color)
        textSize = 16f
        typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        includeFontPadding = false
    }

    private fun sceneNameText(name: String, color: Int) = TextView(this).apply {
        text = name.ifEmpty { "명장면 이름이름" }
        setTextColor(color)
        textSize = 12f
        includeFontPadding = false
    }

    private fun buildHeader(headerH: Int): FrameLayout {
        return FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#212121"))

            addView(ImageView(this@HighlightListActivity).apply {
                setImageResource(R.drawable.ic_back)
                isClickable = true
                isFocusable = true
                setOnClickListener { finish() }
            }, FrameLayout.LayoutParams(dp(24), dp(24)).apply {
                gravity = Gravity.START or Gravity.BOTTOM
                leftMargin = dp(16)
                bottomMargin = dp(16)
            })

            addView(TextView(this@HighlightListActivity).apply {
                text = contentTitle.ifEmpty { "명장면" }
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

    private fun buildSortPill(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(4), dp(4), dp(4))
            background = GradientDrawable().apply {
                setColor(Color.argb(51, 59, 59, 62))
                cornerRadius = dp(32).toFloat()
                setStroke(dp(1), Color.argb(51, 156, 156, 164))
            }

            addView(TextView(this@HighlightListActivity).apply {
                text = "최신순"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = 12f
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent))

            addView(ImageView(this@HighlightListActivity).apply {
                setImageResource(R.drawable.ic_arrow_down)
                setColorFilter(Color.parseColor("#E7E7E7"))
            }, LinearLayout.LayoutParams(dp(24), dp(24)))
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private val matchParent = ViewGroup.LayoutParams.MATCH_PARENT
    private val wrapContent = ViewGroup.LayoutParams.WRAP_CONTENT
}
