package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddCircleOutline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AddCircle
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.ui.screens.CreateVideoScreen
import com.example.ui.screens.EditorScreen
import com.example.ui.screens.ProjectsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurfaceStrong
import com.example.ui.theme.SkyBlueDeep
import com.example.ui.theme.SkyBlueSoft
import com.example.ui.theme.TextMuted

const val ROUTE_HOME = "home"
const val ROUTE_PROJECTS = "projects"
const val ROUTE_CREATE = "create"
const val ROUTE_SETTINGS = "settings"
const val ROUTE_EDITOR = "editor/{projectId}"

private data class BottomNavDest(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

@Composable
fun ThaiDubApp(
    viewModel: ThaiDubViewModel = viewModel(),
) {
    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route

    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showPricingSheet by remember { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    // Zero-permission Android Photo Picker launchers
    val videoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importVideo(uri) { projectId ->
                navController.navigate("editor/$projectId")
            }
        }
    }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importImage(uri) { projectId ->
                navController.navigate("editor/$projectId")
            }
        }
    }

    LaunchedEffect(uiState.errorMessage, uiState.bannerMessage, currentRoute) {
        if (currentRoute != ROUTE_EDITOR) {
            val msg = uiState.errorMessage ?: uiState.bannerMessage
            if (!msg.isNullOrBlank()) {
                snackbarHostState.showSnackbar(msg)
                viewModel.clearBanner()
            }
        }
    }

    // Exactly 4 clean bottom nav tabs requested by the user
    val navItems = remember {
        listOf(
            BottomNavDest(
                route = ROUTE_HOME,
                labelRes = R.string.nav_home,
                selectedIcon = Icons.Rounded.Home,
                unselectedIcon = Icons.Outlined.Home,
                testTag = "nav_home",
            ),
            BottomNavDest(
                route = ROUTE_PROJECTS,
                labelRes = R.string.nav_projects,
                selectedIcon = Icons.Rounded.Folder,
                unselectedIcon = Icons.Outlined.Folder,
                testTag = "nav_projects",
            ),
            BottomNavDest(
                route = ROUTE_CREATE,
                labelRes = R.string.nav_create,
                selectedIcon = Icons.Rounded.AddCircle,
                unselectedIcon = Icons.Outlined.AddCircleOutline,
                testTag = "nav_create",
            ),
            BottomNavDest(
                route = ROUTE_SETTINGS,
                labelRes = R.string.nav_settings,
                selectedIcon = Icons.Rounded.Settings,
                unselectedIcon = Icons.Outlined.Settings,
                testTag = "nav_settings",
            ),
        )
    }

    val showBottomBar = currentRoute in navItems.map { it.route }

    fun navigateTab(route: String) {
        viewModel.stopAudioPreview()
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun launchVideoImport() {
        videoPicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
        )
    }

    fun launchImageImport() {
        imagePicker.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    IosGlassCanvas {
        Scaffold(
            containerColor = Color.Transparent,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showBottomBar) {
                    IosFloatingGlassTabBar(
                        items = navItems,
                        currentRoute = currentRoute,
                        onSelect = ::navigateTab,
                    )
                }
            },
        ) { innerPadding ->
            NavHost(
                navController = navController,
                startDestination = ROUTE_HOME,
                enterTransition = { fadeIn(animationSpec = tween(220)) },
                exitTransition = { fadeOut(animationSpec = tween(180)) },
                popEnterTransition = { fadeIn(animationSpec = tween(220)) },
                popExitTransition = { fadeOut(animationSpec = tween(180)) },
                modifier = Modifier.padding(innerPadding),
            ) {
                composable(ROUTE_HOME) {
                    StudioScreen(
                        recentProjects = projects,
                        uiState = uiState,
                        onImportVideo = ::launchVideoImport,
                        onImportImage = ::launchImageImport,
                        onOpenProject = { id -> navController.navigate("editor/$id") },
                        onPreviewVoice = { viewModel.previewVoiceSample(it) },
                        onSelectDefaultVoice = { viewModel.selectPreferredVoice(it) },
                        onViewAllProjects = { navigateTab(ROUTE_PROJECTS) },
                    )
                }
                composable(ROUTE_PROJECTS) {
                    ProjectsScreen(
                        projects = projects,
                        onOpenProject = { id -> navController.navigate("editor/$id") },
                        onRenameProject = { proj, title -> viewModel.renameProject(proj, title) },
                        onDeleteProject = { viewModel.deleteProject(it) },
                        onGoToCreate = { navigateTab(ROUTE_CREATE) },
                    )
                }
                composable(ROUTE_CREATE) {
                    CreateVideoScreen(
                        uiState = uiState,
                        onImportVideo = ::launchVideoImport,
                        onImportImage = ::launchImageImport,
                        onImportVideoUrl = { url ->
                            viewModel.importVideoFromUrl(url) { projectId ->
                                navController.navigate("editor/$projectId")
                            }
                        },
                        onPreviewVoice = { viewModel.previewVoiceSample(it) },
                        onSelectDefaultVoice = { viewModel.selectPreferredVoice(it) },
                    )
                }
                composable(ROUTE_SETTINGS) {
                    SettingsScreen(
                        uiState = uiState,
                        onPreviewVoice = { viewModel.previewVoiceSample(it) },
                        onSelectDefaultVoice = { viewModel.selectPreferredVoice(it) },
                        onUpdateDefaults = { lipSync, origVol ->
                            viewModel.updateDefaultSettings(lipSync, origVol)
                        },
                        onOpenPricingSheet = { showPricingSheet = true },
                        onRefreshStorage = { viewModel.refreshStorageStats() },
                        onDeleteAllPrivateFiles = { viewModel.deleteAllPrivateFiles() },
                    )
                }
                composable(
                    route = ROUTE_EDITOR,
                    arguments = listOf(navArgument("projectId") { type = NavType.LongType })
                ) { entry ->
                    val projectId = entry.arguments?.getLong("projectId") ?: return@composable
                    EditorScreen(
                        projectId = projectId,
                        viewModel = viewModel,
                        onBack = { navController.popBackStack() },
                    )
                }
            }
        }
    }

    if (showPricingSheet) {
        PricingPlanSheet(onDismiss = { showPricingSheet = false })
    }
}

