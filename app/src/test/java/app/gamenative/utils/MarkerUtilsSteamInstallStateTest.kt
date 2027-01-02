package app.gamenative.utils

import app.gamenative.data.AppInfo
import app.gamenative.db.dao.AppInfoDao
import app.gamenative.enums.Marker
import app.gamenative.service.DownloadService
import app.gamenative.service.SteamService
import java.io.File
import java.nio.file.Files
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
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
            File(gameDir, Marker.DOWNLOAD_COMPLETE_MARKER.fileName).createNewFile()
            File(gameDir, "sub/Game.exe").apply {
                parentFile.mkdirs()
                writeText("binary")
            }
            assertTrue(MarkerUtils.hasGameContent(gameDir.path))

            val deepGameDir = File(root, "deep-game").apply { mkdirs() }
            File(deepGameDir, "Binaries/Win64/Shipping/Game.exe").apply {
                parentFile.mkdirs()
                writeText("binary")
            }
            assertTrue(MarkerUtils.hasGameContent(deepGameDir.path))

            val nestedMetadataOnly = File(root, "nested-metadata").apply { mkdirs() }
            File(nestedMetadataOnly, "sub/.download_complete").apply {
                parentFile.mkdirs()
                writeText("marker")
            }
            File(nestedMetadataOnly, "sub/.DownloadInfo/bytes_downloaded.txt").apply {
                parentFile.mkdirs()
                writeText("4096")
            }
            assertFalse(MarkerUtils.hasGameContent(nestedMetadataOnly.path))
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
            assertFalse(MarkerUtils.hasSteamPartialDownload(emptyDir.path))

            val emptyComplete = File(root, "empty-complete").apply { mkdirs() }
            MarkerUtils.addMarker(emptyComplete.path, Marker.DOWNLOAD_COMPLETE_MARKER)
            assertFalse(MarkerUtils.hasResumablePartialInstall(emptyComplete.path))

            val inProgress = File(root, "in-progress").apply { mkdirs() }
            MarkerUtils.addMarker(inProgress.path, Marker.DOWNLOAD_IN_PROGRESS_MARKER)
            assertTrue(MarkerUtils.hasResumablePartialInstall(inProgress.path))
            assertFalse(
                "a marker-only empty Steam folder must not offer Resume",
                MarkerUtils.hasSteamPartialDownload(inProgress.path),
            )

            val zeroBytes = File(root, "zero-bytes").apply { mkdirs() }
            File(zeroBytes, ".DownloadInfo/bytes_downloaded.txt").apply {
                parentFile.mkdirs()
                writeText("0")
            }
            assertFalse(MarkerUtils.hasPersistedPartialProgress(zeroBytes.path))
            assertFalse(MarkerUtils.hasSteamPartialDownload(zeroBytes.path))

            val withBytes = File(root, "with-bytes").apply { mkdirs() }
            File(withBytes, ".DownloadInfo/bytes_downloaded.txt").apply {
                parentFile.mkdirs()
                writeText("4096")
            }
            assertTrue(MarkerUtils.hasPersistedPartialProgress(withBytes.path))
            assertTrue(MarkerUtils.hasResumablePartialInstall(withBytes.path))
            assertTrue(MarkerUtils.hasSteamPartialDownload(withBytes.path))

            val inProgressWithContent = File(root, "in-progress-content").apply { mkdirs() }
            MarkerUtils.addMarker(inProgressWithContent.path, Marker.DOWNLOAD_IN_PROGRESS_MARKER)
            File(inProgressWithContent, "Game.exe").writeText("partial")
            assertTrue(MarkerUtils.hasSteamPartialDownload(inProgressWithContent.path))
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `DownloadService lists only complete install folders`() {
        val root = Files.createTempDirectory("voxdeck-steam-install-list").toFile()
        try {
            val installRoot = File(root, "steamapps/common").apply { mkdirs() }
            File(installRoot, "Empty").mkdirs()
            File(installRoot, "MarkerOnly").apply {
                mkdirs()
                MarkerUtils.addMarker(path, Marker.DOWNLOAD_COMPLETE_MARKER)
            }
            File(installRoot, "GameAtRoot").apply {
                mkdirs()
                MarkerUtils.addMarker(path, Marker.DOWNLOAD_COMPLETE_MARKER)
                File(this, "Game.exe").writeText("game")
            }
            File(installRoot, "GameInSubfolder").apply {
                mkdirs()
                MarkerUtils.addMarker(path, Marker.DOWNLOAD_COMPLETE_MARKER)
                File(this, "Binaries/Win64/Game.exe").apply {
                    parentFile.mkdirs()
                    writeText("game")
                }
            }
            File(installRoot, "NoCompleteMarker").apply {
                mkdirs()
                File(this, "Game.exe").writeText("game")
            }

            val names = DownloadService.getCompleteInstallSubdirectories(installRoot.path)
            assertEquals(setOf("GameAtRoot", "GameInSubfolder"), names.toSet())
        } finally {
            root.deleteRecursively()
        }
    }

    @Test
    fun `stale install record is deleted on empty completion and skipped depots ignore it`() = runBlocking {
        val root = Files.createTempDirectory("voxdeck-steam-record").toFile()
        try {
            val dao = FakeAppInfoDao(
                listOf(AppInfo(42, isDownloaded = true, downloadedDepots = listOf(100, 200))),
            )
            val emptyDir = File(root, "empty").apply { mkdirs() }
            SteamService.recordCompletedAppDownload(
                appInfoDao = dao,
                downloadingAppId = 42,
                entitledDepotIds = listOf(100, 200),
                selectedDlcAppIds = emptyList(),
                branch = "public",
                hasGameContent = false,
            )
            assertNull(dao.getInstalledApp(42))

            val realDir = File(root, "real").apply { mkdirs() }
            MarkerUtils.addMarker(realDir.path, Marker.DOWNLOAD_COMPLETE_MARKER)
            File(realDir, "Game.exe").writeText("game")
            SteamService.recordCompletedAppDownload(
                appInfoDao = dao,
                downloadingAppId = 42,
                entitledDepotIds = listOf(100, 300),
                selectedDlcAppIds = listOf(7),
                branch = "public",
                hasGameContent = true,
            )
            val saved = dao.getInstalledApp(42)
            assertTrue(saved != null && saved.isDownloaded)
            assertEquals(listOf(100, 300), saved!!.downloadedDepots)
            assertEquals(listOf(7), saved.dlcDepots)

            val stale = AppInfo(42, isDownloaded = true, downloadedDepots = listOf(100, 300))
            assertTrue(SteamService.downloadedDepotsToSkipForInstall(stale, emptyDir.path).isEmpty())
            assertEquals(
                setOf(100, 300),
                SteamService.downloadedDepotsToSkipForInstall(stale, realDir.path),
            )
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

    private class FakeAppInfoDao(initial: List<AppInfo> = emptyList()) : AppInfoDao {
        private val records = linkedMapOf<Int, AppInfo>().apply {
            initial.forEach { put(it.id, it) }
        }

        override suspend fun insert(appInfo: AppInfo) {
            records[appInfo.id] = appInfo
        }

        override suspend fun insertAll(appInfos: List<AppInfo>) {
            appInfos.forEach { records[it.id] = it }
        }

        override suspend fun update(appInfo: AppInfo) {
            records[appInfo.id] = appInfo
        }

        override suspend fun getInstalledApp(appId: Int): AppInfo? = records[appId]

        override suspend fun getAll(): List<AppInfo> = records.values.toList()

        override suspend fun get(appId: Int): AppInfo? = records[appId]

        override suspend fun deleteApp(appId: Int) {
            records.remove(appId)
        }

        override suspend fun deleteAll() {
            records.clear()
        }
    }
}
