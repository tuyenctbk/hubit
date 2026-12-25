package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AccentOrange
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary

@Composable
fun BrowserHeaderCard(
    webUrl: String,
    onWebUrlChange: (String) -> Unit,
    onNavigate: () -> Unit,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onGoBack: () -> Unit,
    onGoForward: () -> Unit,
    onReload: () -> Unit,
    isCurrentBookmarked: Boolean,
    onToggleBookmark: () -> Unit,
    onShowHistory: () -> Unit,
    adBlockerEnabled: Boolean,
    blockedAdsCount: Int,
    onToggleAdBlocker: (Boolean) -> Unit,
    allBookmarks: List<Pair<String, String>>,
    activeUrl: String,
    onSelectBookmark: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = DarkSurface),
        shape = RoundedCornerShape(12.dp)
    ) {
        BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
            val isCompact = maxWidth < 580.dp
            Column(modifier = Modifier.padding(12.dp)) {
                if (isCompact) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedTextField(
                            value = webUrl,
                            onValueChange = onWebUrlChange,
                            placeholder = { Text(stringResource(R.string.fetcher_browser_url_placeholder), color = TextSecondary) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("browser_url_input"),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyanPrimary,
                                unfocusedBorderColor = DarkBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            )
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onNavigate,
                            colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.testTag("browser_go_button")
                        ) {
                            Text(stringResource(R.string.fetcher_btn_go), color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onGoBack, enabled = canGoBack) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = stringResource(R.string.fetcher_browser_back_cd),
                                    tint = if (canGoBack) TextPrimary else TextSecondary.copy(alpha = 0.4f)
                                )
                            }
                            IconButton(onClick = onGoForward, enabled = canGoForward) {
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = stringResource(R.string.fetcher_browser_forward_cd),
                                    tint = if (canGoForward) TextPrimary else TextSecondary.copy(alpha = 0.4f)
                                )
                            }
                            IconButton(onClick = onReload) {
                                Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.fetcher_browser_reload_cd), tint = TextPrimary)
                            }
                            IconButton(
                                onClick = onToggleBookmark,
                                enabled = activeUrl.isNotBlank(),
                                modifier = Modifier.testTag("browser_bookmark_button")
                            ) {
                                Icon(
                                    if (isCurrentBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                    contentDescription = stringResource(
                                        if (isCurrentBookmarked) R.string.fetcher_bookmark_remove_cd else R.string.fetcher_bookmark_add_cd
                                    ),
                                    tint = if (isCurrentBookmarked) AccentOrange else TextPrimary
                                )
                            }
                            IconButton(
                                onClick = onShowHistory,
                                modifier = Modifier.testTag("browser_history_button")
                            ) {
                                Icon(Icons.Default.History, contentDescription = stringResource(R.string.fetcher_history_btn), tint = TextPrimary)
                            }
                        }

                        AdBlockerControlsRow(
                            enabled = adBlockerEnabled,
                            blockedCount = blockedAdsCount,
                            showTitle = false,
                            onToggle = onToggleAdBlocker
                        )
                    }

                    if (allBookmarks.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))

                        BookmarkChipRow(
                            allBookmarks = allBookmarks,
                            activeUrl = activeUrl,
                            onSelect = onSelectBookmark
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onGoBack, enabled = canGoBack) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.fetcher_browser_back_cd),
                                tint = if (canGoBack) TextPrimary else TextSecondary.copy(alpha = 0.4f)
                            )
                        }
                        IconButton(onClick = onGoForward, enabled = canGoForward) {
                            Icon(
                                Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = stringResource(R.string.fetcher_browser_forward_cd),
                                tint = if (canGoForward) TextPrimary else TextSecondary.copy(alpha = 0.4f)
                            )
                        }
                        IconButton(onClick = onReload) {
                            Icon(Icons.Default.Refresh, contentDescription = stringResource(R.string.fetcher_browser_reload_cd), tint = TextPrimary)
                        }
                        OutlinedTextField(
                            value = webUrl,
                            onValueChange = onWebUrlChange,
                            placeholder = { Text(stringResource(R.string.fetcher_browser_url_placeholder), color = TextSecondary) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("browser_url_input"),
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = CyanPrimary,
                                unfocusedBorderColor = DarkBorder,
                                focusedTextColor = TextPrimary,
                                unfocusedTextColor = TextPrimary
                            )
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        IconButton(
                            onClick = onToggleBookmark,
                            enabled = activeUrl.isNotBlank(),
                            modifier = Modifier.testTag("browser_bookmark_button")
                        ) {
                            Icon(
                                if (isCurrentBookmarked) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = stringResource(
                                    if (isCurrentBookmarked) R.string.fetcher_bookmark_remove_cd else R.string.fetcher_bookmark_add_cd
                                ),
                                tint = if (isCurrentBookmarked) AccentOrange else TextPrimary
                            )
                        }
                        IconButton(
                            onClick = onShowHistory,
                            modifier = Modifier.testTag("browser_history_button")
                        ) {
                            Icon(Icons.Default.History, contentDescription = stringResource(R.string.fetcher_history_btn), tint = TextPrimary)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = onNavigate,
                            colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                            modifier = Modifier.testTag("browser_go_button")
                        ) {
                            Text(stringResource(R.string.fetcher_btn_go), color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = if (allBookmarks.isNotEmpty()) Arrangement.SpaceBetween else Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (allBookmarks.isNotEmpty()) {
                            BookmarkChipRow(
                                allBookmarks = allBookmarks,
                                activeUrl = activeUrl,
                                modifier = Modifier.weight(1f, fill = false),
                                onSelect = onSelectBookmark
                            )
                            Spacer(modifier = Modifier.width(16.dp))
                        }
                        AdBlockerControlsRow(
                            enabled = adBlockerEnabled,
                            blockedCount = blockedAdsCount,
                            showTitle = true,
                            onToggle = onToggleAdBlocker
                        )
                    }
                }
            }
        }
    }
}
