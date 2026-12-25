package com.example.hub

import android.net.Uri
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AspectRatio
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.FastRewind
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackGroup
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.example.R
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DarkBorder
import com.example.ui.theme.DarkCard
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.util.dpadFocusable
import com.example.ui.viewmodel.HubitViewModel
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

@OptIn(UnstableApi::class)
@Composable
fun ExoPlayerDialog(
    videoTitle: String,
    videoUrlOrPath: String,
    viewModel: HubitViewModel,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var isPlaying by remember { mutableStateOf(true) }
    var isBuffering by remember { mutableStateOf(true) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var currentPosition by remember { mutableFloatStateOf(0f) }
    var duration by remember { mutableFloatStateOf(1f) }
    var isLiveStream by remember { mutableStateOf(false) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }
    var subtitleEnabled by remember { mutableStateOf(true) }
    var hasSubtitleTracks by remember { mutableStateOf(false) }
    var hasAudioTracks by remember { mutableStateOf(false) }
    var audioTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var subtitleTracks by remember { mutableStateOf<List<TrackOption>>(emptyList()) }
    var showTracksDialog by remember { mutableStateOf(false) }
    var resizeMode by remember { mutableIntStateOf(AspectRatioFrameLayout.RESIZE_MODE_FIT) }
    var controlsVisible by remember { mutableStateOf(true) }
    var interactionTick by remember { mutableIntStateOf(0) }
    var hasAppliedResumeSeek by remember(videoUrlOrPath) { mutableStateOf(false) }
    val rootFocusRequester = remember { FocusRequester() }

    val trackSelector = remember { DefaultTrackSelector(context) }

    val exoPlayer = remember(videoUrlOrPath) {
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()
        ExoPlayer.Builder(context)
            .setAudioAttributes(audioAttributes, true)
            .setTrackSelector(trackSelector)
            .build()
            .apply {
                val mediaItem = buildMediaItem(videoUrlOrPath)
                setMediaItem(mediaItem)
                prepare()
                playWhenReady = true
            }
    }

    // Apply real subtitle track selection via DefaultTrackSelector
    LaunchedEffect(subtitleEnabled, trackSelector) {
        trackSelector.parameters = trackSelector.parameters
            .buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !subtitleEnabled)
            .build()
    }

    // Auto-hide controls after 4 seconds while actively playing and no error
    LaunchedEffect(controlsVisible, isPlaying, isBuffering, errorMessage, interactionTick) {
        if (controlsVisible && isPlaying && !isBuffering && errorMessage == null) {
            delay(4000)
            controlsVisible = false
        }
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
                if (!playing) controlsVisible = true
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                isBuffering = playbackState == Player.STATE_BUFFERING
                if (playbackState == Player.STATE_READY) {
                    errorMessage = null
                    isLiveStream = exoPlayer.isCurrentMediaItemLive
                    if (!hasAppliedResumeSeek && !isLiveStream) {
                        val dur = exoPlayer.duration
                        if (dur != C.TIME_UNSET && dur > 15_000L) {
                            val savedPos = viewModel.getPlaybackPosition(videoUrlOrPath)
                            if (savedPos in 5_000L..(dur - 10_000L)) {
                                exoPlayer.seekTo(savedPos)
                                currentPosition = savedPos.toFloat()
                                viewModel.showToast(
                                    context.getString(R.string.player_resumed_position_toast, formatTime(savedPos))
                                )
                            }
                            hasAppliedResumeSeek = true
                        }
                    }
                }
                if (playbackState == Player.STATE_ENDED) {
                    controlsVisible = true
                    if (!isLiveStream) {
                        viewModel.clearPlaybackPosition(videoUrlOrPath)
                    }
                }
            }

            override fun onTracksChanged(tracks: Tracks) {
                val parsedAudio = mutableListOf<TrackOption>()
                val parsedSubs = mutableListOf<TrackOption>()
                tracks.groups.forEach { group ->
                    if (group.type == C.TRACK_TYPE_AUDIO) {
                        for (i in 0 until group.length) {
                            if (group.isTrackSupported(i)) {
                                val fmt = group.getTrackFormat(i)
                                parsedAudio.add(
                                    TrackOption(
                                        group = group.mediaTrackGroup,
                                        trackIndex = i,
                                        label = buildTrackLabel(fmt.language, fmt.label, parsedAudio.size + 1, context),
                                        isSelected = group.isTrackSelected(i)
                                    )
                                )
                            }
                        }
                    } else if (group.type == C.TRACK_TYPE_TEXT) {
                        for (i in 0 until group.length) {
                            if (group.isTrackSupported(i)) {
                                val fmt = group.getTrackFormat(i)
                                parsedSubs.add(
                                    TrackOption(
                                        group = group.mediaTrackGroup,
                                        trackIndex = i,
                                        label = buildTrackLabel(fmt.language, fmt.label, parsedSubs.size + 1, context),
                                        isSelected = group.isTrackSelected(i)
                                    )
                                )
                            }
                        }
                    }
                }
                audioTracks = parsedAudio
                subtitleTracks = parsedSubs
                hasAudioTracks = parsedAudio.isNotEmpty()
                hasSubtitleTracks = parsedSubs.isNotEmpty()
            }

            override fun onPlayerError(error: PlaybackException) {
                isBuffering = false
                controlsVisible = true
                errorMessage = error.localizedMessage ?: context.getString(R.string.player_error_default)
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            if (!exoPlayer.isCurrentMediaItemLive) {
                val dur = exoPlayer.duration
                val pos = exoPlayer.currentPosition
                if (exoPlayer.playbackState == Player.STATE_ENDED || (dur > 0L && pos >= dur - 10_000L)) {
                    viewModel.clearPlaybackPosition(videoUrlOrPath)
                } else if (dur > 15_000L && pos >= 5_000L) {
                    viewModel.savePlaybackPosition(videoUrlOrPath, pos, dur)
                }
            }
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(exoPlayer, videoUrlOrPath) {
        var saveTick = 0
        while (true) {
            val dur = exoPlayer.duration
            val live = exoPlayer.isCurrentMediaItemLive
            if (dur != C.TIME_UNSET && dur > 0) {
                duration = dur.toFloat()
                currentPosition = exoPlayer.currentPosition.toFloat()
                if (!live && exoPlayer.isPlaying && dur > 15_000L) {
                    saveTick++
                    if (saveTick >= 10) {
                        saveTick = 0
                        viewModel.savePlaybackPosition(videoUrlOrPath, exoPlayer.currentPosition, dur)
                    }
                }
            }
            isLiveStream = live
            delay(500)
        }
    }

    val toggleSubtitles: () -> Unit = {
        showTracksDialog = true
    }

    val cycleResizeMode: () -> Unit = {
        interactionTick++
        resizeMode = when (resizeMode) {
            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            AspectRatioFrameLayout.RESIZE_MODE_FILL -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
        val modeLabel = when (resizeMode) {
            AspectRatioFrameLayout.RESIZE_MODE_FILL -> context.getString(R.string.player_aspect_fill)
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> context.getString(R.string.player_aspect_zoom)
            else -> context.getString(R.string.player_aspect_fit)
        }
        viewModel.showToast(modeLabel)
    }

    LaunchedEffect(controlsVisible, showTracksDialog) {
        if (!controlsVisible && !showTracksDialog) {
            runCatching { rootFocusRequester.requestFocus() }
        }
    }

    val retryPlayback: () -> Unit = {
        errorMessage = null
        isBuffering = true
        exoPlayer.setMediaItem(buildMediaItem(videoUrlOrPath))
        exoPlayer.prepare()
        exoPlayer.playWhenReady = true
    }

    LaunchedEffect(exoPlayer) {
        viewModel.remoteCommand.collect { command ->
            controlsVisible = true
            interactionTick++
            when (command) {
                "ENTER" -> {
                    if (errorMessage != null) {
                        retryPlayback()
                    } else if (exoPlayer.isPlaying) {
                        exoPlayer.pause()
                        viewModel.showToast(context.getString(R.string.player_paused_toast))
                    } else {
                        exoPlayer.play()
                        viewModel.showToast(context.getString(R.string.player_resumed_toast))
                    }
                }
                "LEFT" -> {
                    if (!isLiveStream) {
                        val newPos = (exoPlayer.currentPosition - 10000).coerceAtLeast(0)
                        exoPlayer.seekTo(newPos)
                        viewModel.showToast(context.getString(R.string.player_rewind_toast))
                    }
                }
                "RIGHT" -> {
                    if (!isLiveStream && exoPlayer.duration > 0) {
                        val newPos = (exoPlayer.currentPosition + 10000).coerceAtMost(exoPlayer.duration)
                        exoPlayer.seekTo(newPos)
                        viewModel.showToast(context.getString(R.string.player_forward_toast))
                    }
                }
                "UP" -> {
                    playbackSpeed = (playbackSpeed + 0.25f).coerceAtMost(2.0f)
                    exoPlayer.setPlaybackSpeed(playbackSpeed)
                    viewModel.showToast(context.getString(R.string.player_speed_toast, playbackSpeed))
                }
                "DOWN" -> {
                    playbackSpeed = (playbackSpeed - 0.25f).coerceAtLeast(0.5f)
                    exoPlayer.setPlaybackSpeed(playbackSpeed)
                    viewModel.showToast(context.getString(R.string.player_speed_toast, playbackSpeed))
                }
                "BACK", "HOME" -> {
                    onDismiss()
                }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .focusRequester(rootFocusRequester)
                .focusable()
                .onPreviewKeyEvent { event ->
                    val native = event.nativeKeyEvent
                    if (native.action != KeyEvent.ACTION_DOWN) return@onPreviewKeyEvent false
                    when (native.keyCode) {
                        KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                            controlsVisible = true
                            interactionTick++
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            true
                        }
                        KeyEvent.KEYCODE_MEDIA_PLAY -> {
                            controlsVisible = true
                            interactionTick++
                            exoPlayer.play()
                            true
                        }
                        KeyEvent.KEYCODE_MEDIA_PAUSE -> {
                            controlsVisible = true
                            interactionTick++
                            exoPlayer.pause()
                            true
                        }
                        KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                            if (!isLiveStream && exoPlayer.duration > 0) {
                                controlsVisible = true
                                interactionTick++
                                exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(exoPlayer.duration))
                                viewModel.showToast(context.getString(R.string.player_forward_toast))
                            }
                            true
                        }
                        KeyEvent.KEYCODE_MEDIA_REWIND -> {
                            if (!isLiveStream) {
                                controlsVisible = true
                                interactionTick++
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                viewModel.showToast(context.getString(R.string.player_rewind_toast))
                            }
                            true
                        }
                        KeyEvent.KEYCODE_BACK, KeyEvent.KEYCODE_ESCAPE -> {
                            if (showTracksDialog) {
                                showTracksDialog = false
                            } else {
                                onDismiss()
                            }
                            true
                        }
                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                            if (!controlsVisible && !isLiveStream) {
                                interactionTick++
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                                controlsVisible = true
                                viewModel.showToast(context.getString(R.string.player_rewind_toast))
                                true
                            } else {
                                interactionTick++
                                false
                            }
                        }
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            if (!controlsVisible && !isLiveStream && exoPlayer.duration > 0) {
                                interactionTick++
                                exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(exoPlayer.duration))
                                controlsVisible = true
                                viewModel.showToast(context.getString(R.string.player_forward_toast))
                                true
                            } else {
                                interactionTick++
                                false
                            }
                        }
                        KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN -> {
                            if (!controlsVisible) {
                                controlsVisible = true
                                interactionTick++
                                true
                            } else {
                                interactionTick++
                                false
                            }
                        }
                        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER, KeyEvent.KEYCODE_SPACE -> {
                            if (!controlsVisible) {
                                controlsVisible = true
                                interactionTick++
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                                true
                            } else {
                                interactionTick++
                                false
                            }
                        }
                        else -> false
                    }
                }
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) {
                    controlsVisible = !controlsVisible
                    if (controlsVisible) interactionTick++
                }
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                        this.resizeMode = resizeMode
                    }
                },
                update = { pv ->
                    if (pv.player !== exoPlayer) {
                        pv.player = exoPlayer
                    }
                    pv.resizeMode = resizeMode
                },
                modifier = Modifier.fillMaxSize()
            )

            // Buffering indicator
            if (isBuffering && errorMessage == null) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .background(Color.Black.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    CircularProgressIndicator(color = CyanPrimary, modifier = Modifier.size(36.dp))
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = stringResource(R.string.player_buffering),
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            // Real Playback Error Card with Retry & Close
            errorMessage?.let { msg ->
                Card(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(24.dp),
                    colors = CardDefaults.cardColors(containerColor = DarkSurface),
                    shape = RoundedCornerShape(16.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, DarkBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = Color(0xFFEF4444),
                            modifier = Modifier.size(44.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = stringResource(R.string.player_error_title),
                            color = TextPrimary,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = msg,
                            color = TextSecondary,
                            fontSize = 13.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(18.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            Button(
                                onClick = retryPlayback,
                                colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                                modifier = Modifier
                                    .testTag("player_retry_button")
                                    .dpadFocusable(shape = RoundedCornerShape(10.dp))
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_retry), color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .testTag("player_error_close_button")
                                    .dpadFocusable(shape = RoundedCornerShape(10.dp))
                            ) {
                                Text(stringResource(R.string.action_close), color = TextPrimary)
                            }
                        }
                    }
                }
            }

            // Top Header Bar
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.TopCenter)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.72f))
                        .padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.player_title_label),
                            color = CyanPrimary,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = videoTitle,
                            color = Color.White,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .testTag("player_close_button")
                            .background(Color.White.copy(alpha = 0.2f), CircleShape)
                            .dpadFocusable(shape = CircleShape)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = stringResource(R.string.action_close),
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }

            // Bottom Controller Bar
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.85f))
                        .padding(horizontal = 20.dp, vertical = 16.dp)
                ) {
                    if (!isLiveStream && duration > 1f) {
                        Slider(
                            value = currentPosition.coerceIn(0f, duration),
                            onValueChange = {
                                interactionTick++
                                currentPosition = it
                                exoPlayer.seekTo(it.toLong())
                            },
                            valueRange = 0f..duration.coerceAtLeast(1f),
                            colors = SliderDefaults.colors(
                                thumbColor = CyanPrimary,
                                activeTrackColor = CyanPrimary,
                                inactiveTrackColor = Color.Gray
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatTime(currentPosition.toLong()),
                                color = Color.LightGray,
                                fontSize = 12.sp
                            )
                            Text(
                                text = formatTime(duration.toLong()),
                                color = Color.LightGray,
                                fontSize = 12.sp
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                    } else if (isLiveStream) {
                        Surface(
                            color = Color(0xFFDC2626),
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.padding(bottom = 10.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.player_live_badge),
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                        val isCompact = maxWidth < 420.dp
                        val btnSpacing = if (isCompact) 6.dp else 16.dp

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = {
                                    interactionTick++
                                    if (!isLiveStream) {
                                        val newPos = (exoPlayer.currentPosition - 10000).coerceAtLeast(0)
                                        exoPlayer.seekTo(newPos)
                                    }
                                },
                                enabled = !isLiveStream,
                                modifier = Modifier
                                    .testTag("player_rewind_button")
                                    .background(Color.White.copy(alpha = 0.15f), CircleShape)
                                    .dpadFocusable(shape = CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FastRewind,
                                    contentDescription = stringResource(R.string.player_rewind_cd),
                                    tint = if (!isLiveStream) Color.White else Color.Gray,
                                    modifier = Modifier.size(if (isCompact) 20.dp else 24.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(btnSpacing))

                            IconButton(
                                onClick = {
                                    interactionTick++
                                    if (isPlaying) exoPlayer.pause() else exoPlayer.play()
                                },
                                modifier = Modifier
                                    .testTag("player_play_pause_button")
                                    .background(CyanPrimary, CircleShape)
                                    .size(if (isCompact) 52.dp else 56.dp)
                                    .dpadFocusable(shape = CircleShape)
                            ) {
                                Icon(
                                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                                    contentDescription = stringResource(R.string.player_play_pause_cd),
                                    tint = Color.Black,
                                    modifier = Modifier.size(if (isCompact) 26.dp else 30.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(btnSpacing))

                            IconButton(
                                onClick = {
                                    interactionTick++
                                    if (!isLiveStream && exoPlayer.duration > 0) {
                                        val newPos = (exoPlayer.currentPosition + 10000).coerceAtMost(exoPlayer.duration)
                                        exoPlayer.seekTo(newPos)
                                    }
                                },
                                enabled = !isLiveStream,
                                modifier = Modifier
                                    .testTag("player_forward_button")
                                    .background(Color.White.copy(alpha = 0.15f), CircleShape)
                                    .dpadFocusable(shape = CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FastForward,
                                    contentDescription = stringResource(R.string.player_forward_cd),
                                    tint = if (!isLiveStream) Color.White else Color.Gray,
                                    modifier = Modifier.size(if (isCompact) 20.dp else 24.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(if (isCompact) 8.dp else 24.dp))

                            Surface(
                                onClick = {
                                    interactionTick++
                                    playbackSpeed = when (playbackSpeed) {
                                        1.0f -> 1.25f
                                        1.25f -> 1.5f
                                        1.5f -> 2.0f
                                        else -> 1.0f
                                    }
                                    exoPlayer.setPlaybackSpeed(playbackSpeed)
                                },
                                shape = RoundedCornerShape(20.dp),
                                color = Color.White.copy(alpha = 0.15f),
                                modifier = Modifier
                                    .testTag("player_speed_button")
                                    .dpadFocusable(shape = RoundedCornerShape(20.dp))
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = if (isCompact) 12.dp else 16.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${playbackSpeed}x",
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = if (isCompact) 12.sp else 14.sp
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(btnSpacing))

                            IconButton(
                                onClick = cycleResizeMode,
                                modifier = Modifier
                                    .testTag("player_aspect_button")
                                    .background(Color.White.copy(alpha = 0.15f), CircleShape)
                                    .dpadFocusable(shape = CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AspectRatio,
                                    contentDescription = stringResource(R.string.player_aspect_cd),
                                    tint = if (resizeMode != AspectRatioFrameLayout.RESIZE_MODE_FIT) CyanPrimary else Color.White,
                                    modifier = Modifier.size(if (isCompact) 20.dp else 22.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(btnSpacing))

                            IconButton(
                                onClick = {
                                    interactionTick++
                                    toggleSubtitles()
                                },
                                modifier = Modifier
                                    .testTag("player_subtitles_button")
                                    .background(
                                        if ((subtitleEnabled && hasSubtitleTracks) || audioTracks.size > 1) CyanPrimary.copy(alpha = 0.3f)
                                        else Color.White.copy(alpha = 0.15f),
                                        CircleShape
                                    )
                                    .dpadFocusable(shape = CircleShape)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Subtitles,
                                    contentDescription = stringResource(R.string.player_tracks_cd),
                                    tint = if (subtitleEnabled && hasSubtitleTracks) CyanPrimary else Color.White,
                                    modifier = Modifier.size(if (isCompact) 20.dp else 22.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showTracksDialog) {
        TrackSelectorDialog(
            audioTracks = audioTracks,
            subtitleTracks = subtitleTracks,
            subtitleEnabled = subtitleEnabled,
            onSelectAudio = { option ->
                trackSelector.parameters = trackSelector.parameters
                    .buildUpon()
                    .setOverrideForType(TrackSelectionOverride(option.group, option.trackIndex))
                    .build()
                viewModel.showToast(context.getString(R.string.player_tracks_selected_toast))
                showTracksDialog = false
            },
            onSelectSubtitle = { option ->
                subtitleEnabled = true
                trackSelector.parameters = trackSelector.parameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                    .setOverrideForType(TrackSelectionOverride(option.group, option.trackIndex))
                    .build()
                viewModel.showToast(context.getString(R.string.player_tracks_selected_toast))
                showTracksDialog = false
            },
            onDisableSubtitles = {
                subtitleEnabled = false
                trackSelector.parameters = trackSelector.parameters
                    .buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
                    .clearOverridesOfType(C.TRACK_TYPE_TEXT)
                    .build()
                viewModel.showToast(context.getString(R.string.player_subtitles_off))
                showTracksDialog = false
            },
            onDismiss = { showTracksDialog = false }
        )
    }
}

@OptIn(UnstableApi::class)
private data class TrackOption(
    val group: TrackGroup,
    val trackIndex: Int,
    val label: String,
    val isSelected: Boolean
)

private fun buildTrackLabel(
    language: String?,
    rawLabel: String?,
    fallbackIndex: Int,
    context: android.content.Context
): String {
    val cleanLabel = rawLabel?.trim().orEmpty()
    val cleanLang = language?.takeIf { it.isNotBlank() && it != C.LANGUAGE_UNDETERMINED }
        ?.let { Locale.forLanguageTag(it).displayLanguage.ifBlank { it.uppercase() } }
        .orEmpty()
    return when {
        cleanLabel.isNotEmpty() && cleanLang.isNotEmpty() && !cleanLabel.contains(cleanLang, ignoreCase = true) ->
            "$cleanLabel ($cleanLang)"
        cleanLabel.isNotEmpty() -> cleanLabel
        cleanLang.isNotEmpty() -> cleanLang
        else -> context.getString(R.string.player_tracks_default, fallbackIndex)
    }
}

@OptIn(UnstableApi::class)
@Composable
private fun TrackSelectorDialog(
    audioTracks: List<TrackOption>,
    subtitleTracks: List<TrackOption>,
    subtitleEnabled: Boolean,
    onSelectAudio: (TrackOption) -> Unit,
    onSelectSubtitle: (TrackOption) -> Unit,
    onDisableSubtitles: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        titleContentColor = TextPrimary,
        shape = RoundedCornerShape(18.dp),
        title = {
            Text(stringResource(R.string.player_tracks_title), fontWeight = FontWeight.Bold, color = TextPrimary)
        },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Audiotrack, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.player_tracks_audio_header), color = CyanPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
                if (audioTracks.isEmpty()) {
                    item {
                        Text(stringResource(R.string.player_tracks_none), color = TextSecondary, fontSize = 12.sp)
                    }
                } else {
                    items(audioTracks) { opt ->
                        TrackRowItem(label = opt.label, selected = opt.isSelected, onClick = { onSelectAudio(opt) })
                    }
                }

                item {
                    HorizontalDivider(color = DarkBorder, modifier = Modifier.padding(vertical = 6.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Subtitles, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(stringResource(R.string.player_tracks_subtitle_header), color = CyanPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }
                item {
                    TrackRowItem(
                        label = stringResource(R.string.player_tracks_off),
                        selected = !subtitleEnabled || subtitleTracks.none { it.isSelected },
                        onClick = onDisableSubtitles
                    )
                }
                if (subtitleTracks.isEmpty()) {
                    item {
                        Text(stringResource(R.string.player_tracks_none), color = TextSecondary, fontSize = 12.sp)
                    }
                } else {
                    items(subtitleTracks) { opt ->
                        TrackRowItem(
                            label = opt.label,
                            selected = subtitleEnabled && opt.isSelected,
                            onClick = { onSelectSubtitle(opt) }
                        )
                    }
                }
            }
        },
        confirmButton = {
            OutlinedButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close), color = TextPrimary)
            }
        }
    )
}

@Composable
private fun TrackRowItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) CyanPrimary.copy(alpha = 0.2f) else DarkCard,
        modifier = Modifier
            .fillMaxWidth()
            .dpadFocusable(shape = RoundedCornerShape(10.dp))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                color = if (selected) CyanPrimary else TextPrimary,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                fontSize = 13.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (selected) {
                Icon(Icons.Default.Check, contentDescription = null, tint = CyanPrimary, modifier = Modifier.size(18.dp))
            }
        }
    }
}

private fun buildMediaItem(videoUrlOrPath: String): MediaItem {
    val isRemote = videoUrlOrPath.startsWith("http://", ignoreCase = true) ||
        videoUrlOrPath.startsWith("https://", ignoreCase = true)
    val isUriScheme = videoUrlOrPath.startsWith("content://", ignoreCase = true) ||
        videoUrlOrPath.startsWith("file://", ignoreCase = true)
    return when {
        isRemote -> {
            val builder = MediaItem.Builder().setUri(videoUrlOrPath)
            if (videoUrlOrPath.contains(".m3u8", ignoreCase = true)) {
                builder.setMimeType(androidx.media3.common.MimeTypes.APPLICATION_M3U8)
            }
            builder.build()
        }
        isUriScheme -> MediaItem.fromUri(Uri.parse(videoUrlOrPath))
        else -> MediaItem.fromUri(Uri.fromFile(File(videoUrlOrPath)))
    }
}

internal fun formatTime(millis: Long): String {
    val totalSeconds = (millis / 1000).coerceAtLeast(0)
    val hours = totalSeconds / 3600
    val minutes = (totalSeconds % 3600) / 60
    val seconds = totalSeconds % 60
    return if (hours > 0) {
        String.format(Locale.US, "%02d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
