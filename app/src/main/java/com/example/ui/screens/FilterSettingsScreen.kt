package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.model.AudioFilterSettings
import com.example.data.model.SpeechMode
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun FilterSettingsScreen(
  settings: AudioFilterSettings,
  onSetSpeechMode: (SpeechMode) -> Unit,
  onSetNoiseGateDb: (Float) -> Unit,
  onSetRoadFilter: (Boolean) -> Unit,
  onSetHardwareNs: (Boolean) -> Unit,
  onSetSilenceThresholdMs: (Long) -> Unit,
  onSetAutoBreath: (Boolean) -> Unit,
  modifier: Modifier = Modifier,
) {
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
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 16.dp, vertical = 12.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Text(
        "Filter & Audio",
        style = MaterialTheme.typography.headlineMedium,
        color = MaterialTheme.colorScheme.onBackground,
      )

      // Group 1: Noise & Mic Filter
      Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            "Noise Reduction",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
          )

          SettingsSwitchRow(
            title = "Road Rumble Filter",
            subtitle = "Reduces low-frequency traffic and engine noise",
            checked = settings.roadRumbleFilterEnabled,
            onCheckedChange = onSetRoadFilter,
            testTag = "switch_road_filter",
          )

          HorizontalDivider(color = MaterialTheme.colorScheme.outline)

          SettingsSwitchRow(
            title = "Hardware Noise Suppressor",
            subtitle = "Use built-in device noise suppression",
            checked = settings.hardwareNoiseSuppressorEnabled,
            onCheckedChange = onSetHardwareNs,
            testTag = "switch_hw_ns",
          )

          HorizontalDivider(color = MaterialTheme.colorScheme.outline)

          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text("Noise Gate", style = MaterialTheme.typography.bodyLarge)
              Text(
                "${settings.noiseGateDb.roundToInt()} dB",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Slider(
              value = settings.noiseGateDb,
              onValueChange = onSetNoiseGateDb,
              valueRange = -58f..-22f,
            )
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              FilterChip(
                selected = settings.noiseGateDb <= -48f,
                onClick = { onSetNoiseGateDb(-50f) },
                label = { Text("Quiet") },
                shape = RoundedCornerShape(10.dp),
              )
              FilterChip(
                selected = settings.noiseGateDb in -47f..-38f,
                onClick = { onSetNoiseGateDb(-42f) },
                label = { Text("Normal") },
                shape = RoundedCornerShape(10.dp),
              )
              FilterChip(
                selected = settings.noiseGateDb > -38f,
                onClick = { onSetNoiseGateDb(-34f) },
                label = { Text("Roadside") },
                shape = RoundedCornerShape(10.dp),
              )
            }
          }
        }
      }

      // Group 2: Script & Silence
      Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = MaterialTheme.shapes.large,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
      ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
          Text(
            "Script Formatting",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
          )

          Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Text("Paragraph Silence Break", style = MaterialTheme.typography.bodyLarge)
              Text(
                String.format(Locale.US, "%.1fs", settings.silencePauseThresholdMs / 1000.0),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.primary,
              )
            }
            Slider(
              value = settings.silencePauseThresholdMs.toFloat(),
              onValueChange = { onSetSilenceThresholdMs(it.toLong()) },
              valueRange = 800f..3500f,
            )
          }

          HorizontalDivider(color = MaterialTheme.colorScheme.outline)

          SettingsSwitchRow(
            title = "Auto <breath> Tag",
            subtitle = "Add breath marker after long pauses",
            checked = settings.autoBreathTagEnabled,
            onCheckedChange = onSetAutoBreath,
          )

          HorizontalDivider(color = MaterialTheme.colorScheme.outline)

          Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text("Default Speech Mode", style = MaterialTheme.typography.bodyLarge)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              SpeechMode.entries.forEach { mode ->
                FilterChip(
                  selected = settings.speechMode == mode,
                  onClick = { onSetSpeechMode(mode) },
                  label = { Text(mode.label) },
                  shape = RoundedCornerShape(10.dp),
                )
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun SettingsSwitchRow(
  title: String,
  subtitle: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  testTag: String? = null,
) {
  Row(
    modifier = Modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.SpaceBetween,
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
      Text(title, style = MaterialTheme.typography.bodyLarge)
      Text(
        subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
    Switch(
      checked = checked,
      onCheckedChange = onCheckedChange,
      modifier = if (testTag != null) Modifier.testTag(testTag) else Modifier,
    )
  }
}
