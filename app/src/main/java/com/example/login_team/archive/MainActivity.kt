package com.example.login_team.archive

import android.graphics.Color
import android.os.Bundle
import android.view.Window
import android.widget.FrameLayout
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.login_team.common.ArchiveItem
import com.example.login_team.common.ArchiveStatus
import com.example.login_team.common.ContentType
import com.example.login_team.R

class MainActivity : AppCompatActivity() {
    private lateinit var root: FrameLayout
    private var statusBarInset = 0
    private var navigationBarInset = 0
    private var selectedType = ContentType.TV
    private var selectedStatus = ArchiveStatus.COMPLETED

    // TODO: 실제 API 연결 시 이 더미데이터 대신 API 응답으로 archiveItems를 채울 것
    private val dummyArchiveItems: List<ArchiveItem> = listOf(
        ArchiveItem(
            "tv-1",
            ContentType.TV,
            "귀신공유살림",
            ArchiveStatus.COMPLETED,
            "2026-05-01",
            R.drawable.archive_poster_01
        ),
        ArchiveItem(
            "tv-2",
            ContentType.TV,
            "도깨비",
            ArchiveStatus.COMPLETED,
            "2026-04-30",
            R.drawable.archive_poster_02
        ),
        ArchiveItem(
            "tv-3",
            ContentType.TV,
            "사랑의 불시착",
            ArchiveStatus.COMPLETED,
            "2026-04-29",
            R.drawable.archive_poster_03
        ),
        ArchiveItem(
            "tv-4",
            ContentType.TV,
            "그해 우리는",
            ArchiveStatus.COMPLETED,
            "2026-04-28",
            R.drawable.archive_poster_04
        ),
        ArchiveItem(
            "tv-5",
            ContentType.TV,
            "무빙",
            ArchiveStatus.COMPLETED,
            "2026-04-27",
            R.drawable.archive_poster_05
        ),
        ArchiveItem(
            "tv-6",
            ContentType.TV,
            "치즈인더트랩",
            ArchiveStatus.COMPLETED,
            "2026-04-26",
            R.drawable.archive_poster_06
        ),
        ArchiveItem(
            "tv-7",
            ContentType.TV,
            "하이에나",
            ArchiveStatus.COMPLETED,
            "2026-04-25",
            R.drawable.archive_poster_07
        ),
        ArchiveItem(
            "tv-8",
            ContentType.TV,
            "연인",
            ArchiveStatus.COMPLETED,
            "2026-04-24",
            R.drawable.archive_poster_08
        ),
        ArchiveItem(
            "tv-9",
            ContentType.TV,
            "도도솔솔라라솔",
            ArchiveStatus.COMPLETED,
            "2026-04-23",
            R.drawable.archive_poster_09
        ),
        ArchiveItem(
            "tv-10",
            ContentType.TV,
            "사랑의 불시착",
            ArchiveStatus.COMPLETED,
            "2026-04-22",
            R.drawable.archive_poster_10
        ),
        ArchiveItem(
            "tv-11",
            ContentType.TV,
            "이태원 클라쓰",
            ArchiveStatus.COMPLETED,
            "2026-04-21",
            R.drawable.archive_poster_11
        ),
        ArchiveItem(
            "tv-12",
            ContentType.TV,
            "도도솔솔라라솔",
            ArchiveStatus.COMPLETED,
            "2026-04-20",
            R.drawable.archive_poster_12
        ),
        ArchiveItem(
            "tv-13",
            ContentType.TV,
            "웰컴투 삼달리",
            ArchiveStatus.WATCHING,
            "2026-05-06",
            R.drawable.archive_watching_01
        ),
        ArchiveItem(
            "tv-14",
            ContentType.TV,
            "무빙",
            ArchiveStatus.WATCHING,
            "2026-05-05",
            R.drawable.archive_watching_02
        ),
        ArchiveItem(
            "tv-15",
            ContentType.TV,
            "뷰티 인사이드",
            ArchiveStatus.WATCHING,
            "2026-05-04",
            R.drawable.archive_watching_03
        ),
        ArchiveItem(
            "tv-16",
            ContentType.TV,
            "도도솔솔라라솔",
            ArchiveStatus.WATCHING,
            "2026-05-03",
            R.drawable.archive_watching_04
        ),
        ArchiveItem(
            "tv-17",
            ContentType.TV,
            "사랑의 불시착",
            ArchiveStatus.WATCHING,
            "2026-05-02",
            R.drawable.archive_watching_05
        ),
        ArchiveItem(
            "tv-18",
            ContentType.TV,
            "이태원 클라쓰",
            ArchiveStatus.WATCHING,
            "2026-05-01",
            R.drawable.archive_watching_06
        ),
        ArchiveItem(
            "movie-1",
            ContentType.MOVIE,
            "파묘",
            ArchiveStatus.COMPLETED,
            "2026-04-30",
            R.drawable.archive_poster_07
        ),
        ArchiveItem(
            "movie-2",
            ContentType.MOVIE,
            "듄: 파트 2",
            ArchiveStatus.COMPLETED,
            "2026-04-18",
            R.drawable.archive_poster_08
        ),
        ArchiveItem(
            "movie-3",
            ContentType.MOVIE,
            "소울메이트",
            ArchiveStatus.COMPLETED,
            "2026-04-17",
            R.drawable.archive_poster_09
        ),
        ArchiveItem(
            "movie-4",
            ContentType.MOVIE,
            "헤어질 결심",
            ArchiveStatus.COMPLETED,
            "2026-04-16",
            R.drawable.archive_poster_10
        ),
        ArchiveItem(
            "movie-5",
            ContentType.MOVIE,
            "라라랜드",
            ArchiveStatus.COMPLETED,
            "2026-04-15",
            R.drawable.archive_poster_11
        ),
        ArchiveItem(
            "movie-6",
            ContentType.MOVIE,
            "컨택트",
            ArchiveStatus.COMPLETED,
            "2026-04-14",
            R.drawable.archive_poster_12
        ),
        ArchiveItem(
            "movie-7",
            ContentType.MOVIE,
            "소울메이트",
            ArchiveStatus.WATCHING,
            "2026-05-04",
            R.drawable.archive_watching_03
        ),
        ArchiveItem(
            "movie-8",
            ContentType.MOVIE,
            "웰컴투 삼달리",
            ArchiveStatus.WATCHING,
            "2026-05-03",
            R.drawable.archive_watching_01
        ),
        ArchiveItem(
            "movie-9",
            ContentType.MOVIE,
            "무빙",
            ArchiveStatus.WATCHING,
            "2026-05-02",
            R.drawable.archive_watching_02
        )
    )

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
