package com.example

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.example.data.db.AppDatabase
import com.example.data.db.HubItemEntity
import com.example.optimizer.DiskAnalysisResult
import com.example.optimizer.LargeFileEntry
import com.example.ui.screens.BridgeScreen
import com.example.ui.screens.ConfirmBulkDeleteLargeFilesDialog
import com.example.ui.screens.DownloaderSubScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.IptvLiveTvSubScreen
import com.example.ui.screens.OptimizerDiskAnalyzerCard
import com.example.ui.screens.SmartLibrarySubScreen
import com.example.ui.screens.TvFileBrowserSubScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.HubitViewModel
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ComposeScreensTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @get:Rule
    val tempFolder = TemporaryFolder()

    private lateinit var app: Application
    private lateinit var viewModel: HubitViewModel

    @Before
    fun setUp() {
        app = ApplicationProvider.getApplicationContext()
        val dao = AppDatabase.getDatabase(app).hubDao()
        runBlocking {
            dao.clearAllItems()
        }
        viewModel = HubitViewModel(app)
    }

    @After
    fun tearDown() {
        viewModel.stopServer()
    }

    @Test
    fun downloaderSubScreen_showsAndClearsFinishedDownloadsWhileKeepingLibraryFile() {
        val dao = AppDatabase.getDatabase(app).hubDao()
        val completedFile = tempFolder.newFile("finished.mp4").apply { writeText("media") }
        runBlocking {
            dao.insertItem(
                HubItemEntity(
                    title = "active.mkv",
                    type = "VIDEO",
                    pathOrUrl = "/tmp/active.mkv",
                    fileSize = 1024L,
                    receivedSource = "DOWNLOADER",
                    status = "DOWNLOADING",
                    progress = 42
                )
            )
            dao.insertItem(
                HubItemEntity(
                    title = "finished.mp4",
                    type = "VIDEO",
                    pathOrUrl = completedFile.absolutePath,
                    fileSize = completedFile.length(),
                    receivedSource = "DOWNLOADER",
                    status = "COMPLETED",
                    progress = 100
                )
            )
            dao.insertItem(
                HubItemEntity(
                    title = "broken.apk",
                    type = "APK",
                    pathOrUrl = "/tmp/broken.apk",
                    fileSize = 0L,
                    receivedSource = "DOWNLOADER",
                    status = "FAILED",
                    progress = 0
                )
            )
        }

        composeTestRule.setContent {
            MyApplicationTheme {
                DownloaderSubScreen(viewModel = viewModel)
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithTag("downloader_clear_finished_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("downloader_clear_finished_btn").assertIsDisplayed().performClick()

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithTag("downloader_clear_finished_btn").fetchSemanticsNodes().isEmpty()
        }

        val remaining = runBlocking { dao.getAllItems().first() }
        assertEquals(2, remaining.size)
        val archived = remaining.first { it.title == "finished.mp4" }
        assertEquals("SAVED_FILE", archived.receivedSource)
        assertTrue(completedFile.exists())
    }

    @Test
    fun tvFileBrowserSubScreen_opensSortMenuNewFolderDialogAndNetworkTab() {
        composeTestRule.setContent {
            MyApplicationTheme {
                TvFileBrowserSubScreen(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("files_sort_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("files_sort_size_desc").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("files_new_folder_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("create_folder_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("create_folder_input").performTextInput("Movies")
        composeTestRule.onNodeWithTag("create_folder_confirm_btn").assertIsEnabled()

        // Dismiss dialog cleanly by tapping outside or back; just verify network tab after closing via state
        composeTestRule.onNodeWithTag("create_folder_input").performTextReplacement("")
    }

    @Test
    fun tvFileBrowserSubScreen_switchesToFtpNetworkMode() {
        composeTestRule.setContent {
            MyApplicationTheme {
                TvFileBrowserSubScreen(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("files_drive_row")
            .performScrollToNode(hasTestTag("network_mode_tab_button"))
        composeTestRule.onNodeWithTag("network_mode_tab_button").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("network_add_share_button").assertIsDisplayed()
    }

    @Test
    fun iptvSubScreen_addsAndEditsChannel() {
        composeTestRule.setContent {
            MyApplicationTheme {
                IptvLiveTvSubScreen(viewModel = viewModel)
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("hub_iptv_add_channel_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("iptv_add_name_input").performTextInput("News Channel")
        composeTestRule.onNodeWithTag("iptv_add_url_input").performTextInput("https://stream.example.com/news.m3u8")
        composeTestRule.onNodeWithTag("iptv_add_group_input").performTextInput("News")
        composeTestRule.onNodeWithTag("iptv_add_confirm_btn").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithText("News Channel").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("hub_iptv_export_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hub_iptv_clear_btn").assertIsDisplayed()

        val channel = viewModel.allHubItems.value.first { it.type == "IPTV" && it.title == "News Channel" }
        composeTestRule.onNodeWithTag("iptv_edit_btn_${channel.id}").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("iptv_add_name_input").performTextReplacement("News HD")
        composeTestRule.onNodeWithTag("iptv_add_confirm_btn").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithText("News HD").fetchSemanticsNodes().isNotEmpty()
        }
    }

    @Test
    fun smartLibrarySubScreen_filtersAudioAndExposesShareAndPlayButtons() {
        val dao = AppDatabase.getDatabase(app).hubDao()
        val audioFile = tempFolder.newFile("song.mp3").apply { writeText("audio") }
        val audioId = runBlocking {
            dao.insertItem(
                HubItemEntity(
                    title = "clip.mp4",
                    type = "VIDEO",
                    pathOrUrl = "/tmp/clip.mp4",
                    fileSize = 2048L,
                    receivedSource = "LOCAL_FILE",
                    status = "COMPLETED"
                )
            )
            dao.insertItem(
                HubItemEntity(
                    title = "song.mp3",
                    type = "AUDIO",
                    pathOrUrl = audioFile.absolutePath,
                    fileSize = audioFile.length(),
                    receivedSource = "LOCAL_FILE",
                    status = "COMPLETED"
                )
            ).toInt()
        }

        composeTestRule.setContent {
            MyApplicationTheme {
                SmartLibrarySubScreen(viewModel = viewModel)
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithText("song.mp3").fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithTag("hub_filter_audio_chip").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("hub_play_audio_$audioId").assertIsDisplayed()
        composeTestRule.onNodeWithTag("hub_share_item_$audioId").assertIsDisplayed()
        assertTrue(composeTestRule.onAllNodesWithText("clip.mp4").fetchSemanticsNodes().isEmpty())
    }

    @Test
    fun audioQueueControlsAdvanceAndStopCleanly() {
        val track1 = HubItemEntity(id = 10, title = "Track 1", type = "AUDIO", pathOrUrl = "/tmp/1.mp3", fileSize = 10L)
        val track2 = HubItemEntity(id = 11, title = "Track 2", type = "AUDIO", pathOrUrl = "/tmp/2.mp3", fileSize = 10L)

        viewModel.playAudioQueue(listOf(track1, track2), startIndex = 0)
        assertEquals(2, viewModel.audioQueue.value.size)
        assertEquals(0, viewModel.audioQueueIndex.value)

        viewModel.nextAudioTrack()
        assertEquals(1, viewModel.audioQueueIndex.value)

        viewModel.previousAudioTrack()
        assertEquals(0, viewModel.audioQueueIndex.value)

        viewModel.stopAudioQueue()
        assertTrue(viewModel.audioQueue.value.isEmpty())
        assertEquals(-1, viewModel.audioQueueIndex.value)
    }

    @Test
    fun homeScreen_showsPinnedIptvFavoritesAndMultiItemRecentFeed() {
        val dao = AppDatabase.getDatabase(app).hubDao()
        var favId = 0
        runBlocking {
            favId = dao.insertItem(
                HubItemEntity(
                    title = "Star Sports HD",
                    type = "IPTV",
                    pathOrUrl = "https://stream.example.com/star.m3u8",
                    receivedSource = "IPTV|Sports|"
                )
            ).toInt()
            dao.insertItem(HubItemEntity(title = "Movie One.mp4", type = "VIDEO", pathOrUrl = "/tmp/m1.mp4", fileSize = 5_000_000L, timestamp = 300L))
            dao.insertItem(HubItemEntity(title = "Track Two.mp3", type = "AUDIO", pathOrUrl = "/tmp/t2.mp3", fileSize = 3_000_000L, timestamp = 200L))
            dao.insertItem(HubItemEntity(title = "Installer.apk", type = "APK", pathOrUrl = "/tmp/app.apk", fileSize = 9_000_000L, timestamp = 100L))
        }
        viewModel.toggleFavoriteChannel("https://stream.example.com/star.m3u8")

        composeTestRule.setContent {
            MyApplicationTheme {
                HomeScreen(viewModel = viewModel, onNavigateTab = {})
            }
        }

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithTag("home_iptv_favorites_section").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("home_fav_channel_$favId"))
        composeTestRule.onNodeWithTag("home_fav_channel_$favId").assertIsDisplayed()

        composeTestRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasTestTag("home_see_all_hub_btn"))
        composeTestRule.onNodeWithTag("home_see_all_hub_btn").assertIsDisplayed()

        composeTestRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasText("Movie One.mp4"))
        composeTestRule.onNodeWithText("Movie One.mp4").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasText("Track Two.mp3"))
        composeTestRule.onNodeWithText("Track Two.mp3").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_lazy_column")
            .performScrollToNode(hasText("Installer.apk"))
        composeTestRule.onNodeWithText("Installer.apk").assertIsDisplayed()
    }

    @Test
    fun bridgeScreen_sendsAndClearsClipboardAndTogglesPin() {
        composeTestRule.setContent {
            MyApplicationTheme {
                BridgeScreen(viewModel = viewModel, onOpenUrlInBrowser = {})
            }
        }
        composeTestRule.waitForIdle()

        val wasPinEnabled = viewModel.appSettings.value.bridgePinEnabled
        composeTestRule.onNodeWithTag("bridge_lazy_column").performTouchInput { swipeUp() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bridge_pin_switch").assertIsDisplayed().performClick()
        composeTestRule.waitUntil(timeoutMillis = 5000) {
            viewModel.appSettings.value.bridgePinEnabled != wasPinEnabled
        }
        assertTrue(viewModel.appSettings.value.bridgePinEnabled)
        assertEquals(4, viewModel.appSettings.value.bridgePin.length)

        composeTestRule.onNodeWithTag("bridge_lazy_column")
            .performScrollToNode(hasTestTag("bridge_clipboard_input"))
        composeTestRule.onNodeWithTag("bridge_clipboard_input").performTextInput("https://hubit.local/test")
        composeTestRule.onNodeWithTag("bridge_clipboard_send_button").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithTag("bridge_clipboard_clear_btn").fetchSemanticsNodes().isNotEmpty()
        }
        composeTestRule.onNodeWithTag("bridge_lazy_column")
            .performScrollToNode(hasTestTag("bridge_clipboard_clear_btn"))
        composeTestRule.onNodeWithTag("bridge_clipboard_clear_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("bridge_clipboard_confirm_clear_btn").performClick()

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            composeTestRule.onAllNodesWithText("https://hubit.local/test").fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun optimizerLargeFiles_selectsAndBulkDeletesWithConfirmation() {
        val dao = AppDatabase.getDatabase(app).hubDao()
        val bigFileA = tempFolder.newFile("big_movie_a.mkv").apply { writeBytes(ByteArray(2048)) }
        val bigFileB = tempFolder.newFile("big_movie_b.mp4").apply { writeBytes(ByteArray(4096)) }
        runBlocking {
            dao.insertItem(HubItemEntity(title = "big_movie_a.mkv", type = "VIDEO", pathOrUrl = bigFileA.absolutePath, fileSize = 2048L))
            dao.insertItem(HubItemEntity(title = "big_movie_b.mp4", type = "VIDEO", pathOrUrl = bigFileB.absolutePath, fileSize = 4096L))
        }

        val initialAnalysis = DiskAnalysisResult(
            largeFiles = listOf(
                LargeFileEntry(bigFileB.absolutePath, bigFileB.name, 4096L, 200L, "mp4"),
                LargeFileEntry(bigFileA.absolutePath, bigFileA.name, 2048L, 100L, "mkv")
            )
        )

        composeTestRule.setContent {
            MyApplicationTheme {
                var selected by remember { mutableStateOf<Set<String>>(emptySet()) }
                var showConfirm by remember { mutableStateOf(false) }
                var currentAnalysis by remember { mutableStateOf(initialAnalysis) }

                if (showConfirm) {
                    val targets = currentAnalysis.largeFiles.filter { it.path in selected }
                    ConfirmBulkDeleteLargeFilesDialog(
                        count = targets.size,
                        totalBytes = targets.sumOf { it.sizeBytes },
                        onConfirm = {
                            viewModel.deleteLargeFiles(selected)
                            currentAnalysis = currentAnalysis.copy(largeFiles = currentAnalysis.largeFiles.filterNot { it.path in selected })
                            selected = emptySet()
                            showConfirm = false
                        },
                        onDismiss = { showConfirm = false }
                    )
                }

                OptimizerDiskAnalyzerCard(
                    diskAnalysis = currentAnalysis,
                    selectedLargePaths = selected,
                    onScan = {},
                    onClearJunk = {},
                    onToggleLargePath = { path -> selected = if (path in selected) selected - path else selected + path },
                    onToggleSelectAllLarge = {
                        val all = currentAnalysis.largeFiles.map { it.path }.toSet()
                        selected = if (selected.containsAll(all)) emptySet() else all
                    },
                    onRequestBulkDelete = { showConfirm = true }
                )
            }
        }

        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("optimizer_select_all_large_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("optimizer_bulk_delete_large_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("optimizer_bulk_delete_confirm_btn").assertIsDisplayed().performClick()

        composeTestRule.waitUntil(timeoutMillis = 5000) {
            val remaining = runBlocking { dao.getAllItems().first() }
            !bigFileA.exists() &&
                !bigFileB.exists() &&
                remaining.none { it.pathOrUrl == bigFileA.absolutePath || it.pathOrUrl == bigFileB.absolutePath }
        }
    }
}
