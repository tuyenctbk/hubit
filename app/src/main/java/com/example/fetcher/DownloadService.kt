package com.example.fetcher

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import com.example.MainActivity
import com.example.R
import com.example.data.AppSettingsManager
import com.example.data.db.AppDatabase
import com.example.data.db.HubItemEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import java.io.File

class DownloadService : Service() {

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.Main + serviceJob)
    private var downloader: MultiThreadDownloader? = null
    private var observeJob: Job? = null
    private var hadActiveDownload = false
    private var lastActionWasCancel = false

    private fun localizedCtx(): Context = AppSettingsManager.wrapContextWithLocale(this)

    companion object {
        const val CHANNEL_ID = "hubit_downloads_channel"
        const val NOTIFICATION_ID = 1001

        const val ACTION_START_DOWNLOAD = "com.example.fetcher.action.START"
        const val ACTION_PAUSE_DOWNLOAD = "com.example.fetcher.action.PAUSE"
        const val ACTION_RESUME_DOWNLOAD = "com.example.fetcher.action.RESUME"
        const val ACTION_CANCEL_DOWNLOAD = "com.example.fetcher.action.CANCEL"
        const val ACTION_RETRY_DOWNLOAD = "com.example.fetcher.action.RETRY"

        const val EXTRA_URL = "extra_url"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_TARGET_DIR = "extra_target_dir"
        const val EXTRA_ITEM_ID = "extra_item_id"
        const val EXTRA_MAX_THREADS = "extra_max_threads"

        fun startDownload(
            context: Context,
            url: String,
            title: String? = null,
            targetDir: String? = null,
            maxThreads: Int? = null
        ): Boolean {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_START_DOWNLOAD
                putExtra(EXTRA_URL, url)
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_TARGET_DIR, targetDir)
                if (maxThreads != null) putExtra(EXTRA_MAX_THREADS, maxThreads)
            }
            return startServiceSafely(context, intent, foreground = true)
        }

        fun pauseDownload(context: Context, itemId: Int): Boolean {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_PAUSE_DOWNLOAD
                putExtra(EXTRA_ITEM_ID, itemId)
            }
            return startServiceSafely(context, intent, foreground = false)
        }

        fun resumeDownload(context: Context, itemId: Int): Boolean {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_RESUME_DOWNLOAD
                putExtra(EXTRA_ITEM_ID, itemId)
            }
            return startServiceSafely(context, intent, foreground = true)
        }

        fun cancelDownload(context: Context, itemId: Int): Boolean {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_CANCEL_DOWNLOAD
                putExtra(EXTRA_ITEM_ID, itemId)
            }
            return startServiceSafely(context, intent, foreground = false)
        }

        fun retryDownload(context: Context, itemId: Int): Boolean {
            val intent = Intent(context, DownloadService::class.java).apply {
                action = ACTION_RETRY_DOWNLOAD
                putExtra(EXTRA_ITEM_ID, itemId)
            }
            return startServiceSafely(context, intent, foreground = true)
        }

        private fun startServiceSafely(context: Context, intent: Intent, foreground: Boolean): Boolean {
            return try {
                if (foreground && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
                true
            } catch (e: Exception) {
                Log.w("DownloadService", "Cannot start DownloadService for ${intent.action}", e)
                false
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val dao = AppDatabase.getDatabase(applicationContext).hubDao()
        downloader = MultiThreadDownloader(applicationContext, dao)
        ServiceCompat.startForeground(
            this,
            NOTIFICATION_ID,
            buildInitialNotification(),
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
            } else {
                0
            }
        )

        observeActiveDownloads()
    }

    private fun observeActiveDownloads() {
        val dao = AppDatabase.getDatabase(applicationContext).hubDao()
        observeJob = serviceScope.launch {
            dao.getActiveDownloads().collectLatest { activeList ->
                if (activeList.isNotEmpty()) {
                    hadActiveDownload = true
                    val first = activeList.first()
                    updateNotification(first, activeList.size)
                } else if (hadActiveDownload) {
                    hadActiveDownload = false
                    if (lastActionWasCancel) {
                        lastActionWasCancel = false
                        stopForeground(STOP_FOREGROUND_REMOVE)
                        stopSelf()
                    } else {
                        val ctx = localizedCtx()
                        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
                        val doneNotification = NotificationCompat.Builder(this@DownloadService, CHANNEL_ID)
                            .setSmallIcon(R.mipmap.ic_launcher)
                            .setContentTitle(ctx.getString(R.string.dl_notif_done_title))
                            .setContentText(ctx.getString(R.string.dl_notif_done_text))
                            .setOngoing(false)
                            .setAutoCancel(true)
                            .build()
                        notificationManager.notify(NOTIFICATION_ID, doneNotification)
                        stopForeground(STOP_FOREGROUND_DETACH)
                        stopSelf()
                    }
                }
            }
        }
    }

    private fun stopIfIdle() {
        val dao = AppDatabase.getDatabase(applicationContext).hubDao()
        serviceScope.launch {
            if (dao.getActiveDownloadPathsOnce().isEmpty()) {
                hadActiveDownload = false
                lastActionWasCancel = false
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val ctx = localizedCtx()
            val channel = NotificationChannel(
                CHANNEL_ID,
                ctx.getString(R.string.dl_notif_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = ctx.getString(R.string.dl_notif_channel_desc)
                setShowBadge(false)
            }
            val manager = getSystemService(NotificationManager::class.java)
            manager?.createNotificationChannel(channel)
        }
    }

    private fun buildInitialNotification(): Notification {
        val ctx = localizedCtx()
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(ctx.getString(R.string.dl_notif_title_default))
            .setContentText(ctx.getString(R.string.dl_notif_running))
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun updateNotification(item: HubItemEntity, activeCount: Int) {
        val ctx = localizedCtx()
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (activeCount > 1) {
            ctx.getString(R.string.dl_notif_title_multi, activeCount, item.title)
        } else {
            ctx.getString(R.string.dl_notif_title_single, item.title)
        }

        val isIndeterminate = item.progress < 0
        val speedText = when {
            item.downloadSpeed.isNotBlank() -> item.downloadSpeed
            isIndeterminate -> ctx.getString(R.string.dl_status_downloading)
            else -> "${item.progress}%"
        }
        val contentText = if (isIndeterminate) speedText else "${item.progress}% • $speedText"

        val isPaused = item.status == "PAUSED"
        val toggleActionIntent = Intent(this, DownloadService::class.java).apply {
            action = if (isPaused) ACTION_RESUME_DOWNLOAD else ACTION_PAUSE_DOWNLOAD
            putExtra(EXTRA_ITEM_ID, item.id)
        }
        val togglePendingIntent = if (isPaused && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            PendingIntent.getForegroundService(
                this,
                item.id * 10 + 1,
                toggleActionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        } else {
            PendingIntent.getService(
                this,
                item.id * 10 + 1,
                toggleActionIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        val cancelIntent = Intent(this, DownloadService::class.java).apply {
            action = ACTION_CANCEL_DOWNLOAD
            putExtra(EXTRA_ITEM_ID, item.id)
        }
        val cancelPendingIntent = PendingIntent.getService(
            this,
            item.id * 10 + 2,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(contentText)
            .setProgress(100, item.progress.coerceIn(0, 100), isIndeterminate || item.progress == 0)
            .setContentIntent(pendingIntent)
            .addAction(
                if (isPaused) android.R.drawable.ic_media_play else android.R.drawable.ic_media_pause,
                ctx.getString(if (isPaused) R.string.dl_notif_action_resume else R.string.dl_notif_action_pause),
                togglePendingIntent
            )
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                ctx.getString(R.string.dl_notif_action_cancel),
                cancelPendingIntent
            )
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()

        val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action
        when (action) {
            ACTION_START_DOWNLOAD -> {
                lastActionWasCancel = false
                val url = intent.getStringExtra(EXTRA_URL)
                val title = intent.getStringExtra(EXTRA_TITLE)
                val targetDir = intent.getStringExtra(EXTRA_TARGET_DIR)?.let { File(it) }
                val maxThreads = intent.getIntExtra(EXTRA_MAX_THREADS, -1).takeIf { it > 0 }
                if (!url.isNullOrBlank()) {
                    downloader?.startDownload(url, title, targetDir, maxThreads, serviceScope)
                } else {
                    stopIfIdle()
                }
            }
            ACTION_PAUSE_DOWNLOAD -> {
                val itemId = intent.getIntExtra(EXTRA_ITEM_ID, -1)
                if (itemId != -1) {
                    downloader?.pauseDownload(itemId, serviceScope)
                } else {
                    stopIfIdle()
                }
            }
            ACTION_RESUME_DOWNLOAD -> {
                lastActionWasCancel = false
                val itemId = intent.getIntExtra(EXTRA_ITEM_ID, -1)
                val maxThreads = intent.getIntExtra(EXTRA_MAX_THREADS, -1).takeIf { it > 0 }
                if (itemId != -1) {
                    downloader?.resumeDownload(itemId, maxThreads, serviceScope)
                } else {
                    stopIfIdle()
                }
            }
            ACTION_CANCEL_DOWNLOAD -> {
                lastActionWasCancel = true
                val itemId = intent.getIntExtra(EXTRA_ITEM_ID, -1)
                if (itemId != -1) {
                    downloader?.cancelDownload(itemId, serviceScope)
                }
                stopIfIdle()
            }
            ACTION_RETRY_DOWNLOAD -> {
                lastActionWasCancel = false
                val itemId = intent.getIntExtra(EXTRA_ITEM_ID, -1)
                val maxThreads = intent.getIntExtra(EXTRA_MAX_THREADS, -1).takeIf { it > 0 }
                if (itemId != -1) {
                    downloader?.retryDownload(itemId, maxThreads, serviceScope)
                } else {
                    stopIfIdle()
                }
            }
            else -> stopIfIdle()
        }
        return START_NOT_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        super.onDestroy()
        observeJob?.cancel()
        serviceScope.cancel()
    }
}
