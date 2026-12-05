package dev.hearth.launcher

import android.content.Context
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * A focusable app tile: icon, label, and a visible focus state (scale + accent ring
 * from tile_bg.xml). D-pad focus is wired explicitly by MainActivity.
 */
class AppTileView(
    context: Context,
    val app: AppInfo,
    onOpen: (AppInfo) -> Unit,
    onInfo: (AppInfo) -> Unit
) : LinearLayout(context) {

    init {
        id = View.generateViewId()
        orientation = VERTICAL
        gravity = Gravity.CENTER
        isFocusable = true
        isFocusableInTouchMode = true
        isClickable = true
        setBackgroundResource(R.drawable.tile_bg)
        setPadding(dp(10), dp(10), dp(10), dp(8))

        val icon = ImageView(context).apply {
            layoutParams = LayoutParams(dp(64), dp(64))
            scaleType = ImageView.ScaleType.FIT_CENTER
            setImageDrawable(app.icon)
            contentDescription = app.label
        }

        val label = TextView(context).apply {
            layoutParams = LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
            }
            text = app.label
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            @Suppress("DEPRECATION")
            setTextColor(resources.getColor(R.color.text_primary))
            gravity = Gravity.CENTER
            maxLines = 2
            ellipsize = android.text.TextUtils.TruncateAt.END
        }

        addView(icon)
        addView(label)

        setOnClickListener { onOpen(app) }
        setOnLongClickListener {
            onInfo(app)
            true
        }

        setOnFocusChangeListener { view, hasFocus ->
            view.animate().cancel()
            view.animate()
                .scaleX(if (hasFocus) 1.06f else 1f)
                .scaleY(if (hasFocus) 1.06f else 1f)
                .setDuration(140L)
                .start()
            view.elevation = if (hasFocus) dp(10).toFloat() else 0f
        }
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()
}
