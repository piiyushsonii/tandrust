package com.tandrust.app.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tandrust.app.core.*
import com.tandrust.app.ui.glass.LiquidGlassSurface
import com.tandrust.app.ui.glass.TandrustSymmetricDialog
import com.tandrust.app.ui.theme.LocalTandrustPalette
import com.tandrust.app.ui.theme.paletteFor

@Composable
fun SettingsDialog(
  profile: UserProfile,
  currentWeightKg: Double,
  onUpdateProfile: (UserProfile) -> Unit,
  onClearTodayLogs: () -> Unit,
  onResetAllData: () -> Unit,
  onReopenOnboarding: () -> Unit,
  onDismiss: () -> Unit,
) {
  val palette = LocalTandrustPalette.current
  val targets = remember(profile, currentWeightKg) {
    NutritionEngine.calculateTargets(profile, currentWeightKg)
  }

  var showAiDialog by remember { mutableStateOf(false) }
  var showClearTodayConfirm by remember { mutableStateOf(false) }
  var showResetAllConfirm by remember { mutableStateOf(false) }
  var statusNote by remember { mutableStateOf<String?>(null) }

  BackHandler(onBack = onDismiss)

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(palette.background)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = {},
      ),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(horizontal = 16.dp),
    ) {
      // Centered Header
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close settings", tint = palette.textPrimary)
        }
        Text(
          text = "Settings",
          color = palette.textPrimary,
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
        )
        Spacer(Modifier.width(48.dp))
      }

      LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 6.dp, bottom = 28.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
      ) {
        if (statusNote != null) {
          item {
            LiquidGlassSurface(
              cornerRadius = 18.dp,
              tintColor = palette.accentDeep.copy(alpha = 0.24f),
              contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.CheckCircle, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                Text(statusNote!!, color = palette.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
              }
            }
          }
        }

        // 1. Theme Selector
        item {
          LiquidGlassSurface(cornerRadius = 24.dp, contentPadding = PaddingValues(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Palette, null, tint = palette.accent, modifier = Modifier.size(18.dp))
                Text("Appearance", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
              }
              Text("Choose a color theme for the workspace and dock.", color = palette.textSecondary, fontSize = 12.5.sp)
              LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(AppThemeId.entries) { theme ->
                  ThemeSwatchTile(
                    theme = theme,
                    selected = profile.themeId == theme,
                    onClick = { onUpdateProfile(profile.copy(themeId = theme)) },
                  )
                }
              }
            }
          }
        }

        // 2. Units
        item {
          LiquidGlassSurface(cornerRadius = 24.dp, contentPadding = PaddingValues(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Straighten, null, tint = palette.secondary, modifier = Modifier.size(18.dp))
                Text("Units", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
              }

              Text("Weight", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                WeightUnit.entries.forEach { unit ->
                  val sel = profile.weightUnit == unit
                  SymmetricChoicePill(
                    label = unit.label,
                    selected = sel,
                    modifier = Modifier.weight(1f),
                    onClick = { onUpdateProfile(profile.copy(weightUnit = unit)) },
                  )
                }
              }

              Text("Hydration Volume", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.Medium)
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                VolumeUnit.entries.forEach { unit ->
                  val sel = profile.volumeUnit == unit
                  SymmetricChoicePill(
                    label = unit.label,
                    selected = sel,
                    modifier = Modifier.weight(1f),
                    onClick = { onUpdateProfile(profile.copy(volumeUnit = unit)) },
                  )
                }
              }
            }
          }
        }

        // 3. Macro Split Preset
        item {
          LiquidGlassSurface(cornerRadius = 24.dp, contentPadding = PaddingValues(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Tune, null, tint = palette.warm, modifier = Modifier.size(18.dp))
                Text("Macro Distribution", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
              }
              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MacroPreset.entries.forEach { preset ->
                  SymmetricChoicePill(
                    label = preset.label,
                    selected = profile.macroPreset == preset,
                    modifier = Modifier.weight(1f),
                    onClick = { onUpdateProfile(profile.copy(macroPreset = preset)) },
                  )
                }
              }
              Text(
                text = "Daily targets: ${targets.kcal} kcal · P ${targets.proteinG}g · C ${targets.carbsG}g · F ${targets.fatG}g",
                color = palette.accent,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
              )
            }
          }
        }

        // 4. AI & Cloud Configuration
        item {
          LiquidGlassSurface(
            cornerRadius = 24.dp,
            interactive = true,
            onClick = { showAiDialog = true },
            contentPadding = PaddingValues(18.dp),
          ) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(Icons.Rounded.CloudQueue, null, tint = palette.secondary, modifier = Modifier.size(20.dp))
                Column {
                  Text("AI & Cloud Sync", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                  val geminiState = if (profile.geminiApiKey.isNotBlank()) "Gemini active" else "Gemini not configured"
                  val cloudState = if (profile.supabaseUrl.isNotBlank()) "Cloud linked" else "Device storage"
                  Text("$geminiState · $cloudState", color = palette.textSecondary, fontSize = 12.sp)
                }
              }
              Icon(Icons.Rounded.ChevronRight, null, tint = palette.textSecondary)
            }
          }
        }

        // 5. Data Management
        item {
          LiquidGlassSurface(cornerRadius = 24.dp, contentPadding = PaddingValues(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Storage, null, tint = palette.danger, modifier = Modifier.size(18.dp))
                Text("Data & Setup", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.5.sp)
              }

              OutlinedButton(
                onClick = {
                  onDismiss()
                  onReopenOnboarding()
                },
                modifier = Modifier.fillMaxWidth().height(46.dp),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, palette.textPrimary.copy(alpha = 0.16f)),
              ) {
                Text("Run Initial Setup Again", color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
              }

              Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                  onClick = { showClearTodayConfirm = true },
                  modifier = Modifier.weight(1f).height(46.dp),
                  shape = RoundedCornerShape(14.dp),
                  border = BorderStroke(1.dp, palette.warm.copy(alpha = 0.55f)),
                ) {
                  Text("Clear Today", color = palette.warm, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
                OutlinedButton(
                  onClick = { showResetAllConfirm = true },
                  modifier = Modifier.weight(1f).height(46.dp),
                  shape = RoundedCornerShape(14.dp),
                  border = BorderStroke(1.dp, palette.danger.copy(alpha = 0.6f)),
                ) {
                  Text("Reset All", color = palette.danger, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                }
              }
            }
          }
        }

        // 6. About
        item {
          LiquidGlassSurface(cornerRadius = 24.dp, contentPadding = PaddingValues(18.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Text("Tandrust · Version 1.0", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
              Text(
                "Nutrition, hydration, weight, and strength records stay on your device unless you add cloud keys.",
                color = palette.textSecondary,
                fontSize = 12.sp,
                lineHeight = 17.sp,
              )
            }
          }
        }
      }
    }
  }

  if (showAiDialog) {
    AiConfigSymmetricDialog(
      profile = profile,
      onDismiss = { showAiDialog = false },
      onSave = { updated ->
        onUpdateProfile(updated)
        showAiDialog = false
        statusNote = "Integration settings saved"
      },
    )
  }

  if (showClearTodayConfirm) {
    TandrustSymmetricDialog(
      title = "Clear Today's Logs?",
      subtitle = "Meals, water, and activity recorded today will be removed. Past days and PRs stay intact.",
      onDismiss = { showClearTodayConfirm = false },
      confirmLabel = "Clear Today",
      confirmColor = palette.warm,
      onConfirm = {
        onClearTodayLogs()
        showClearTodayConfirm = false
        statusNote = "Today's logs cleared"
      },
    ) {}
  }

  if (showResetAllConfirm) {
    TandrustSymmetricDialog(
      title = "Reset All Data?",
      subtitle = "Deletes all logged meals, weight entries, workouts, favorites, and resets your profile.",
      onDismiss = { showResetAllConfirm = false },
      confirmLabel = "Reset Data",
      confirmColor = palette.danger,
      onConfirm = {
        onResetAllData()
        showResetAllConfirm = false
        onDismiss()
      },
    ) {}
  }
}

