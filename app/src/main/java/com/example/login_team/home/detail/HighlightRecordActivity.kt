package com.example.login_team.home.detail

import android.app.Dialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Paint
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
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
import androidx.core.view.WindowInsetsCompat
import coil.load
import com.example.login_team.R
import com.example.login_team.common.DeleteRecordDialog
import com.example.login_team.common.EpisodeNumbering
import com.example.login_team.common.GradientBlobView
import com.example.login_team.common.RecordRepository
import com.example.login_team.common.expandTouchArea
import com.example.login_team.network.ApiClient
import com.example.login_team.network.SeasonDto
import java.io.File
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.launch

class HighlightRecordActivity : AppCompatActivity() {

    private var selectedEpisode = 1
    private lateinit var tvEpisode: TextView
    private lateinit var tvStartMin: TextView
    private lateinit var tvStartSec: TextView
    private lateinit var tvEndMin: TextView
    private lateinit var tvEndSec: TextView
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
        tvStartMin = findViewById(R.id.tvStartMin)
        tvStartSec = findViewById(R.id.tvStartSec)
        tvEndMin = findViewById(R.id.tvEndMin)
        tvEndSec = findViewById(R.id.tvEndSec)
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
                onPhotoPicked(Uri.parse(originalPhotoUri))
            }

            findViewById<EditText>(R.id.etSceneName).setText(originalSceneName)
            findViewById<EditText>(R.id.etComment).setText(originalComment)

            // 시간 파싱: "00:00 ~ 00:00"/"00:00 - 00:00"(시작+종료) 또는 "00:00"(시작만, 종료 시간
            // 없이 저장된 기존 명장면) 모두 처리. 60분 넘는 값은 "H:MM:SS"로 저장되므로 함께 처리
            // (분 칸은 합산한 총 분으로 환산해 보여준다). 시작만 있을 때도 시작 칸은 채워야 저장 시
            // 0으로 덮어쓰지 않는다(종료 시간 없는 기록을 열었을 때 생기던 초기화 버그).
            val parts = originalTimeRange.split(Regex(" [~\\-] "))
            parts.getOrNull(0)?.let { parseTimeToFields(it) }?.let { (m, s) -> tvStartMin.text = m; tvStartSec.text = s }
            parts.getOrNull(1)?.let { parseTimeToFields(it) }?.let { (m, s) -> tvEndMin.text = m; tvEndSec.text = s }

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

        tvStartMin.setOnClickListener { showTimeInputDialog(tvStartMin) }
        tvStartSec.setOnClickListener { showTimeInputDialog(tvStartSec) }
        tvEndMin.setOnClickListener { showTimeInputDialog(tvEndMin) }
        tvEndSec.setOnClickListener { showTimeInputDialog(tvEndSec) }

        findViewById<View>(R.id.btnBack).apply { setOnClickListener { finish() }; expandTouchArea() }
        findViewById<View>(R.id.btnCancel).setOnClickListener { finish() }
        findViewById<View>(R.id.btnSave).setOnClickListener { saveAndFinish() }
        findViewById<View>(R.id.photoArea).setOnClickListener { showPhotoSourceDialog() }
        ivScenePhoto.setOnClickListener { showPhotoSourceDialog() }
        findViewById<View>(R.id.episodeChip).setOnClickListener { showEpisodePopup(it) }
    }

    private fun onPhotoPicked(uri: Uri) {
        scenePhotoUri = uri
        ivScenePhoto.visibility = View.VISIBLE
        ivScenePhoto.load(uri) {
            crossfade(true)
            allowHardware(false)
        }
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
        val comment = findViewById<EditText>(R.id.etComment).text.toString().trim()
        val episode = if (intent.getStringExtra("contentType") == "drama") "${selectedEpisode}화" else ""

        val updatedRecord = RecordRepository.HighlightRecord(
            contentTitle = contentTitle,
            sceneName = sceneName,
            timeRange = "${tvStartMin.text}:${tvStartSec.text} ~ ${tvEndMin.text}:${tvEndSec.text}",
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

    private fun showTimeInputDialog(target: TextView) {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_time_input)
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            val lp = attributes
            lp.dimAmount = 0.49f
            attributes = lp
        }

        val isMinuteField = target === tvStartMin || target === tvEndMin
        val maxValue = if (isMinuteField) 999 else 59

        val etTime = dialog.findViewById<EditText>(R.id.etTimeInput).apply {
            setText(target.text)
            filters = arrayOf(android.text.InputFilter.LengthFilter(if (isMinuteField) 3 else 2))
            selectAll()
        }

        dialog.findViewById<View>(R.id.btnCloseTimeDialog).setOnClickListener { dialog.dismiss() }
        dialog.findViewById<View>(R.id.btnTimeCancel).setOnClickListener { dialog.dismiss() }
        dialog.findViewById<View>(R.id.btnTimeConfirm).setOnClickListener {
            val value = etTime.text.toString().toIntOrNull()?.coerceIn(0, maxValue) ?: 0
            target.text = value.toString().padStart(2, '0')
            setActiveTimeField(target)
            dialog.dismiss()
        }

        dialog.show()
    }

    // "MM:SS" 또는 "H:MM:SS"를 (분 칸, 초 칸) 텍스트 쌍으로 변환. 분 칸은 시간을 합산한 총 분이다
    // (예: "1:15:00" → "75", "00"). 타임라인 캡처 자동 입력도 같은 형식("1:02:27")을 기대한다.
    private fun parseTimeToFields(time: String): Pair<String, String>? {
        val nums = time.split(":").mapNotNull { it.toIntOrNull() }
        return when (nums.size) {
            3 -> Pair((nums[0] * 60 + nums[1]).toString(), nums[2].toString().padStart(2, '0'))
            2 -> Pair(nums[0].toString(), nums[1].toString().padStart(2, '0'))
            else -> null
        }
    }

    private fun setActiveTimeField(target: TextView) {
        listOf(tvStartMin, tvStartSec, tvEndMin, tvEndSec).forEach {
            it.setTextColor(Color.parseColor("#E7E7E7"))
            it.paintFlags = it.paintFlags and Paint.UNDERLINE_TEXT_FLAG.inv()
        }
        target.setTextColor(Color.parseColor("#DAFF9E"))
        target.paintFlags = target.paintFlags or Paint.UNDERLINE_TEXT_FLAG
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
        }
        dialog.findViewById<View>(R.id.popupRoot).setOnClickListener { dialog.dismiss() }

        val rootLayout = findViewById<View>(R.id.rootLayout)
        val anchorLoc = IntArray(2)
        anchor.getLocationInWindow(anchorLoc)
        val rootLoc = IntArray(2)
        rootLayout.getLocationInWindow(rootLoc)
        val anchorTop = anchorLoc[1] - rootLoc[1] + anchor.height + dp(4)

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
