package com.music.bitchord

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView

class FarewellActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val prefs = getSharedPreferences("musik_farewell", Context.MODE_PRIVATE)
        if (prefs.getBoolean("seen_v113_farewell", false)) {
            finish()
            return
        }

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.BLACK)
            isClickable = true
        }

        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            val pad = dp(32)
            setPadding(pad, 0, pad, 0)
        }

        val goodbye = TextView(this).apply {
            text = "Goodbye."
            setTextColor(Color.argb(235, 255, 255, 255))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            gravity = Gravity.CENTER
        }

        val line2 = TextView(this).apply {
            text = "It was nice knowing you all, but it's my time out."
            setTextColor(Color.argb(184, 255, 255, 255))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            gravity = Gravity.CENTER
            visibility = View.INVISIBLE
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.topMargin = dp(14)
            layoutParams = lp
        }

        val share = Button(this).apply {
            text = "Share Wrapped"
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAllCaps = false
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(999).toFloat()
                setColor(Color.parseColor("#FA243C"))
            }
            val hp = dp(22)
            val vp = dp(10)
            setPadding(hp, vp, hp, vp)
            visibility = View.INVISIBLE
            val lp = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            lp.topMargin = dp(28)
            layoutParams = lp
            setOnClickListener {
                prefs.edit().putBoolean("seen_v113_farewell", true).apply()
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, "My Musik Wrapped")
                }
                startActivity(Intent.createChooser(shareIntent, "Share Wrapped"))
                finish()
            }
        }

        column.addView(goodbye)
        column.addView(line2)
        column.addView(share)

        val params = FrameLayout.LayoutParams(
            FrameLayout.LayoutParams.MATCH_PARENT,
            FrameLayout.LayoutParams.WRAP_CONTENT
        ).apply { gravity = Gravity.CENTER }
        root.addView(column, params)
        setContentView(root)

        val handler = Handler(Looper.getMainLooper())
        handler.postDelayed({ line2.visibility = View.VISIBLE }, 1400)
        handler.postDelayed({ share.visibility = View.VISIBLE }, 2600)
    }

    @Deprecated("Back closes farewell")
    override fun onBackPressed() {
        getSharedPreferences("musik_farewell", Context.MODE_PRIVATE)
            .edit().putBoolean("seen_v113_farewell", true).apply()
        super.onBackPressed()
    }

    private fun dp(value: Int): Int =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()
}
