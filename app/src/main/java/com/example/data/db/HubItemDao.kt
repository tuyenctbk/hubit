package com.example.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface HubItemDao {
    @Query("SELECT * FROM hub_items ORDER BY timestamp DESC")
    fun getAllItems(): Flow<List<HubItemEntity>>

    @Query("SELECT * FROM hub_items WHERE type = :type ORDER BY timestamp DESC")
    fun getItemsByType(type: String): Flow<List<HubItemEntity>>

    @Query("SELECT * FROM hub_items WHERE status = 'DOWNLOADING' OR status = 'PAUSED' ORDER BY timestamp DESC")
    fun getActiveDownloads(): Flow<List<HubItemEntity>>

    @Query("SELECT * FROM hub_items ORDER BY timestamp DESC LIMIT 1")
    fun getLatestItem(): Flow<HubItemEntity?>

    @Query("SELECT * FROM hub_items WHERE id = :id LIMIT 1")
    suspend fun getItemById(id: Int): HubItemEntity?

    @Query("SELECT COUNT(*) FROM hub_items")
    suspend fun getItemCount(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: HubItemEntity): Long

    @Update
    suspend fun updateItem(item: HubItemEntity)

    @Query("DELETE FROM hub_items WHERE id = :id")
    suspend fun deleteItemById(id: Int)

    @Query("DELETE FROM hub_items WHERE pathOrUrl = :pathOrUrl")
    suspend fun deleteItemsByPath(pathOrUrl: String)

    @Query("DELETE FROM hub_items WHERE pathOrUrl = :pathOrUrl OR pathOrUrl LIKE :dirPrefix || '%'")
    suspend fun deleteItemsByPathOrPrefix(pathOrUrl: String, dirPrefix: String)

    @Query("SELECT * FROM hub_items WHERE pathOrUrl LIKE :dirPrefix || '%'")
    suspend fun getItemsByPathPrefixOnce(dirPrefix: String): List<HubItemEntity>

    @Query("SELECT pathOrUrl FROM hub_items WHERE status = 'DOWNLOADING' OR status = 'PAUSED'")
    suspend fun getActiveDownloadPathsOnce(): List<String>

    @Query("UPDATE hub_items SET pathOrUrl = :newPath, title = :newTitle WHERE pathOrUrl = :oldPath")
    suspend fun updateItemPathAndTitle(oldPath: String, newPath: String, newTitle: String)

    @Query("DELETE FROM hub_items")
    suspend fun clearAllItems()

    // Clipboard
    @Query("SELECT * FROM clipboard_items ORDER BY timestamp DESC")
    fun getAllClipboardItems(): Flow<List<ClipboardEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertClipboard(item: ClipboardEntity): Long

    @Query("DELETE FROM clipboard_items WHERE id = :id")
    suspend fun deleteClipboardById(id: Int)

    @Query("DELETE FROM clipboard_items")
    suspend fun clearClipboard()

    // Browser History & Bookmarks
    @Query("SELECT * FROM browser_history ORDER BY timestamp DESC LIMIT 50")
    fun getBrowserHistory(): Flow<List<BrowserHistoryEntity>>

    @Query("SELECT * FROM browser_history WHERE isBookmark = 0 ORDER BY timestamp DESC LIMIT 50")
    fun getRecentHistory(): Flow<List<BrowserHistoryEntity>>

    @Query("SELECT * FROM browser_history WHERE isBookmark = 0 ORDER BY timestamp DESC LIMIT 1")
    suspend fun getLatestHistoryOnce(): BrowserHistoryEntity?

    @Query("SELECT * FROM browser_history WHERE isBookmark = 1 ORDER BY timestamp DESC")
    fun getBookmarks(): Flow<List<BrowserHistoryEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertHistory(item: BrowserHistoryEntity): Long

    @Query("DELETE FROM browser_history WHERE id = :id")
    suspend fun deleteHistoryById(id: Int)

    @Query("DELETE FROM browser_history WHERE isBookmark = 1 AND url = :url")
    suspend fun deleteBookmarkByUrl(url: String)

    @Query("DELETE FROM browser_history WHERE isBookmark = 0")
    suspend fun clearNonBookmarkHistory()

    @Query("SELECT * FROM hub_items WHERE type = :type ORDER BY timestamp DESC")
    suspend fun getItemsByTypeOnce(type: String): List<HubItemEntity>

    @Query("SELECT * FROM browser_history WHERE isBookmark = 1 ORDER BY timestamp DESC")
    suspend fun getBookmarksOnce(): List<BrowserHistoryEntity>

    @Query("UPDATE hub_items SET receivedSource = 'SAVED_FILE' WHERE receivedSource LIKE 'DOWNLOADER%' AND status = 'COMPLETED'")
    suspend fun archiveCompletedDownloads()

    @Query("SELECT pathOrUrl FROM hub_items WHERE receivedSource LIKE 'DOWNLOADER%' AND status = 'FAILED'")
    suspend fun getFailedDownloadPaths(): List<String>

    @Query("DELETE FROM hub_items WHERE receivedSource LIKE 'DOWNLOADER%' AND status = 'FAILED'")
    suspend fun deleteFailedDownloads()

    @Query("DELETE FROM hub_items WHERE type = :type")
    suspend fun deleteItemsByType(type: String)
}
