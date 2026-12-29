package com.notifybridge.app.util

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.Locale

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
)

object InstalledAppsHelper {

    // Cache downscaled app icons so LazyColumn scrolling stays smooth without holding full bitmaps.
    private val iconCache = object : LruCache<String, ImageBitmap>(200) {}

    fun getCachedIcon(packageName: String): ImageBitmap? = iconCache.get(packageName)

    suspend fun loadAppIcon(
        context: Context,
        packageName: String,
        sizePx: Int = 112,
    ): ImageBitmap? {
        iconCache.get(packageName)?.let { return it }
        return withContext(Dispatchers.IO) {
            iconCache.get(packageName)?.let { return@withContext it }
            val pm = context.applicationContext.packageManager
            val drawable = try {
                pm.getApplicationIcon(packageName)
            } catch (_: PackageManager.NameNotFoundException) {
                null
            } catch (_: Exception) {
                null
            } ?: return@withContext null

            val imageBitmap = runCatching {
                drawableToBitmap(drawable.mutate(), sizePx.coerceIn(48, 192)).asImageBitmap()
            }.getOrNull() ?: return@withContext null

            iconCache.put(packageName, imageBitmap)
            imageBitmap
        }
    }

    private fun drawableToBitmap(drawable: Drawable, sizePx: Int): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null && !drawable.bitmap.isRecycled) {
            val src = drawable.bitmap
            if (src.width == sizePx && src.height == sizePx) {
                return src
            }
            return Bitmap.createScaledBitmap(src, sizePx, sizePx, true)
        }
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    suspend fun loadInstalledApps(context: Context): List<InstalledAppInfo> =
        withContext(Dispatchers.IO) {
            val pm = context.applicationContext.packageManager
            val queryIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
            val resolveInfos = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(
                        queryIntent,
                        PackageManager.ResolveInfoFlags.of(0L),
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(queryIntent, 0)
                }
            } catch (_: Exception) {
                emptyList()
            }

            val collator = Collator.getInstance(Locale.CHINA)
            val appComparator = Comparator<InstalledAppInfo> { a, b ->
                val nameCmp = collator.compare(a.appName, b.appName)
                if (nameCmp != 0) nameCmp else a.packageName.compareTo(b.packageName)
            }

            resolveInfos
                .mapNotNull { info ->
                    val pkg = info.activityInfo?.packageName?.takeIf { it.isNotBlank() }
                        ?: return@mapNotNull null
                    val label = try {
                        info.loadLabel(pm).toString().trim().ifEmpty { pkg }
                    } catch (_: Exception) {
                        pkg
                    }
                    InstalledAppInfo(
                        packageName = pkg,
                        appName = label,
                    )
                }
                .distinctBy { it.packageName }
                .sortedWith(appComparator)
        }
}
