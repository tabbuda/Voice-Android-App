package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.audio.LiveRecorderState
import com.example.data.model.AudioFilterSettings
import com.example.data.model.EmotionTag
import com.example.data.model.ModelSetupState
import com.example.data.model.SpeechMode
import com.example.nlp.ExpressiveScriptFormatter
import java.util.Locale

@Composable
fun StudioScreen(
  modelSetupState: ModelSetupState,
  filterSettings: AudioFilterSettings,
  recorderState: LiveRecorderState,
  onSelectSpeechMode: (SpeechMode) -> Unit,
  onRetryModelSetup: () -> Unit,
  onStartRecording: () -> Unit,
  onTogglePause: () -> Unit,
  onQueueEmotionTag: (EmotionTag) -> Unit,
  onStopAndSave: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var hasMicPermission by remember {
    mutableStateOf(
      ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) ==
        PackageManager.PERMISSION_GRANTED
    )
  }

  val permissionLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.RequestMultiplePermissions()
  ) { results ->
    hasMicPermission = results[Manifest.permission.RECORD_AUDIO] == true
  }

  fun requestMicAndStart() {
    val perms = buildList {
      add(Manifest.permission.RECORD_AUDIO)
      if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(Manifest.permission.POST_NOTIFICATIONS)
      }
    }.toTypedArray()
    permissionLauncher.launch(perms)
  }

  val listState = rememberLazyListState()
  LaunchedEffect(recorderState.segments.size, recorderState.partialText) {
    if (recorderState.segments.isNotEmpty()) {
      listState.animateScrollToItem((recorderState.segments.size - 1).coerceAtLeast(0))
    }
  }

  Box(
    modifier = modifier
      .fillMaxSize()
      .background(MaterialTheme.colorScheme.background),
    contentAlignment = Alignment.TopCenter,
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .widthIn(max = 600.dp)
        .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      // Clean Flutter-style App Bar
      StudioHeader(
        speechMode = filterSettings.speechMode,
        isRecording = recorderState.isRecording,
        onSelectMode = onSelectSpeechMode,
      )

      // Model Unpacking / Error Banner (only when needed)
      when (modelSetupState) {
        is ModelSetupState.Checking, is ModelSetupState.Unpacking -> {
          val progress = (modelSetupState as? ModelSetupState.Unpacking)?.progressPercent ?: 15
          val label = (modelSetupState as? ModelSetupState.Unpacking)?.label
            ?: "Preparing offline speech..."
          Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = MaterialTheme.shapes.medium,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(
              modifier = Modifier.padding(14.dp),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Text(label, style = MaterialTheme.typography.titleMedium)
              LinearProgressIndicator(
                progress = { progress / 100f },
                modifier = Modifier
                  .fillMaxWidth()
                  .height(6.dp)
                  .clip(RoundedCornerShape(3.dp)),
              )
            }
          }
        }
        is ModelSetupState.Error -> {
          Surface(
            color = MaterialTheme.colorScheme.errorContainer,
            shape = MaterialTheme.shapes.medium,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(14.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text(
                modelSetupState.message,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onErrorContainer,
              )
              Spacer(Modifier.width(8.dp))
              Button(
                onClick = onRetryModelSetup,
                modifier = Modifier.testTag("retry_model_button"),
              ) {
                Text("Retry")
              }
            }
          }
        }
        ModelSetupState.Ready -> Unit
      }

      if (!hasMicPermission) {
        MicPermissionCard(onGrantClick = { requestMicAndStart() })
        return@Column
      }

      // Compact Solid Waveform + Timer Card
      CompactWaveformCard(recorderState = recorderState)

      // Clean Live Script Monitor
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .weight(1f),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(
              "Live Script",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
            if (recorderState.pendingEmotionTag.isNotEmpty()) {
              Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(8.dp),
              ) {
                Text(
                  recorderState.pendingEmotionTag,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
              }
            }
          }

          Spacer(Modifier.height(10.dp))

          if (recorderState.segments.isEmpty() && recorderState.partialText.isEmpty()) {
            Box(
              modifier = Modifier.fillMaxSize(),
              contentAlignment = Alignment.Center,
            ) {
              Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp),
              ) {
                Surface(
                  color = MaterialTheme.colorScheme.primaryContainer,
                  shape = CircleShape,
                  modifier = Modifier.size(52.dp),
                ) {
                  Box(contentAlignment = Alignment.Center) {
                    Icon(
                      imageVector = Icons.Filled.GraphicEq,
                      contentDescription = null,
                      tint = MaterialTheme.colorScheme.primary,
                      modifier = Modifier.size(26.dp),
                    )
                  }
                }
                Text(
                  if (recorderState.isRecording) "Listening..." else "Tap Record & Speak",
                  style = MaterialTheme.typography.titleMedium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                  if (recorderState.isRecording) {
                    "Continuous offline capture active"
                  } else {
                    "100% offline Hinglish & English voice script"
                  },
                  style = MaterialTheme.typography.bodyMedium,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                  textAlign = TextAlign.Center,
                )
              }
            }
          } else {
            LazyColumn(
              state = listState,
              modifier = Modifier.fillMaxSize(),
              verticalArrangement = Arrangement.spacedBy(10.dp),
              contentPadding = PaddingValues(bottom = 8.dp),
            ) {
              items(recorderState.segments, key = { it.id }) { seg ->
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                  Text(
                    ExpressiveScriptFormatter.formatTimestamp(seg.startMs),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                  )
                  Column(modifier = Modifier.weight(1f)) {
                    if (seg.silenceBeforeMs >= 1500L) {
                      Text(
                        "... ${String.format(Locale.US, "%.1fs", seg.silenceBeforeMs / 1000.0)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                    val prefix = if (seg.emotionPrefix.isNotBlank()) "${seg.emotionPrefix} " else ""
                    Text(
                      prefix + seg.hinglishText,
                      style = MaterialTheme.typography.bodyLarge,
                      color = MaterialTheme.colorScheme.onSurface,
                    )
                  }
                }
              }
              if (recorderState.partialText.isNotEmpty()) {
                item(key = "live_partial") {
                  Text(
                    recorderState.partialText,
                    style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                    color = MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
          }
        }
      }

      // Minimal Emotion Chips (only shown while actively recording)
      AnimatedVisibility(visible = recorderState.isRecording) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          val liveTags = listOf(
            EmotionTag.BREATH,
            EmotionTag.LAUGH,
            EmotionTag.GASP,
            EmotionTag.PAUSE_LONG,
          )
          liveTags.forEach { tag ->
            val selected = recorderState.pendingEmotionTag == tag.token
            Surface(
              onClick = { onQueueEmotionTag(tag) },
              shape = RoundedCornerShape(10.dp),
              color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
              border = if (selected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
              modifier = Modifier
                .height(40.dp)
                .testTag("live_tag_${tag.name.lowercase()}"),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(horizontal = 12.dp),
              ) {
                Text(
                  tag.token,
                  style = MaterialTheme.typography.labelMedium,
                  color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }
      }

      recorderState.errorMessage?.let { err ->
        Text(
          err,
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.error,
        )
      }

      // Clean Flutter-Style Bottom Action Bar
      RecordActionControls(
        isRecording = recorderState.isRecording,
        isPaused = recorderState.isPaused,
        isReady = modelSetupState is ModelSetupState.Ready || modelSetupState is ModelSetupState.Error,
        isInitializing = recorderState.isInitializingRecognizer,
        onStart = onStartRecording,
        onTogglePause = onTogglePause,
        onStop = onStopAndSave,
      )
    }
  }
}

@Composable
private fun StudioHeader(
  speechMode: SpeechMode,
  isRecording: Boolean,
  onSelectMode: (SpeechMode) -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Text(
      stringResource(R.string.app_name),
      style = MaterialTheme.typography.headlineMedium,
      color = MaterialTheme.colorScheme.onBackground,
    )

    // Clean Flutter-style segmented pill toggle
    Surface(
      shape = RoundedCornerShape(12.dp),
      color = MaterialTheme.colorScheme.surface,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
      Row(
        modifier = Modifier.padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        SpeechMode.entries.forEach { mode ->
          val selected = mode == speechMode
          val bg by animateColorAsState(
            if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
            label = "modeBg",
          )
          val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
          Box(
            modifier = Modifier
              .clip(RoundedCornerShape(9.dp))
              .background(bg)
              .clickable(enabled = !isRecording) { onSelectMode(mode) }
              .padding(horizontal = 12.dp, vertical = 7.dp)
              .testTag("mode_${mode.name.lowercase()}"),
            contentAlignment = Alignment.Center,
          ) {
            Text(
              mode.label,
              style = MaterialTheme.typography.labelLarge,
              color = fg,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun MicPermissionCard(onGrantClick: () -> Unit) {
  Surface(
    modifier = Modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(
      modifier = Modifier.padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        color = MaterialTheme.colorScheme.primaryContainer,
        shape = CircleShape,
        modifier = Modifier.size(64.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            Icons.Filled.Mic,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(30.dp),
          )
        }
      }
      Text(
        stringResource(R.string.mic_permission_title),
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
      )
      Text(
        stringResource(R.string.mic_permission_body),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
      )
      Spacer(Modifier.height(4.dp))
      Button(
        onClick = onGrantClick,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
          .fillMaxWidth()
          .height(50.dp)
          .testTag("grant_mic_button"),
      ) {
        Text(stringResource(R.string.grant_permission))
      }
    }
  }
}

@Composable
private fun CompactWaveformCard(recorderState: LiveRecorderState) {
  val infiniteTransition = rememberInfiniteTransition(label = "recPulse")
  val pulseAlpha by infiniteTransition.animateFloat(
    initialValue = 0.35f,
    targetValue = 1f,
    animationSpec = infiniteRepeatable(tween(750), RepeatMode.Reverse),
    label = "pulseAlpha",
  )

  val barColorActive = MaterialTheme.colorScheme.primary
  val barColorVoice = MaterialTheme.colorScheme.secondary
  val barColorIdle = MaterialTheme.colorScheme.outline

  Surface(
    modifier = Modifier.fillMaxWidth(),
    color = MaterialTheme.colorScheme.surface,
    shape = MaterialTheme.shapes.large,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          Box(
            modifier = Modifier
              .size(10.dp)
              .clip(CircleShape)
              .background(
                when {
                  recorderState.isRecording && !recorderState.isPaused ->
                    MaterialTheme.colorScheme.tertiary.copy(alpha = pulseAlpha)
                  recorderState.isPaused -> MaterialTheme.colorScheme.primary
                  else -> MaterialTheme.colorScheme.outline
                }
              )
          )
          Text(
            ExpressiveScriptFormatter.formatTimestamp(recorderState.elapsedMs),
            style = MaterialTheme.typography.titleLarge.copy(
              fontFamily = MaterialTheme.typography.labelMedium.fontFamily,
              fontWeight = FontWeight.Bold,
            ),
          )
        }

        val statusText = when {
          recorderState.isPaused -> "Paused"
          recorderState.isRecording && recorderState.silenceDurationMs >= 1500L ->
            "Silence ${String.format(Locale.US, "%.1fs", recorderState.silenceDurationMs / 1000.0)}"
          recorderState.isRecording -> "${recorderState.currentWpm} WPM"
          else -> "Ready"
        }
        Surface(
          color = if (recorderState.isRecording) {
            MaterialTheme.colorScheme.primaryContainer
          } else {
            MaterialTheme.colorScheme.surfaceVariant
          },
          shape = RoundedCornerShape(8.dp),
        ) {
          Text(
            statusText,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            style = MaterialTheme.typography.labelSmall,
            color = if (recorderState.isRecording) {
              MaterialTheme.colorScheme.onPrimaryContainer
            } else {
              MaterialTheme.colorScheme.onSurfaceVariant
            },
          )
        }
      }

      Canvas(
        modifier = Modifier
          .fillMaxWidth()
          .height(44.dp),
      ) {
        val bars = recorderState.waveformBars
        val count = bars.size.coerceAtLeast(1)
        val slotWidth = size.width / count
        val barWidth = (slotWidth * 0.55f).coerceAtLeast(3f)
        val centerY = size.height / 2f

        bars.forEachIndexed { idx, level ->
          val barHeight = (level * size.height * 0.9f).coerceAtLeast(5f)
          val x = idx * slotWidth + (slotWidth - barWidth) / 2f
          val y = centerY - barHeight / 2f
          val color = when {
            !recorderState.isRecording -> barColorIdle
            recorderState.isVoiceDetected && idx >= count - 8 -> barColorVoice
            else -> barColorActive
          }
          drawRoundRect(
            color = color,
            topLeft = Offset(x, y),
            size = Size(barWidth, barHeight),
            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
          )
        }
      }
    }
  }
}

@Composable
private fun RecordActionControls(
  isRecording: Boolean,
  isPaused: Boolean,
  isReady: Boolean,
  isInitializing: Boolean,
  onStart: () -> Unit,
  onTogglePause: () -> Unit,
  onStop: () -> Unit,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    if (!isRecording) {
      Button(
        onClick = onStart,
        enabled = isReady && !isInitializing,
        modifier = Modifier
          .fillMaxWidth()
          .height(54.dp)
          .testTag("record_toggle_button"),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.primary,
          contentColor = MaterialTheme.colorScheme.onPrimary,
        ),
      ) {
        Icon(Icons.Filled.Mic, contentDescription = "Start recording")
        Spacer(Modifier.width(8.dp))
        Text(
          if (isInitializing) "Starting..." else "Record",
          style = MaterialTheme.typography.titleMedium,
        )
      }
    } else {
      OutlinedButton(
        onClick = onTogglePause,
        modifier = Modifier
          .weight(1f)
          .height(54.dp)
          .testTag("pause_resume_button"),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Icon(
          if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
          contentDescription = if (isPaused) "Resume recording" else "Pause recording",
        )
        Spacer(Modifier.width(6.dp))
        Text(if (isPaused) "Resume" else "Pause")
      }

      Button(
        onClick = onStop,
        modifier = Modifier
          .weight(1.4f)
          .height(54.dp)
          .testTag("record_toggle_button"),
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(
          containerColor = MaterialTheme.colorScheme.tertiary,
          contentColor = MaterialTheme.colorScheme.onTertiary,
        ),
      ) {
        Icon(Icons.Filled.Stop, contentDescription = "Stop and save script")
        Spacer(Modifier.width(6.dp))
        Text("Stop & Save", style = MaterialTheme.typography.titleMedium)
      }
    }
  }
}
