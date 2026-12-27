package com.fosskit.files.data

import android.content.Context
import android.content.Intent
import android.media.MediaScannerConnection
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class ClipboardState(
    val paths: List<String> = emptyList(),
    val isMove: Boolean = false
) {
    val isEmpty: Boolean get() = paths.isEmpty()
}

object FileClipboard {
    private val _state = MutableStateFlow(ClipboardState())
    val state: StateFlow<ClipboardState> = _state.asStateFlow()

    fun set(paths: List<String>, isMove: Boolean) {
        _state.value = ClipboardState(paths = paths, isMove = isMove)
    }

    fun clear() {
        _state.value = ClipboardState()
    }
}

object FileOperations {

    private fun scanPaths(context: Context, paths: List<String>) {
        if (paths.isNotEmpty()) {
            MediaScannerConnection.scanFile(context, paths.toTypedArray(), null, null)
        }
    }

    private fun uniqueFile(destDir: File, baseName: String, isDirectory: Boolean): File {
        var candidate = File(destDir, baseName)
        if (!candidate.exists()) return candidate

        val nameWithoutExt = if (!isDirectory && baseName.contains('.')) {
            baseName.substringBeforeLast('.')
        } else {
            baseName
        }
        val ext = if (!isDirectory && baseName.contains('.')) {
            "." + baseName.substringAfterLast('.')
        } else {
            ""
        }

        var counter = 1
        while (candidate.exists()) {
            candidate = File(destDir, "$nameWithoutExt ($counter)$ext")
            counter++
        }
        return candidate
    }

