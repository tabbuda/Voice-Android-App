package com.example.ui.screens

import android.widget.Toast
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FastForward
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.RecordVoiceOver
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.audio.AudioPlaybackState
import com.example.audio.ExportHelper
import com.example.audio.TtsPreviewState
import com.example.data.model.EmotionTag
import com.example.data.model.RecordingSummary
import com.example.data.model.TranscriptSegment
import com.example.nlp.ExpressiveScriptFormatter
import java.util.Locale

@Composable
fun ScriptDetailScreen(
  recording: RecordingSummary?,
  playbackState: AudioPlaybackState,
  ttsState: TtsPreviewState,
  onBack: () -> Unit,
  onLoadAudio: (RecordingSummary) -> Unit,
  onStopAudioAndTts: () -> Unit,
  onTogglePlayPause: () -> Unit,
  onSeekAudio: (Long, Boolean) -> Unit,
  onChangeSpeed: (Float) -> Unit,
  onToggleSkipSilence: () -> Unit,
  onToggleTtsPreview: (String, List<TranscriptSegment>) -> Unit,
  onChangeTtsRate: (Float) -> Unit,
  onUpdateTitle: (Long, String) -> Unit,
  onUpdateParawiseScript: (Long, String) -> Unit,
  onUpdateSegmentText: (Long, Long, String, List<TranscriptSegment>) -> Unit,
  onRegenerateParawise: (Long) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current

  DisposableEffect(Unit) {
    onDispose { onStopAudioAndTts() }
  }

  if (recording == null) {
    Box(
      modifier = modifier
        .fillMaxSize()
        .background(MaterialTheme.colorScheme.background),
      contentAlignment = Alignment.Center,
    ) {
      Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Recording not found", style = MaterialTheme.typography.titleMedium)
        Button(onClick = onBack) { Text("Go Back") }
      }
    }
    return
  }

  LaunchedEffect(recording.id, recording.segments.size) {
    onLoadAudio(recording)
  }

  var selectedTab by remember { mutableIntStateOf(0) } // 0 = Timestamped, 1 = Expressive
  var showRenameDialog by remember { mutableStateOf(false) }
  var editingSegment by remember { mutableStateOf<TranscriptSegment?>(null) }

  var parawiseField by remember(recording.id) {
    mutableStateOf(TextFieldValue(recording.parawiseScript))
  }
  LaunchedEffect(recording.parawiseScript) {
    if (recording.parawiseScript != parawiseField.text &&
      parawiseField.selection == TextRange.Zero
    ) {
      parawiseField = TextFieldValue(recording.parawiseScript)
    }
  }
  var hasUnsavedParawise by remember(recording.id) { mutableStateOf(false) }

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
        .padding(horizontal = 16.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      // Clean Flutter AppBar Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(
          onClick = onBack,
          modifier = Modifier.testTag("detail_back_button"),
        ) {
          Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to library")
        }
        Column(
          modifier = Modifier
            .weight(1f)
            .clickable { showRenameDialog = true },
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
              recording.title,
              style = MaterialTheme.typography.titleLarge,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f, fill = false),
            )
            Icon(
              Icons.Filled.Edit,
              contentDescription = "Rename take",
              modifier = Modifier.size(16.dp),
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Text(
            "${recording.wordCount} words • ${recording.speechMode.label}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      // Compact Solid Audio Player Card
      CompactAudioPlayerCard(
        playbackState = playbackState,
        onTogglePlayPause = onTogglePlayPause,
        onSeekTo = { onSeekAudio(it, false) },
        onCycleSpeed = {
          val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
          val next = speeds[(speeds.indexOf(playbackState.playbackSpeed) + 1) % speeds.size]
          onChangeSpeed(next)
        },
        onToggleSkipSilence = onToggleSkipSilence,
      )

      // Clean 3-button Export Row
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedButton(
          onClick = {
            val ok = ExportHelper.shareOriginalWav(context, recording.title, recording.audioFilePath)
            if (!ok) {
              Toast.makeText(context, "Original WAV file missing", Toast.LENGTH_SHORT).show()
            }
          },
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          contentPadding = PaddingValues(horizontal = 10.dp),
          modifier = Modifier.weight(1f).height(42.dp).testTag("export_wav_button"),
        ) {
          Icon(Icons.Filled.AudioFile, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("WAV", style = MaterialTheme.typography.labelMedium)
        }

        OutlinedButton(
          onClick = {
            val content = if (selectedTab == 0) recording.timestampedPreview else parawiseField.text
            ExportHelper.copyToClipboard(context, recording.title, content)
            Toast.makeText(context, "Copied!", Toast.LENGTH_SHORT).show()
          },
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          contentPadding = PaddingValues(horizontal = 10.dp),
          modifier = Modifier.weight(1f).height(42.dp).testTag("copy_script_button"),
        ) {
          Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Copy", style = MaterialTheme.typography.labelMedium)
        }

        OutlinedButton(
          onClick = {
            val content = if (selectedTab == 0) recording.timestampedPreview else parawiseField.text
            val suffix = if (selectedTab == 0) "timestamped" else "parawise_expressive"
            ExportHelper.shareTextScript(context, recording.title, content, suffix)
          },
          shape = RoundedCornerShape(10.dp),
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          contentPadding = PaddingValues(horizontal = 10.dp),
          modifier = Modifier.weight(1f).height(42.dp).testTag("share_txt_button"),
        ) {
          Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Share", style = MaterialTheme.typography.labelMedium)
        }
      }

      // Flutter-style Segmented Tab Switcher
      Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(modifier = Modifier.padding(4.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          listOf(
            0 to "Timestamp" to "tab_timestamp_script",
            1 to "Expressive" to "tab_parawise_script",
          ).forEach { (tabPair, tag) ->
            val (idx, label) = tabPair
            val selected = selectedTab == idx
            Box(
              modifier = Modifier
                .weight(1f)
                .clip(RoundedCornerShape(9.dp))
                .background(if (selected) MaterialTheme.colorScheme.primary else Color.Transparent)
                .clickable { selectedTab = idx }
                .padding(vertical = 9.dp)
                .testTag(tag),
              contentAlignment = Alignment.Center,
            ) {
              Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      if (selectedTab == 0) {
        TimestampScriptPane(
          segments = recording.segments,
          activeSegmentIndex = playbackState.activeSegmentIndex,
          onTapSegment = { seg -> onSeekAudio(seg.startMs, true) },
          onEditSegment = { seg -> editingSegment = seg },
          modifier = Modifier.weight(1f),
        )
      } else {
        ParawiseExpressivePane(
          textFieldValue = parawiseField,
          hasUnsavedChanges = hasUnsavedParawise,
          ttsState = ttsState,
          onValueChange = {
            parawiseField = it
            hasUnsavedParawise = true
          },
          onInsertTag = { token ->
            val current = parawiseField
            val start = current.selection.min.coerceIn(0, current.text.length)
            val end = current.selection.max.coerceIn(0, current.text.length)
            val prefixSpace = if (start > 0 && !current.text[start - 1].isWhitespace()) " " else ""
            val suffixSpace = if (end < current.text.length && !current.text[end].isWhitespace()) " " else ""
            val insertStr = "$prefixSpace$token$suffixSpace"
            val updatedText = current.text.replaceRange(start, end, insertStr)
            val newCursor = start + insertStr.length
            parawiseField = TextFieldValue(updatedText, TextRange(newCursor))
            hasUnsavedParawise = true
          },
          onSaveEdits = {
            onUpdateParawiseScript(recording.id, parawiseField.text)
            hasUnsavedParawise = false
            Toast.makeText(context, "Script saved", Toast.LENGTH_SHORT).show()
          },
          onRegenerate = {
            onRegenerateParawise(recording.id)
            val regenerated = ExpressiveScriptFormatter.formatParawiseExpressive(recording.segments)
            parawiseField = TextFieldValue(regenerated, TextRange(regenerated.length))
            hasUnsavedParawise = false
          },
          onToggleTtsPreview = {
            onToggleTtsPreview(parawiseField.text, recording.segments)
          },
          onCycleTtsRate = {
            val rates = listOf(0.85f, 1.0f, 1.15f)
            val next = rates[(rates.indexOf(ttsState.speechRate) + 1) % rates.size]
            onChangeTtsRate(next)
          },
          modifier = Modifier.weight(1f),
        )
      }
    }
  }

  if (showRenameDialog) {
    var titleInput by remember(recording.title) { mutableStateOf(recording.title) }
    AlertDialog(
      onDismissRequest = { showRenameDialog = false },
      title = { Text("Rename Script") },
      text = {
        OutlinedTextField(
          value = titleInput,
          onValueChange = { titleInput = it },
          singleLine = true,
          label = { Text("Title") },
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            onUpdateTitle(recording.id, titleInput)
            showRenameDialog = false
          }
        ) { Text("Save") }
      },
      dismissButton = {
        TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
      },
    )
  }

  editingSegment?.let { seg ->
    var segInput by remember(seg.id) { mutableStateOf(seg.hinglishText) }
    AlertDialog(
      onDismissRequest = { editingSegment = null },
      title = { Text("Edit Line [${ExpressiveScriptFormatter.formatTimestamp(seg.startMs)}]") },
      text = {
        OutlinedTextField(
          value = segInput,
          onValueChange = { segInput = it },
          label = { Text("Hinglish text") },
          maxLines = 4,
        )
      },
      confirmButton = {
        TextButton(
          onClick = {
            onUpdateSegmentText(recording.id, seg.id, segInput, recording.segments)
            editingSegment = null
          }
        ) { Text("Update") }
      },
      dismissButton = {
        TextButton(onClick = { editingSegment = null }) { Text("Cancel") }
      },
    )
  }
}

@Composable
private fun CompactAudioPlayerCard(
  playbackState: AudioPlaybackState,
  onTogglePlayPause: () -> Unit,
  onSeekTo: (Long) -> Unit,
  onCycleSpeed: () -> Unit,
  onToggleSkipSilence: () -> Unit,
) {
  val duration = playbackState.durationMs.coerceAtLeast(1L)
  val pos = playbackState.currentPositionMs.coerceIn(0L, duration)

  Surface(
    modifier = Modifier.fillMaxWidth(),
    color = MaterialTheme.colorScheme.surface,
    shape = MaterialTheme.shapes.medium,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
      verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        Surface(
          onClick = onTogglePlayPause,
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(44.dp).testTag("detail_play_button"),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = if (playbackState.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
              contentDescription = if (playbackState.isPlaying) "Pause audio" else "Play original audio",
              tint = MaterialTheme.colorScheme.onPrimary,
            )
          }
        }

        Column(modifier = Modifier.weight(1f)) {
          Slider(
            value = pos.toFloat(),
            onValueChange = { onSeekTo(it.toLong()) },
            valueRange = 0f..duration.toFloat(),
            modifier = Modifier.fillMaxWidth().height(26.dp),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              ExpressiveScriptFormatter.formatTimestamp(pos),
              style = MaterialTheme.typography.labelSmall,
            )
            Text(
              ExpressiveScriptFormatter.formatTimestamp(duration),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Surface(
          onClick = onToggleSkipSilence,
          shape = RoundedCornerShape(8.dp),
          color = if (playbackState.skipSilence) {
            MaterialTheme.colorScheme.primaryContainer
          } else {
            MaterialTheme.colorScheme.surfaceVariant
          },
          modifier = Modifier.testTag("skip_silence_chip"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
          ) {
            Icon(
              Icons.Filled.FastForward,
              contentDescription = null,
              modifier = Modifier.size(14.dp),
              tint = if (playbackState.skipSilence) {
                MaterialTheme.colorScheme.onPrimaryContainer
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
            )
            Text(
              "Skip Silence",
              style = MaterialTheme.typography.labelSmall,
              color = if (playbackState.skipSilence) {
                MaterialTheme.colorScheme.onPrimaryContainer
              } else {
                MaterialTheme.colorScheme.onSurfaceVariant
              },
            )
          }
        }

        Surface(
          onClick = onCycleSpeed,
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surfaceVariant,
        ) {
          Text(
            "Speed ${playbackState.playbackSpeed}x",
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }
    }
  }
}

@Composable
private fun TimestampScriptPane(
  segments: List<TranscriptSegment>,
  activeSegmentIndex: Int,
  onTapSegment: (TranscriptSegment) -> Unit,
  onEditSegment: (TranscriptSegment) -> Unit,
  modifier: Modifier = Modifier,
) {
  if (segments.isEmpty()) {
    Box(modifier = modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
      Text(
        "No speech detected.\nSwitch to Expressive tab to write notes.",
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    return
  }

  LazyColumn(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
    contentPadding = PaddingValues(vertical = 4.dp),
  ) {
    itemsIndexed(segments, key = { _, seg -> seg.id }) { idx, seg ->
      val isActive = idx == activeSegmentIndex
      Surface(
        modifier = Modifier
          .fillMaxWidth()
          .clickable { onTapSegment(seg) },
        color = if (isActive) {
          MaterialTheme.colorScheme.primaryContainer
        } else {
          MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
          width = if (isActive) 1.5.dp else 1.dp,
          color = if (isActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
        ),
        shape = MaterialTheme.shapes.medium,
      ) {
        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
          if (seg.silenceBeforeMs >= 1300L && idx > 0) {
            Text(
              "... ${String.format(Locale.US, "%.1fs", seg.silenceBeforeMs / 1000.0)} silence",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }

          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Text(
              ExpressiveScriptFormatter.formatTimestamp(seg.startMs),
              style = MaterialTheme.typography.labelMedium,
              color = MaterialTheme.colorScheme.primary,
              modifier = Modifier.padding(top = 2.dp),
            )

            val prefix = if (seg.emotionPrefix.isNotBlank()) "${seg.emotionPrefix} " else ""
            Text(
              prefix + seg.hinglishText,
              style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Normal
              ),
              modifier = Modifier.weight(1f),
            )

            IconButton(
              onClick = { onEditSegment(seg) },
              modifier = Modifier.size(32.dp),
            ) {
              Icon(
                Icons.Filled.Edit,
                contentDescription = "Edit line",
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }
    }
  }
}

@Composable
private fun ParawiseExpressivePane(
  textFieldValue: TextFieldValue,
  hasUnsavedChanges: Boolean,
  ttsState: TtsPreviewState,
  onValueChange: (TextFieldValue) -> Unit,
  onInsertTag: (String) -> Unit,
  onSaveEdits: () -> Unit,
  onRegenerate: () -> Unit,
  onToggleTtsPreview: () -> Unit,
  onCycleTtsRate: () -> Unit,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    // Emotion Tag Bar
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .horizontalScroll(rememberScrollState()),
      horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      EmotionTag.entries.forEach { tag ->
        Surface(
          onClick = { onInsertTag(tag.token) },
          shape = RoundedCornerShape(8.dp),
          color = MaterialTheme.colorScheme.surface,
          border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier.height(36.dp).testTag("insert_tag_${tag.name.lowercase()}"),
        ) {
          Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 10.dp),
          ) {
            Text(
              tag.token,
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.primary,
            )
          }
        }
      }
    }

    OutlinedTextField(
      value = textFieldValue,
      onValueChange = onValueChange,
      modifier = Modifier
        .fillMaxWidth()
        .weight(1f)
        .testTag("parawise_editor"),
      placeholder = {
        Text("<breath> Yaar... kabhi-kabhi lagta hai ki sab kuch ruk gaya ho...")
      },
      colors = OutlinedTextFieldDefaults.colors(
        focusedContainerColor = MaterialTheme.colorScheme.surface,
        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
        unfocusedBorderColor = MaterialTheme.colorScheme.outline,
      ),
      textStyle = MaterialTheme.typography.bodyLarge,
      shape = MaterialTheme.shapes.medium,
    )

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      OutlinedButton(
        onClick = onRegenerate,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
        modifier = Modifier.weight(1f).height(46.dp),
      ) {
        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text("Reset")
      }

      Button(
        onClick = onSaveEdits,
        enabled = hasUnsavedChanges,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.weight(1f).height(46.dp).testTag("save_parawise_button"),
      ) {
        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
        Spacer(Modifier.width(6.dp))
        Text(if (hasUnsavedChanges) "Save" else "Saved")
      }
    }

    // Compact TTS Preview Row
    Surface(
      modifier = Modifier.fillMaxWidth(),
      color = MaterialTheme.colorScheme.surface,
      shape = MaterialTheme.shapes.medium,
      border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Button(
          onClick = onToggleTtsPreview,
          enabled = ttsState.isReady && textFieldValue.text.isNotBlank(),
          shape = RoundedCornerShape(10.dp),
          modifier = Modifier.height(40.dp).testTag("tts_preview_button"),
        ) {
          Icon(
            if (ttsState.isPlaying) Icons.Filled.Stop else Icons.Filled.RecordVoiceOver,
            contentDescription = "Preview script voice",
            modifier = Modifier.size(16.dp),
          )
          Spacer(Modifier.width(6.dp))
          Text(if (ttsState.isPlaying) "Stop" else "Voice Preview")
        }

        Spacer(Modifier.weight(1f))

        Surface(
          onClick = onCycleTtsRate,
          color = MaterialTheme.colorScheme.surfaceVariant,
          shape = RoundedCornerShape(8.dp),
        ) {
          Text(
            "${ttsState.speechRate}x",
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelSmall,
          )
        }
      }
    }
  }
}
