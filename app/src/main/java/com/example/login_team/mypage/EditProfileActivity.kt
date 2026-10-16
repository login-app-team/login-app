package com.example.login_team.mypage

import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.Window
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
import com.example.login_team.R
import com.example.login_team.common.AuthTokenStore
import com.example.login_team.common.AvatarHelper
import com.example.login_team.common.UserPreferencesStore
import java.util.Calendar

// 서버에 프로필 수정 API가 아직 없어서(조회만 가능), 여기서 저장하는 이름/성별/연도는
// 이 기기에만 남고 다른 기기나 /auth/me 응답에는 반영되지 않는다 (formFields()의 안내 문구 참고).
class EditProfileActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0

    private lateinit var nameEditText: EditText
    private lateinit var genderValueText: TextView
    private lateinit var yearValueText: TextView
    private var selectedGender = ""
    private var selectedYear = ""
    private var activePicker: View? = null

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

        selectedGender = UserPreferencesStore.getGender(this, selectedGender)
        selectedYear = UserPreferencesStore.getBirthYear(this, selectedYear)

        root = FrameLayout(this).apply { setBackgroundColor(Color.parseColor("#212121")) }
        setContentView(root)

        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            if (statusBarInset != bars.top || navigationBarInset != bars.bottom) {
                statusBarInset = bars.top
                navigationBarInset = bars.bottom
                buildUI()
            }
            insets
        }
        buildUI()
    }

    private fun buildUI() {
        root.removeAllViews()

        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, statusBarInset + sdp(12), 0, navigationBarInset + sdp(96))
        }
        val contentCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
        }

        contentCol.addView(header(), LinearLayout.LayoutParams(matchParent, sdp(56)))
        contentCol.addView(avatarEditBlock(), LinearLayout.LayoutParams(wrapContent, wrapContent).apply { topMargin = sdp(32) })
        contentCol.addView(formFields(), LinearLayout.LayoutParams(sdp(328), wrapContent).apply { topMargin = sdp(32) })

        scroll.addView(contentCol, ViewGroup.LayoutParams(matchParent, wrapContent))
        root.addView(scroll, FrameLayout.LayoutParams(matchParent, matchParent))

        root.addView(deleteAccountButton(), FrameLayout.LayoutParams(sdp(328), wrapContent, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = navigationBarInset + sdp(32)
        })
    }

    private fun saveAndFinish() {
        val name = nameEditText.text.toString().trim()
        if (name.isNotEmpty()) {
            UserPreferencesStore.saveName(this, name)
        }
        UserPreferencesStore.saveGender(this, selectedGender)
        UserPreferencesStore.saveBirthYear(this, selectedYear)
        finish()
    }

    private fun header(): FrameLayout {
        return FrameLayout(this).apply {
            addView(TextView(this@EditProfileActivity).apply {
                text = "내 정보 수정"
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = ssp(24)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                gravity = Gravity.CENTER
            }, FrameLayout.LayoutParams(matchParent, matchParent, Gravity.CENTER))

            addView(ImageView(this@EditProfileActivity).apply {
                setImageResource(R.drawable.ic_back)
                setColorFilter(Color.parseColor("#E7E7E7"))
                isClickable = true
                isFocusable = true
                setOnClickListener { finish() }
            }, FrameLayout.LayoutParams(sdp(24), sdp(24), Gravity.CENTER_VERTICAL or Gravity.START).apply { leftMargin = sdp(16) })

            addView(TextView(this@EditProfileActivity).apply {
                text = "완료"
                setTextColor(Color.parseColor("#DAFF9E"))
                textSize = ssp(16)
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                includeFontPadding = false
                isClickable = true
                isFocusable = true
                setOnClickListener { saveAndFinish() }
            }, FrameLayout.LayoutParams(wrapContent, wrapContent, Gravity.CENTER_VERTICAL or Gravity.END).apply { rightMargin = sdp(16) })
        }
    }

    private fun avatarEditBlock(): FrameLayout {
        return FrameLayout(this).apply {
            val avatar = AvatarHelper.build(this@EditProfileActivity, sdp(140), sdp(5))
            addView(avatar, FrameLayout.LayoutParams(sdp(116), sdp(116)))

            addView(FrameLayout(this@EditProfileActivity).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#E7E7E7"))
                }
                addView(ImageView(this@EditProfileActivity).apply {
                    setImageResource(R.drawable.ic_edit)
                }, FrameLayout.LayoutParams(sdp(20), sdp(20), Gravity.CENTER))
            }, FrameLayout.LayoutParams(sdp(31), sdp(30), Gravity.BOTTOM or Gravity.END).apply {
                rightMargin = sdp(5)
                bottomMargin = sdp(3)
            })
        }
    }

    private fun formFields(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(
                textBoxField(
                    "이름",
                    UserPreferencesStore.getName(this@EditProfileActivity, AuthTokenStore.getNickname().orEmpty()),
                    editable = true
                ) { nameEditText = it },
                lp().apply { topMargin = 0 }
            )
            addView(genderDropdownField(), lp().apply { topMargin = sdp(24) })
            addView(yearDropdownField(), lp().apply { topMargin = sdp(24) })
            addView(TextView(this@EditProfileActivity).apply {
                text = "이 정보는 이 기기에만 저장되며, 서버 프로필 수정 기능은 추후 제공됩니다."
                setTextColor(Color.parseColor("#9F9FA1"))
                textSize = ssp(12)
                includeFontPadding = false
            }, lp().apply { topMargin = sdp(12) })
        }
    }

    private fun fieldLabel(text: String): TextView {
        return TextView(this).apply {
            this.text = text
            setTextColor(Color.parseColor("#FEFEFE"))
            textSize = ssp(16)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
        }
    }

    private fun textBoxField(
        label: String,
        value: String,
        editable: Boolean,
        onEditTextCreated: ((EditText) -> Unit)? = null
    ): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(fieldLabel(label), lp())

            val fieldView: View = if (editable) {
                EditText(this@EditProfileActivity).apply {
                    setText(value)
                    setTextColor(Color.parseColor("#B7B7B8"))
                    textSize = ssp(12)
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    includeFontPadding = false
                    background = null
                    setPadding(0, 0, 0, 0)
                    setSelection(value.length)
                    onEditTextCreated?.invoke(this)
                }
            } else {
                TextView(this@EditProfileActivity).apply {
                    text = value
                    setTextColor(Color.parseColor("#B7B7B8"))
                    textSize = ssp(12)
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    includeFontPadding = false
                }
            }
            addView(FrameLayout(this@EditProfileActivity).apply {
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#3B3B3E"))
                    cornerRadius = sdp(12).toFloat()
                }
                setPadding(sdp(14), sdp(16), sdp(14), sdp(16))
                addView(fieldView, FrameLayout.LayoutParams(matchParent, wrapContent))
            }, lp().apply { topMargin = sdp(12) })
        }
    }

    private fun genderDropdownField(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(fieldLabel("성별"), lp())

            genderValueText = TextView(this@EditProfileActivity).apply {
                text = selectedGender.ifEmpty { "선택" }
                setTextColor(Color.parseColor("#B7B7B8"))
                textSize = ssp(12)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }
            addView(LinearLayout(this@EditProfileActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#3B3B3E"))
                    cornerRadius = sdp(12).toFloat()
                }
                setPadding(sdp(14), sdp(14), sdp(14), sdp(14))
                isClickable = true
                isFocusable = true
                addView(genderValueText, LinearLayout.LayoutParams(0, wrapContent, 1f))
                addView(ImageView(this@EditProfileActivity).apply {
                    setImageResource(R.drawable.ic_chevron_right_small)
                    setColorFilter(Color.parseColor("#B7B7B8"))
                }, LinearLayout.LayoutParams(sdp(18), sdp(18)))
                setOnClickListener {
                    showListPicker(listOf("여", "남")) { picked ->
                        selectedGender = picked
                        genderValueText.text = picked
                    }
                }
            }, lp().apply { topMargin = sdp(12) })
        }
    }

    private fun yearDropdownField(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(fieldLabel("태어난 연도"), lp())

            yearValueText = TextView(this@EditProfileActivity).apply {
                text = selectedYear.ifEmpty { "선택" }
                setTextColor(Color.parseColor("#B7B7B8"))
                textSize = ssp(12)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }
            addView(LinearLayout(this@EditProfileActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#3B3B3E"))
                    cornerRadius = sdp(12).toFloat()
                }
                setPadding(sdp(14), sdp(14), sdp(14), sdp(14))
                isClickable = true
                isFocusable = true
                addView(yearValueText, LinearLayout.LayoutParams(0, wrapContent, 1f))
                addView(ImageView(this@EditProfileActivity).apply {
                    setImageResource(R.drawable.ic_chevron_right_small)
                    setColorFilter(Color.parseColor("#B7B7B8"))
                }, LinearLayout.LayoutParams(sdp(18), sdp(18)))
                setOnClickListener {
                    val currentYear = Calendar.getInstance().get(Calendar.YEAR)
                    val years = (currentYear downTo currentYear - 100).map { it.toString() }
                    showListPicker(years) { picked ->
                        selectedYear = picked
                        yearValueText.text = picked
                    }
                }
            }, lp().apply { topMargin = sdp(12) })
        }
    }

    // ─── 공용 리스트 선택 팝업 ───
    private fun showListPicker(items: List<String>, onPick: (String) -> Unit) {
        activePicker?.let { root.removeView(it) }

        val scrim = FrameLayout(this).apply {
            setBackgroundColor(Color.argb(150, 0, 0, 0))
            isClickable = true
            setOnClickListener {
                root.removeView(this)
                activePicker = null
            }
        }

        val listCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        items.forEach { item ->
            listCol.addView(TextView(this@EditProfileActivity).apply {
                text = item
                setTextColor(Color.parseColor("#E7E7E7"))
                textSize = ssp(15)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                gravity = Gravity.CENTER
                setPadding(0, sdp(14), 0, sdp(14))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    onPick(item)
                    root.removeView(scrim)
                    activePicker = null
                }
            }, LinearLayout.LayoutParams(matchParent, wrapContent))
        }

        val scroller = ScrollView(this).apply {
            isVerticalScrollBarEnabled = false
            addView(listCol, ViewGroup.LayoutParams(matchParent, wrapContent))
        }

        val maxVisibleRows = 6
        val scrollerHeight = if (items.size <= maxVisibleRows) wrapContent else sdp(46) * maxVisibleRows

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = sdp(16).toFloat()
            }
            setPadding(sdp(8), sdp(8), sdp(8), sdp(8))
            addView(scroller, LinearLayout.LayoutParams(matchParent, scrollerHeight))
        }

        scrim.addView(card, FrameLayout.LayoutParams(sdp(280), wrapContent, Gravity.CENTER))
        root.addView(scrim, FrameLayout.LayoutParams(matchParent, matchParent))
        activePicker = scrim
    }

    private fun deleteAccountButton(): TextView {
        return TextView(this).apply {
            text = "계정 삭제"
            setTextColor(Color.parseColor("#FF7C73"))
            textSize = ssp(18)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = sdp(12).toFloat()
            }
            setPadding(sdp(10), sdp(16), sdp(10), sdp(16))
            isClickable = true
            isFocusable = true
            setOnClickListener { showDeleteAccountDialog() }
        }
    }

    private fun showDeleteAccountDialog() {
        val scrim = FrameLayout(this).apply {
            setBackgroundColor(Color.argb(125, 0, 0, 0))
            isClickable = true
        }

        lateinit var dismiss: () -> Unit

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = sdp(12).toFloat()
            }
            setPadding(sdp(20), sdp(20), sdp(20), sdp(20))

            addView(ImageView(this@EditProfileActivity).apply {
                setImageResource(R.drawable.ic_close)
                isClickable = true
                isFocusable = true
                setOnClickListener { dismiss() }
            }, LinearLayout.LayoutParams(sdp(24), sdp(24)).apply {
                gravity = Gravity.END
            })

            addView(TextView(this@EditProfileActivity).apply {
                text = "정말 탈퇴하시겠어요?"
                setTextColor(Color.parseColor("#FEFEFE"))
                textSize = ssp(18)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(matchParent, wrapContent).apply { topMargin = sdp(16) })

            addView(TextView(this@EditProfileActivity).apply {
                text = "계정을 삭제하면 저장된 정보와 이용 내역이\n모두 삭제되며, 복구할 수 없습니다."
                setTextColor(Color.parseColor("#FEFEFE"))
                textSize = ssp(14)
                typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                includeFontPadding = false
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(matchParent, wrapContent).apply { topMargin = sdp(8) })

            addView(LinearLayout(this@EditProfileActivity).apply {
                orientation = LinearLayout.HORIZONTAL

                addView(TextView(this@EditProfileActivity).apply {
                    text = "계정 삭제"
                    setTextColor(Color.parseColor("#191919"))
                    textSize = ssp(16)
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    includeFontPadding = false
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#DAFF9E"))
                        cornerRadius = sdp(8).toFloat()
                    }
                    setPadding(sdp(10), sdp(12), sdp(10), sdp(12))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { dismiss() }
                }, LinearLayout.LayoutParams(0, wrapContent, 1f).apply { rightMargin = sdp(4) })

                addView(TextView(this@EditProfileActivity).apply {
                    text = "취소"
                    setTextColor(Color.parseColor("#CFCFD0"))
                    textSize = ssp(16)
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    includeFontPadding = false
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#6F6F73"))
                        cornerRadius = sdp(8).toFloat()
                    }
                    setPadding(sdp(10), sdp(12), sdp(10), sdp(12))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { dismiss() }
                }, LinearLayout.LayoutParams(0, wrapContent, 1f).apply { leftMargin = sdp(4) })
            }, LinearLayout.LayoutParams(matchParent, wrapContent).apply { topMargin = sdp(32) })
        }

        scrim.addView(card, FrameLayout.LayoutParams(sdp(328), wrapContent, Gravity.CENTER))
        root.addView(scrim, FrameLayout.LayoutParams(matchParent, matchParent))

        dismiss = { root.removeView(scrim) }
    }

    private fun lp() = LinearLayout.LayoutParams(matchParent, wrapContent)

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
