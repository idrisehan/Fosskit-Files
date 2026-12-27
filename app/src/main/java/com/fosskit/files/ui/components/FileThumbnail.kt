package com.fosskit.files.ui.components

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.ThumbnailUtils
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import com.fosskit.files.data.FileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private object ThumbnailCache {
    private val cache = object : LruCache<String, ImageBitmap>(120) {}
    fun get(key: String): ImageBitmap? = cache.get(key)
    fun put(key: String, bitmap: ImageBitmap) {
        cache.put(key, bitmap)
    }
}

@Composable
fun FileIconOrThumbnail(
    item: FileItem,
    fallbackIcon: ImageVector,
    iconTint: Color,
    size: Dp,
    cornerRadius: Dp = 6.dp
) {
    val context = LocalContext.current
    val supportsThumb = !item.isDirectory && (
            item.mimeType.startsWith("image/") ||
                    item.mimeType.startsWith("video/") ||
                    item.extension == "apk"
            )

    var thumbnail by remember(item.path) {
        mutableStateOf(if (supportsThumb) ThumbnailCache.get(item.path) else null)
    }

    LaunchedEffect(item.path) {
        if (supportsThumb && thumbnail == null) {
            val loaded = loadThumbnail(context, item)
            if (loaded != null) {
                ThumbnailCache.put(item.path, loaded)
                thumbnail = loaded
            }
        }
    }

    if (thumbnail != null) {
        Image(
            bitmap = thumbnail!!,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(cornerRadius))
        )
    } else {
        Icon(
            imageVector = fallbackIcon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(size)
        )
    }
}

private suspend fun loadThumbnail(context: Context, item: FileItem): ImageBitmap? =
    withContext(Dispatchers.IO) {
        runCatching {
            val file = File(item.path)
            if (!file.exists()) return@runCatching null

            val bitmap: Bitmap? = when {
                item.extension == "apk" -> {
                    val pm = context.packageManager
                    val pkgInfo = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        pm.getPackageArchiveInfo(item.path, PackageManager.PackageInfoFlags.of(0))
                    } else {
                        @Suppress("DEPRECATION")
                        pm.getPackageArchiveInfo(item.path, 0)
                    }
                    pkgInfo?.applicationInfo?.let { appInfo ->
                        appInfo.sourceDir = item.path
                        appInfo.publicSourceDir = item.path
                        appInfo.loadIcon(pm)?.toBitmap(96, 96)
                    }
                }
                item.mimeType.startsWith("video/") -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        ThumbnailUtils.createVideoThumbnail(file, Size(192, 192), null)
                    } else {
                        @Suppress("DEPRECATION")
                        ThumbnailUtils.createVideoThumbnail(
                            item.path,
                            MediaStore.Images.Thumbnails.MINI_KIND
                        )
                    }
                }
                item.mimeType.startsWith("image/") -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        ThumbnailUtils.createImageThumbnail(file, Size(192, 192), null)
                    } else {
                        val opts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                        BitmapFactory.decodeFile(item.path, opts)
                        val sample = maxOf(1, minOf(opts.outWidth / 192, opts.outHeight / 192))
                        BitmapFactory.decodeFile(
                            item.path,
                            BitmapFactory.Options().apply { inSampleSize = sample }
                        )
                    }
                }
                else -> null
            }

            bitmap?.asImageBitmap()
        }.getOrNull()
    }