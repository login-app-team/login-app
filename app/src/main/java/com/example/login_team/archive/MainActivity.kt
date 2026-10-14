package com.example.login_team.archive

import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.Window
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.example.login_team.common.ArchiveItem
import com.example.login_team.common.ArchiveStatus
import com.example.login_team.common.ContentType
import com.example.login_team.common.RecordRepository
import com.example.login_team.network.RecordedContentDto
import com.example.login_team.R
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {
    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0
    private var selectedType = ContentType.TV
    private var selectedStatus = ArchiveStatus.COMPLETED

    private val archiveItems: MutableList<ArchiveItem> = mutableListOf()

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
        lifecycleScope.launch {
            val recorded = try {
                RecordRepository.getRecordedContents()
            } catch (e: Exception) {
                Log.e("ArchiveMainActivity", "getRecordedContents error: ${e.message}", e)
                emptyList()
            }
            archiveItems.clear()
            archiveItems.addAll(recorded.map { it.toArchiveItem() })
            renderArchive()
        }
    }

    // 서버에 watch_status(보는 중/다 봄) 조회 API가 없어서(PUT만 존재) "기록 중"과 "기록 완료"를
    // 구분할 방법이 없다. 그래서 기록이 하나라도 있는 콘텐츠는 전부 "기록 완료"로 취급한다.
    private fun RecordedContentDto.toArchiveItem(): ArchiveItem = ArchiveItem(
        id = contentId.toString(),
        type = if (contentType == "MOVIE") ContentType.MOVIE else ContentType.TV,
        title = title,
        status = ArchiveStatus.COMPLETED,
        updatedAt = RecordRepository.formatSavedAt(latestRecordAt),
        posterRes = 0,
        year = releaseYear?.toString() ?: "",
        contentId = contentId,
        posterUrl = posterUrl
    )

    private fun renderArchive() {
        if (!::root.isInitialized) return
        root.removeAllViews()
        val view = if (selectedStatus == ArchiveStatus.COMPLETED) {
            ArchiveCompletedView(this, selectedType, archiveItems, statusBarInset, navigationBarInset, ::setType, ::setStatus)
        } else {
            ArchiveWatchingView(this, selectedType, archiveItems, statusBarInset, navigationBarInset, ::setType, ::setStatus, ::completeItem)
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

    private fun completeItem(id: String) {
        val idx = archiveItems.indexOfFirst { it.id == id }
        if (idx >= 0) {
            archiveItems[idx] = archiveItems[idx].copy(status = ArchiveStatus.COMPLETED)
        }
        selectedStatus = ArchiveStatus.COMPLETED
        renderArchive()
    }

    private fun systemBarDimension(name: String): Int {
        val id = resources.getIdentifier(name, "dimen", "android")
        return if (id > 0) resources.getDimensionPixelSize(id) else 0
    }
}