@Composable
private fun ThemeSwatchTile(
  theme: AppThemeId,
  selected: Boolean,
  onClick: () -> Unit,
) {
  val preview = remember(theme) { paletteFor(theme) }
  val activePalette = LocalTandrustPalette.current
  val borderColor = if (selected) activePalette.accent else activePalette.textPrimary.copy(alpha = 0.14f)

  Column(
    modifier = Modifier
      .width(92.dp)
      .clip(RoundedCornerShape(18.dp))
      .background(preview.background)
      .border(width = if (selected) 2.dp else 1.dp, color = borderColor, shape = RoundedCornerShape(18.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 10.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
      Box(
        modifier = Modifier
          .size(18.dp)
          .clip(CircleShape)
          .background(Brush.linearGradient(listOf(preview.accent, preview.accentDeep))),
      )
      Box(
        modifier = Modifier
          .size(14.dp)
          .clip(CircleShape)
          .background(Brush.linearGradient(listOf(preview.secondary, preview.orb2))),
      )
    }
    Text(
      text = theme.label,
      color = preview.textPrimary,
      fontSize = 12.5.sp,
      fontWeight = FontWeight.Bold,
      textAlign = TextAlign.Center,
    )
    Text(
      text = if (preview.isLight) "Light" else "Dark",
      color = preview.textSecondary,
      fontSize = 10.5.sp,
      textAlign = TextAlign.Center,
    )
  }
}

@Composable
internal fun SymmetricChoicePill(
  label: String,
  selected: Boolean,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  val palette = LocalTandrustPalette.current
  val bg = if (selected) palette.accentDeep.copy(alpha = if (palette.isLight) 0.16f else 0.30f) else palette.textPrimary.copy(alpha = 0.06f)
  val border = if (selected) palette.accent else palette.textPrimary.copy(alpha = 0.14f)
  val textColor = if (selected) palette.textPrimary else palette.textSecondary

  Box(
    modifier = modifier
      .height(44.dp)
      .clip(RoundedCornerShape(14.dp))
      .background(bg)
      .border(1.dp, border, RoundedCornerShape(14.dp))
      .clickable(onClick = onClick)
      .padding(horizontal = 8.dp),
    contentAlignment = Alignment.Center,
  ) {
    Text(
      text = label,
      color = textColor,
      fontSize = 12.sp,
      fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
      textAlign = TextAlign.Center,
      maxLines = 1,
    )
  }
}

@Composable
internal fun AiConfigSymmetricDialog(
  profile: UserProfile,
  onDismiss: () -> Unit,
  onSave: (UserProfile) -> Unit,
) {
  val palette = LocalTandrustPalette.current
  var geminiKey by remember { mutableStateOf(profile.geminiApiKey) }
  var sbUrl by remember { mutableStateOf(profile.supabaseUrl) }
  var sbKey by remember { mutableStateOf(profile.supabaseAnonKey) }

  TandrustSymmetricDialog(
    title = "AI & Cloud Configuration",
    subtitle = "Stored locally on your device for meal scanning and optional sync.",
    onDismiss = onDismiss,
    confirmLabel = "Save",
    onConfirm = {
      onSave(
        profile.copy(
          geminiApiKey = geminiKey.trim(),
          supabaseUrl = sbUrl.trim(),
          supabaseAnonKey = sbKey.trim(),
        )
      )
    },
  ) {
    OutlinedTextField(
      value = geminiKey,
      onValueChange = { geminiKey = it },
      label = { Text("Gemini API Key") },
      visualTransformation = PasswordVisualTransformation(),
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
      colors = symmetricFieldColors(),
    )
    OutlinedTextField(
      value = sbUrl,
      onValueChange = { sbUrl = it },
      label = { Text("Supabase Project URL") },
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
      colors = symmetricFieldColors(),
    )
    OutlinedTextField(
      value = sbKey,
      onValueChange = { sbKey = it },
      label = { Text("Supabase Anon Key") },
      visualTransformation = PasswordVisualTransformation(),
      singleLine = true,
      modifier = Modifier.fillMaxWidth(),
      colors = symmetricFieldColors(),
    )
  }
}

@Composable
internal fun symmetricFieldColors(): TextFieldColors {
  val palette = LocalTandrustPalette.current
  return OutlinedTextFieldDefaults.colors(
    focusedTextColor = palette.textPrimary,
    unfocusedTextColor = palette.textPrimary,
    focusedBorderColor = palette.accent,
    unfocusedBorderColor = palette.textPrimary.copy(alpha = 0.25f),
    focusedLabelColor = palette.accent,
    unfocusedLabelColor = palette.textSecondary,
    cursorColor = palette.accent,
  )
}
