package com.example.ui.screens

import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.R
import com.example.data.db.BrowserHistoryEntity
import com.example.fetcher.AdBlocker
import com.example.ui.theme.AccentOrange
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkCard
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.EmeraldTertiary
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.util.dpadFocusable
import com.example.ui.viewmodel.HubitViewModel

@Composable
fun BrowserSubScreen(viewModel: HubitViewModel) {
    val context = LocalContext.current
    val clipboardManager = LocalClipboardManager.current
    val pendingUrl by viewModel.pendingBrowserUrl.collectAsState()
    val savedBookmarks by viewModel.browserBookmarks.collectAsState()
    val history by viewModel.browserHistory.collectAsState()
    val appSettings by viewModel.appSettings.collectAsState()
    val adBlockerEnabled = appSettings.adBlockerEnabled
    val currentAdBlockerEnabled by rememberUpdatedState(adBlockerEnabled)

    var webUrl by remember { mutableStateOf("") }
    var currentUrl by remember { mutableStateOf("") }
    var lastLoadedUrl by remember { mutableStateOf("") }
    var pageTitle by remember { mutableStateOf("") }
    var loadProgress by remember { mutableIntStateOf(0) }
    var pageError by remember { mutableStateOf<String?>(null) }
    var canGoBack by remember { mutableStateOf(false) }
    var canGoForward by remember { mutableStateOf(false) }
    var blockedAdsCount by remember { mutableIntStateOf(0) }
    var detectedLinks by remember { mutableStateOf<List<AdBlocker.SniffedMediaLink>>(emptyList()) }
    var snifferBannerDismissed by remember { mutableStateOf(false) }
    var showSnifferDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }
    var webViewInstance by remember { mutableStateOf<WebView?>(null) }

    BackHandler(enabled = canGoBack) {
        webViewInstance?.goBack()
    }

    LaunchedEffect(pendingUrl) {
        if (!pendingUrl.isNullOrBlank()) {
            val handedOff = viewModel.consumePendingBrowserUrl()
            if (!handedOff.isNullOrBlank()) {
                webUrl = handedOff
                currentUrl = handedOff
                pageError = null
            }
        }
    }

    val navigateToInput: () -> Unit = {
        val raw = webUrl.trim()
        val normalized = if (raw.startsWith("http://", ignoreCase = true) ||
            raw.startsWith("https://", ignoreCase = true)
        ) {
            raw
        } else {
            "https://$raw"
        }
        val valid = raw.isNotEmpty() && (normalized.contains(".") || normalized.contains("localhost", ignoreCase = true))
        if (valid) {
            val sameUrl = normalized == lastLoadedUrl && webViewInstance != null
            webUrl = normalized
            currentUrl = normalized
            pageError = null
            if (sameUrl) {
                webViewInstance?.loadUrl(normalized)
            }
        } else {
            viewModel.showToast(context.getString(R.string.fetcher_invalid_url_toast))
        }
    }

    val allBookmarks = remember(savedBookmarks) {
        val seen = mutableSetOf<String>()
        buildList {
            savedBookmarks.forEach { item ->
                val key = item.url.trimEnd('/').lowercase()
                if (seen.add(key)) add(item.title.ifBlank { item.url } to item.url)
            }
        }
    }

    val activeUrl = webViewInstance?.url?.takeIf { it.isNotBlank() } ?: currentUrl
    val isCurrentBookmarked = remember(savedBookmarks, activeUrl) {
        val key = activeUrl.trimEnd('/').lowercase()
        savedBookmarks.any { it.url.trimEnd('/').lowercase() == key }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        BrowserHeaderCard(
            webUrl = webUrl,
            onWebUrlChange = { webUrl = it },
            onNavigate = navigateToInput,
            canGoBack = canGoBack,
            canGoForward = canGoForward,
            onGoBack = { webViewInstance?.goBack() },
            onGoForward = { webViewInstance?.goForward() },
            onReload = { pageError = null; webViewInstance?.reload() },
            isCurrentBookmarked = isCurrentBookmarked,
            onToggleBookmark = { viewModel.toggleBrowserBookmark(pageTitle.ifBlank { activeUrl }, activeUrl) },
            onShowHistory = { showHistoryDialog = true },
            adBlockerEnabled = adBlockerEnabled,
            blockedAdsCount = blockedAdsCount,
            onToggleAdBlocker = { viewModel.setAdBlockerEnabled(it) },
            allBookmarks = allBookmarks,
            activeUrl = activeUrl,
            onSelectBookmark = { url ->
                webUrl = url
                currentUrl = url
                pageError = null
            }
        )

        if (loadProgress in 1..99) {
            LinearProgressIndicator(
                progress = { loadProgress / 100f },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
                    .height(3.dp)
                    .clip(CircleShape),
                color = CyanPrimary,
                trackColor = DarkBorder
            )
        }

        AnimatedVisibility(visible = !pageError.isNullOrBlank()) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFFEF4444).copy(alpha = 0.16f)),
                border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.ErrorOutline, contentDescription = null, tint = Color(0xFFEF4444), modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.fetcher_browser_error_prefix, pageError.orEmpty()),
                            color = TextPrimary,
                            fontSize = 11.sp,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    TextButton(onClick = { pageError = null; webViewInstance?.reload() }) {
                        Text(stringResource(R.string.action_retry), color = CyanPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
            }
        }

        AnimatedVisibility(visible = detectedLinks.isNotEmpty() && !snifferBannerDismissed) {
            val latest = detectedLinks.firstOrNull()
            if (latest != null) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp)
                        .testTag("sniffer_banner_card"),
                    colors = CardDefaults.cardColors(containerColor = AccentOrange.copy(alpha = 0.2f)),
                    border = BorderStroke(1.dp, AccentOrange)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.RocketLaunch, contentDescription = null, tint = AccentOrange)
                            Spacer(modifier = Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = "${stringResource(R.string.fetcher_sniffer_detected)} • ${latest.typeLabel}",
                                    color = AccentOrange,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = latest.url,
                                    color = TextPrimary,
                                    fontSize = 11.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            if (latest.isPlayable) {
                                OutlinedButton(
                                    onClick = { viewModel.playVideo(latest.typeLabel, latest.url) },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("sniffer_play_latest_btn")
                                ) {
                                    Icon(Icons.Default.PlayArrow, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.fetcher_sniffer_play_btn), color = CyanPrimary, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                            if (detectedLinks.size > 1) {
                                OutlinedButton(
                                    onClick = { showSnifferDialog = true },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("sniffer_all_links_btn")
                                ) {
                                    Text(
                                        stringResource(R.string.fetcher_sniffer_list_btn, detectedLinks.size),
                                        color = TextPrimary,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Button(
                                onClick = {
                                    viewModel.downloadUrl(latest.url)
                                    snifferBannerDismissed = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = AccentOrange),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("sniffer_download_latest_btn")
                            ) {
                                Text(stringResource(R.string.fetcher_btn_download), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                            IconButton(
                                onClick = { snifferBannerDismissed = true },
                                modifier = Modifier.testTag("sniffer_dismiss_btn")
                            ) {
                                Icon(Icons.Default.Close, contentDescription = stringResource(R.string.fetcher_browser_dismiss_cd), tint = TextPrimary)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Card(
            modifier = Modifier.fillMaxSize(),
            colors = CardDefaults.cardColors(containerColor = DarkSurface),
            shape = RoundedCornerShape(12.dp)
        ) {
            if (currentUrl.isBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            Icons.Default.RocketLaunch,
                            contentDescription = null,
                            tint = CyanPrimary,
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.fetcher_browser_empty_title),
                            color = TextPrimary,
                            fontWeight = FontWeight.Bold,
                            fontSize = 16.sp
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = stringResource(R.string.fetcher_browser_empty_hint),
                            color = TextSecondary,
                            fontSize = 13.sp
                        )
                    }
                }
            } else {
                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webChromeClient = object : WebChromeClient() {
                            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                loadProgress = newProgress
                            }

                            override fun onReceivedTitle(view: WebView?, title: String?) {
                                if (!title.isNullOrBlank()) pageTitle = title
                            }
                        }
                        setDownloadListener { url, _, _, _, _ ->
                            if (!url.isNullOrBlank()) {
                                viewModel.downloadUrl(url)
                            }
                        }
                        webViewClient = object : WebViewClient() {
                            override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                                pageError = null
                                if (!url.isNullOrBlank() && url != lastLoadedUrl) {
                                    detectedLinks = emptyList()
                                    blockedAdsCount = 0
                                    snifferBannerDismissed = false
                                }
                                super.onPageStarted(view, url, favicon)
                            }

                            override fun onPageFinished(view: WebView?, url: String?) {
                                super.onPageFinished(view, url)
                                canGoBack = view?.canGoBack() == true
                                canGoForward = view?.canGoForward() == true
                                val loadedUrl = url ?: return
                                lastLoadedUrl = loadedUrl
                                webUrl = loadedUrl
                                currentUrl = loadedUrl
                                val title = view?.title?.takeIf { it.isNotBlank() } ?: loadedUrl
                                pageTitle = title
                                viewModel.recordBrowserVisit(title, loadedUrl)
                            }

                            override fun onReceivedError(
                                view: WebView?,
                                request: WebResourceRequest?,
                                error: WebResourceError?
                            ) {
                                super.onReceivedError(view, request, error)
                                if (request?.isForMainFrame == true) {
                                    pageError = error?.description?.toString()?.ifBlank {
                                        context.getString(R.string.dl_status_connection_lost)
                                    } ?: context.getString(R.string.dl_status_connection_lost)
                                }
                            }

                            override fun shouldInterceptRequest(
                                view: WebView?,
                                request: WebResourceRequest?
                            ): WebResourceResponse? {
                                val url = request?.url?.toString() ?: ""
                                if (currentAdBlockerEnabled && AdBlocker.isAdUrl(url)) {
                                    view?.post { blockedAdsCount++ }
                                    return AdBlocker.createEmptyResponse()
                                }
                                val sniffed = AdBlocker.sniffMediaLink(url)
                                if (sniffed != null) {
                                    view?.post {
                                        if (detectedLinks.none { it.url == sniffed.url }) {
                                            detectedLinks = (listOf(sniffed) + detectedLinks).take(30)
                                            snifferBannerDismissed = false
                                        }
                                    }
                                }
                                return super.shouldInterceptRequest(view, request)
                            }
                        }
                        lastLoadedUrl = currentUrl
                        loadUrl(currentUrl)
                        webViewInstance = this
                    }
                },
                update = { wv ->
                    if (currentUrl.isNotBlank() && currentUrl != lastLoadedUrl) {
                        lastLoadedUrl = currentUrl
                        wv.loadUrl(currentUrl)
                    }
                },
                onRelease = { wv ->
                    wv.stopLoading()
                    wv.setDownloadListener(null)
                    wv.webChromeClient = null
                    wv.webViewClient = WebViewClient()
                    (wv.parent as? ViewGroup)?.removeView(wv)
                    wv.destroy()
                    if (webViewInstance === wv) {
                        webViewInstance = null
                    }
                },
                modifier = Modifier.fillMaxSize()
            )
            }
        }
    }

    if (showSnifferDialog) {
        SniffedLinksDialog(
            links = detectedLinks,
            onPlay = { item ->
                showSnifferDialog = false
                viewModel.playVideo(item.typeLabel, item.url)
            },
            onCopy = { item ->
                clipboardManager.setText(AnnotatedString(item.url))
                viewModel.showToast(context.getString(R.string.fetcher_sniffer_copied_toast))
            },
            onDownload = { item ->
                viewModel.downloadUrl(item.url)
                showSnifferDialog = false
            },
            onClearAll = {
                detectedLinks = emptyList()
                showSnifferDialog = false
            },
            onDismiss = { showSnifferDialog = false }
        )
    }

    if (showHistoryDialog) {
        BrowserHistoryDialog(
            history = history,
            onNavigate = { url ->
                webUrl = url
                currentUrl = url
                pageError = null
                showHistoryDialog = false
            },
            onDeleteItem = { item -> viewModel.deleteBrowserHistoryItem(item.id) },
            onClearAll = { viewModel.clearBrowserHistory() },
            onDismiss = { showHistoryDialog = false }
        )
    }
}
