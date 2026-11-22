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

// 닉네임 글자 수. 서버와 동일한 기준(앞뒤 공백 제외, 코드포인트 단위)으로 세야 한다 — String.length는
// UTF-16 코드 단위라 서로게이트 페어로 인코딩되는 이모지를 2글자로 센다.
fun String.nicknameLength(): Int {
    val t = trim()
    return t.codePointCount(0, t.length)
}
