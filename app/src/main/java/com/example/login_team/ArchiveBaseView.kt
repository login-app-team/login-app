package com.example.login_team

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
import android.widget.PopupWindow
import android.widget.TextView
import androidx.core.view.doOnAttach
import eightbitlab.com.blurview.BlurAlgorithm
import eightbitlab.com.blurview.BlurView
import eightbitlab.com.blurview.RenderEffectBlur
import eightbitlab.com.blurview.RenderScriptBlur
import com.example.login_team.R

abstract class ArchiveBaseView(
    context: Context,
    protected val selectedType: ContentType,
    protected val selectedStatus: ArchiveStatus,
    protected val statusBarInset: Int,
    protected val navigationBarInset: Int,
    private val onTypeChange: (ContentType) -> Unit,
    private val onStatusChange: (ArchiveStatus) -> Unit
) : FrameLayout(context) {
    protected fun installArchiveContent(content: View) {
        removeAllViews()
        setBackgroundColor(color("#212121"))
        addView(
            vertical().apply {
                setPadding(0, statusBarInset + sdp(12), 0, 0)
                addView(topControls())
                addView(content, LinearLayout.LayoutParams(match, 0, 1f))
            },
            LayoutParams(match, match)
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

    private fun typePill(): View {
        return horizontal().apply {
            gravity = Gravity.CENTER
            background = rounded("#333335", 32f, strokeColor = "#DAFF9E", strokeWidthDp = 1, strokeAlpha = 140)
            setPadding(dp(12), 0, dp(10), 0)
            minimumWidth = dp(75)
            addView(text(selectedType.label, 12, "#E7E7E7", false))
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_chevron_right_small)
                setColorFilter(color("#E7E7E7"))
                rotation = 90f
            }, LinearLayout.LayoutParams(dp(12), dp(12)).apply { leftMargin = dp(8) })
            setOnClickListener {
                showTypeMenu(this)
            }
        }
    }

    private fun showTypeMenu(anchor: View) {
        val menu = vertical().apply {
            background = rounded("#333335", 12f, strokeColor = "#DAFF9E", strokeWidthDp = 1, strokeAlpha = 140)
            setPadding(0, dp(16), 0, dp(16))
            ContentType.values().forEach { type ->
                addView(text(type.label, 14, "#E7E7E7", false).apply {
                    gravity = Gravity.CENTER
                    includeFontPadding = false
                    textSize = 14f
                    setOnClickListener {
                        (parent as? ViewGroup)?.let { viewGroup ->
                            (viewGroup.tag as? PopupWindow)?.dismiss()
                        }
                        onTypeChange(type)
                    }
                }, LinearLayout.LayoutParams(match, dp(17)))
                if (type != ContentType.values().last()) {
                    addView(View(context).apply {
                        setBackgroundColor(color("#6F6F73"))
                        alpha = 0.5f
                    }, LinearLayout.LayoutParams(match, 1).apply {
                        topMargin = dp(12)
                        bottomMargin = dp(12)
                    })
                }
            }
        }
        val popup = PopupWindow(menu, dp(109), dp(90), true).apply {
            isOutsideTouchable = true
            elevation = dp(8).toFloat()
        }
        menu.tag = popup
        popup.showAsDropDown(anchor, anchor.width - dp(109), dp(10))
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

    private fun searchBar(): View {
        return FrameLayout(context).apply {
            background = rounded("#303033", 12f)
            addView(ImageView(context).apply {
                setImageResource(R.drawable.ic_search)
                setColorFilter(color("#8C8C90"))
                scaleType = ImageView.ScaleType.FIT_START
            }, LayoutParams(sdp(20), sdp(20), Gravity.CENTER_VERTICAL or Gravity.START).apply {
                leftMargin = sdp(16)
            })
            addView(EditText(context).apply {
                hint = "Search"
                setHintTextColor(color("#E7E7E7"))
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
                setPadding(sdp(5), sdp(4), sdp(5), sdp(4))
                tabs.forEachIndexed { index, icon ->
                    addView(FrameLayout(context).apply {
                        if (index == 2) {
                            addView(View(context).apply {
                                background = rounded("#17171B", 999f)
                            }, LayoutParams(sdp(56), sdp(56), Gravity.CENTER))
                        }
                        addView(ImageView(context).apply {
                            setImageResource(icon)
                        }, LayoutParams(sdp(24), sdp(24), Gravity.CENTER))
                        when (index) {
                            0 -> setOnClickListener {
                                context.startActivity(Intent(context, HomeActivity::class.java))
                            }
                            2 -> setOnClickListener {
                                context.startActivity(Intent(context, MainActivity::class.java))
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
        const val match = ViewGroup.LayoutParams.MATCH_PARENT
        const val wrap = ViewGroup.LayoutParams.WRAP_CONTENT
    }
}
