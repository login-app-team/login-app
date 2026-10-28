package com.example.login_team.common

import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.util.AttributeSet
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.LinearSnapHelper
import androidx.recyclerview.widget.RecyclerView
import kotlin.math.abs
import kotlin.math.roundToInt

// 피그마 ".atm_wheelPicker"(node 2517:7421) 느낌의 숫자 스크롤 휠: 가운데 값은 크고 밝은 포인트
// 컬러로, 멀어질수록 작고 흐려진다. RecyclerView + LinearSnapHelper로 가운데 스냅을 구현한다.
class WheelNumberPicker @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : FrameLayout(context, attrs) {

    private val visibleCount = 5
    private val itemHeightPx = (44 * resources.displayMetrics.density).toInt()
    private val recyclerView = RecyclerView(context)
    private val values = mutableListOf<Int>()
    private val layoutManager = LinearLayoutManager(context)

    private val adapter = object : RecyclerView.Adapter<Holder>() {
        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): Holder {
            val textView = TextView(context).apply {
                layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, itemHeightPx)
                gravity = Gravity.CENTER
                typeface = Typeface.create("sans-serif-light", Typeface.NORMAL)
            }
            return Holder(textView)
        }

        override fun getItemCount() = values.size

        override fun onBindViewHolder(holder: Holder, position: Int) {
            holder.textView.text = values[position].toString().padStart(2, '0')
        }
    }

    private class Holder(val textView: TextView) : RecyclerView.ViewHolder(textView)

    init {
        recyclerView.layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, itemHeightPx * visibleCount)
        recyclerView.layoutManager = layoutManager
        recyclerView.adapter = adapter
        recyclerView.clipToPadding = false
        recyclerView.overScrollMode = View.OVER_SCROLL_NEVER
        recyclerView.setPadding(0, itemHeightPx * (visibleCount / 2), 0, itemHeightPx * (visibleCount / 2))
        LinearSnapHelper().attachToRecyclerView(recyclerView)
        addView(recyclerView)

        recyclerView.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) = updateChildStyles()
        })
    }

    fun setRange(range: IntRange, initial: Int) {
        values.clear()
        values.addAll(range)
        adapter.notifyDataSetChanged()
        val index = (initial - range.first).coerceIn(0, values.size - 1)
        post {
            layoutManager.scrollToPositionWithOffset(index, 0)
            recyclerView.post { updateChildStyles() }
        }
    }

    fun getValue(): Int = values.getOrElse(centerIndex()) { values.firstOrNull() ?: 0 }

    private fun centerIndex(): Int {
        if (recyclerView.childCount == 0) return 0
        val centerY = recyclerView.height / 2f
        var closest = 0
        var minDistance = Float.MAX_VALUE
        for (i in 0 until recyclerView.childCount) {
            val child = recyclerView.getChildAt(i)
            val childCenterY = (child.top + child.bottom) / 2f
            val distance = abs(centerY - childCenterY)
            if (distance < minDistance) {
                minDistance = distance
                closest = recyclerView.getChildAdapterPosition(child)
            }
        }
        return closest
    }

    // 중앙에서 멀어질수록(0~4칸) 글자가 작고 흐려지는 휠 느낌을 준다.
    private fun updateChildStyles() {
        val centerY = recyclerView.height / 2f
        for (i in 0 until recyclerView.childCount) {
            val child = recyclerView.getChildAt(i) as? TextView ?: continue
            val childCenterY = (child.top + child.bottom) / 2f
            val tier = (abs(centerY - childCenterY) / itemHeightPx).roundToInt().coerceIn(0, 4)
            val (size, alpha, color) = STYLE_TIERS[tier]
            child.textSize = size
            child.alpha = alpha
            child.setTextColor(color)
        }
    }

    companion object {
        // (textSize sp, alpha, color): 중앙(0) → 바깥(4)으로 갈수록 작고 흐려진다.
        private val STYLE_TIERS = arrayOf(
            Triple(32f, 1.0f, Color.parseColor("#DAFF9E")),
            Triple(24f, 0.45f, Color.WHITE),
            Triple(19f, 0.32f, Color.WHITE),
            Triple(15f, 0.2f, Color.WHITE),
            Triple(12f, 0.12f, Color.WHITE)
        )
    }
}
