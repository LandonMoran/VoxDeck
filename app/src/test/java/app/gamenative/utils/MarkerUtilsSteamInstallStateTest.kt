package app.gamenative.utils

import app.gamenative.enums.Marker
import app.gamenative.service.SteamService
import java.io.File
import java.nio.file.Files
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MarkerUtilsSteamInstallStateTest {

    @Test
    fun `hasGameContent is false for empty or metadata-only directories`() {
        val root = Files.createTempDirectory("voxdeck-steam-content-empty").toFile()
        try {
            val missing = File(root, "missing")
            assertFalse(MarkerUtils.hasGameContent(missing.path))

            val empty = File(root, "empty").apply { mkdirs() }
            assertFalse(MarkerUtils.hasGameContent(empty.path))

            val markersOnly = File(root, "markers-only").apply { mkdirs() }
            File(markersOnly, Marker.DOWNLOAD_COMPLETE_MARKER.fileName).createNewFile()
            File(markersOnly, Marker.DOWNLOAD_IN_PROGRESS_MARKER.fileName).createNewFile()
            File(markersOnly, ".DownloadInfo/bytes_downloaded.txt").apply {
                parentFile.mkdirs()
                writeText("12345")
            }
            File(markersOnly, ".DepotDownloader/state.bin").apply {
                parentFile.mkdirs()
                writeText("state")
            }
            assertFalse(MarkerUtils.hasGameContent(markersOnly.path))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `hasGameContent is true when non-metadata game files exist`() {
        val root = Files.createTempDirectory("voxdeck-steam-content-present").toFile()
        try {
            val gameDir = File(root, "game").apply { mkdirs() }
            File(gameDir, "sub/Game.exe").apply {
                parentFile.mkdirs()
                writeText("binary")
            }
            assertTrue(MarkerUtils.hasGameContent(gameDir.path))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `hasCompleteInstall rejects stale complete marker on an empty folder`() {
        val root = Files.createTempDirectory("voxdeck-steam-complete-check").toFile()
        try {
            val emptyWithMarker = File(root, "empty-marked").apply { mkdirs() }
            MarkerUtils.addMarker(emptyWithMarker.path, Marker.DOWNLOAD_COMPLETE_MARKER)
            assertFalse(MarkerUtils.hasCompleteInstall(emptyWithMarker.path))

            val realInstall = File(root, "real-install").apply { mkdirs() }
            MarkerUtils.addMarker(realInstall.path, Marker.DOWNLOAD_COMPLETE_MARKER)
            File(realInstall, "game.exe").writeText("exe")
            assertTrue(MarkerUtils.hasCompleteInstall(realInstall.path))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `hasResumablePartialInstall is false for empty folder and true for real partial transfer`() {
        val root = Files.createTempDirectory("voxdeck-steam-partial-check").toFile()
        try {
            val emptyDir = File(root, "empty").apply { mkdirs() }
            assertFalse(MarkerUtils.hasResumablePartialInstall(emptyDir.path))

            val emptyComplete = File(root, "empty-complete").apply { mkdirs() }
            MarkerUtils.addMarker(emptyComplete.path, Marker.DOWNLOAD_COMPLETE_MARKER)
            assertFalse(MarkerUtils.hasResumablePartialInstall(emptyComplete.path))

            val inProgress = File(root, "in-progress").apply { mkdirs() }
            MarkerUtils.addMarker(inProgress.path, Marker.DOWNLOAD_IN_PROGRESS_MARKER)
            assertTrue(MarkerUtils.hasResumablePartialInstall(inProgress.path))

            val withBytes = File(root, "with-bytes").apply { mkdirs() }
            File(withBytes, ".DownloadInfo/bytes_downloaded.txt").apply {
                parentFile.mkdirs()
                writeText("4096")
            }
            assertTrue(MarkerUtils.hasResumablePartialInstall(withBytes.path))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `notifyDownloadStarted emits event plays tone and announces download`() {
        var emitted = false
        val announcements = mutableListOf<String>()
        val tones = mutableListOf<Int>()

        SteamService.notifyDownloadStarted(
            appId = 1714040,
            appName = "Super Auto Pets",
            emitEvent = { emitted = true },
            announce = { announcements.add(it) },
            playTone = { tones.add(it) },
        )

        assertTrue(emitted)
        assertEquals(listOf(0), tones)
        assertEquals(listOf("Starting download for Super Auto Pets"), announcements)

        announcements.clear()
        tones.clear()
        SteamService.notifyDownloadStarted(
            appId = 1714040,
            appName = null,
            emitEvent = {},
            announce = { announcements.add(it) },
            playTone = { tones.add(it) },
        )
        assertEquals(listOf(0), tones)
        assertEquals(listOf("Starting download"), announcements)
    }
}
