package com.example.login_team.archive

import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.MotionEvent
import android.view.Window
import android.widget.FrameLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.example.login_team.common.ArchiveItem
import com.example.login_team.common.ArchiveStatus
import com.example.login_team.common.ContentType
import com.example.login_team.common.KeyboardUtils
import com.example.login_team.common.RecordRepository
import com.example.login_team.network.RecordedContentDto
import com.example.login_team.R
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    // 화면 아무 데나(EditText 바깥) 누르면 키보드가 내려가게.
    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        KeyboardUtils.dismissIfTouchedOutside(this, ev)
        return super.dispatchTouchEvent(ev)
    }
    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0
    private var selectedType = ContentType.TV
    private var selectedStatus = ArchiveStatus.COMPLETED

    private val archiveItems: MutableList<ArchiveItem> = mutableListOf()
    // 첫 로딩 전엔 목록이 비어있어서 "기록이 없어요" 빈 화면이 잠깐 잘못 보였다(서버 데이터가
    // 도착하기 전 깜빡임). 로딩이 끝나기 전까진 빈 상태 화면 자체를 보여주지 않는다.
    private var hasLoadedOnce = false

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
                renderArchive()
            }
            insets
        }
        renderArchive()
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch { reloadArchive() }
    }

    private suspend fun reloadArchive() {
        val recorded = try {
            RecordRepository.getRecordedContents()
        } catch (e: Exception) {
            Log.e("ArchiveMainActivity", "getRecordedContents error: ${e.message}", e)
            emptyList()
        }
        archiveItems.clear()
        archiveItems.addAll(recorded.map { it.toArchiveItem() })
        hasLoadedOnce = true
        renderArchive()
    }

    // 스와이프 → 체크 버튼: 총평 없이 바로 "기록 완료"로 옮긴다(FRONT_ARCHIVE_COMPLETE.md).
    // 화면에서만 상태를 바꾸지 않고, 서버 응답을 받은 뒤 목록을 다시 불러와 반영한다.
    private fun completeArchive(item: ArchiveItem, onResult: (success: Boolean) -> Unit) {
        lifecycleScope.launch {
            when (val result = RecordRepository.completeArchive(item.contentId)) {
                is RecordRepository.ArchiveStatusResult.Success -> {
                    onResult(true)
                    reloadArchive()
                }
                is RecordRepository.ArchiveStatusResult.ApiError -> {
                    onResult(false)
                    showArchiveCompleteError(result)
                }
                is RecordRepository.ArchiveStatusResult.NetworkError -> {
                    onResult(false)
                    Toast.makeText(this@MainActivity, "네트워크 연결을 확인해 주세요", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun showArchiveCompleteError(error: RecordRepository.ArchiveStatusResult.ApiError) {
        val message = when (error.code) {
            "NOT_FOUND" -> "작품 정보를 찾을 수 없어요"
            "ARCHIVE_RECORD_REQUIRED" -> "기록이 있는 작품만 완료할 수 있어요"
            "OVERALL_REVIEW_EXISTS" -> "총평이 있는 작품은 기록 완료로 유지돼요. 총평을 지우면 기록 중으로 바뀌어요"
            "DATABASE_ERROR" -> "잠시 후 다시 시도해 주세요"
            else -> error.message ?: "잠시 후 다시 시도해 주세요"
        }
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
        // 404/409는 서버 상태가 화면과 달라졌을 수 있으니 목록을 다시 불러온다.
        if (error.code == "NOT_FOUND" || error.code == "ARCHIVE_RECORD_REQUIRED" || error.code == "OVERALL_REVIEW_EXISTS") {
            lifecycleScope.launch { reloadArchive() }
        }
    }

    // "기록 중"/"기록 완료" 구분은 서버가 내려주는 archiveStatus를 그대로 쓴다
    // (총평이 있으면 COMPLETED, 명장면/회차만 있으면 IN_PROGRESS — 서버 정책).
    private fun RecordedContentDto.toArchiveItem(): ArchiveItem = ArchiveItem(
        id = contentId.toString(),
        type = if (contentType == "MOVIE") ContentType.MOVIE else ContentType.TV,
        title = title,
        status = if (archiveStatus == "IN_PROGRESS") ArchiveStatus.WATCHING else ArchiveStatus.COMPLETED,
        updatedAt = RecordRepository.formatSavedAt(latestRecordAt),
        posterRes = 0,
        year = releaseYear?.toString() ?: "",
        genre = genre ?: genres?.split(",")?.firstOrNull()?.trim() ?: "",
        synopsis = overview ?: "",
        contentId = contentId,
        posterUrl = posterUrl
    )

    private fun renderArchive() {
        if (!::root.isInitialized) return
        root.removeAllViews()
        val view = if (selectedStatus == ArchiveStatus.COMPLETED) {
            ArchiveCompletedView(this, selectedType, archiveItems, statusBarInset, navigationBarInset, hasLoadedOnce, ::setType, ::setStatus)
        } else {
            ArchiveWatchingView(this, selectedType, archiveItems, statusBarInset, navigationBarInset, hasLoadedOnce, ::setType, ::setStatus, ::completeArchive)
        }
        root.addView(view, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
    }

    private fun setType(type: ContentType) {
        selectedType = type
        renderArchive()
    }

    private fun setStatus(status: ArchiveStatus) {
        selectedStatus = status
        renderArchive()
    }

    private fun systemBarDimension(name: String): Int {
        val id = resources.getIdentifier(name, "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else 0
    }
}