    suspend fun createFolder(context: Context, parentPath: String, folderName: String): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = folderName.trim()
                require(trimmed.isNotEmpty() && !trimmed.contains('/')) { "Invalid folder name" }
                val target = File(parentPath, trimmed)
                require(!target.exists()) { "A file or folder with that name already exists" }
                check(target.mkdirs()) { "Could not create folder" }
                scanPaths(context, listOf(target.absolutePath))
                target
            }
        }

    suspend fun renameFile(context: Context, file: File, newName: String): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmed = newName.trim()
                require(trimmed.isNotEmpty() && !trimmed.contains('/')) { "Invalid name" }
                val target = File(file.parentFile, trimmed)
                require(!target.exists()) { "Name already exists" }
                val oldPath = file.absolutePath
                check(file.renameTo(target)) { "Could not rename item" }
                scanPaths(context, listOf(oldPath, target.absolutePath))
                target
            }
        }

    suspend fun deleteFiles(context: Context, files: List<File>): Result<Int> =
        withContext(Dispatchers.IO) {
            runCatching {
                var deletedCount = 0
                val scanned = mutableListOf<String>()
                for (file in files) {
                    val path = file.absolutePath
                    if (file.deleteRecursively()) {
                        deletedCount++
                        scanned.add(path)
                    }
                }
                scanPaths(context, scanned)
                deletedCount
            }
        }

    suspend fun copyOrMoveFiles(
        context: Context,
        sources: List<File>,
        destDir: File,
        isMove: Boolean
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            require(destDir.exists() && destDir.isDirectory) { "Destination is not a folder" }
            val destCanonical = destDir.canonicalPath
            var count = 0
            val scanned = mutableListOf<String>()

            for (source in sources) {
                if (!source.exists()) continue
                val srcCanonical = source.canonicalPath

                // Prevent copying/moving a folder into itself
                if (source.isDirectory && (destCanonical == srcCanonical || destCanonical.startsWith("$srcCanonical${File.separator}"))) {
                    throw IllegalArgumentException("Cannot place \"${source.name}\" inside itself")
                }

                // Skip moving into the exact same folder
                if (isMove && source.parentFile?.canonicalPath == destCanonical) {
                    continue
                }

                val target = uniqueFile(destDir, source.name, source.isDirectory)

                if (isMove) {
                    // Fast atomic rename when on the same volume, fallback to copy+delete across volumes
                    val renamed = source.renameTo(target)
                    if (!renamed) {
                        source.copyRecursively(target, overwrite = false)
                        source.deleteRecursively()
                    }
                    scanned.add(source.absolutePath)
                    scanned.add(target.absolutePath)
                } else {
                    source.copyRecursively(target, overwrite = false)
                    scanned.add(target.absolutePath)
                }
                count++
            }
            scanPaths(context, scanned)
            count
        }
    }

    suspend fun compressToZip(
        context: Context,
        sources: List<File>,
        destDir: File,
        archiveName: String
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanName = archiveName.trim().removeSuffix(".zip")
            require(cleanName.isNotEmpty() && !cleanName.contains('/')) { "Invalid archive name" }
            val zipFile = uniqueFile(destDir, "$cleanName.zip", isDirectory = false)

            ZipOutputStream(BufferedOutputStream(FileOutputStream(zipFile))).use { zos ->
                for (source in sources) {
                    if (source.exists()) {
                        addFileToZip(zos, source, source.name)
                    }
                }
            }
            scanPaths(context, listOf(zipFile.absolutePath))
            zipFile
        }
    }

    private fun addFileToZip(zos: ZipOutputStream, file: File, entryName: String) {
        if (file.isDirectory) {
            val dirEntryName = if (entryName.endsWith("/")) entryName else "$entryName/"
            zos.putNextEntry(ZipEntry(dirEntryName))
            zos.closeEntry()
            file.listFiles()?.forEach { child ->
                addFileToZip(zos, child, "$dirEntryName${child.name}")
            }
        } else {
            val buffer = ByteArray(8192)
            BufferedInputStream(FileInputStream(file)).use { bis ->
                zos.putNextEntry(ZipEntry(entryName))
                var length: Int
                while (bis.read(buffer).also { length = it } > 0) {
                    zos.write(buffer, 0, length)
                }
                zos.closeEntry()
            }
        }
    }

    suspend fun extractZip(context: Context, zipFile: File, destParentDir: File): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(zipFile.exists() && zipFile.isFile) { "ZIP file not found" }
                val targetFolderName = zipFile.nameWithoutExtension.ifBlank { "Extracted" }
                val extractDir = uniqueFile(destParentDir, targetFolderName, isDirectory = true)
                check(extractDir.mkdirs()) { "Could not create extraction folder" }

                val canonicalExtractDir = extractDir.canonicalPath
                val buffer = ByteArray(8192)

                ZipInputStream(BufferedInputStream(FileInputStream(zipFile))).use { zis ->
                    var entry: ZipEntry? = zis.nextEntry
                    while (entry != null) {
                        val outFile = File(extractDir, entry.name)
                        val canonicalOut = outFile.canonicalPath
                        // Zip Slip security check
                        if (!canonicalOut.startsWith("$canonicalExtractDir${File.separator}") &&
                            canonicalOut != canonicalExtractDir
                        ) {
                            throw SecurityException("Blocked unsafe ZIP entry: ${entry.name}")
                        }

                        if (entry.isDirectory) {
                            outFile.mkdirs()
                        } else {
                            outFile.parentFile?.mkdirs()
                            BufferedOutputStream(FileOutputStream(outFile)).use { bos ->
                                var len: Int
                                while (zis.read(buffer).also { len = it } > 0) {
                                    bos.write(buffer, 0, len)
                                }
                            }
                        }
                        zis.closeEntry()
                        entry = zis.nextEntry
                    }
                }
                scanPaths(context, listOf(extractDir.absolutePath))
                extractDir
            }
        }

    suspend fun calculateFolderStats(dir: File): Pair<Long, Int> = withContext(Dispatchers.IO) {
        var totalSize = 0L
        var itemCount = 0
        runCatching {
            dir.walkTopDown().forEach { file ->
                if (file != dir) {
                    itemCount++
                    if (file.isFile) totalSize += file.length()
                }
            }
        }
        totalSize to itemCount
    }

    suspend fun computeChecksum(file: File, algorithm: String): String = withContext(Dispatchers.IO) {
        val digest = MessageDigest.getInstance(algorithm)
        val buffer = ByteArray(8192)
        BufferedInputStream(FileInputStream(file)).use { bis ->
            var bytesRead: Int
            while (bis.read(buffer).also { bytesRead = it } != -1) {
                digest.update(buffer, 0, bytesRead)
            }
        }
        digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun shareFiles(context: Context, files: List<File>) {
        val shareable = files.filter { it.exists() && it.isFile }
        if (shareable.isEmpty()) {
            Toast.makeText(context, "Folders cannot be shared directly — compress to ZIP first", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val authority = "${context.packageName}.fileprovider"
            val uris = ArrayList<Uri>(shareable.size)
            shareable.forEach { file ->
                uris.add(FileProvider.getUriForFile(context, authority, file))
            }

            val intent = if (uris.size == 1) {
                Intent(Intent.ACTION_SEND).apply {
                    type = FileOpener.getMimeType(shareable.first())
                    putExtra(Intent.EXTRA_STREAM, uris.first())
                }
            } else {
                Intent(Intent.ACTION_SEND_MULTIPLE).apply {
                    type = "*/*"
                    putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
                }
            }.apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            context.startActivity(Intent.createChooser(intent, "Share"))
        } catch (e: Exception) {
            Toast.makeText(context, "Unable to share selected files", Toast.LENGTH_SHORT).show()
        }
    }
}