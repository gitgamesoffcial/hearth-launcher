package dev.hearth.launcher

import android.content.Intent
import android.graphics.drawable.Drawable

/**
 * One launchable app shown on the home screen.
 */
data class AppInfo(
    val label: String,
    val packageName: String,
    val icon: Drawable,
    val launchIntent: Intent?
)
