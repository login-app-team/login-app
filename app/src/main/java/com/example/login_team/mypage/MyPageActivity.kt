package com.example.login_team.mypage

import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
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
import androidx.lifecycle.lifecycleScope
import com.example.login_team.auth.GenreSelectionActivity
import com.example.login_team.auth.LoginActivity
import com.example.login_team.auth.OttSelectionActivity
import com.example.login_team.auth.TastePreferenceActivity
import com.example.login_team.common.AuthRepository
import com.example.login_team.common.AvatarHelper
import com.example.login_team.common.NavBarHelper
import com.example.login_team.common.UserPreferencesStore
import kotlinx.coroutines.launch

class MyPageActivity : AppCompatActivity() {

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0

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
        setContentView(R.layout.activity_main)

        root = findViewById(R.id.main)
        ViewCompat.setOnApplyWindowInsetsListener(root) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            if (statusBarInset != bars.top || navigationBarInset != bars.bottom) {
                statusBarInset = bars.top
                navigationBarInset = bars.bottom
                buildMyPage()
            }
            insets
        }
        buildMyPage()
    }

    override fun onResume() {
        super.onResume()
        // 정보 수정 화면에서 돌아왔을 때 변경된 닉네임/성별/연도 등을 바로 반영
        buildMyPage()
    }

    private fun buildMyPage() {
        root.removeAllViews()
        root.setBackgroundColor(Color.parseColor("#212121"))

        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, 0, 0, navigationBarInset + sdp(96))
        }
        val contentCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(sdp(16), statusBarInset + sdp(48), sdp(16), 0)
        }

        contentCol.addView(profileBlock(), lp(matchParent, wrapContent))
        contentCol.addView(statRow(), lp(matchParent, sdp(73)).apply { topMargin = sdp(32) })
        contentCol.addView(infoList(), lp(matchParent, wrapContent).apply { topMargin = sdp(32) })
        contentCol.addView(preferenceList(), lp(matchParent, wrapContent).apply { topMargin = sdp(16) })
        contentCol.addView(logoutText(), lp(wrapContent, wrapContent).apply {
            topMargin = sdp(32)
            gravity = Gravity.CENTER_HORIZONTAL
        })

        scroll.addView(contentCol, ViewGroup.LayoutParams(matchParent, wrapContent))
        root.addView(scroll, FrameLayout.LayoutParams(matchParent, matchParent))

        NavBarHelper.attach(root, 4, navigationBarInset)
    }

    private fun profileBlock(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL

            addView(AvatarHelper.build(this@MyPageActivity, sdp(140), sdp(5)), LinearLayout.LayoutParams(sdp(116), sdp(116)))

            addView(TextView(this@MyPageActivity).apply {
                text = UserPreferencesStore.getName(this@MyPageActivity, "릿컷릿컷")
                setTextColor(Color.parseColor("#FEFEFE"))
                textSize = ssp(24)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { topMargin = sdp(12) })

            addView(TextView(this@MyPageActivity).apply {
                text = "내 정보 수정"
                setTextColor(Color.parseColor("#191919"))
                textSize = ssp(12)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#DAFF9E"))
                    cornerRadius = sdp(8).toFloat()
                }
                setPadding(sdp(12), sdp(8), sdp(12), sdp(8))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    startActivity(Intent(this@MyPageActivity, EditProfileActivity::class.java))
                }
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { topMargin = sdp(12) })
        }
    }

    private fun statRow(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            addView(statCell(R.drawable.ic_mypage_favorite, "좋아요한 콘텐츠", isLeft = true) {
                startActivity(Intent(this@MyPageActivity, LikedContentActivity::class.java))
            }, LinearLayout.LayoutParams(0, matchParent, 1f))
            addView(statCell(R.drawable.ic_mypage_schedule, "최근 본 콘텐츠", isLeft = false) {
                startActivity(Intent(this@MyPageActivity, LikedContentActivity::class.java).putExtra("title", "최근 본 콘텐츠"))
            }, LinearLayout.LayoutParams(0, matchParent, 1f))
        }
    }

    private fun statCell(iconRes: Int, label: String, isLeft: Boolean, onClick: (() -> Unit)? = null): LinearLayout {
        val r = sdp(12).toFloat()
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(0, sdp(12), 0, 0)
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadii = if (isLeft) {
                    floatArrayOf(r, r, 0f, 0f, 0f, 0f, r, r)
                } else {
                    floatArrayOf(0f, 0f, r, r, r, r, 0f, 0f)
                }
            }
            if (onClick != null) {
                isClickable = true
                isFocusable = true
                setOnClickListener { onClick() }
            }
            addView(ImageView(this@MyPageActivity).apply { setImageResource(iconRes) }, LinearLayout.LayoutParams(sdp(24), sdp(24)))
            addView(TextView(this@MyPageActivity).apply {
                text = label
                setTextColor(Color.parseColor("#B7B7B8"))
                textSize = ssp(14)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { topMargin = sdp(8) })
        }
    }

    private fun infoList(): LinearLayout {
        val rows = listOf(
            Triple(R.drawable.ic_mypage_mail, "이메일", "yeogido123@gmail.com"),
            Triple(R.drawable.figma_nav_person, "성별", UserPreferencesStore.getGender(this, "여")),
            Triple(R.drawable.ic_mypage_cake, "태어난 연도", UserPreferencesStore.getBirthYear(this, "2000"))
        )
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = sdp(12).toFloat()
            }
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, sdp(12).toFloat())
                }
            }
            rows.forEach { (iconRes, label, value) ->
                addView(infoRow(iconRes, label, value), LinearLayout.LayoutParams(matchParent, wrapContent))
            }
        }
    }

    private fun infoRow(iconRes: Int, label: String, value: String, onClick: (() -> Unit)? = null): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(sdp(20), sdp(16), sdp(20), sdp(16))
            if (onClick != null) {
                isClickable = true
                isFocusable = true
                setOnClickListener { onClick() }
            }
            addView(FrameLayout(this@MyPageActivity).apply {
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#6F6F73"))
                    cornerRadius = sdp(12).toFloat()
                }
                addView(ImageView(this@MyPageActivity).apply { setImageResource(iconRes) }, FrameLayout.LayoutParams(sdp(24), sdp(24), Gravity.CENTER))
            }, LinearLayout.LayoutParams(sdp(36), sdp(36)))
            addView(LinearLayout(this@MyPageActivity).apply {
                orientation = LinearLayout.VERTICAL
                addView(TextView(this@MyPageActivity).apply {
                    text = label
                    setTextColor(Color.parseColor("#B7B7B8"))
                    textSize = ssp(12)
                    typeface = Typeface.create("sans-serif", Typeface.NORMAL)
                    includeFontPadding = false
                }, LinearLayout.LayoutParams(wrapContent, wrapContent))
                addView(TextView(this@MyPageActivity).apply {
                    text = value
                    setTextColor(Color.parseColor("#FEFEFE"))
                    textSize = ssp(16)
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    includeFontPadding = false
                }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { topMargin = sdp(2) })
            }, LinearLayout.LayoutParams(wrapContent, wrapContent).apply { leftMargin = sdp(12) })
        }
    }

    // 회원가입 설문(장르/분위기/OTT)에서 선택한 항목을 불러와서 보여준다. 각 항목을 누르면 해당 선택 화면이
    // 수정 모드로 열리고, 저장 후 돌아오면 onResume()에서 buildMyPage()가 다시 그려 변경 내용을 반영한다.
    private fun preferenceList(): LinearLayout {
        fun format(values: List<String>, emptyText: String) =
            if (values.isEmpty()) emptyText else values.joinToString(", ")

        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = sdp(12).toFloat()
            }
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, sdp(12).toFloat())
                }
            }
            addView(infoRow(
                R.drawable.ic_mypage_theater, "선호 장르",
                format(UserPreferencesStore.getGenres(this@MyPageActivity), "아직 선택한 장르가 없어요")
            ) {
                startActivity(Intent(this@MyPageActivity, GenreSelectionActivity::class.java)
                    .putExtra(GenreSelectionActivity.EXTRA_EDIT_MODE, true))
            }, LinearLayout.LayoutParams(matchParent, wrapContent))
            addView(infoRow(
                R.drawable.ic_mypage_flare, "선호 분위기",
                format(UserPreferencesStore.getTastes(this@MyPageActivity), "아직 선택한 분위기가 없어요")
            ) {
                startActivity(Intent(this@MyPageActivity, TastePreferenceActivity::class.java)
                    .putExtra(TastePreferenceActivity.EXTRA_EDIT_MODE, true))
            }, LinearLayout.LayoutParams(matchParent, wrapContent))
            addView(infoRow(
                R.drawable.ic_mypage_movie, "이용 중인 OTT",
                format(UserPreferencesStore.getOtt(this@MyPageActivity), "아직 선택한 OTT가 없어요")
            ) {
                startActivity(Intent(this@MyPageActivity, OttSelectionActivity::class.java)
                    .putExtra(OttSelectionActivity.EXTRA_EDIT_MODE, true))
            }, LinearLayout.LayoutParams(matchParent, wrapContent))
        }
    }

    private fun logoutText(): TextView {
        return TextView(this).apply {
            text = "로그아웃"
            setTextColor(Color.parseColor("#9F9FA1"))
            textSize = ssp(16)
            typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
            includeFontPadding = false
            paintFlags = paintFlags or Paint.UNDERLINE_TEXT_FLAG
            isClickable = true
            isFocusable = true
            setOnClickListener { onLogoutClicked(this) }
        }
    }

    // 로컬 세션은 AuthRepository.logout()이 즉시 지우고, 서버 세션 폐기는 실패해도 로그아웃을 막지 않는다.
    private fun onLogoutClicked(button: View) {
        button.isEnabled = false
        lifecycleScope.launch {
            AuthRepository.logout()
            startActivity(Intent(this@MyPageActivity, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            })
        }
    }

    private fun lp(w: Int, h: Int) = LinearLayout.LayoutParams(w, h)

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
