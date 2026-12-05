package dev.hearth.launcher

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build

/**
 * Reads every app that has a launcher entry, excluding this launcher itself.
 */
object AppLoader {

    fun load(context: Context): List<AppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)

        val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0L))
        } else {
            @Suppress("DEPRECATION")
            pm.queryIntentActivities(intent, 0)
        }

        val seen = HashSet<String>()
        val apps = ArrayList<AppInfo>(resolved.size)

        for (info in resolved) {
            val activityInfo = info.activityInfo ?: continue
            val pkg = activityInfo.packageName ?: continue
            if (pkg == context.packageName) continue
            if (!seen.add(pkg)) continue

            val rawLabel = try {
                info.loadLabel(pm)?.toString()?.trim()
            } catch (_: Exception) {
                null
            }
            val label = if (rawLabel.isNullOrEmpty()) {
                pkg.substringAfterLast('.')
            } else {
                rawLabel
            }

            val icon = try {
                info.loadIcon(pm) ?: pm.defaultActivityIcon
            } catch (_: Exception) {
                pm.defaultActivityIcon
            }

            val launchIntent = try {
                pm.getLaunchIntentForPackage(pkg)
            } catch (_: Exception) {
                null
            }

            apps.add(AppInfo(label, pkg, icon, launchIntent))
        }

        apps.sortWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.label })
        return apps
    }
}
