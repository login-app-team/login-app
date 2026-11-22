package com.example.login_team.mypage

import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.example.login_team.R
import com.example.login_team.common.expandTouchArea
import com.example.login_team.auth.LoginActivity
import com.example.login_team.common.AuthRepository
import com.example.login_team.common.AuthTokenStore
import com.example.login_team.common.AvatarHelper
import com.example.login_team.common.KeyboardUtils
import com.example.login_team.common.nicknameLength
import kotlinx.coroutines.launch
import java.io.File
import java.util.Calendar

// PATCH/DELETE /api/auth/me로 실제 서버에 저장되는 내 정보 수정 화면.
class EditProfileActivity : AppCompatActivity() {

    // 화면 아무 데나(EditText 바깥) 누르면 키보드가 내려가게.
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        KeyboardUtils.dismissIfTouchedOutside(this, ev)
        return super.dispatchTouchEvent(ev)
    }

    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0

    private lateinit var nicknameEditText: EditText
    private lateinit var nicknameErrorText: TextView
    private lateinit var genderValueText: TextView
    private lateinit var yearValueText: TextView
    private lateinit var doneButton: TextView

    private var selectedGenderLabel = ""
    private var selectedYear = ""
    private var displayEmail = "미입력"
    private var activePicker: View? = null
    private var isSaving = false

    // 프로필 사진 — 명장면 기록과 같은 카메라/앨범 선택 모달(popup_photo_source)을 그대로 쓴다.
    // 고르는 즉시 POST /api/auth/me/profile-image로 올라가고, 서버 사진(profileImageUrl)만 쓴다.
    private lateinit var avatarContainer: FrameLayout
    private var avatarUri: String? = AuthTokenStore.getDisplayAvatarUrl()
    private var pendingCameraUri: Uri? = null
    private var pendingCameraFile: File? = null
    private var isUploadingAvatar = false

    private val cameraLauncher = registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        val file = pendingCameraFile
        val uri = pendingCameraUri
        pendingCameraFile = null
        pendingCameraUri = null
        if (success && uri != null) onAvatarPicked(uri, file) else file?.delete()
    }

    private val galleryLauncher = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onAvatarPicked(uri, cameraFile = null)
    }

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
            if (statusBarInset != bars.top || navigationBarInset != bars.bottom) {
                statusBarInset = bars.top
                navigationBarInset = bars.bottom
                buildUI()
            }
            insets
        }
        buildUI()
        loadProfile()
    }

    // 서버 값으로 화면을 채운다. 캐시된 닉네임으로 먼저 보이고, 도착하면 전체를 다시 그린다.
    private fun loadProfile() {
        lifecycleScope.launch {
            when (val result = AuthRepository.getMe()) {
                is AuthRepository.AuthResult.Success -> {
                    val user = result.data
                    displayEmail = user.email?.takeIf { it.isNotBlank() } ?: "미입력"
                    selectedGenderLabel = when (user.gender) {
                        "MALE" -> "남"
                        "FEMALE" -> "여"
                        else -> ""
                    }
                    selectedYear = user.birthDate?.takeIf { it.length >= 4 }?.take(4) ?: ""
                    buildUI()
                }
                else -> { /* 실패하면 캐시된 닉네임만 보이는 상태를 유지 */ }
            }
        }
    }

    private fun buildUI() {
        root.removeAllViews()

        val scroll = ScrollView(this).apply {
            clipToPadding = false
            isVerticalScrollBarEnabled = false
            setPadding(0, statusBarInset + sdp(12), 0, navigationBarInset + sdp(150))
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

        root.addView(bottomActionColumn(), FrameLayout.LayoutParams(sdp(328), wrapContent, Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL).apply {
            bottomMargin = navigationBarInset + sdp(24)
        })
    }

    private fun saveAndFinish() {
        if (isSaving) return
        val nickname = nicknameEditText.text.toString().trim()
        if (nickname.isEmpty()) {
            showNicknameError("이름을 입력해 주세요")
            return
        }
        if (nickname.nicknameLength() > 6) {
            showNicknameError("이름은 6자 이내로 입력해 주세요")
            return
        }
        hideNicknameError()
        val genderCode = when (selectedGenderLabel) {
            "여" -> "FEMALE"
            "남" -> "MALE"
            else -> null
        }
        val birthDate = selectedYear.takeIf { it.length == 4 }?.let { "$it-01-01" }

        isSaving = true
        doneButton.alpha = 0.5f
        lifecycleScope.launch {
            val result = AuthRepository.updateMe(
                nickname = nickname,
                birthDate = birthDate,
                gender = genderCode
            )
            isSaving = false
            doneButton.alpha = 1f
            when (result) {
                is AuthRepository.AuthResult.Success -> finish()
                is AuthRepository.AuthResult.ApiError -> when (result.code) {
                    "NICKNAME_UNAVAILABLE" -> showNicknameError("이미 사용 중인 이름입니다")
                    "INVALID_NICKNAME" -> showNicknameError("사용할 수 없는 이름입니다")
                    else -> Toast.makeText(this@EditProfileActivity, "수정에 실패했어요. 잠시 후 다시 시도해주세요.", Toast.LENGTH_SHORT).show()
                }
                is AuthRepository.AuthResult.NetworkError ->
                    Toast.makeText(this@EditProfileActivity, "네트워크 연결을 확인해 주세요", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun showNicknameError(message: String) {
        nicknameErrorText.text = message
        nicknameErrorText.visibility = View.VISIBLE
    }

    private fun hideNicknameError() {
        nicknameErrorText.text = ""
        nicknameErrorText.visibility = View.GONE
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
                expandTouchArea()
            }, FrameLayout.LayoutParams(sdp(24), sdp(24), Gravity.CENTER_VERTICAL or Gravity.START).apply { leftMargin = sdp(16) })
        }
    }

    private fun avatarEditBlock(): FrameLayout {
        avatarContainer = FrameLayout(this)
        return avatarContainer.apply {
            addView(buildAvatarView(), FrameLayout.LayoutParams(sdp(116), sdp(116)))

            addView(FrameLayout(this@EditProfileActivity).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#E7E7E7"))
                }
                isClickable = true
                isFocusable = true
                setOnClickListener { showPhotoSourceDialog() }
                addView(ImageView(this@EditProfileActivity).apply {
                    setImageResource(R.drawable.ic_edit)
                }, FrameLayout.LayoutParams(sdp(20), sdp(20), Gravity.CENTER))
            }, FrameLayout.LayoutParams(sdp(31), sdp(30), Gravity.BOTTOM or Gravity.END).apply {
                rightMargin = sdp(5)
                bottomMargin = sdp(3)
            })
        }
    }

    private fun buildAvatarView(): View = AvatarHelper.build(this, sdp(140), sdp(5), avatarUri)

    private fun refreshAvatar() {
        avatarContainer.removeViewAt(0)
        avatarContainer.addView(buildAvatarView(), 0, FrameLayout.LayoutParams(sdp(116), sdp(116)))
    }

    // 명장면 기록(HighlightRecordActivity)과 같은 카메라 촬영/앨범선택 모달.
    private fun showPhotoSourceDialog() {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.popup_photo_source)
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            val lp = attributes
            lp.dimAmount = 0.49f
            attributes = lp
        }
        dialog.setCanceledOnTouchOutside(true)
        dialog.findViewById<View>(R.id.btnCamera).setOnClickListener {
            dialog.dismiss()
            launchAvatarCamera()
        }
        dialog.findViewById<View>(R.id.btnGallery).setOnClickListener {
            dialog.dismiss()
            launchAvatarGallery()
        }
        dialog.findViewById<View>(R.id.btnCancelPhoto).setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun launchAvatarCamera() {
        if (Intent(MediaStore.ACTION_IMAGE_CAPTURE).resolveActivity(packageManager) == null) {
            Toast.makeText(this, "이 기기에서는 카메라를 사용할 수 없어요.", Toast.LENGTH_SHORT).show()
            return
        }
        val imagesDir = File(cacheDir, "profile_images").apply { mkdirs() }
        val file = File.createTempFile("profile_", ".jpg", imagesDir)
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        pendingCameraFile = file
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    private fun launchAvatarGallery() {
        galleryLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    // 고르면 바로 미리 보여주고 업로드한다. 실패하면 이전 사진으로 되돌리고, 업로드 중 다시
    // 고르면(중복 업로드 방지) 새 선택은 버린다. cameraFile은 카메라로 찍었을 때만 있고,
    // 업로드 시도가 끝나면 cacheDir/profile_images에 남은 임시 파일이라 바로 지운다.
    private fun onAvatarPicked(uri: Uri, cameraFile: File?) {
        if (isUploadingAvatar) {
            cameraFile?.delete()
            return
        }
        val previousAvatarUri = avatarUri
        avatarUri = uri.toString()
        refreshAvatar()

        isUploadingAvatar = true
        lifecycleScope.launch {
            val result = AuthRepository.uploadProfileImage(applicationContext, uri)
            isUploadingAvatar = false
            when (result) {
                is AuthRepository.AuthResult.Success -> {
                    avatarUri = AuthTokenStore.getDisplayAvatarUrl()
                    refreshAvatar()
                }
                is AuthRepository.AuthResult.ApiError -> {
                    avatarUri = previousAvatarUri
                    refreshAvatar()
                    profileImageUploadErrorMessage(result.code)?.let {
                        Toast.makeText(this@EditProfileActivity, it, Toast.LENGTH_SHORT).show()
                    }
                }
                is AuthRepository.AuthResult.NetworkError -> {
                    avatarUri = previousAvatarUri
                    refreshAvatar()
                    Toast.makeText(this@EditProfileActivity, "네트워크 연결을 확인해 주세요", Toast.LENGTH_SHORT).show()
                }
            }
            cameraFile?.delete()
        }
    }

    // 2절 에러 코드별 안내 문구. 401류는 null을 반환해 토스트를 띄우지 않는다 —
    // TokenAuthenticator/AuthInterceptor가 이미 세션 만료 처리를 하고 있어서다.
    private fun profileImageUploadErrorMessage(code: String?): String? = when (code) {
        "AUTHENTICATION_REQUIRED", "INVALID_ACCESS_TOKEN" -> null
        "IMAGE_REQUIRED" -> "사진을 다시 선택해 주세요"
        "INVALID_IMAGE" -> "사진을 읽을 수 없어요. 다른 사진을 선택해 주세요"
        "IMAGE_TOO_LARGE" -> "사진이 너무 커요. 다른 사진을 선택해 주세요"
        "UNSUPPORTED_IMAGE_TYPE" -> "JPG, PNG, WEBP 사진만 올릴 수 있어요"
        "RATE_LIMITED" -> "잠시 후 다시 시도해 주세요"
        "IMAGE_STORAGE_UNAVAILABLE" -> "지금은 사진을 올릴 수 없어요. 잠시 후 다시 시도해 주세요"
        else -> "사진을 올리지 못했어요. 잠시 후 다시 시도해 주세요"
    }

    private fun formFields(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(emailField(), lp().apply { topMargin = 0 })
            addView(nicknameField(), lp().apply { topMargin = sdp(24) })
            addView(genderDropdownField(), lp().apply { topMargin = sdp(24) })
            addView(yearDropdownField(), lp().apply { topMargin = sdp(24) })
        }
    }

    // 카카오 로그인 시 이메일 동의를 받았으면 GET /api/auth/me의 email로 채워진다. 이메일은
    // PATCH /api/auth/me로 수정할 수 없는 필드라 읽기 전용으로만 보여준다.
    private fun emailField(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(fieldLabel("이메일"), lp())
            addView(TextView(this@EditProfileActivity).apply {
                text = ": $displayEmail"
                setTextColor(Color.parseColor("#B7B7B8"))
                textSize = ssp(14)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
            }, lp().apply { topMargin = sdp(8) })
        }
    }

    // 화면 라벨은 "이름"이지만, 서버 필드는 nickname이다(홈 인사말 등 앱 전체에서 쓰는 값이라
    // 서버의 별도 name 필드 대신 이걸 수정한다).
    private fun nicknameField(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(fieldLabel("이름"), lp())

            nicknameEditText = EditText(this@EditProfileActivity).apply {
                setText(AuthTokenStore.getNickname().orEmpty())
                setTextColor(Color.parseColor("#B7B7B8"))
                textSize = ssp(12)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                background = null
                setPadding(0, 0, 0, 0)
                maxLines = 1
                setSelection(text?.length ?: 0)
            }
            addView(FrameLayout(this@EditProfileActivity).apply {
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#3B3B3E"))
                    cornerRadius = sdp(12).toFloat()
                }
                setPadding(sdp(14), sdp(16), sdp(14), sdp(16))
                addView(nicknameEditText, FrameLayout.LayoutParams(matchParent, wrapContent))
            }, lp().apply { topMargin = sdp(8) })

            nicknameErrorText = TextView(this@EditProfileActivity).apply {
                setTextColor(Color.parseColor("#FF7C73"))
                textSize = ssp(12)
                includeFontPadding = false
                text = ""
                visibility = View.GONE
            }
            addView(nicknameErrorText, lp().apply { topMargin = sdp(6) })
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

    private fun genderDropdownField(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(fieldLabel("성별"), lp())

            genderValueText = TextView(this@EditProfileActivity).apply {
                text = selectedGenderLabel.ifEmpty { "선택" }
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
                    setImageResource(R.drawable.ic_arrow_down)
                    setColorFilter(Color.parseColor("#B7B7B8"))
                }, LinearLayout.LayoutParams(sdp(18), sdp(18)))
                setOnClickListener {
                    showListPicker(listOf("여", "남")) { picked ->
                        selectedGenderLabel = picked
                        genderValueText.text = picked
                    }
                }
            }, lp().apply { topMargin = sdp(8) })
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
                    setImageResource(R.drawable.ic_arrow_down)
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
            }, lp().apply { topMargin = sdp(8) })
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

    // 피그마 node 1704:7867: "계정삭제"는 완료 버튼 위에 작은 텍스트 링크로, "완료"는 하단
    // 전체 너비 버튼으로 둔다.
    private fun bottomActionColumn(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL

            addView(TextView(this@EditProfileActivity).apply {
                text = "계정삭제"
                setTextColor(Color.parseColor("#9F9FA1"))
                textSize = ssp(12)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                paintFlags = paintFlags or Paint.UNDERLINE_TEXT_FLAG
                isClickable = true
                isFocusable = true
                setOnClickListener { showDeleteAccountDialog() }
            }, LinearLayout.LayoutParams(wrapContent, wrapContent))

            doneButton = TextView(this@EditProfileActivity).apply {
                text = "완료"
                setTextColor(Color.parseColor("#191919"))
                textSize = ssp(16)
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    setColor(Color.parseColor("#DAFF9E"))
                    cornerRadius = sdp(12).toFloat()
                }
                isClickable = true
                isFocusable = true
                setOnClickListener { saveAndFinish() }
            }
            addView(doneButton, LinearLayout.LayoutParams(matchParent, sdp(56)).apply { topMargin = sdp(12) })
        }
    }

    private fun showDeleteAccountDialog() {
        val scrim = FrameLayout(this).apply {
            setBackgroundColor(Color.argb(125, 0, 0, 0))
            isClickable = true
        }

        lateinit var dismiss: () -> Unit
        lateinit var confirmButton: TextView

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

                confirmButton = TextView(this@EditProfileActivity).apply {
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
                    setOnClickListener { onDeleteAccountConfirmed(confirmButton, dismiss) }
                }
                addView(confirmButton, LinearLayout.LayoutParams(0, wrapContent, 1f).apply { rightMargin = sdp(4) })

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

    // 명세: 재인증 없이 즉시 처리되며, 성공하면 서버의 모든 토큰이 무효화된다.
    private fun onDeleteAccountConfirmed(button: View, dismiss: () -> Unit) {
        button.isEnabled = false
        lifecycleScope.launch {
            when (AuthRepository.deleteAccount()) {
                is AuthRepository.AuthResult.Success -> {
                    startActivity(Intent(this@EditProfileActivity, LoginActivity::class.java).apply {
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    })
                }
                else -> {
                    button.isEnabled = true
                    dismiss()
                    Toast.makeText(this@EditProfileActivity, "탈퇴에 실패했어요. 잠시 후 다시 시도해주세요.", Toast.LENGTH_SHORT).show()
                }
            }
        }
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
