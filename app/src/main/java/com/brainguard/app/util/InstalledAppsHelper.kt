package com.brainguard.app.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.brainguard.app.data.AppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object InstalledAppsHelper {
    private const val ICON_CACHE_MAX_BYTES = 5 * 1024 * 1024 // 5 MiB bounded icon cache
    private const val ICON_BITMAP_SIZE_PX = 96

    // Never allow user to accidentally block core launcher/system settings/this app
    private val EXCLUDED_PACKAGES = setOf(
        "com.android.settings",
        "com.android.systemui",
        "com.android.phone",
        "com.google.android.dialer"
    )

    private val iconCache = object : LruCache<String, ImageBitmap>(ICON_CACHE_MAX_BYTES) {
        override fun sizeOf(key: String, value: ImageBitmap): Int =
            (value.width * value.height * 4).coerceAtLeast(1)
    }

    suspend fun getLaunchableApps(context: Context): List<AppInfo> = withContext(Dispatchers.IO) {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        val homePkg = pm.resolveActivity(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),
            PackageManager.MATCH_DEFAULT_ONLY
        )?.activityInfo?.packageName

        resolved
            .mapNotNull { ri ->
                val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName || pkg == homePkg || pkg in EXCLUDED_PACKAGES) {
                    return@mapNotNull null
                }
                val label = ri.loadLabel(pm)?.toString()?.trim().takeUnless { it.isNullOrEmpty() } ?: pkg
                AppInfo(packageName = pkg, label = label)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
    }

    fun getAppIcon(context: Context, packageName: String): Drawable? =
        runCatching { context.packageManager.getApplicationIcon(packageName) }.getOrNull()

    fun getCachedAppIcon(packageName: String): ImageBitmap? =
        iconCache.get(packageName)

    suspend fun loadAppIconBitmap(context: Context, packageName: String): ImageBitmap? {
        iconCache.get(packageName)?.let { return it }
        val appContext = context.applicationContext
        return withContext(Dispatchers.IO) {
            iconCache.get(packageName)?.let { return@withContext it }
            val drawable = getAppIcon(appContext, packageName) ?: return@withContext null
            val imageBitmap = runCatching {
                drawable.toSafeBitmap(ICON_BITMAP_SIZE_PX).asImageBitmap()
            }.getOrNull() ?: return@withContext null
            iconCache.put(packageName, imageBitmap)
            imageBitmap
        }
    }

    private fun Drawable.toSafeBitmap(size: Int): Bitmap {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        setBounds(0, 0, size, size)
        draw(canvas)
        return bmp
    }
}
