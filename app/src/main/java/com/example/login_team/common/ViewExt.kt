package com.example.login_team.common

import android.graphics.Rect
import android.view.TouchDelegate
import android.view.View
import androidx.core.view.doOnAttach

// 24dp 아이콘처럼 시각적으로 작은 버튼은 터치 목표가 Android 권장 최소(48dp)보다 작아 첫 탭이
// 씹히기 쉽다(특히 뒤로가기 버튼). 레이아웃/아이콘 크기는 그대로 두고 실제 탭 가능 영역만
// 부모 뷰 기준으로 넓힌다.
fun View.expandTouchArea(extraDp: Int = 12) {
    doOnAttach {
        val parent = parent as? View ?: return@doOnAttach
        parent.post {
            val extra = (extraDp * resources.displayMetrics.density).toInt()
            val rect = Rect()
            getHitRect(rect)
            rect.inset(-extra, -extra)
            parent.touchDelegate = TouchDelegate(rect, this)
        }
    }
}
