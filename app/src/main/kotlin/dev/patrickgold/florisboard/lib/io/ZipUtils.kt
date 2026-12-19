/*
 * Copyright (C) 2021-2025 The FlorisBoard Contributors
 * Modified 2026 by The Akshar Contributors
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 * http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package dev.patrickgold.florisboard.lib.io

import android.content.Context
import android.net.Uri
import org.florisboard.lib.android.copyRecursively
import org.florisboard.lib.android.write
import org.florisboard.lib.kotlin.io.FsDir
import org.florisboard.lib.kotlin.io.FsFile
import java.io.ByteArrayOutputStream
import java.io.FileOutputStream
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream

object ZipUtils {
    const val MAX_ENTRIES = 4_096
    const val MAX_ENTRY_BYTES = 50L * 1024 * 1024
    const val MAX_TOTAL_UNCOMPRESSED_BYTES = 100L * 1024 * 1024
    const val MAX_READ_FILE_BYTES = 10L * 1024 * 1024
    private const val COPY_BUFFER_SIZE = 8 * 1024

    fun readFileFromArchive(context: Context, zipRef: FlorisRef, relPath: String) = runCatching<String> {
        when {
            zipRef.isAssets -> {
                zipRef.subRef(relPath).loadTextAsset(context).getOrThrow()
            }
            zipRef.isCache || zipRef.isInternal -> {
                val flexHandle = FsFile(zipRef.absolutePath(context))
                check(flexHandle.isFile) { "Given ref $zipRef is not a file!" }
                readFileFromArchive(flexHandle, relPath, MAX_READ_FILE_BYTES)
            }
            else -> error("Unsupported source!")
        }
    }

    internal fun readFileFromArchive(
        srcFile: FsFile,
        relPath: String,
        maxReadFileBytes: Long = MAX_READ_FILE_BYTES,
    ): String {
        check(srcFile.isFile) { "Given file $srcFile is not a file!" }
        ZipFile(srcFile).use { flexFile ->
            val flexEntry = flexFile.getEntry(relPath)
                ?: error("Failed to load requested file $relPath")
            return flexFile.readEntryTextBounded(flexEntry, maxReadFileBytes)
        }
    }

    private fun ZipFile.readEntryTextBounded(
        entry: ZipEntry,
        maxBytes: Long,
    ): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(COPY_BUFFER_SIZE)
        var totalRead = 0L
        this.getInputStream(entry).use { inStream ->
            while (true) {
                val read = inStream.read(buffer)
                if (read == -1) break
                totalRead += read
                if (totalRead > maxBytes) {
                    throw SecurityException(
                        "Zip entry '${entry.name}' exceeds maximum readable size ($maxBytes bytes)."
                    )
                }
                output.write(buffer, 0, read)
            }
        }
        return output.toString(Charsets.UTF_8.name())
    }

    fun zip(context: Context, srcRef: FlorisRef, dstRef: FlorisRef) =
        zip(context, FsDir(srcRef.absolutePath(context)), dstRef)

    fun zip(context: Context, srcDir: FsDir, dstRef: FlorisRef) = runCatching {
        check(srcDir.exists() && srcDir.isDirectory) { "Cannot zip standalone file." }
        when {
            dstRef.isCache || dstRef.isInternal -> {
                val flexFile = FsFile(dstRef.absolutePath(context))
                flexFile.parentFile?.mkdirs()
                flexFile.delete()
                FileOutputStream(flexFile).use { fileOut ->
                    ZipOutputStream(fileOut).use { zipOut ->
                        zip(srcDir, zipOut, "")
                    }
                }
            }
            else -> error("Unsupported destination!")
        }
    }

    fun zip(srcDir: FsDir, dstFile: FsFile) {
        check(srcDir.exists() && srcDir.isDirectory) { "Cannot zip standalone file." }
        dstFile.parentFile?.mkdirs()
        dstFile.delete()
        FileOutputStream(dstFile).use { outStream ->
            ZipOutputStream(outStream).use { zipOut ->
                zip(srcDir, zipOut, "")
            }
        }
    }

    fun zip(context: Context, srcDir: FsDir, uri: Uri) = runCatching {
        check(srcDir.exists() && srcDir.isDirectory) { "Cannot zip standalone file." }
        context.contentResolver.write(uri) { fileOut ->
            ZipOutputStream(fileOut).use { zipOut ->
                zip(srcDir, zipOut, "")
            }
        }
    }

    internal fun zip(srcDir: FsDir, zipOut: ZipOutputStream, base: String) {
        val dir = FsDir(srcDir, base)
        for (file in dir.listFiles() ?: arrayOf()) {
            val path = if (base.isBlank()) file.name else "$base/${file.name}"
            if (file.isDirectory) {
                zipOut.putNextEntry(ZipEntry("$path/"))
                zipOut.closeEntry()
                zip(srcDir, zipOut, path)
            } else {
                zipOut.putNextEntry(ZipEntry(path))
                file.inputStream().use { it.copyTo(zipOut) }
                zipOut.closeEntry()
            }
        }
    }

    fun unzip(context: Context, srcRef: FlorisRef, dstRef: FlorisRef) =
        unzip(context, srcRef, FsDir(dstRef.absolutePath(context)))

    fun unzip(context: Context, srcRef: FlorisRef, dstDir: FsFile) = runCatching {
        check(dstDir.exists() && dstDir.isDirectory) { "Cannot unzip into file." }
        dstDir.mkdirs()
        when {
            srcRef.isAssets -> {
                context.assets.copyRecursively(srcRef.relativePath.removeSuffix("/"), dstDir)
            }
            srcRef.isCache || srcRef.isInternal -> {
                val flexHandle = FsFile(srcRef.absolutePath(context))
                unzip(srcFile = flexHandle, dstDir = dstDir)
            }
            else -> error("Unsupported source!")
        }
    }

    /**
     * Unzips a given Zip file to the destination directory.
     *
     * @param srcFile The source Zip file handle.
     * @param dstDir The destination directory where the [srcFile] contents should be unzipped to.
     *
     * @throws IllegalArgumentException If the given [srcFile] is not existing on the file system or if it points to
     *  a directory instead.
     * @throws java.lang.SecurityException If the current file system does not permit an action.
     * @throws java.util.zip.ZipException If a Zip format error has occurred.
     * @throws java.io.IOException If an I/O error has occurred.
     */
    fun unzip(srcFile: FsFile, dstDir: FsDir) {
        unzipWithLimits(
            srcFile = srcFile,
            dstDir = dstDir,
            maxEntries = MAX_ENTRIES,
            maxEntryBytes = MAX_ENTRY_BYTES,
            maxTotalUncompressedBytes = MAX_TOTAL_UNCOMPRESSED_BYTES,
        )
    }

    internal fun unzipWithLimits(
        srcFile: FsFile,
        dstDir: FsDir,
        maxEntries: Int = MAX_ENTRIES,
        maxEntryBytes: Long = MAX_ENTRY_BYTES,
        maxTotalUncompressedBytes: Long = MAX_TOTAL_UNCOMPRESSED_BYTES,
    ) {
        require(srcFile.exists() && srcFile.isFile) { "Given src file `$srcFile` is not valid or a directory." }
        dstDir.mkdirs()
        val canonicalDstDir = dstDir.canonicalPath
        val canonicalDstDirPrefix = if (canonicalDstDir.endsWith(FsFile.separator)) {
            canonicalDstDir
        } else {
            canonicalDstDir + FsFile.separator
        }
        var entryCount = 0
        var totalUncompressedBytes = 0L

        ZipFile(srcFile).use { flexFile ->
            val flexEntries = flexFile.entries()
            while (flexEntries.hasMoreElements()) {
                val flexEntry = flexEntries.nextElement()
                entryCount++
                if (entryCount > maxEntries) {
                    throw SecurityException(
                        "Zip archive exceeds maximum entry count ($maxEntries)."
                    )
                }

                val entryName = flexEntry.name
                if (entryName.indexOf('\u0000') >= 0) {
                    throw SecurityException("Zip-Slip path traversal detected: null byte in entry name.")
                }

                val flexEntryFile = FsFile(dstDir, entryName)
                val canonicalEntry = flexEntryFile.canonicalPath
                if (flexEntry.isDirectory && canonicalEntry == canonicalDstDir) {
                    continue
                }
                if (!canonicalEntry.startsWith(canonicalDstDirPrefix)) {
                    throw SecurityException("Zip-Slip path traversal detected: $entryName")
                }

                val targetFile = FsFile(canonicalEntry)
                val parentDir = targetFile.parentFile
                    ?: throw SecurityException("Zip-Slip path traversal detected: $entryName")
                val canonicalParent = parentDir.canonicalPath
                if (canonicalParent != canonicalDstDir && !canonicalParent.startsWith(canonicalDstDirPrefix)) {
                    throw SecurityException("Zip-Slip path traversal detected: $entryName")
                }

                if (flexEntry.isDirectory) {
                    if (!targetFile.exists() && !targetFile.mkdirs() && !targetFile.isDirectory) {
                        throw IOException("Failed to create directory: $targetFile")
                    }
                    if (!targetFile.canonicalPath.startsWith(canonicalDstDirPrefix)) {
                        throw SecurityException("Zip-Slip path traversal detected: $entryName")
                    }
                } else {
                    if (!parentDir.exists() && !parentDir.mkdirs() && !parentDir.isDirectory) {
                        throw IOException("Failed to create parent directory: $parentDir")
                    }
                    val verifiedParent = parentDir.canonicalPath
                    if (verifiedParent != canonicalDstDir && !verifiedParent.startsWith(canonicalDstDirPrefix)) {
                        throw SecurityException("Zip-Slip path traversal detected: $entryName")
                    }
                    val verifiedEntry = targetFile.canonicalPath
                    if (!verifiedEntry.startsWith(canonicalDstDirPrefix)) {
                        throw SecurityException("Zip-Slip path traversal detected: $entryName")
                    }

                    val bytesWritten = flexFile.copyBounded(
                        srcEntry = flexEntry,
                        dstFile = targetFile,
                        maxEntryBytes = maxEntryBytes,
                        totalBytesWrittenSoFar = totalUncompressedBytes,
                        maxTotalUncompressedBytes = maxTotalUncompressedBytes,
                    )
                    totalUncompressedBytes += bytesWritten
                }
            }
        }
    }

    private fun ZipFile.copyBounded(
        srcEntry: ZipEntry,
        dstFile: FsFile,
        maxEntryBytes: Long,
        totalBytesWrittenSoFar: Long,
        maxTotalUncompressedBytes: Long,
    ): Long {
        val remainingArchiveBytes = maxTotalUncompressedBytes - totalBytesWrittenSoFar
        var entryBytesWritten = 0L
        var limitExceededMessage: String? = null
        val buffer = ByteArray(COPY_BUFFER_SIZE)
        try {
            this.getInputStream(srcEntry).use { inStream ->
                dstFile.outputStream().use { outStream ->
                    while (true) {
                        val read = inStream.read(buffer)
                        if (read == -1) break
                        entryBytesWritten += read
                        if (entryBytesWritten > maxEntryBytes) {
                            limitExceededMessage =
                                "Zip entry '${srcEntry.name}' exceeds maximum uncompressed size ($maxEntryBytes bytes)."
                            break
                        }
                        if (entryBytesWritten > remainingArchiveBytes) {
                            limitExceededMessage =
                                "Zip archive exceeds maximum total uncompressed size ($maxTotalUncompressedBytes bytes)."
                            break
                        }
                        outStream.write(buffer, 0, read)
                    }
                }
            }
        } catch (t: Throwable) {
            dstFile.delete()
            throw t
        }
        if (limitExceededMessage != null) {
            dstFile.delete()
            throw SecurityException(limitExceededMessage)
        }
        return entryBytesWritten
    }
}
