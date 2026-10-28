package com.example.login_team.common

import android.app.Activity
import android.content.Context
import android.graphics.Rect
import android.view.MotionEvent
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.EditText

object KeyboardUtils {

    // view의 windowToken으로 숨긴다 — activity.currentFocus를 호출 시점에 다시 읽으면, 포커스를
    // 이미 뺀 뒤라 null이 되어(루트 뷰가 focusableInTouchMode가 아니면 아무도 포커스를 안 가져감)
    // hideSoftInputFromWindow 자체가 조용히 스킵되는 버그가 있었다. 포커스를 빼기 전에 들고 있던
    // 뷰를 그대로 넘겨 받아야 한다.
    fun hide(activity: Activity, view: View?) {
        view ?: return
        val imm = activity.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        imm.hideSoftInputFromWindow(view.windowToken, 0)
    }

    // 액티비티의 dispatchTouchEvent에서 ACTION_DOWN마다 호출한다. 포커스가 EditText에 있는데
    // 그 바깥을 눌렀으면 키보드를 내리고 포커스를 뺀다. 화면이 ScrollView·동적 addView 등으로
    // 바뀌어도(최초 호출 시점의 뷰 트리를 저장해두는 방식이 아니라 매 터치마다 현재 포커스 뷰의
    // 실제 위치를 확인하는 방식이라) 항상 정확하게 동작한다.
    fun dismissIfTouchedOutside(activity: Activity, ev: MotionEvent) {
        if (ev.action != MotionEvent.ACTION_DOWN) return
        val focused = activity.currentFocus
        if (focused is EditText) {
            val rect = Rect()
            focused.getGlobalVisibleRect(rect)
            if (!rect.contains(ev.rawX.toInt(), ev.rawY.toInt())) {
                hide(activity, focused)
                focused.clearFocus()
            }
        }
    }
}
