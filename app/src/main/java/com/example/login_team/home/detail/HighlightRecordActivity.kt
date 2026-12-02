package com.example.login_team.home.detail

import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.util.Log
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.view.Window
import android.view.WindowManager
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.FileProvider
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import coil.load
import com.example.login_team.R
import com.example.login_team.common.DeleteRecordDialog
import com.example.login_team.common.EpisodeNumbering
import com.example.login_team.common.GradientBlobView
import com.example.login_team.common.KeyboardUtils
import com.example.login_team.common.RecordRepository
import com.example.login_team.common.WheelNumberPicker
import com.example.login_team.common.expandTouchArea
import com.example.login_team.network.ApiClient
import com.example.login_team.network.SeasonDto
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import eightbitlab.com.blurview.BlurAlgorithm
import eightbitlab.com.blurview.BlurView
import eightbitlab.com.blurview.RenderEffectBlur
import eightbitlab.com.blurview.RenderScriptBlur
import java.io.File
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class HighlightRecordActivity : AppCompatActivity() {

    companion object {
        private const val KEY_PENDING_CAMERA_URI = "pendingCameraUri"
        private const val TAG = "HighlightRecordActivity"

        // 화면 위 10%는 상태바 시계가 찍히는 영역이라 제외한다.
        private const val STATUS_BAR_HEIGHT_RATIO = 0.1
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        pendingCameraUri?.let { outState.putString(KEY_PENDING_CAMERA_URI, it.toString()) }
    }

    // 화면 아무 데나(EditText 바깥) 누르면 키보드가 내려가게.
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        KeyboardUtils.dismissIfTouchedOutside(this, ev)
        return super.dispatchTouchEvent(ev)
    }

    private var selectedEpisode = 1
    private lateinit var tvEpisode: TextView
    private lateinit var tvStartHour: TextView
    private lateinit var tvStartMinute: TextView
    private lateinit var tvEndHour: TextView
    private lateinit var tvEndMinute: TextView
    private lateinit var ivScenePhoto: ImageView
    private var contentTitle = ""
    private var contentId = 0
    private var editRecordId = 0
    private var scenePhotoUri: Uri? = null
    private var pendingCameraUri: Uri? = null
    private var totalEpisodes: Int? = null
    private var seasons: List<SeasonDto> = emptyList()

    // 편집 모드 원본 데이터
    private var isEditMode = false
    private var originalSceneName = ""
    private var originalTimeRange = ""
    private var originalComment = ""
    private var originalEpisode = ""
    private var originalSavedAt = ""
    private var originalPhotoUri = ""

    private val cameraLauncher = registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success) pendingCameraUri?.let { onPhotoPicked(it) }
    }

    private val galleryLauncher = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) onPhotoPicked(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 카메라 앱이 떠 있는 동안 시스템이 메모리 확보를 위해 이 액티비티를 죽였다가 다시 만들 수
        // 있다(카메라처럼 무거운 외부 앱을 띄울 때 흔함). pendingCameraUri가 plain var라
        // 복원이 안 되면, 사진은 찍었는데 콜백에서 null이라 아무 일도 안 일어난 것처럼 보였다
        // (사진도 안 뜨고 시간 인식도 안 됨) — 재생성 전 URI를 꺼내 되살린다.
        pendingCameraUri = savedInstanceState?.getString(KEY_PENDING_CAMERA_URI)?.let { Uri.parse(it) }
        setContentView(R.layout.activity_highlight_record)

        val rootLayout = findViewById<ConstraintLayout>(R.id.rootLayout)
        // 배경 그라디언트 blob (피그마 "총평/명장면 기록" 공통 배경, ReviewDetailActivity와 동일 계산)
        rootLayout.addView(
            GradientBlobView.create(this),
            0,
            ConstraintLayout.LayoutParams(dp(594), dp(546)).apply {
                topToTop = ConstraintLayout.LayoutParams.PARENT_ID
                startToStart = ConstraintLayout.LayoutParams.PARENT_ID
                topMargin = -dp(107)
                leftMargin = -dp(141)
            }
        )

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.rootLayout)) { v, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            insets
        }

        tvEpisode = findViewById(R.id.tvEpisode)
        tvStartHour = findViewById(R.id.tvStartHour)
        tvStartMinute = findViewById(R.id.tvStartMinute)
        tvEndHour = findViewById(R.id.tvEndHour)
        tvEndMinute = findViewById(R.id.tvEndMinute)
        ivScenePhoto = findViewById<ImageView>(R.id.ivScenePhoto).apply {
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(12).toFloat())
                }
            }
        }

        contentTitle = intent.getStringExtra("title") ?: ""
        contentId = intent.getIntExtra("contentId", 0)
        if (contentTitle.isNotEmpty()) {
            findViewById<TextView>(R.id.tvContentTitle).text = contentTitle
        }

        val isDrama = intent.getStringExtra("contentType") == "drama"
        findViewById<View>(R.id.episodeChipRow).visibility =
            if (isDrama) View.VISIBLE else View.GONE
        if (isDrama && contentId > 0) loadEpisodeInfo()

        // 편집 모드: 기존 데이터 pre-fill
        isEditMode = intent.getBooleanExtra("editMode", false)
        editRecordId = intent.getIntExtra("editRecordId", 0)
        if (isEditMode) {
            originalSceneName = intent.getStringExtra("editSceneName") ?: ""
            originalTimeRange = intent.getStringExtra("editTimeRange") ?: ""
            originalComment   = intent.getStringExtra("editComment") ?: ""
            originalEpisode   = intent.getStringExtra("editEpisode") ?: ""
            originalSavedAt   = intent.getStringExtra("editSavedAt") ?: ""
            originalPhotoUri  = intent.getStringExtra("editPhotoUri") ?: ""
            if (originalPhotoUri.isNotEmpty()) {
                // 편집 모드에서 기존 사진을 복원할 때는 이미 저장된 시간을 OCR로 덮어쓰면 안 된다.
                onPhotoPicked(Uri.parse(originalPhotoUri), runOcr = false)
            }

            findViewById<EditText>(R.id.etSceneName).setText(originalSceneName)
            findViewById<EditText>(R.id.etComment).setText(originalComment)

            // 시간 파싱: "00:00 ~ 00:00"/"00:00 - 00:00"(시작+종료) 또는 "00:00"(시작만, 종료 시간
            // 없이 저장된 기존 명장면) 모두 처리. 시작만 있을 때도 시작 칸은 채워야 저장 시 0으로
            // 덮어쓰지 않는다(종료 시간 없는 기록을 열었을 때 생기던 초기화 버그).
            val parts = originalTimeRange.split(Regex(" [~\\-] "))
            parts.getOrNull(0)?.let { parseTimeToFields(it) }?.let { (h, m) -> tvStartHour.text = h; tvStartMinute.text = m }
            parts.getOrNull(1)?.let { parseTimeToFields(it) }?.let { (h, m) -> tvEndHour.text = h; tvEndMinute.text = m }

            // 화수 복원
            if (originalEpisode.isNotEmpty()) {
                val epNum = originalEpisode.replace("화", "").toIntOrNull() ?: 1
                selectedEpisode = epNum
                tvEpisode.text = originalEpisode
            }

            findViewById<TextView>(R.id.btnSave).text = "수정"
            findViewById<View>(R.id.btnDelete).apply {
                visibility = View.VISIBLE
                setOnClickListener { showDeleteDialog() }
            }
        }

        findViewById<View>(R.id.startTimeGroup).setOnClickListener {
            showWheelTimeDialog(tvStartHour, tvStartMinute)
        }
        findViewById<View>(R.id.endTimeGroup).setOnClickListener {
            showWheelTimeDialog(tvEndHour, tvEndMinute)
        }

        findViewById<View>(R.id.btnBack).apply { setOnClickListener { finish() }; expandTouchArea() }
        findViewById<View>(R.id.btnCancel).setOnClickListener { finish() }
        findViewById<View>(R.id.btnSave).setOnClickListener { saveAndFinish() }
        findViewById<View>(R.id.photoArea).setOnClickListener { showPhotoSourceDialog() }
        ivScenePhoto.setOnClickListener { showPhotoSourceDialog() }
        findViewById<View>(R.id.episodeChip).setOnClickListener { showEpisodePopup(it) }
    }

    private fun onPhotoPicked(uri: Uri, runOcr: Boolean = true) {
        scenePhotoUri = uri
        ivScenePhoto.visibility = View.VISIBLE
        ivScenePhoto.load(uri) {
            crossfade(true)
            allowHardware(false)
        }
        if (runOcr) recognizeStartTime(uri)
    }

    // 타임라인 캡처(넷플릭스·쿠팡플레이 재생 화면)에서 숫자만 인식해 시작 시간을 채운다.
    // 기기 안에서만 처리되고(ML Kit on-device), 사진 자체는 서버에 올리지 않는다.
    private fun recognizeStartTime(uri: Uri) {
        val image = try {
            InputImage.fromFilePath(this, uri)
        } catch (e: Exception) {
            showTimeNotFoundNotice()
            return
        }
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
            .process(image)
            .addOnSuccessListener { result ->
                val timeSeconds = findPlaybackTimeSeconds(result, image.height)
                if (timeSeconds != null) applyRecognizedStartTime(timeSeconds) else showTimeNotFoundNotice()
            }
            .addOnFailureListener { showTimeNotFoundNotice() }
    }

    // 줄 안에서 시간 표기 부분을 찾는다. 앞뒤로 숫자나 ':'가 더 붙어 있으면(=더 긴 숫자열의
    // 일부면) 매칭하지 않도록 lookaround로 경계를 둔다. 분·초는 항상 두 자리 00~59로 고정.
    private val playbackTimePattern =
        Regex("""(?<![\d:])(\d{1,3}):([0-5]\d)(?::([0-5]\d))?(?![\d:])""")

    // 재생 컨트롤의 시간 표시를 찾는다. 예전엔 줄(line) 전체가 시간 표기만으로 이루어진
    // 경우만 받았는데(matchEntire), 그러면 "▶ 52:13"처럼 줄에 다른 글자가 섞이거나
    // "52:13 1:10:00"처럼 "/"가 OCR에서 공백·l·|로 잘못 읽혀 구분자가 깨진 줄이 통째로
    // 버려졌다. 그래서 줄 안에서 시간 패턴을 부분 매칭(find)으로 찾는다.
    private fun findPlaybackTimeSeconds(result: Text, imageHeight: Int): Int? {
        val statusBarCutoff = imageHeight * STATUS_BAR_HEIGHT_RATIO
        val lineEntries = result.textBlocks.flatMap { it.lines }
            .mapNotNull { line ->
                val top = line.boundingBox?.top
                if (top != null && top < statusBarCutoff) return@mapNotNull null
                line.text.trim() to (top ?: Int.MAX_VALUE)
            }

        // 한 줄에 시간이 두 개 있으면("12:34 / 1:02:45", "52:13 1:10:00") 앞쪽이 현재 재생 시간이다.
        lineEntries.firstNotNullOfOrNull { (line, _) ->
            val matches = playbackTimePattern.findAll(line).map { it.value }.toList()
            if (matches.size < 2) return@firstNotNullOfOrNull null
            val current = matches[0]
            val total = matches[1]
            current.takeIf { isPlausibleTime(it) && isPlausibleTime(total) }
        }?.let { return parseToSeconds(it) }

        // 현재/전체가 따로따로 줄에 있는 경우: 상태바 시계는 위에서 이미 제외했으니, 남은 줄
        // 중 화면 아래쪽(재생바 근처)에 가장 가까운, 즉 boundingBox.top이 가장 큰 줄을 쓴다.
        // textBlocks의 순서는 보장되지 않아 "뒤에서 두 번째" 같은 순서 기반 규칙은 불안정하다.
        val singleTimeCandidates = lineEntries.mapNotNull { (line, top) ->
            val matches = playbackTimePattern.findAll(line).map { it.value }.toList()
            if (matches.size != 1) return@mapNotNull null
            matches[0].takeIf { isPlausibleTime(it) }?.let { it to top }
        }
        val best = singleTimeCandidates.maxByOrNull { it.second } ?: run {
            Log.d(TAG, "playback time not found. OCR lines: ${lineEntries.map { it.first }}")
            return null
        }
        return parseToSeconds(best.first)
    }

    // 초 자리는 항상 00~59여야 진짜 재생시간 표기로 본다(정규식이 이미 강제함). 분 자리는
    // "MM:SS"(2칸)면 영화·롱폼 영상의 경과 분까지 고려해 0~180까지 허용하고, "H:MM:SS"(3칸)면
    // 가운뎃자리가 분이므로 0~59로 막는다. OCR이 글자를 숫자로 잘못 읽어 "875:40"처럼
    // 말이 안 되는 값을 만드는 경우를 걸러낸다.
    private fun isPlausibleTime(text: String): Boolean {
        val parts = text.split(":").mapNotNull { it.toIntOrNull() }
        return when (parts.size) {
            2 -> parts[0] in 0..180
            3 -> parts[1] in 0..59
            else -> false
        }
    }

    // "MM:SS"/"H:MM:SS"를 초 단위 정수로 바꾼다.
    private fun parseToSeconds(timeText: String): Int? {
        val nums = timeText.split(":").mapNotNull { it.toIntOrNull() }
        return when (nums.size) {
            3 -> nums[0] * 3600 + nums[1] * 60 + nums[2]
            2 -> nums[0] * 60 + nums[1]
            else -> null
        }
    }

    // 시작 시간 칸(시간/분)에 채운다. 초 단위는 버린다(화면에 초 칸이 없음).
    // 끝 시간도 일단 같은 값으로 채워둔다 — 사용자가 실제 끝 시간을 보고 직접 고치는 게
    // 비어있는 채로 두는 것보다 편해서(끝 시간만 따로 알아낼 방법이 없음).
    private fun applyRecognizedStartTime(timeSeconds: Int) {
        val totalMinutes = timeSeconds / 60
        val hourText = (totalMinutes / 60).toString().padStart(2, '0')
        val minuteText = (totalMinutes % 60).toString().padStart(2, '0')
        tvStartHour.text = hourText
        tvStartMinute.text = minuteText
        tvEndHour.text = hourText
        tvEndMinute.text = minuteText
        setActiveTimeGroup(tvStartHour, tvStartMinute, tvEndHour, tvEndMinute)
    }

    private fun showTimeNotFoundNotice() {
        Toast.makeText(this, "시간을 찾지 못했어요. 직접 입력해 주세요", Toast.LENGTH_SHORT).show()
    }

    private fun launchCamera() {
        if (Intent(MediaStore.ACTION_IMAGE_CAPTURE).resolveActivity(packageManager) == null) {
            Toast.makeText(this, "이 기기에서는 카메라를 사용할 수 없어요.", Toast.LENGTH_SHORT).show()
            return
        }
        val imagesDir = File(cacheDir, "scene_images").apply { mkdirs() }
        val file = File.createTempFile("scene_", ".jpg", imagesDir)
        val uri = FileProvider.getUriForFile(this, "$packageName.fileprovider", file)
        pendingCameraUri = uri
        cameraLauncher.launch(uri)
    }

    private fun launchGallery() {
        galleryLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    private fun saveAndFinish() {
        val sceneName = findViewById<EditText>(R.id.etSceneName).text.toString().trim()
        if (sceneName.isEmpty()) {
            Toast.makeText(this, "장면 이름을 입력해 주세요.", Toast.LENGTH_SHORT).show()
            return
        }
        if (contentId <= 0) {
            Toast.makeText(this, "콘텐츠 정보를 불러오지 못했어요. 다시 시도해주세요.", Toast.LENGTH_SHORT).show()
            return
        }
        val startTotalMinutes = (tvStartHour.text.toString().toIntOrNull() ?: 0) * 60 +
            (tvStartMinute.text.toString().toIntOrNull() ?: 0)
        val endTotalMinutes = (tvEndHour.text.toString().toIntOrNull() ?: 0) * 60 +
            (tvEndMinute.text.toString().toIntOrNull() ?: 0)
        if (endTotalMinutes < startTotalMinutes) {
            Toast.makeText(this, "종료 시간이 시작 시간보다 빠를 수 없어요.", Toast.LENGTH_SHORT).show()
            return
        }
        val comment = findViewById<EditText>(R.id.etComment).text.toString().trim()
        val episode = if (intent.getStringExtra("contentType") == "drama") "${selectedEpisode}화" else ""

        val updatedRecord = RecordRepository.HighlightRecord(
            contentTitle = contentTitle,
            sceneName = sceneName,
            timeRange = "${tvStartHour.text}:${tvStartMinute.text} ~ ${tvEndHour.text}:${tvEndMinute.text}",
            comment = comment,
            episode = episode,
            savedAt = if (isEditMode) originalSavedAt else RecordRepository.today(),
            photoUri = scenePhotoUri?.toString() ?: ""
        )

        lifecycleScope.launch {
            val ok = if (isEditMode) {
                RecordRepository.updateHighlight(editRecordId, updatedRecord)
            } else {
                RecordRepository.saveHighlight(contentId, updatedRecord)
            }
            if (ok) {
                Toast.makeText(
                    this@HighlightRecordActivity,
                    if (isEditMode) "수정됐어요!" else "명장면이 저장됐어요!",
                    Toast.LENGTH_SHORT
                ).show()
                finish()
            } else {
                Toast.makeText(this@HighlightRecordActivity, "저장에 실패했어요. 다시 시도해주세요.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // 피그마 node 2502:5823: 시간/분을 각각 스크롤 휠로 고르는 바텀시트. 시작/끝 묶음을 한 번에 연다.
    // Dialog(별도 window)가 아니라 rootLayout에 직접 붙이는 오버레이로 구현한다 — BlurView는
    // 같은 window 안의 뷰만 블러할 수 있어서, 화면 배경(그라디언트)을 실제로 흐리게 보여주려면
    // Dialog의 윈도우 레벨 블러(API 31+에서만 동작, 기기/에뮬레이터 지원이 들쭉날쭉함) 대신
    // NavBarHelper와 같은 방식으로 rootLayout 자체를 블러해야 한다.
    private fun showWheelTimeDialog(hourView: TextView, minuteView: TextView) {
        val root = findViewById<ConstraintLayout>(R.id.rootLayout)
        val overlay = layoutInflater.inflate(R.layout.dialog_time_wheel_picker, root, false)
        root.addView(
            overlay,
            ConstraintLayout.LayoutParams(ConstraintLayout.LayoutParams.MATCH_PARENT, ConstraintLayout.LayoutParams.MATCH_PARENT)
        )

        overlay.findViewById<BlurView>(R.id.wheelSheetBlur).apply {
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    // 아래쪽 모서리는 뷰 바깥으로 밀어내 둥근 모서리가 위쪽에만 보이게 한다.
                    val radius = dp(24)
                    outline.setRoundRect(0, 0, view.width, view.height + radius, radius.toFloat())
                }
            }
            clipToOutline = true
            val algorithm: BlurAlgorithm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                RenderEffectBlur()
            } else {
                @Suppress("DEPRECATION")
                RenderScriptBlur(this@HighlightRecordActivity)
            }
            setupWith(root, algorithm)
                .setBlurRadius(16f)
                .setBlurAutoUpdate(true)
                .setOverlayColor(Color.parseColor("#809F9FA1"))
        }

        val pickerHour = overlay.findViewById<WheelNumberPicker>(R.id.pickerHour).apply {
            setRange(0..23, hourView.text.toString().toIntOrNull()?.coerceIn(0, 23) ?: 0)
        }
        val pickerMinute = overlay.findViewById<WheelNumberPicker>(R.id.pickerMinute).apply {
            setRange(0..59, minuteView.text.toString().toIntOrNull()?.coerceIn(0, 59) ?: 0)
        }

        fun dismiss() = root.removeView(overlay)

        overlay.setOnClickListener { dismiss() }
        overlay.findViewById<View>(R.id.btnWheelConfirm).setOnClickListener {
            hourView.text = pickerHour.getValue().toString().padStart(2, '0')
            minuteView.text = pickerMinute.getValue().toString().padStart(2, '0')
            setActiveTimeGroup(hourView, minuteView)
            dismiss()
        }
    }

    // "H:MM" (또는 과거 형식 호환을 위해 그 이상 구간도) 에서 앞 두 값을 (시간 칸, 분 칸) 텍스트 쌍으로 변환.
    private fun parseTimeToFields(time: String): Pair<String, String>? {
        val nums = time.split(":").mapNotNull { it.toIntOrNull() }
        if (nums.size < 2) return null
        return Pair(nums[0].toString(), nums[1].toString().padStart(2, '0'))
    }

    private fun setActiveTimeGroup(vararg views: TextView) {
        listOf(tvStartHour, tvStartMinute, tvEndHour, tvEndMinute).forEach {
            it.setTextColor(Color.parseColor("#E7E7E7"))
            it.paintFlags = it.paintFlags and Paint.UNDERLINE_TEXT_FLAG.inv()
        }
        views.forEach {
            it.setTextColor(Color.parseColor("#DAFF9E"))
            it.paintFlags = it.paintFlags or Paint.UNDERLINE_TEXT_FLAG
        }
    }

    // 드라마일 때만 호출. 서버가 12시간 캐시하므로 화면 진입 때마다 불러도 부담이 작다.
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
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            // 액티비티 창과 같은 엣지투엣지 좌표계로 맞춘다 — 안 맞추면 다이얼로그 쪽만 상태바
            // 높이만큼 안으로 들어와서, 칩 바로 아래 계산한 좌표가 아래로 밀려 보인다.
            WindowCompat.setDecorFitsSystemWindows(this, false)
        }
        dialog.findViewById<View>(R.id.popupRoot).setOnClickListener { dialog.dismiss() }

        val rootLayout = findViewById<View>(R.id.rootLayout)
        val anchorLoc = IntArray(2)
        anchor.getLocationInWindow(anchorLoc)
        val rootLoc = IntArray(2)
        rootLayout.getLocationInWindow(rootLoc)
        // 피그마 node 2064:9693 기준 칩과 살짝 간격을 두고 아래로 내려서 띄운다.
        val anchorTop = anchorLoc[1] - rootLoc[1] + anchor.height + dp(8)
        // 칩 바로 아래, 칩 중심에 맞춰서 뜨도록 — 화면 가장자리에 걸리면 안으로 당긴다.
        val cardWidth = dp(104)
        val anchorLeft = (anchorLoc[0] - rootLoc[0] + anchor.width / 2 - cardWidth / 2)
            .coerceIn(dp(8), (rootLayout.width - cardWidth - dp(8)).coerceAtLeast(dp(8)))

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
                    dialog.dismiss()
                }
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, rowHeight))
        }

        val card = dialog.findViewById<View>(R.id.episodeCard)
        card.layoutParams = (card.layoutParams as FrameLayout.LayoutParams).apply {
            topMargin = anchorTop
            leftMargin = anchorLeft
            height = rowHeight * minOf(lastEpisode, 5)
        }

        dialog.show()
    }

    private fun showDeleteDialog() {
        DeleteRecordDialog.show(this) { dismiss ->
            lifecycleScope.launch {
                val ok = RecordRepository.deleteHighlight(editRecordId)
                dismiss()
                if (ok) {
                    finish()
                } else {
                    Toast.makeText(this@HighlightRecordActivity, "삭제에 실패했어요. 다시 시도해주세요.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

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
            launchCamera()
        }
        dialog.findViewById<View>(R.id.btnGallery).setOnClickListener {
            dialog.dismiss()
            launchGallery()
        }
        dialog.findViewById<View>(R.id.btnCancelPhoto).setOnClickListener { dialog.dismiss() }
        dialog.show()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