/**
 * Clean floating iOS-style frosted glass bottom bar with 4 balanced tabs
 * and proper WindowInsets.navigationBars spacing.
 */
@Composable
private fun IosFloatingGlassTabBar(
    items: List<BottomNavDest>,
    currentRoute: String?,
    onSelect: (String) -> Unit,
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .shadow(
                    elevation = 14.dp,
                    shape = RoundedCornerShape(28.dp),
                    ambientColor = Color(0xFF91A4C4).copy(alpha = 0.25f),
                    spotColor = Color(0xFF7B93BC).copy(alpha = 0.20f),
                )
                .clip(RoundedCornerShape(28.dp))
                .background(GlassSurfaceStrong)
                .border(1.dp, Color.White, RoundedCornerShape(28.dp))
                .border(0.6.dp, GlassBorder, RoundedCornerShape(28.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            items.forEach { dest ->
                val selected = currentRoute == dest.route
                val interaction = remember { MutableInteractionSource() }
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (selected) SkyBlueSoft else Color.Transparent)
                        .clickable(
                            interactionSource = interaction,
                            indication = androidx.compose.material3.ripple(color = SkyBlueDeep.copy(alpha = 0.14f)),
                            onClick = { onSelect(dest.route) },
                        )
                        .padding(vertical = 6.dp)
                        .testTag(dest.testTag),
                ) {
                    Icon(
                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                        contentDescription = stringResource(dest.labelRes),
                        tint = if (selected) SkyBlueDeep else TextMuted,
                        modifier = Modifier.size(22.dp),
                    )
                    Spacer(Modifier.height(2.dp))
                    Text(
                        text = stringResource(dest.labelRes),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) SkyBlueDeep else TextMuted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
