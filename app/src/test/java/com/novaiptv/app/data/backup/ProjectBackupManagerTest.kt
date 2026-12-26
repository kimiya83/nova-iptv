package com.novaiptv.app.data.backup

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

class ProjectBackupManagerTest {

    @Test
    fun shouldExcludeBuildCachesAndSecrets() {
        assertTrue(ProjectBackupManager.shouldExclude("build", isDirectory = true))
        assertTrue(ProjectBackupManager.shouldExclude("app/build/outputs/apk/app.apk", isDirectory = false))
        assertTrue(ProjectBackupManager.shouldExclude(".gradle/caches/foo", isDirectory = false))
        assertTrue(ProjectBackupManager.shouldExclude(".idea/workspace.xml", isDirectory = false))
        assertTrue(ProjectBackupManager.shouldExclude("local.properties", isDirectory = false))
        assertTrue(ProjectBackupManager.shouldExclude("debug.keystore", isDirectory = false))
        assertTrue(ProjectBackupManager.shouldExclude("release.jks", isDirectory = false))
        assertTrue(ProjectBackupManager.shouldExclude("app/release.aab", isDirectory = false))

        assertFalse(ProjectBackupManager.shouldExclude("app/build.gradle.kts", isDirectory = false))
        assertFalse(ProjectBackupManager.shouldExclude("settings.gradle.kts", isDirectory = false))
        assertFalse(ProjectBackupManager.shouldExclude("app/src/main/AndroidManifest.xml", isDirectory = false))
        assertFalse(ProjectBackupManager.shouldExclude("app/src/main/java/com/novaiptv/app/MainActivity.kt", isDirectory = false))
        assertFalse(ProjectBackupManager.shouldExclude("app/src/main/res/values/strings.xml", isDirectory = false))
        assertFalse(ProjectBackupManager.shouldExclude("README.md", isDirectory = false))
    }

    @Test
    fun sanitizeRelativePathBlocksZipSlipVariants() {
        assertEquals("app/src/main/MainActivity.kt", ProjectBackupManager.sanitizeRelativePath("app/src/main/MainActivity.kt"))
        val badPaths = listOf(
            "",
            "../secret.txt",
            "app/../../etc/passwd",
            "/etc/passwd",
            "C:\\Windows\\System32\\cmd.exe",
            "app\\src\\Main.kt",
            "app/./Main.kt",
            "app/bad\u0000name.kt"
        )
        for (bad in badPaths) {
            try {
                ProjectBackupManager.sanitizeRelativePath(bad)
                fail("Expected PROJECT_ENTRY_UNSAFE for: $bad")
            } catch (e: BackupException) {
                assertEquals(BackupErrorCode.PROJECT_ENTRY_UNSAFE, e.code)
            }
        }
    }

    @Test
    fun inspectZipSummarizesValidProjectArchive() {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            val files = mapOf(
                "settings.gradle.kts" to "rootProject.name = \"Nova\"",
                "app/build.gradle.kts" to "plugins {}",
                "app/src/main/AndroidManifest.xml" to "<manifest/>",
                "app/src/main/java/Main.kt" to "fun main() {}"
            )
            files.forEach { (path, content) ->
                zip.putNextEntry(ZipEntry(path))
                zip.write(content.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }
        }
        val info = ProjectBackupManager.inspectZip(ByteArrayInputStream(out.toByteArray()))
        assertEquals(4, info.fileCount)
        assertTrue(info.hasGradle)
        assertTrue(info.hasManifest)
        assertTrue("settings.gradle.kts" in info.topLevelEntries)
        assertTrue("app" in info.topLevelEntries)
    }

    @Test
    fun backupFileNameMatchingAcceptsNbkAndZip() {
        assertTrue(BackupFiles.isBackupFileName("nova-backup-20260101-1200.nbk"))
        assertTrue(BackupFiles.isBackupFileName("nova-backup-20260101-120030.zip"))
        assertTrue(BackupFiles.isBackupFileName("NOVA-BACKUP-old.NBK"))
        assertFalse(BackupFiles.isBackupFileName("nova-backup-notes.txt"))
        assertFalse(BackupFiles.isBackupFileName("other-backup.nbk"))
    }
}
