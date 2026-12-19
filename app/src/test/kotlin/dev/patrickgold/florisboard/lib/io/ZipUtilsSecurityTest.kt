/*
 * Copyright (C) 2026 The Akshar Contributors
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

import java.io.File
import java.io.FileOutputStream
import java.nio.file.Files
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ZipUtilsSecurityTest {
    private fun withTempDir(block: (File) -> Unit) {
        val tempRoot = Files.createTempDirectory("akshar-zip-security-test-").toFile()
        try {
            block(tempRoot)
        } finally {
            tempRoot.deleteRecursively()
        }
    }

    private fun createZip(zipFile: File, entries: List<Pair<String, ByteArray?>>) {
        FileOutputStream(zipFile).use { fos ->
            ZipOutputStream(fos).use { zos ->
                for ((name, content) in entries) {
                    zos.putNextEntry(ZipEntry(name))
                    if (content != null) {
                        zos.write(content)
                    }
                    zos.closeEntry()
                }
            }
        }
    }

    @Test
    fun `normal safe zip extraction succeeds`() = withTempDir { tempRoot ->
        val zipFile = File(tempRoot, "safe.zip")
        val dstDir = File(tempRoot, "out")
        createZip(
            zipFile,
            listOf(
                "root.txt" to "namaste".toByteArray(Charsets.UTF_8),
                "sub/" to null,
                "sub/nested.txt" to "akshar".toByteArray(Charsets.UTF_8),
                "implicit/deep/file.txt" to "devanagari".toByteArray(Charsets.UTF_8),
            ),
        )

        ZipUtils.unzip(zipFile, dstDir)

        assertEquals("namaste", File(dstDir, "root.txt").readText(Charsets.UTF_8))
        assertTrue(File(dstDir, "sub").isDirectory)
        assertEquals("akshar", File(dstDir, "sub/nested.txt").readText(Charsets.UTF_8))
        assertEquals("devanagari", File(dstDir, "implicit/deep/file.txt").readText(Charsets.UTF_8))
    }

    @Test
    fun `zip slip direct parent traversal throws SecurityException and writes nothing outside dstDir`() = withTempDir { tempRoot ->
        val zipFile = File(tempRoot, "slip-direct.zip")
        val dstDir = File(tempRoot, "out")
        createZip(
            zipFile,
            listOf(
                "../escape.txt" to "pwned".toByteArray(Charsets.UTF_8),
            ),
        )

        assertFailsWith<SecurityException> {
            ZipUtils.unzip(zipFile, dstDir)
        }

        assertFalse(File(tempRoot, "escape.txt").exists())
        val rootChildren = tempRoot.listFiles()?.map { it.name }?.toSet().orEmpty()
        assertEquals(setOf("slip-direct.zip", "out"), rootChildren)
    }

    @Test
    fun `zip slip nested parent traversal throws SecurityException and writes nothing outside dstDir`() = withTempDir { tempRoot ->
        val zipFile = File(tempRoot, "slip-nested.zip")
        val dstDir = File(tempRoot, "out")
        createZip(
            zipFile,
            listOf(
                "sub/../../escape.txt" to "pwned".toByteArray(Charsets.UTF_8),
            ),
        )

        assertFailsWith<SecurityException> {
            ZipUtils.unzip(zipFile, dstDir)
        }

        assertFalse(File(tempRoot, "escape.txt").exists())
        val rootChildren = tempRoot.listFiles()?.map { it.name }?.toSet().orEmpty()
        assertEquals(setOf("slip-nested.zip", "out"), rootChildren)
    }

    @Test
    fun `zip slip sibling prefix traversal throws SecurityException and writes nothing outside dstDir`() = withTempDir { tempRoot ->
        val zipFile = File(tempRoot, "slip-sibling.zip")
        val dstDir = File(tempRoot, "out")
        createZip(
            zipFile,
            listOf(
                "../out_evil/escape.txt" to "pwned".toByteArray(Charsets.UTF_8),
            ),
        )

        assertFailsWith<SecurityException> {
            ZipUtils.unzip(zipFile, dstDir)
        }

        assertFalse(File(tempRoot, "out_evil/escape.txt").exists())
        assertFalse(File(tempRoot, "out_evil").exists())
    }

    @Test
    fun `oversized entry zip bomb throws SecurityException and deletes partial file`() = withTempDir { tempRoot ->
        val zipFile = File(tempRoot, "entry-bomb.zip")
        val dstDir = File(tempRoot, "out")
        val bombPayload = ByteArray(64 * 1024) { 0 }
        createZip(
            zipFile,
            listOf("bomb.bin" to bombPayload),
        )
        // High compression ratio confirms stream expansion is bounded by actual decompressed bytes.
        assertTrue(zipFile.length() < 4 * 1024)

        assertFailsWith<SecurityException> {
            ZipUtils.unzipWithLimits(
                srcFile = zipFile,
                dstDir = dstDir,
                maxEntryBytes = 16 * 1024L,
                maxTotalUncompressedBytes = 128 * 1024L,
            )
        }

        assertFalse(File(dstDir, "bomb.bin").exists())
    }

    @Test
    fun `cumulative archive zip bomb throws SecurityException and deletes partial file`() = withTempDir { tempRoot ->
        val zipFile = File(tempRoot, "total-bomb.zip")
        val dstDir = File(tempRoot, "out")
        val chunk = ByteArray(12 * 1024) { 0 }
        createZip(
            zipFile,
            listOf(
                "part1.bin" to chunk,
                "part2.bin" to chunk,
                "part3.bin" to chunk,
            ),
        )

        assertFailsWith<SecurityException> {
            ZipUtils.unzipWithLimits(
                srcFile = zipFile,
                dstDir = dstDir,
                maxEntryBytes = 16 * 1024L,
                maxTotalUncompressedBytes = 24 * 1024L,
            )
        }

        assertFalse(File(dstDir, "part3.bin").exists())
    }

    @Test
    fun `entry count bomb exceeding MAX_ENTRIES throws SecurityException`() = withTempDir { tempRoot ->
        val zipFile = File(tempRoot, "entry-count-bomb.zip")
        val dstDir = File(tempRoot, "out")
        val entries = (0..ZipUtils.MAX_ENTRIES).map { idx ->
            "e_$idx.txt" to ByteArray(0)
        }
        createZip(zipFile, entries)

        assertFailsWith<SecurityException> {
            ZipUtils.unzip(zipFile, dstDir)
        }
    }

    @Test
    fun `readFileFromArchive enforces bounded size limit`() = withTempDir { tempRoot ->
        val zipFile = File(tempRoot, "manifest.zip")
        val payload = "a".repeat(32 * 1024)
        createZip(
            zipFile,
            listOf("extension.json" to payload.toByteArray(Charsets.UTF_8)),
        )

        val okText = ZipUtils.readFileFromArchive(
            srcFile = zipFile,
            relPath = "extension.json",
            maxReadFileBytes = 64 * 1024L,
        )
        assertEquals(payload, okText)

        assertFailsWith<SecurityException> {
            ZipUtils.readFileFromArchive(
                srcFile = zipFile,
                relPath = "extension.json",
                maxReadFileBytes = 8 * 1024L,
            )
        }
    }
}
