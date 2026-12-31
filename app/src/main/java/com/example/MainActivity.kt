package com.example

import com.example.review.InAppReviewAndShareManager

import com.example.update.InAppUpdateController
import com.example.update.InAppUpdateHost

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.core.content.ContextCompat
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.AppSettingsManager
import com.example.hub.ExoPlayerDialog
import com.example.ui.screens.BridgeScreen
import com.example.ui.screens.FetcherScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.HubScreen
import com.example.ui.screens.OptimizerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.theme.CyanPrimary
import com.example.ui.theme.DarkBackground
import com.example.ui.theme.DarkSurface
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.util.dpadFocusable
import com.example.ui.viewmodel.HubitViewModel

class MainActivity : ComponentActivity() {
    private lateinit var inAppReviewAndShareManager: InAppReviewAndShareManager

    private lateinit var inAppUpdateController: InAppUpdateController

    private val inAppUpdateLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        inAppUpdateController.handleActivityResult(result.resultCode)
    }


    private val viewModel: HubitViewModel by viewModels()

    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(AppSettingsManager.wrapContextWithLocale(newBase))
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        inAppReviewAndShareManager = InAppReviewAndShareManager(this).also {
            it.recordAppLaunch()
        }
        inAppUpdateController = InAppUpdateController(this).also {
            it.attach(inAppUpdateLauncher)
        }
        inAppUpdateController.checkForUpdates(manual = false, autoLaunchFlow = true)
        enableEdgeToEdge()

        val handledShareOnLaunch = if (savedInstanceState == null) {
            viewModel.handleSharedIntent(intent)
        } else {
            false
        }

        setContent {
            InAppUpdateHost(controller = inAppUpdateController) {

            MyApplicationTheme {
                var showSplash by rememberSaveable { mutableStateOf(!handledShareOnLaunch) }

                if (showSplash) {
                    SplashScreen(
                        onSplashFinished = { showSplash = false }
                    )
                } else {
                    HubitAppContent(viewModel)
                }
            }
        
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        viewModel.handleSharedIntent(intent)
    }

    override fun onResume() {
        super.onResume()
        if (::inAppUpdateController.isInitialized) inAppUpdateController.resumeStalledUpdateIfNeeded()
        viewModel.onAppResumed()
    }

    override fun onStart() {
        super.onStart()
        if (::inAppUpdateController.isInitialized) inAppUpdateController.onStart()
    }

    override fun onStop() {
        if (::inAppUpdateController.isInitialized) inAppUpdateController.onStop()
        super.onStop()
    }

    override fun onDestroy() {
        if (::inAppUpdateController.isInitialized) inAppUpdateController.onDestroy()
        super.onDestroy()
    }
}

