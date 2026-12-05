package dev.hearth.launcher

import android.content.Context

/**
 * Remembers the apps launched most recently, newest first.
 */
class LauncherPrefs(context: Context) {

    private val prefs = context.getSharedPreferences(FILE, Context.MODE_PRIVATE)

    fun recentPackages(): List<String> =
        prefs.getString(KEY_RECENT, "")
            ?.split('\n')
            ?.map { it.trim() }
            ?.filter { it.isNotEmpty() }
            ?: emptyList()

    fun recordLaunch(packageName: String) {
        val current = recentPackages().toMutableList()
        current.remove(packageName)
        current.add(0, packageName)
        while (current.size > MAX_RECENT) {
            current.removeAt(current.size - 1)
        }
        prefs.edit().putString(KEY_RECENT, current.joinToString("\n")).apply()
    }

    private companion object {
        const val FILE = "hearth_launcher"
        const val KEY_RECENT = "recent_packages"
        const val MAX_RECENT = 8
    }
}
