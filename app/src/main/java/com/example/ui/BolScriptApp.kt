package com.example.ui

import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.LibraryBooks
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.ui.screens.FilterSettingsScreen
import com.example.ui.screens.ScriptDetailScreen
import com.example.ui.screens.ScriptsLibraryScreen
import com.example.ui.screens.StudioScreen

object Routes {
  const val STUDIO = "studio"
  const val SCRIPTS = "scripts"
  const val FILTER = "filter"
  const val SCRIPT_DETAIL = "script_detail/{recordingId}"

  fun detailRoute(recordingId: Long): String = "script_detail/$recordingId"
}

private data class TopDestination(
  val route: String,
  val labelRes: Int,
  val selectedIcon: ImageVector,
  val unselectedIcon: ImageVector,
  val testTag: String,
)

private val topDestinations = listOf(
  TopDestination(
    route = Routes.STUDIO,
    labelRes = R.string.nav_studio,
    selectedIcon = Icons.Filled.Mic,
    unselectedIcon = Icons.Outlined.Mic,
    testTag = "nav_studio",
  ),
  TopDestination(
    route = Routes.SCRIPTS,
    labelRes = R.string.nav_scripts,
    selectedIcon = Icons.Filled.LibraryBooks,
    unselectedIcon = Icons.Outlined.LibraryBooks,
    testTag = "nav_scripts",
  ),
  TopDestination(
    route = Routes.FILTER,
    labelRes = R.string.nav_settings,
    selectedIcon = Icons.Filled.Tune,
    unselectedIcon = Icons.Outlined.Tune,
    testTag = "nav_filter",
  ),
)

@Composable
fun BolScriptApp(viewModel: BolScriptViewModel) {
  val navController = rememberNavController()
  val backStackEntry by navController.currentBackStackEntryAsState()
  val currentRoute = backStackEntry?.destination?.route

  val modelSetupState by viewModel.modelSetupState.collectAsStateWithLifecycle()
  val filterSettings by viewModel.filterSettings.collectAsStateWithLifecycle()
  val recorderState by viewModel.recorderState.collectAsStateWithLifecycle()
  val recordings by viewModel.recordings.collectAsStateWithLifecycle()
  val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
  val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()

  val isTopLevel = currentRoute in topDestinations.map { it.route }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useRail = maxWidth >= 700.dp

    Scaffold(
      containerColor = MaterialTheme.colorScheme.background,
      contentWindowInsets = WindowInsets.safeDrawing,
      bottomBar = {
        if (isTopLevel && !useRail) {
          Column {
            HorizontalDivider(thickness = 1.dp, color = MaterialTheme.colorScheme.outline)
            NavigationBar(
              containerColor = MaterialTheme.colorScheme.surface,
              tonalElevation = 0.dp,
            ) {
              topDestinations.forEach { dest ->
                val selected = currentRoute == dest.route
                NavigationBarItem(
                  selected = selected,
                  onClick = {
                    if (!selected) {
                      navController.navigate(dest.route) {
                        popUpTo(Routes.STUDIO) { saveState = true }
                        launchSingleTop = true
                        restoreState = true
                      }
                    }
                  },
                  icon = {
                    Icon(
                      if (selected) dest.selectedIcon else dest.unselectedIcon,
                      contentDescription = stringResource(dest.labelRes),
                    )
                  },
                  label = { Text(stringResource(dest.labelRes)) },
                  colors = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                  ),
                  modifier = Modifier.testTag(dest.testTag),
                )
              }
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .padding(innerPadding),
      ) {
        if (isTopLevel && useRail) {
          NavigationRail(
            containerColor = MaterialTheme.colorScheme.surface,
          ) {
            topDestinations.forEach { dest ->
              val selected = currentRoute == dest.route
              NavigationRailItem(
                selected = selected,
                onClick = {
                  if (!selected) {
                    navController.navigate(dest.route) {
                      popUpTo(Routes.STUDIO) { saveState = true }
                      launchSingleTop = true
                      restoreState = true
                    }
                  }
                },
                icon = {
                  Icon(
                    if (selected) dest.selectedIcon else dest.unselectedIcon,
                    contentDescription = stringResource(dest.labelRes),
                  )
                },
                label = { Text(stringResource(dest.labelRes)) },
                modifier = Modifier.testTag(dest.testTag),
              )
            }
          }
        }

        NavHost(
          navController = navController,
          startDestination = Routes.STUDIO,
          modifier = Modifier.weight(1f),
        ) {
          composable(Routes.STUDIO) {
            StudioScreen(
              modelSetupState = modelSetupState,
              filterSettings = filterSettings,
              recorderState = recorderState,
              onSelectSpeechMode = viewModel::setSpeechMode,
              onRetryModelSetup = viewModel::retryModelSetup,
              onStartRecording = viewModel::startRecording,
              onTogglePause = viewModel::togglePauseRecording,
              onQueueEmotionTag = viewModel::queueLiveEmotionTag,
              onStopAndSave = {
                viewModel.stopAndSaveRecording { newId ->
                  navController.navigate(Routes.detailRoute(newId))
                }
              },
            )
          }

          composable(Routes.SCRIPTS) {
            ScriptsLibraryScreen(
              recordings = recordings,
              onOpenRecording = { id ->
                navController.navigate(Routes.detailRoute(id))
              },
              onDeleteRecording = viewModel::deleteRecording,
              onGoToStudio = {
                navController.navigate(Routes.STUDIO) {
                  popUpTo(Routes.STUDIO) { inclusive = true }
                }
              },
            )
          }

          composable(Routes.FILTER) {
            FilterSettingsScreen(
              settings = filterSettings,
              onSetSpeechMode = viewModel::setSpeechMode,
              onSetNoiseGateDb = viewModel::setNoiseGateDb,
              onSetRoadFilter = viewModel::setRoadFilterEnabled,
              onSetHardwareNs = viewModel::setHardwareNoiseSuppressor,
              onSetSilenceThresholdMs = viewModel::setSilenceThresholdMs,
              onSetAutoBreath = viewModel::setAutoBreathEnabled,
            )
          }

          composable(
            route = Routes.SCRIPT_DETAIL,
            arguments = listOf(navArgument("recordingId") { type = NavType.LongType }),
          ) { entry ->
            val recId = entry.arguments?.getLong("recordingId") ?: -1L
            val summary by viewModel.observeRecording(recId).collectAsStateWithLifecycle(initialValue = null)
            ScriptDetailScreen(
              recording = summary,
              playbackState = playbackState,
              ttsState = ttsState,
              onBack = { navController.popBackStack() },
              onLoadAudio = viewModel::loadAudioForDetail,
              onStopAudioAndTts = {
                viewModel.stopPlayback()
                viewModel.stopTts()
              },
              onTogglePlayPause = viewModel::togglePlayPause,
              onSeekAudio = viewModel::seekAudioTo,
              onChangeSpeed = viewModel::setPlaybackSpeed,
              onToggleSkipSilence = viewModel::toggleSkipSilence,
              onToggleTtsPreview = viewModel::toggleTtsPreview,
              onChangeTtsRate = viewModel::setTtsRate,
              onUpdateTitle = viewModel::updateTitle,
              onUpdateParawiseScript = viewModel::updateParawiseScript,
              onUpdateSegmentText = viewModel::updateSingleSegmentText,
              onRegenerateParawise = viewModel::regenerateParawiseFromSegments,
            )
          }
        }
      }
    }
  }
}