@Composable
fun HubitAppContent(viewModel: HubitViewModel) {
    val context = LocalContext.current
    val selectedTab by viewModel.selectedTab.collectAsState()
    val activeVideo by viewModel.activeVideoToPlay.collectAsState()
    val toastMessage by viewModel.toastMessage.collectAsState()
    val showInstallPermissionDialog by viewModel.showInstallPermissionDialog.collectAsState()

    var showExitDialog by remember { mutableStateOf(false) }

    val notificationPermissionsNeeded = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    var hasNotificationPermission by remember {
        mutableStateOf(
            !notificationPermissionsNeeded ||
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        )
    }
    var notifPromptDismissed by rememberSaveable { mutableStateOf(false) }
    val notificationLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotificationPermission = granted
        if (!granted) notifPromptDismissed = true
    }

    val mediaPermissions = remember {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO,
                Manifest.permission.READ_MEDIA_IMAGES
            )
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }
    var hasMediaPermission by remember {
        mutableStateOf(
            mediaPermissions.all {
                ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
            }
        )
    }
    var mediaPromptDismissed by rememberSaveable { mutableStateOf(false) }
    val mediaLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasMediaPermission = results.values.all { it }
        if (!hasMediaPermission) mediaPromptDismissed = true
    }

    BackHandler(enabled = true) {
        if (activeVideo != null) {
            viewModel.dismissVideoPlayer()
        } else if (selectedTab != 0) {
            viewModel.selectTab(0)
        } else {
            showExitDialog = true
        }
    }

    // Handle global remote navigation keys when ExoPlayer is not open
    LaunchedEffect(Unit) {
        viewModel.remoteCommand.collect { command ->
            if (viewModel.activeVideoToPlay.value != null) return@collect
            when (command) {
                "HOME" -> {
                    showExitDialog = false
                    viewModel.selectTab(0)
                }
                "BACK" -> {
                    if (showExitDialog) {
                        showExitDialog = false
                    } else if (viewModel.selectedTab.value != 0) {
                        viewModel.selectTab(0)
                    }
                }
                "MENU" -> {
                    val current = viewModel.selectedTab.value
                    viewModel.selectTab(if (current == 5) 1 else 5)
                }
            }
        }
    }

    LaunchedEffect(toastMessage) {
        toastMessage?.let {
            Toast.makeText(context, it, Toast.LENGTH_SHORT).show()
            viewModel.clearToast()
        }
    }

    LaunchedEffect(Unit) {
        viewModel.recreateActivityEvent.collect {
            (context as? ComponentActivity)?.recreate()
        }
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasNotificationPermission = !notificationPermissionsNeeded ||
                    ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
                hasMediaPermission = mediaPermissions.all {
                    ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val tabs = listOf(
        NavigationTab(0, stringResource(R.string.nav_home), Icons.Default.Home, "nav_tab_home"),
        NavigationTab(1, stringResource(R.string.nav_bridge), Icons.Default.Share, "nav_tab_bridge"),
        NavigationTab(2, stringResource(R.string.nav_fetcher), Icons.Default.Download, "nav_tab_fetcher"),
        NavigationTab(3, stringResource(R.string.nav_hub), Icons.Default.Folder, "nav_tab_hub"),
        NavigationTab(4, stringResource(R.string.nav_optimizer), Icons.Default.Speed, "nav_tab_optimizer"),
        NavigationTab(5, stringResource(R.string.nav_settings), Icons.Default.Settings, "nav_tab_settings")
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWideScreen = maxWidth >= 600.dp

        Scaffold(
            containerColor = DarkBackground,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!isWideScreen) {
                    NavigationBar(
                        containerColor = DarkSurface,
                        contentColor = TextPrimary
                    ) {
                        tabs.forEach { tab ->
                            NavigationBarItem(
                                selected = selectedTab == tab.index,
                                onClick = { viewModel.selectTab(tab.index) },
                                alwaysShowLabel = false,
                                icon = { Icon(tab.icon, contentDescription = tab.title) },
                                label = {
                                    Text(
                                        text = tab.title,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier
                                    .testTag(tab.testTag)
                                    .dpadFocusable(shape = RoundedCornerShape(16.dp)),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = Color.Black,
                                    selectedTextColor = CyanPrimary,
                                    indicatorColor = CyanPrimary,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isWideScreen) {
                    NavigationRail(
                        containerColor = DarkSurface,
                        contentColor = TextPrimary,
                        header = {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(vertical = 12.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = CyanPrimary,
                                    modifier = Modifier.size(44.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("H!", color = Color.Black, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(stringResource(R.string.app_name), color = CyanPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp)
                            }
                        },
                        modifier = Modifier
                            .fillMaxHeight()
                            .verticalScroll(rememberScrollState())
                    ) {
                        tabs.forEach { tab ->
                            NavigationRailItem(
                                selected = selectedTab == tab.index,
                                onClick = { viewModel.selectTab(tab.index) },
                                icon = { Icon(tab.icon, contentDescription = tab.title) },
                                label = {
                                    Text(
                                        text = tab.title,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                modifier = Modifier
                                    .testTag(tab.testTag)
                                    .dpadFocusable(shape = RoundedCornerShape(16.dp)),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = Color.Black,
                                    selectedTextColor = CyanPrimary,
                                    indicatorColor = CyanPrimary,
                                    unselectedIconColor = TextSecondary,
                                    unselectedTextColor = TextSecondary
                                )
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 1280.dp)
                    ) {
                        if (selectedTab == 2 && !hasNotificationPermission && !notifPromptDismissed) {
                            PermissionBanner(
                                message = stringResource(R.string.perm_notification_banner),
                                onAllow = {
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                        notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                },
                                onOpenSettings = {
                                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                    runCatching { context.startActivity(intent) }
                                },
                                onDismiss = { notifPromptDismissed = true },
                                testTagPrefix = "notif_perm"
                            )
                        } else if (selectedTab == 3 && !hasMediaPermission && !mediaPromptDismissed) {
                            PermissionBanner(
                                message = stringResource(R.string.perm_media_banner),
                                onAllow = { mediaLauncher.launch(mediaPermissions) },
                                onOpenSettings = {
                                    val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                                        data = Uri.parse("package:${context.packageName}")
                                    }
                                    runCatching { context.startActivity(intent) }
                                },
                                onDismiss = { mediaPromptDismissed = true },
                                testTagPrefix = "media_perm"
                            )
                        }

                        Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                            AnimatedContent(
                                targetState = selectedTab,
                                transitionSpec = {
                                    if (targetState > initialState) {
                                        (slideInHorizontally { width -> width / 4 } + fadeIn(animationSpec = tween(250))) togetherWith
                                            (slideOutHorizontally { width -> -width / 4 } + fadeOut(animationSpec = tween(200)))
                                    } else {
                                        (slideInHorizontally { width -> -width / 4 } + fadeIn(animationSpec = tween(250))) togetherWith
                                            (slideOutHorizontally { width -> width / 4 } + fadeOut(animationSpec = tween(200)))
                                    }
                                },
                                label = "TabContentAnimation"
                            ) { targetTab ->
                                when (targetTab) {
                                    0 -> HomeScreen(viewModel, onNavigateTab = { viewModel.selectTab(it) })
                                    1 -> BridgeScreen(
                                        viewModel = viewModel,
                                        onOpenUrlInBrowser = { url -> viewModel.openUrlInFetcherBrowser(url) }
                                    )
                                    2 -> FetcherScreen(viewModel)
                                    3 -> HubScreen(viewModel)
                                    4 -> OptimizerScreen(viewModel)
                                    5 -> SettingsScreen(viewModel)
                                }
                            }
                        }
                    }
                }
            }
        }

        activeVideo?.let { (title, pathOrUrl) ->
            ExoPlayerDialog(
                videoTitle = title,
                videoUrlOrPath = pathOrUrl,
                viewModel = viewModel,
                onDismiss = { viewModel.dismissVideoPlayer() }
            )
        }

        if (showExitDialog) {
            AlertDialog(
                onDismissRequest = { showExitDialog = false },
                containerColor = DarkSurface,
                titleContentColor = TextPrimary,
                textContentColor = TextSecondary,
                shape = RoundedCornerShape(18.dp),
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = CircleShape,
                            color = CyanPrimary,
                            modifier = Modifier.size(32.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text("H!", color = Color.Black, fontWeight = FontWeight.Black, fontSize = 14.sp)
                            }
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.exit_dialog_title),
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = TextPrimary
                        )
                    }
                },
                text = {
                    Text(
                        text = stringResource(R.string.exit_dialog_message),
                        fontSize = 14.sp,
                        color = TextSecondary
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showExitDialog = false
                            viewModel.performExitCleanupIfEnabled {
                                (context as? ComponentActivity)?.finish()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFEF4444)),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .testTag("exit_confirm_button")
                            .dpadFocusable(shape = RoundedCornerShape(10.dp))
                    ) {
                        Text(stringResource(R.string.exit_dialog_confirm), color = Color.White, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    OutlinedButton(
                        onClick = { showExitDialog = false },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .testTag("exit_cancel_button")
                            .dpadFocusable(shape = RoundedCornerShape(10.dp))
                    ) {
                        Text(stringResource(R.string.exit_dialog_cancel), color = TextPrimary)
                    }
                }
            )
        }

        if (showInstallPermissionDialog) {
            AlertDialog(
                onDismissRequest = { viewModel.dismissInstallPermissionDialog() },
                containerColor = DarkSurface,
                shape = RoundedCornerShape(16.dp),
                title = {
                    Text(
                        text = stringResource(R.string.hub_install_permission_title),
                        color = TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                },
                text = {
                    Text(
                        text = stringResource(R.string.hub_install_permission_msg),
                        color = TextSecondary,
                        fontSize = 14.sp
                    )
                },
                confirmButton = {
                    Button(
                        onClick = { viewModel.openInstallPermissionSettings() },
                        colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .testTag("install_perm_open_settings_button")
                            .dpadFocusable(shape = RoundedCornerShape(10.dp))
                    ) {
                        Text(stringResource(R.string.hub_install_permission_btn), color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                },
                dismissButton = {
                    OutlinedButton(
                        onClick = { viewModel.dismissInstallPermissionDialog() },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.dpadFocusable(shape = RoundedCornerShape(10.dp))
                    ) {
                        Text(stringResource(R.string.action_cancel), color = TextPrimary)
                    }
                }
            )
        }
    }
}

@Composable
private fun PermissionBanner(
    message: String,
    onAllow: () -> Unit,
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit,
    testTagPrefix: String
) {
    Surface(
        color = DarkSurface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp, vertical = 8.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            if (maxWidth < 520.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = message,
                        color = TextPrimary,
                        fontSize = 12.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = onOpenSettings,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .testTag("${testTagPrefix}_settings_button")
                                .dpadFocusable(shape = RoundedCornerShape(8.dp))
                        ) {
                            Text(stringResource(R.string.perm_open_settings_btn), color = TextSecondary, fontSize = 11.sp, maxLines = 1)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        OutlinedButton(
                            onClick = onDismiss,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .testTag("${testTagPrefix}_dismiss_button")
                                .dpadFocusable(shape = RoundedCornerShape(8.dp))
                        ) {
                            Text(stringResource(R.string.action_close), color = TextSecondary, fontSize = 11.sp, maxLines = 1)
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Button(
                            onClick = onAllow,
                            colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .testTag("${testTagPrefix}_allow_button")
                                .dpadFocusable(shape = RoundedCornerShape(8.dp))
                        ) {
                            Text(stringResource(R.string.perm_grant_btn), color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = message,
                        color = TextPrimary,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    OutlinedButton(
                        onClick = onOpenSettings,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .testTag("${testTagPrefix}_settings_button")
                            .dpadFocusable(shape = RoundedCornerShape(8.dp))
                    ) {
                        Text(stringResource(R.string.perm_open_settings_btn), color = TextSecondary, fontSize = 11.sp, maxLines = 1)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .testTag("${testTagPrefix}_dismiss_button")
                            .dpadFocusable(shape = RoundedCornerShape(8.dp))
                    ) {
                        Text(stringResource(R.string.action_close), color = TextSecondary, fontSize = 11.sp, maxLines = 1)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Button(
                        onClick = onAllow,
                        colors = ButtonDefaults.buttonColors(containerColor = CyanPrimary),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .testTag("${testTagPrefix}_allow_button")
                            .dpadFocusable(shape = RoundedCornerShape(8.dp))
                    ) {
                        Text(stringResource(R.string.perm_grant_btn), color = Color.Black, fontWeight = FontWeight.Bold, fontSize = 11.sp, maxLines = 1)
                    }
                }
            }
        }
    }
}

data class NavigationTab(
    val index: Int,
    val title: String,
    val icon: ImageVector,
    val testTag: String
)
