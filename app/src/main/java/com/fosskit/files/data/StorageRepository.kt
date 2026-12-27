package com.fosskit.files.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object StorageRepository {

    fun hasStoragePermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            val read = ContextCompat.checkSelfPermission(
                context, Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            val write = ContextCompat.checkSelfPermission(
                context, Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            read && write
        }
    }

    suspend fun getStorageVolumes(context: Context): List<StorageVolumeInfo> = withContext(Dispatchers.IO) {
        val result = mutableListOf<StorageVolumeInfo>()
        val storageManager = context.getSystemService(Context.STORAGE_SERVICE) as StorageManager

        for (volume in storageManager.storageVolumes) {
            if (volume.state != Environment.MEDIA_MOUNTED) continue

            val dir: File? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                volume.directory
            } else {
                // Fallback for Android 8–10
                runCatching {
                    val getPath = volume.javaClass.getMethod("getPath")
                    val path = getPath.invoke(volume) as? String
                    path?.let { File(it) }
                }.getOrNull()
            }

            if (dir != null && dir.exists()) {
                runCatching {
                    val stat = StatFs(dir.path)
                    val total = stat.totalBytes
                    val free = stat.availableBytes
                    val label = if (volume.isPrimary) {
                        "Internal Storage"
                    } else {
                        volume.getDescription(context)?.takeIf { it.isNotBlank() } ?: "External Storage"
                    }
                    result.add(
                        StorageVolumeInfo(
                            name = label,
                            path = dir.absolutePath,
                            totalBytes = total,
                            freeBytes = free,
                            isPrimary = volume.isPrimary,
                            isRemovable = volume.isRemovable
                        )
                    )
                }
            }
        }

        // Guarantee Internal Storage appears even if StorageManager returns empty on custom ROMs
        if (result.isEmpty()) {
            val primary = Environment.getExternalStorageDirectory()
            if (primary.exists()) {
                runCatching {
                    val stat = StatFs(primary.path)
                    result.add(
                        StorageVolumeInfo(
                            name = "Internal Storage",
                            path = primary.absolutePath,
                            totalBytes = stat.totalBytes,
                            freeBytes = stat.availableBytes,
                            isPrimary = true,
                            isRemovable = false
                        )
                    )
                }
            }
        }

        result
    }

    suspend fun getRecentFiles(context: Context, limit: Int = 20): List<FileItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<FileItem>()
        val uri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.MIME_TYPE
        )
        val selection = "${MediaStore.Files.FileColumns.SIZE} > 0"
        val sortOrder = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"

        runCatching {
            context.contentResolver.query(uri, projection, selection, null, sortOrder)?.use { cursor ->
                val dataIdx = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATA)
                val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val dateIdx = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val mimeIdx = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)

                while (cursor.moveToNext() && items.size < limit) {
                    val path = cursor.getString(dataIdx) ?: continue
                    val file = File(path)
                    if (!file.exists() || file.isDirectory || file.name.startsWith(".")) continue

                    val name = cursor.getString(nameIdx) ?: file.name
                    val size = cursor.getLong(sizeIdx)
                    val modifiedMs = cursor.getLong(dateIdx) * 1000L
                    val mime = cursor.getString(mimeIdx) ?: FileOpener.getMimeType(file)

                    items.add(
                        FileItem(
                            path = path,
                            name = name,
                            size = size,
                            lastModified = modifiedMs,
                            isDirectory = false,
                            mimeType = mime
                        )
                    )
                }
            }
        }
        items
    }

    suspend fun listDirectory(
        path: String,
        showHidden: Boolean,
        sortBy: SortBy,
        sortOrder: SortOrder
    ): List<FileItem> = withContext(Dispatchers.IO) {
        val dir = File(path)
        val rawFiles = dir.listFiles() ?: return@withContext emptyList()

        val mapped = rawFiles.mapNotNull { file ->
            if (!showHidden && file.name.startsWith(".")) return@mapNotNull null
            FileItem(
                path = file.absolutePath,
                name = file.name,
                size = if (file.isDirectory) (file.list()?.size?.toLong() ?: 0L) else file.length(),
                lastModified = file.lastModified(),
                isDirectory = file.isDirectory,
                mimeType = if (file.isDirectory) "inode/directory" else FileOpener.getMimeType(file)
            )
        }

        sortFiles(mapped, sortBy, sortOrder)
    }

    suspend fun getFilesByCategory(
        context: Context,
        category: FileCategory,
        showHidden: Boolean,
        sortBy: SortBy,
        sortOrder: SortOrder
    ): List<FileItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<FileItem>()

        val (uri, selection, selectionArgs) = when (category) {
            FileCategory.IMAGES -> Triple(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                null,
                null
            )
            FileCategory.VIDEOS -> Triple(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                null,
                null
            )
            FileCategory.AUDIO -> Triple(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                null,
                null
            )
            FileCategory.APKS -> Triple(
                MediaStore.Files.getContentUri("external"),
                "${MediaStore.Files.FileColumns.DATA} LIKE ?",
                arrayOf("%.apk")
            )
            FileCategory.DOCUMENTS -> Triple(
                MediaStore.Files.getContentUri("external"),
                "${MediaStore.Files.FileColumns.MIME_TYPE} IN (?, ?, ?, ?, ?, ?, ?, ?)",
                arrayOf(
                    "application/pdf",
                    "text/plain",
                    "application/msword",
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                    "application/vnd.ms-excel",
                    "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
                    "application/vnd.ms-powerpoint",
                    "application/vnd.openxmlformats-officedocument.presentationml.presentation"
                )
            )
            FileCategory.LARGE_FILES -> Triple(
                MediaStore.Files.getContentUri("external"),
                "${MediaStore.Files.FileColumns.SIZE} >= ?",
                arrayOf((50L * 1024L * 1024L).toString())
            )
            FileCategory.DOWNLOADS -> {
                val downloadsPath = Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_DOWNLOADS
                ).absolutePath
                return@withContext listDirectory(downloadsPath, showHidden, sortBy, sortOrder)
            }
        }

        val projection = arrayOf(
            MediaStore.MediaColumns.DATA,
            MediaStore.MediaColumns.DISPLAY_NAME,
            MediaStore.MediaColumns.SIZE,
            MediaStore.MediaColumns.DATE_MODIFIED,
            MediaStore.MediaColumns.MIME_TYPE
        )

        runCatching {
            context.contentResolver.query(uri, projection, selection, selectionArgs, null)?.use { cursor ->
                val dataIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATA)
                val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.SIZE)
                val dateIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.DATE_MODIFIED)
                val mimeIdx = cursor.getColumnIndexOrThrow(MediaStore.MediaColumns.MIME_TYPE)

                while (cursor.moveToNext()) {
                    val path = cursor.getString(dataIdx) ?: continue
                    val size = cursor.getLong(sizeIdx)
                    if (size <= 0L) continue

                    val name = cursor.getString(nameIdx) ?: path.substringAfterLast('/')
                    if (!showHidden && name.startsWith(".")) continue

                    val modifiedMs = cursor.getLong(dateIdx) * 1000L
                    val mime = cursor.getString(mimeIdx) ?: "*/*"

                    items.add(
                        FileItem(
                            path = path,
                            name = name,
                            size = size,
                            lastModified = modifiedMs,
                            isDirectory = false,
                            mimeType = mime
                        )
                    )
                }
            }
        }

        if (category == FileCategory.LARGE_FILES && sortBy == SortBy.NAME) {
            sortFiles(items, SortBy.SIZE, SortOrder.DESC)
        } else {
            sortFiles(items, sortBy, sortOrder)
        }
    }

    private fun sortFiles(
        files: List<FileItem>,
        sortBy: SortBy,
        sortOrder: SortOrder
    ): List<FileItem> {
        val baseComparator: Comparator<FileItem> = when (sortBy) {
            SortBy.NAME -> compareBy(String.CASE_INSENSITIVE_ORDER) { it.name }
            SortBy.DATE -> compareBy { it.lastModified }
            SortBy.SIZE -> compareBy { it.size }
            SortBy.TYPE -> compareBy<FileItem, String>(String.CASE_INSENSITIVE_ORDER) { it.extension }
                .thenBy(String.CASE_INSENSITIVE_ORDER) { it.name }
        }

        val directedComparator = if (sortOrder == SortOrder.ASC) {
            baseComparator
        } else {
            baseComparator.reversed()
        }

        // Always keep folders grouped above files
        return files.sortedWith(
            compareByDescending<FileItem> { it.isDirectory }.then(directedComparator)
        )
    }

    suspend fun searchFiles(
        context: Context,
        query: String,
        limit: Int = 60
    ): List<FileItem> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return@withContext emptyList()

        val items = mutableListOf<FileItem>()
        val uri = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns.DATA,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_MODIFIED,
            MediaStore.Files.FileColumns.MIME_TYPE
        )
        val selection = "${MediaStore.Files.FileColumns.DISPLAY_NAME} LIKE ? AND ${MediaStore.Files.FileColumns.SIZE} > 0"
        val selectionArgs = arrayOf("%$trimmed%")
        val sortOrder = "${MediaStore.Files.FileColumns.DATE_MODIFIED} DESC"

        runCatching {
            context.contentResolver.query(uri, projection, selection, selectionArgs, sortOrder)?.use { cursor ->
                val dataIdx = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATA)
                val nameIdx = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.SIZE)
                val dateIdx = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.DATE_MODIFIED)
                val mimeIdx = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns.MIME_TYPE)

                while (cursor.moveToNext() && items.size < limit) {
                    val path = cursor.getString(dataIdx) ?: continue
                    val name = cursor.getString(nameIdx) ?: path.substringAfterLast('/')
                    val size = cursor.getLong(sizeIdx)
                    val modifiedMs = cursor.getLong(dateIdx) * 1000L
                    val mime = cursor.getString(mimeIdx) ?: "*/*"

                    items.add(
                        FileItem(
                            path = path,
                            name = name,
                            size = size,
                            lastModified = modifiedMs,
                            isDirectory = false,
                            mimeType = mime
                        )
                    )
                }
            }
        }
        items
    }
}