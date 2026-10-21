package com.example.login_team.common

import android.app.Activity
import android.app.Dialog
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.view.WindowManager
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import com.example.login_team.R

// 기록 삭제 확인 팝업(피그마: "기록을 삭제하시겠어요?"). 명장면 수정/회차·총평 상세 화면이
// 공통으로 쓴다. Dialog로 띄우므로 호출하는 화면의 루트가 ConstraintLayout이든 FrameLayout이든
// 상관없다(HighlightRecordActivity의 다른 팝업들과 같은 방식).
object DeleteRecordDialog {

    // onConfirm은 "기록 삭제" 버튼을 눌렀을 때 호출된다. 실제 삭제 API 호출은 호출 측이
    // 담당하고, 끝나면 받은 dismiss()를 호출해 팝업을 닫는다(성공/실패 모두 호출 측이 결정).
    fun show(activity: Activity, onConfirm: (dismiss: () -> Unit) -> Unit) {
        fun dp(v: Int) = (v * activity.resources.displayMetrics.density).toInt()

        val dialog = Dialog(activity)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
            addFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            val lp = attributes
            lp.dimAmount = 0.49f
            attributes = lp
        }

        lateinit var confirmButton: TextView
        val card = LinearLayout(activity).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#3B3B3E"))
                cornerRadius = dp(12).toFloat()
            }
            setPadding(dp(20), dp(20), dp(20), dp(20))

            addView(ImageView(activity).apply {
                setImageResource(R.drawable.ic_close)
                isClickable = true
                isFocusable = true
                setOnClickListener { dialog.dismiss() }
            }, LinearLayout.LayoutParams(dp(24), dp(24)).apply { gravity = Gravity.END })

            addView(TextView(activity).apply {
                text = "기록을 삭제하시겠어요?"
                setTextColor(Color.parseColor("#FEFEFE"))
                textSize = 18f
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                includeFontPadding = false
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(16)
            })

            addView(TextView(activity).apply {
                text = "삭제한 기록은 복구할 수 없습니다."
                setTextColor(Color.parseColor("#FEFEFE"))
                textSize = 14f
                includeFontPadding = false
                gravity = Gravity.CENTER
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            })

            addView(LinearLayout(activity).apply {
                orientation = LinearLayout.HORIZONTAL

                confirmButton = TextView(activity).apply {
                    text = "기록 삭제"
                    setTextColor(Color.parseColor("#191919"))
                    textSize = 16f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    includeFontPadding = false
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#DAFF9E"))
                        cornerRadius = dp(8).toFloat()
                    }
                    setPadding(dp(10), dp(12), dp(10), dp(12))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener {
                        isEnabled = false
                        onConfirm { dialog.dismiss() }
                    }
                }
                addView(confirmButton, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    rightMargin = dp(4)
                })

                addView(TextView(activity).apply {
                    text = "취소"
                    setTextColor(Color.parseColor("#CFCFD0"))
                    textSize = 16f
                    typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                    includeFontPadding = false
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        setColor(Color.parseColor("#6F6F73"))
                        cornerRadius = dp(8).toFloat()
                    }
                    setPadding(dp(10), dp(12), dp(10), dp(12))
                    isClickable = true
                    isFocusable = true
                    setOnClickListener { dialog.dismiss() }
                }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    leftMargin = dp(4)
                })
            }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(32)
            })
        }

        dialog.setContentView(FrameLayout(activity).apply {
            addView(card, FrameLayout.LayoutParams(dp(328), ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        })
        dialog.show()
    }
}
