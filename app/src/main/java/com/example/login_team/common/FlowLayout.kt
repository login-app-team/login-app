package com.example.login_team.common

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.view.ViewGroup

// 장르/분위기 선택 칩처럼 "다 안 들어가면 다음 줄로" 흘러가는 배치(Figma의 flex-wrap)를 위한
// 최소 구현. 실제 측정된 child 너비로 줄바꿈을 판단한다.
//
// onMeasure와 onLayout은 반드시 같은 기준으로 줄을 나눠야 한다(안 그러면 측정된 전체 높이와
// 실제 배치가 어긋나 칩이 잘리거나 겹쳐 보인다). 그래서 두 메서드 모두 같은 헬퍼로 "이 칩 앞에서
// 줄바꿈해야 하는가"를 판단한다.
class FlowLayout @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : ViewGroup(context, attrs) {

    var horizontalGap: Int = 0
    var verticalGap: Int = 0

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val availableWidth = MeasureSpec.getSize(widthMeasureSpec) - paddingLeft - paddingRight
        var x = 0
        var rowHeight = 0
        var totalHeight = 0
        var first = true

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == View.GONE) continue
            measureChild(child, widthMeasureSpec, heightMeasureSpec)
            val childWidth = child.measuredWidth
            val childHeight = child.measuredHeight
            val gap = if (first) 0 else horizontalGap

            if (!first && x + gap + childWidth > availableWidth) {
                totalHeight += rowHeight + verticalGap
                x = childWidth
                rowHeight = childHeight
            } else {
                x += gap + childWidth
                rowHeight = maxOf(rowHeight, childHeight)
            }
            first = false
        }
        totalHeight += rowHeight + paddingTop + paddingBottom

        setMeasuredDimension(
            MeasureSpec.getSize(widthMeasureSpec),
            resolveSize(totalHeight, heightMeasureSpec)
        )
    }

    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) {
        val availableWidth = (r - l) - paddingLeft - paddingRight
        var x = 0
        var y = paddingTop
        var rowHeight = 0
        var first = true

        for (i in 0 until childCount) {
            val child = getChildAt(i)
            if (child.visibility == View.GONE) continue
            val childWidth = child.measuredWidth
            val childHeight = child.measuredHeight
            val gap = if (first) 0 else horizontalGap

            if (!first && x + gap + childWidth > availableWidth) {
                y += rowHeight + verticalGap
                x = 0
                rowHeight = 0
            } else {
                x += gap
            }
            val left = paddingLeft + x
            child.layout(left, y, left + childWidth, y + childHeight)
            x += childWidth
            rowHeight = maxOf(rowHeight, childHeight)
            first = false
        }
    }
}
