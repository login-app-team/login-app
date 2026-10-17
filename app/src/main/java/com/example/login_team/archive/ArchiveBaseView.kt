package com.example.login_team.archive

import android.content.Context
import android.content.Context.INPUT_METHOD_SERVICE
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.core.view.doOnAttach
import com.example.login_team.common.ArchiveStatus
import com.example.login_team.common.ContentType
import eightbitlab.com.blurview.BlurAlgorithm
import eightbitlab.com.blurview.BlurView
import eightbitlab.com.blurview.RenderEffectBlur
import eightbitlab.com.blurview.RenderScriptBlur
import com.example.login_team.R
import com.example.login_team.explore.ExploreActivity
import com.example.login_team.home.HomeActivity
import com.example.login_team.mypage.MyPageActivity
import com.example.login_team.search.SearchActivity

abstract class ArchiveBaseView(
    context: Context,
    protected val selectedType: ContentType,
    protected val selectedStatus: ArchiveStatus,
    protected val statusBarInset: Int,
    protected val navigationBarInset: Int,
    private val onTypeChange: (ContentType) -> Unit,
    private val onStatusChange: (ArchiveStatus) -> Unit
) : FrameLayout(context) {

    private var dropdownViews: Pair<View, View>? = null

    protected fun installArchiveContent(content: View) {
        removeAllViews()
        setBackgroundColor(color("#212121"))

        // Controls area height: statusBar + top padding + typePill(30) + gap(24) + statusTabs(28) + gap(24) + searchBar(35)
        val controlsAreaHeight = statusBarInset + sdp(12) +
                dp(30) + sdp(24) + dp(28) + sdp(24) + sdp(35)

        // Full-height scroll: paddingTop pushes content start below controls at rest;
        // clipToPadding=false lets it scroll behind the blur overlay above
        (content as? ScrollView)?.let { sv ->
            sv.setPadding(sv.paddingLeft, sv.paddingTop + controlsAreaHeight, sv.paddingRight, sv.paddingBottom)
        }
        addView(content, LayoutParams(match, match))

        // Blur overlay: always visible, covers status bar + controls area
        val blurH = controlsAreaHeight + sdp(8)
        val blurAlgorithm: BlurAlgorithm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RenderEffectBlur()
        } else {
            @Suppress("DEPRECATION")
            RenderScriptBlur(context)
        }
        addView(BlurView(context).apply {
            doOnAttach {
                setupWith(this@ArchiveBaseView, blurAlgorithm)
                    .setBlurRadius(2f)
                    .setBlurAutoUpdate(true)
                    .setOverlayColor(Color.argb(204, 33, 33, 33))
            }
        }, LayoutParams(match, blurH))

        // Top controls sit on top of the blur
        addView(
            vertical().apply {
                setPadding(0, statusBarInset + sdp(12), 0, 0)
                addView(topControls())
            },
            LayoutParams(match, wrap)
        )

        addView(bottomNav(), LayoutParams(sdp(340), sdp(64), Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = sdp(16)
        })
    }

    private fun topControls(): View {
        return vertical().apply {
            addView(horizontal().apply {
                gravity = Gravity.END
                setPadding(0, 0, sdp(15), 0)
                addView(typePill(), LinearLayout.LayoutParams(dp(75), dp(30)))
            }, LinearLayout.LayoutParams(match, dp(30)))
            addView(statusTabs(), LinearLayout.LayoutParams(match, dp(28)).apply {
                topMargin = sdp(24)
            })
            addView(searchBar(), LinearLayout.LayoutParams(match, sdp(35)).apply {
                topMargin = sdp(24)
                leftMargin = sdp(20)
                rightMargin = sdp(20)
            })
        }
    }

    // 좋아요한/최근 본 콘텐츠 화면의 드롭다운과 같은 배경·테두리(#ABABAB)로 맞춘다.
    private fun typePill(): View {
        return horizontal().apply {
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.argb(77, 59, 59, 62))
                cornerRadius = sdp(32).toFloat()
                setStroke(1, Color.parseColor("#ABABAB"))
            }
            setPadding(dp(12), 0, dp(10), 0)
            minimumWidth = dp(75)
            addView(text(selectedType.label, 12, "#E7E7E7", false))
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_chevron_right_small)
                setColorFilter(color("#E7E7E7"))
                rotation = 90f
            }, LinearLayout.LayoutParams(dp(12), dp(12)).apply { leftMargin = dp(8) })
            setOnClickListener {
                if (dropdownViews != null) dismissTypeMenu() else showTypeMenu(this)
            }
        }
    }

    private fun showTypeMenu(anchor: View) {
        // 앵커(드롭다운 버튼) 위치 계산
        val anchorLoc = IntArray(2)
        anchor.getLocationInWindow(anchorLoc)
        val selfLoc = IntArray(2)
        this.getLocationInWindow(selfLoc)
        val menuTop = anchorLoc[1] - selfLoc[1] + anchor.height + dp(8)

        // 바깥 터치 차단용 투명 오버레이
        val touchBlocker = View(context).apply {
            isClickable = true
            setOnClickListener { dismissTypeMenu() }
        }

        val algorithm: BlurAlgorithm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RenderEffectBlur()
        } else {
            @Suppress("DEPRECATION")
            RenderScriptBlur(context)
        }

        val menuBlur = BlurView(context).apply {
            elevation = dp(8).toFloat()
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, sdp(12).toFloat())
                }
            }
            clipToOutline = true
            // 테두리: 좋아요한/최근 본 콘텐츠 드롭다운과 같은 #ACACAC로 맞춘다(기존 형광 초록이었음)
            foreground = GradientDrawable().apply {
                setColor(Color.TRANSPARENT)
                cornerRadius = sdp(12).toFloat()
                setStroke(dp(1), color("#ACACAC"))
            }
            doOnAttach {
                setupWith(this@ArchiveBaseView, algorithm)
                    .setBlurRadius(10f)
                    .setBlurAutoUpdate(true)
                    .setOverlayColor(Color.argb(20, 59, 59, 62)) // rgba(59,59,62,0.08)
            }

            addView(vertical().apply {
                setPadding(sdp(20), sdp(16), sdp(20), sdp(16))
                ContentType.values().forEachIndexed { idx, type ->
                    addView(text(type.label, 14, "#E7E7E7", false).apply {
                        gravity = Gravity.CENTER
                        includeFontPadding = false
                        setOnClickListener {
                            dismissTypeMenu()
                            onTypeChange(type)
                        }
                    }, LinearLayout.LayoutParams(match, dp(17)))
                    if (idx < ContentType.values().size - 1) {
                        addView(View(context).apply {
                            setBackgroundColor(color("#6F6F73"))
                            alpha = 0.5f
                        }, LinearLayout.LayoutParams(match, 1).apply {
                            topMargin = dp(12)
                            bottomMargin = dp(12)
                        })
                    }
                }
            }, LayoutParams(match, wrap))
        }

        addView(touchBlocker, LayoutParams(match, match))
        addView(menuBlur, LayoutParams(dp(109), wrap).apply {
            gravity = Gravity.TOP or Gravity.END
            topMargin = menuTop
            rightMargin = sdp(15)
        })
        dropdownViews = Pair(touchBlocker, menuBlur)
    }

    private fun dismissTypeMenu() {
        dropdownViews?.let { (blocker, menu) ->
            removeView(blocker)
            removeView(menu)
        }
        dropdownViews = null
    }

    private fun statusTabs(): View {
        return horizontal().apply {
            gravity = Gravity.CENTER
            addView(statusTab("기록 완료", ArchiveStatus.COMPLETED), LinearLayout.LayoutParams(wrap, dp(28)))
            addView(text("|", 16, "#E7E7E7", false).apply { gravity = Gravity.CENTER }, LinearLayout.LayoutParams(wrap, dp(28)).apply {
                leftMargin = sdp(34)
                rightMargin = sdp(34)
            })
            addView(statusTab("기록 중", ArchiveStatus.WATCHING), LinearLayout.LayoutParams(wrap, dp(28)))
        }
    }

    private fun statusTab(label: String, status: ArchiveStatus): TextView {
        val active = selectedStatus == status
        return text(label, 18, if (active) "#E7E7E7" else "#6F6F73", active).apply {
            gravity = Gravity.CENTER
            includeFontPadding = false
            minWidth = sdp(72)
            setOnClickListener { onStatusChange(status) }
        }
    }

    protected open fun onSearchQuery(query: String) {}

    protected fun emptyArchiveState(message: String, ctaLabel: String, onCtaClick: () -> Unit): View {
        return FrameLayout(context).apply {
            addView(ImageView(context).apply {
                setImageResource(R.drawable.empty_state_illustration)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }, LayoutParams(sdp(239), sdp(243), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = statusBarInset + sdp(245)
            })

            addView(text(message, 14, "#E7E7E7", false).apply {
                gravity = Gravity.CENTER
                includeFontPadding = false
            }, LayoutParams(match, wrap, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = statusBarInset + sdp(471)
            })

            addView(text(ctaLabel, 16, "#DAFF9E", false).apply {
                gravity = Gravity.CENTER
                includeFontPadding = false
                setOnClickListener { onCtaClick() }
            }, LayoutParams(match, wrap, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = statusBarInset + sdp(496)
            })

            addView(View(context).apply {
                setBackgroundColor(color("#DAFF9E"))
            }, LayoutParams(sdp(85), sdp(1), Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = statusBarInset + sdp(517)
            })

            // 마지막에 추가해 일러스트 위에 절대 가려지지 않도록 함
            addView(text("텅", 32, "#DAFF9E", true).apply {
                gravity = Gravity.CENTER
            }, LayoutParams(match, wrap, Gravity.TOP or Gravity.CENTER_HORIZONTAL).apply {
                topMargin = statusBarInset + sdp(226)
            })
        }
    }

    private fun searchBar(): View {
        return FrameLayout(context).apply {
            background = android.graphics.drawable.GradientDrawable().apply {
                setColor(Color.argb(128, 59, 59, 62))
                cornerRadius = sdp(12).toFloat()
            }
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_search)
                setColorFilter(color("#8C8C90"))
                scaleType = ImageView.ScaleType.FIT_START
            }, LayoutParams(sdp(20), sdp(20), Gravity.CENTER_VERTICAL or Gravity.START).apply {
                leftMargin = sdp(16)
            })
            addView(EditText(context).apply {
                hint = "Search"
                setHintTextColor(color("#B7B7B8"))
                setTextColor(color("#E7E7E7"))
                textSize = ssp(16)
                typeface = Typeface.create("sans", Typeface.NORMAL)
                includeFontPadding = false
                background = null
                setSingleLine(true)
                inputType = InputType.TYPE_CLASS_TEXT
                setPadding(0, 0, 0, 0)
                setOnFocusChangeListener { view, hasFocus ->
                    if (hasFocus) {
                        val imm = context.getSystemService(INPUT_METHOD_SERVICE) as InputMethodManager
                        imm.showSoftInput(view, InputMethodManager.SHOW_IMPLICIT)
                    }
                }
                addTextChangedListener(object : android.text.TextWatcher {
                    override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
                    override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                    override fun afterTextChanged(s: android.text.Editable?) {
                        onSearchQuery(s?.toString() ?: "")
                    }
                })
            }, LayoutParams(match, match).apply {
                leftMargin = sdp(51)
                rightMargin = sdp(16)
            })
        }
    }

    private fun bottomNav(): View {
        val tabs = listOf(
            R.drawable.figma_nav_home,
            R.drawable.figma_nav_search,
            R.drawable.figma_nav_archive,
            R.drawable.figma_nav_explore,
            R.drawable.figma_nav_person
        )
        return BlurView(context).apply {
            elevation = sdp(10).toFloat()
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, view.height / 2f)
                }
            }
            clipToOutline = true
            doOnAttach {
                val algorithm: BlurAlgorithm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    RenderEffectBlur()
                } else {
                    @Suppress("DEPRECATION")
                    RenderScriptBlur(context)
                }
                setupWith(this@ArchiveBaseView, algorithm)
                    .setBlurRadius(10f)
                    .setBlurAutoUpdate(true)
                    .setOverlayColor(Color.parseColor("#803B3B3E"))
            }
            addView(horizontal().apply {
                gravity = Gravity.CENTER
                isClickable = true  // 탭 영역 터치 통과 차단
                setPadding(sdp(5), sdp(4), sdp(5), sdp(4))
                val flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
                tabs.forEachIndexed { index, icon ->
                    addView(FrameLayout(context).apply {
                        if (index == 2) {
                            addView(View(context).apply {
                                background = rounded("#17171B", 999f)
                            }, LayoutParams(sdp(56), sdp(56), Gravity.CENTER))
                        }
                        addView(ImageView(context).apply {
                            setImageResource(icon)
                            setColorFilter(
                                if (index == 2) Color.parseColor("#DAFF9E")
                                else Color.parseColor("#9F9FA1")
                            )
                        }, LayoutParams(sdp(24), sdp(24), Gravity.CENTER))
                        // 모든 탭에 클릭 리스너를 달아 터치 이벤트를 반드시 소비
                        setOnClickListener {
                            when (index) {
                                0 -> context.startActivity(
                                    Intent(context, HomeActivity::class.java).addFlags(flags)
                                )
                                1 -> context.startActivity(
                                    Intent(context, SearchActivity::class.java).addFlags(flags)
                                )
                                2 -> context.startActivity(
                                    Intent(context, MainActivity::class.java).addFlags(flags)
                                )
                                3 -> context.startActivity(
                                    Intent(context, ExploreActivity::class.java).addFlags(flags)
                                )
                                4 -> context.startActivity(
                                    Intent(context, MyPageActivity::class.java).addFlags(flags)
                                )
                            }
                        }
                    }, LinearLayout.LayoutParams(0, match, 1f))
                }
            }, LayoutParams(match, match))
        }
    }

    protected fun text(value: String, sp: Int, colorHex: String, bold: Boolean): TextView {
        return TextView(context).apply {
            text = value
            setTextColor(color(colorHex))
            textSize = ssp(sp)
            includeFontPadding = true
            typeface = Typeface.create("sans", if (bold) Typeface.BOLD else Typeface.NORMAL)
        }
    }

    protected fun vertical() = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }

    protected fun horizontal() = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }

    protected fun size(widthDp: Int, heightDp: Int) = LinearLayout.LayoutParams(sdp(widthDp), sdp(heightDp))

    protected fun sdp(value: Int): Int = (value * designScale * resources.displayMetrics.density).toInt()

    protected fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    protected fun ssp(value: Int): Float = value * designScale.coerceAtMost(1.12f)

    private val designScale: Float
        get() {
            val widthDp = resources.displayMetrics.widthPixels / resources.displayMetrics.density
            return (widthDp / 360f).coerceIn(1f, 1.18f)
        }

    protected fun color(hex: String): Int = Color.parseColor(hex)

    protected fun rounded(
        fill: String,
        radius: Float,
        strokeColor: String? = null,
        strokeWidthDp: Int = 0,
        strokeAlpha: Int = 255
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color(fill))
            cornerRadius = sdp(radius.toInt()).toFloat()
            strokeColor?.let {
                val stroke = color(it)
                setStroke(sdp(strokeWidthDp), Color.argb(strokeAlpha, Color.red(stroke), Color.green(stroke), Color.blue(stroke)))
            }
        }
    }

    protected companion object {
        const val match = LayoutParams.MATCH_PARENT
        const val wrap = LayoutParams.WRAP_CONTENT
    }
}
