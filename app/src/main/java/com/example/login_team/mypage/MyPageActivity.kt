package com.example.login_team.mypage

import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.Log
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
import com.example.login_team.auth.ContentPreferenceActivity
import com.example.login_team.auth.GenreSelectionActivity
import com.example.login_team.auth.LoginActivity
import com.example.login_team.auth.OttSelectionActivity
import com.example.login_team.auth.TastePreferenceActivity
import com.example.login_team.common.AuthRepository
import com.example.login_team.common.AuthTokenStore
import com.example.login_team.common.AvatarHelper
import com.example.login_team.common.NavBarHelper
import com.example.login_team.common.OnboardingFlowState
import com.example.login_team.common.OnboardingRepository
import com.example.login_team.common.UserPreferencesStore
import com.example.login_team.network.OnboardingPreferences
import kotlinx.coroutines.launch
import android.widget.Toast

class MyPageActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "MyPageActivity"
        private const val UNSET_LABEL = "미입력"
    }

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0

    // GET /api/auth/me 응답으로 갱신된다. 응답이 오기 전까지는 AuthTokenStore에 캐시된 값(다른
    // 화면에서 이미 불러왔거나 방금 수정해서 저장된 값)으로 먼저 보여주므로, 수정 후 돌아왔을 때
    // 재조회가 끝나기 전까지 예전 값이 잠깐 보이는 문제가 없다. 캐시도 없으면 "미입력".
    // (SharedPreferences를 쓰는 UserPreferencesStore 폴백은 Context가 필요해 onCreate 이후에만
    // 안전하므로, 여기 초기값은 AuthTokenStore만 보고 onCreate에서 genderLabel/birthYearLabel로
    // 다시 채운다.)
    private var displayNickname: String = AuthTokenStore.getNickname().orEmpty()
    private var displayEmail: String = AuthTokenStore.getEmail()?.takeIf { it.isNotBlank() } ?: UNSET_LABEL
    private var displayGenderLabel: String = UNSET_LABEL
    private var displayBirthYear: String = UNSET_LABEL

    // GET /api/onboarding 응답. null이면 아직 못 불러왔거나(로딩 중) 온보딩을 완료하지 않은 상태.
    private var onboardingPreferences: OnboardingPreferences? = null
    private var onboardingLoaded = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // AuthTokenStore 캐시로 초기값을 채운다(UserPreferencesStore 폴백은 Context가 필요해
        // super.onCreate() 이후인 여기서만 안전하게 호출할 수 있다).
        displayGenderLabel = genderLabel(AuthTokenStore.getGender())
        displayBirthYear = birthYearLabel(AuthTokenStore.getBirthDate())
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
        refreshMyInfo()
        refreshOnboardingSummary()
    }

    // 마이페이지의 선호 장르/분위기/OTT 표시용. id/code를 options의 displayName으로 바꿔서 보여준다.
    private fun refreshOnboardingSummary() {
        lifecycleScope.launch {
            val statusResult = OnboardingRepository.getStatus()
            onboardingPreferences = (statusResult as? OnboardingRepository.Result.Success)?.data?.preferences
            if (OnboardingFlowState.options == null) {
                val optionsResult = OnboardingRepository.getOptions()
                if (optionsResult is OnboardingRepository.Result.Success) {
                    OnboardingFlowState.options = optionsResult.data
                }
            }
            onboardingLoaded = true
            buildMyPage()
        }
    }

    // 장르/분위기/OTT 수정 화면은 PUT이 5개 필드를 한 번에 전체 교체하므로, 들어가기 전에
    // 서버의 현재 선택값을 OnboardingFlowState에 채워 넣어야 다른 카테고리가 날아가지 않는다.
    private fun openPreferenceEdit(launch: () -> Unit) {
        if (!onboardingLoaded) {
            Toast.makeText(this, "잠시만 기다려 주세요", Toast.LENGTH_SHORT).show()
            return
        }
        val preferences = onboardingPreferences
        if (preferences == null) {
            // 아직 온보딩을 완료한 적이 없으면(LEGACY_SKIPPED/REQUIRED) 한 항목만 고칠 수 없으니
            // 전체 온보딩 흐름부터 시작하게 한다.
            startActivity(Intent(this, ContentPreferenceActivity::class.java))
            return
        }
        OnboardingFlowState.loadFrom(preferences)
        launch()
    }

    // 서버 기준 내 정보(닉네임/성별/생년)를 불러와 화면에 반영한다. 실패하면 마지막으로
    // 불러왔던 값(또는 로그인 시 캐시된 닉네임)을 그대로 유지한다.
    private fun refreshMyInfo() {
        lifecycleScope.launch {
            when (val result = AuthRepository.getMe()) {
                is AuthRepository.AuthResult.Success -> {
                    val user = result.data
                    user.nickname?.takeIf { it.isNotBlank() }?.let { displayNickname = it }
                    displayEmail = user.email?.takeIf { it.isNotBlank() } ?: UNSET_LABEL
                    displayGenderLabel = genderLabel(user.gender)
                    displayBirthYear = birthYearLabel(user.birthDate)
                    buildMyPage()
                }
                is AuthRepository.AuthResult.ApiError ->
                    Log.w(TAG, "getMe failed: ${result.httpCode} ${result.code}")
                is AuthRepository.AuthResult.NetworkError ->
                    Log.w(TAG, "getMe network error: ${result.throwable.message}")
            }
        }
    }

    // 서버에 아직 성별이 없으면(프로필 수정 API 전까지) 이 기기에 저장된 값을 보여준다.
    private fun genderLabel(code: String?): String = when (code) {
        "MALE" -> "남"
        "FEMALE" -> "여"
        "OTHER" -> "기타"
        else -> UserPreferencesStore.getGender(this, "").ifBlank { UNSET_LABEL }
    }

    // 서버에 아직 생년이 없으면(프로필 수정 API 전까지) 이 기기에 저장된 값을 보여준다.
    private fun birthYearLabel(birthDate: String?): String =
        birthDate?.takeIf { it.length >= 4 }?.take(4)
            ?: UserPreferencesStore.getBirthYear(this, "").ifBlank { UNSET_LABEL }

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
                text = displayNickname.ifBlank { UNSET_LABEL }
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
            Triple(R.drawable.ic_mypage_mail, "이메일", displayEmail),
            Triple(R.drawable.figma_nav_person, "성별", displayGenderLabel),
            Triple(R.drawable.ic_mypage_cake, "태어난 연도", displayBirthYear)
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

    // 장르/분위기/OTT 중 하나를 수정하고 돌아오면 OnboardingFlowState가 이미 방금 저장한 최신값을
    // 메모리에 들고 있다(편집 화면들이 저장 직전에 채워 넣음). 그 값을 우선 쓰면 onResume()에서
    // 서버 재조회(refreshOnboardingSummary)가 끝나기 전까지 이전 값이 잠깐 보이는 깜빡임이 없다.
    // OnboardingFlowState가 아직 안 채워진 경우(수정 없이 그냥 들어온 경우 등)에만 마지막으로
    // 불러온 서버 값으로 대체한다.
    private fun displayedPreferences(): OnboardingPreferences? =
        OnboardingFlowState.toPreferences() ?: onboardingPreferences

    // GET /api/onboarding(선택한 id/code)과 GET /api/onboarding/options(id/code→표시명)를 합쳐서 보여준다.
    // 각 항목을 누르면 해당 선택 화면이 수정 모드로 열리고, 저장 후 돌아오면 onResume()에서 다시 불러온다.
    private fun preferenceList(): LinearLayout {
        val preferences = displayedPreferences()
        val options = OnboardingFlowState.options

        val genreLabel = preferences?.genreIds
            ?.mapNotNull { id -> options?.genres?.find { it.id == id }?.displayName }
            ?.takeIf { it.isNotEmpty() }?.joinToString(", ")
            ?: "아직 선택한 장르가 없어요"
        val moodLabel = preferences?.moodCodes
            ?.mapNotNull { code -> options?.moodCodes?.find { it.code == code }?.displayName }
            ?.takeIf { it.isNotEmpty() }?.joinToString(", ")
            ?: "아직 선택한 분위기가 없어요"
        val ottLabel = preferences?.ottIds
            ?.mapNotNull { id -> options?.ottProviders?.find { it.id == id }?.displayName }
            ?.takeIf { it.isNotEmpty() }?.joinToString(", ")
            ?: "아직 선택한 OTT가 없어요"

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
            addView(infoRow(R.drawable.ic_mypage_theater, "선호 장르", genreLabel) {
                openPreferenceEdit {
                    startActivity(Intent(this@MyPageActivity, GenreSelectionActivity::class.java)
                        .putExtra(GenreSelectionActivity.EXTRA_EDIT_MODE, true))
                }
            }, LinearLayout.LayoutParams(matchParent, wrapContent))
            addView(infoRow(R.drawable.ic_mypage_flare, "선호 분위기", moodLabel) {
                openPreferenceEdit {
                    startActivity(Intent(this@MyPageActivity, TastePreferenceActivity::class.java)
                        .putExtra(TastePreferenceActivity.EXTRA_EDIT_MODE, true))
                }
            }, LinearLayout.LayoutParams(matchParent, wrapContent))
            addView(infoRow(R.drawable.ic_mypage_movie, "이용 중인 OTT", ottLabel) {
                openPreferenceEdit {
                    startActivity(Intent(this@MyPageActivity, OttSelectionActivity::class.java)
                        .putExtra(OttSelectionActivity.EXTRA_EDIT_MODE, true))
                }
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
        UserPreferencesStore.clearProfileAndPreferences(this)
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
