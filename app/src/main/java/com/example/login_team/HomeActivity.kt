package com.example.login_team

import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import android.content.Intent

class HomeActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0

    // dummy data — 지난 기록 카드
    private val lastRecord = Triple(
        R.drawable.archive_poster_09,   // poster
        "도도솔솔라라솔",                  // title
        "2026.04.12"                    // date
    )
    private val lastRecordEpisode = "9화"
    private val lastRecordReview = "작성한 내용 작성한 내용 작성한 내용 작성한 내용 작성한 내용 작성한 내용 작성한 내용 작성한 내용"

    // 추천 콘텐츠 rows (using archive dummy images)
    private val recommendRows = listOf(
        listOf(
            R.drawable.archive_watching_01,
            R.drawable.archive_poster_04,
            R.drawable.archive_watching_03,
            R.drawable.archive_poster_01,
            R.drawable.archive_poster_06
        ),
        listOf(
            R.drawable.archive_poster_02,
            R.drawable.archive_poster_05,
            R.drawable.archive_poster_03,
            R.drawable.archive_poster_11,
            R.drawable.archive_watching_02
        ),
        listOf(
            R.drawable.archive_poster_07,
            R.drawable.archive_watching_04,
            R.drawable.archive_poster_10,
            R.drawable.archive_poster_08,
            R.drawable.archive_watching_05
        )
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestWindowFeature(Window.FEATURE_NO_TITLE)
        WindowCompat.setDecorFitsSystemWindows(window, true)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            show(WindowInsetsCompat.Type.systemBars())
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
        }
        window.statusBarColor = Color.parseColor("#212121")
        window.navigationBarColor = Color.parseColor("#212121")
        setContentView(R.layout.activity_main)

        root = findViewById(R.id.main)
        statusBarInset = systemBarDimension("status_bar_height")
        navigationBarInset = systemBarDimension("navigation_bar_height")
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            if (statusBarInset != bars.top || navigationBarInset != bars.bottom) {
                statusBarInset = bars.top
                navigationBarInset = bars.bottom
                buildHome()
            }
            insets
        }
        buildHome()
    }

    private fun buildHome() {
        root.removeAllViews()
        root.setBackgroundColor(Color.parseColor("#212121"))

        // ── 그라디언트 배경 blob (green radial behind content) ──
        root.addView(gradientBlob(), FrameLayout.LayoutParams(sdp(594), sdp(546)).apply {
            topMargin = -sdp(107)
            gravity = Gravity.TOP
            leftMargin = sdp(145)
        })

        // ── 메인 스크롤 콘텐츠 (프로필 헤더 포함) ──
        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, 0, 0, navigationBarInset + sdp(96))
        }
        val contentCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            // 상단: 상태바 높이만큼 여백, 좌우: 피그마 auto_전체 기준 15dp
            setPadding(sdp(15), statusBarInset + sdp(9), sdp(15), 0)
        }

        // 프로필 헤더: ScrollView 안에 포함 → 콘텐츠와 함께 스크롤
        contentCol.addView(profileHeader(), lpVertical(matchParent, sdp(56)))

        // 피그마 기준 프로필 하단~콘텐츠 상단 간격 (149 - (53+56) = 40dp)
        contentCol.addView(sectionLabel("지난 기록을 확인해보세요!", 18),
            lpVertical(matchParent, wrapContent).apply { topMargin = sdp(40) })
        contentCol.addView(lastRecordCard(), lpVertical(matchParent, wrapContent).apply { topMargin = sdp(16) })
        val rowTargets = listOf(ContentDetailActivity::class.java, DramaDetailActivity::class.java)
        recommendRows.forEachIndexed { rowIndex, row ->
            contentCol.addView(sectionLabel("추천 콘텐츠", 16), lpVertical(matchParent, wrapContent).apply { topMargin = sdp(24) })
            val target = rowTargets.getOrNull(rowIndex)
            contentCol.addView(recommendRow(row, target), lpVertical(matchParent, wrapContent).apply { topMargin = sdp(8) })
        }
        scroll.addView(contentCol, ViewGroup.LayoutParams(matchParent, wrapContent))
        root.addView(scroll, FrameLayout.LayoutParams(matchParent, matchParent))

        // ── 하단 네비게이션 바 ──
        NavBarHelper.attach(root, 0)
    }

    // ─── gradient blob: radial green/yellow fading to transparent ───
    private fun gradientBlob(): View {
        return View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                gradientType = GradientDrawable.RADIAL_GRADIENT
                colors = intArrayOf(
                    Color.argb(100, 218, 255, 158),
                    Color.argb(50, 126, 145, 96),
                    Color.TRANSPARENT
                )
                gradientRadius = sdp(297).toFloat()
            }
        }
    }

    // ─── 프로필 헤더: 아바타 원 + 인사 텍스트 ───
    private fun profileHeader(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(sdp(1), 0, 0, 0) // contentCol의 sdp(15) 패딩 안에 있으므로 추가 좌측 여백만 최소화

            // 아바타 원 (#DAFF9E)
            addView(View(this@HomeActivity).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#DAFF9E"))
                }
            }, LinearLayout.LayoutParams(sdp(40), sdp(40)).apply { rightMargin = sdp(16) })

            // 인사 텍스트
            addView(TextView(this@HomeActivity).apply {
                text = "안녕하세요, 00님"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = ssp(24)
                typeface = Typeface.create("sans-serif-medium", Typeface.BOLD)
                includeFontPadding = false
            })
        }
    }

    // ─── 지난 기록 카드 ───
    private fun lastRecordCard(): View {
        val (posterRes, title, date) = lastRecord
        return FrameLayout(this).apply {
            // 배경: 반투명 green-border 카드
            background = GradientDrawable().apply {
                setColor(Color.argb(60, 40, 50, 30))
                cornerRadius = sdp(12).toFloat()
                setStroke(sdp(1), Color.argb(64, 218, 255, 158))
            }

            // 포스터 이미지
            addView(ImageView(this@HomeActivity).apply {
                setImageResource(posterRes)
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#303033"))
                    cornerRadius = sdp(12).toFloat()
                }
                clipToOutline = true
            }, FrameLayout.LayoutParams(sdp(120), sdp(173)).apply {
                leftMargin = sdp(7)
                topMargin = sdp(12)
                bottomMargin = sdp(12)
            })

            // 오른쪽 텍스트 영역
            val textCol = LinearLayout(this@HomeActivity).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, sdp(18), sdp(12), sdp(12))

                addView(TextView(this@HomeActivity).apply {
                    text = title
                    setTextColor(Color.parseColor("#E7E7E7"))
                    textSize = ssp(16)
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    includeFontPadding = false
                })

                addView(LinearLayout(this@HomeActivity).apply {
                    orientation = LinearLayout.HORIZONTAL
                    setPadding(0, sdp(8), 0, 0)
                    addView(label(date, 11))
                    addView(label(lastRecordEpisode, 11).apply {
                        (layoutParams as? LinearLayout.LayoutParams)?.leftMargin = sdp(12)
                    })
                }, lpVertical(matchParent, wrapContent))

                addView(TextView(this@HomeActivity).apply {
                    text = lastRecordReview
                    setTextColor(Color.parseColor("#E7E7E7"))
                    textSize = ssp(11)
                    typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                    includeFontPadding = false
                    maxLines = 4
                    ellipsize = android.text.TextUtils.TruncateAt.END
                }, lpVertical(matchParent, wrapContent).apply { topMargin = sdp(8) })
            }
            addView(textCol, FrameLayout.LayoutParams(matchParent, matchParent).apply {
                leftMargin = sdp(140)
            })
        }
    }

    // ─── 추천 콘텐츠 가로 스크롤 행 ───
    private fun recommendRow(posters: List<Int>, target: Class<*>?): HorizontalScrollView {
        return HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            clipToPadding = false
            val row = LinearLayout(this@HomeActivity).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            posters.forEachIndexed { idx, res ->
                row.addView(ImageView(this@HomeActivity).apply {
                    setImageResource(res)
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
                    if (target != null) {
                        setOnClickListener { startActivity(Intent(this@HomeActivity, target)) }
                    }
                }, LinearLayout.LayoutParams(sdp(102), sdp(150)).apply {
                    if (idx > 0) leftMargin = sdp(12)
                })
            }
            addView(row, ViewGroup.LayoutParams(wrapContent, wrapContent))
        }
    }

    // ─── 섹션 제목 텍스트 ───
    private fun sectionLabel(text: String, sp: Int): TextView {
        return TextView(this).apply {
            this.text = text
            setTextColor(Color.parseColor("#E7E7E7"))
            textSize = ssp(sp)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
        }
    }

    private fun label(text: String, sp: Int): TextView {
        return TextView(this).apply {
            this.text = text
            setTextColor(Color.parseColor("#E7E7E7"))
            textSize = ssp(sp)
            typeface = Typeface.create("sans-serif", Typeface.NORMAL)
            includeFontPadding = false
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

    private fun systemBarDimension(name: String): Int {
        val id = resources.getIdentifier(name, "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else 0
    }

    private val matchParent = ViewGroup.LayoutParams.MATCH_PARENT
    private val wrapContent = ViewGroup.LayoutParams.WRAP_CONTENT
}

