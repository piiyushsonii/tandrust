package com.tandrust.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tandrust.app.R
import com.tandrust.app.core.*
import com.tandrust.app.ui.glass.LiquidGlassSurface
import com.tandrust.app.ui.glass.TandrustSymmetricDialog
import com.tandrust.app.ui.theme.LocalTandrustPalette
import com.tandrust.app.ui.theme.formatVolume
import com.tandrust.app.ui.theme.formatWeight
import kotlin.math.roundToInt

@Composable
fun ProfileScreen(
  state: AppState,
  currentWeightKg: Double,
  targets: DailyTargets,
  todaySteps: Int,
  todayBurn: Int,
  onUpdateProfile: (UserProfile) -> Unit,
  onUpdateActivity: (Int, Int) -> Unit,
  onDeleteFavorite: (String) -> Unit,
  onLogFavorite: (SavedMealTemplate) -> Unit,
  onOpenOnboarding: () -> Unit,
  onOpenSettings: () -> Unit,
) {
  val palette = LocalTandrustPalette.current
  val weightUnit = state.profile.weightUnit

  var showCalibrator by remember { mutableStateOf(false) }
  var showActivityDialog by remember { mutableStateOf(false) }
  var showAiConfigDialog by remember { mutableStateOf(false) }

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 84.dp, bottom = 122.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item {
      LiquidGlassSurface(
        cornerRadius = 26.dp,
        interactive = true,
        onClick = { showCalibrator = true },
        contentPadding = PaddingValues(18.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
          Icon(Icons.Rounded.Tune, null, tint = palette.secondary)
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text("Goal & Macro Calibration", color = palette.textPrimary, fontWeight = FontWeight.Bold)
            Text(
              "${targets.kcal} kcal · P ${targets.proteinG}g · C ${targets.carbsG}g · F ${targets.fatG}g",
              color = palette.textSecondary,
              fontSize = 12.sp,
            )
            Text(
              "${state.profile.sex.label}, ${state.profile.age}y, ${state.profile.heightCm.roundToInt()}cm · ${state.profile.dietaryPref.label}",
              color = palette.accent,
              fontSize = 11.5.sp,
            )
          }
          Icon(Icons.Rounded.ChevronRight, null, tint = palette.textSecondary)
        }
      }
    }

    item {
      LiquidGlassSurface(
        cornerRadius = 26.dp,
        interactive = true,
        onClick = { showActivityDialog = true },
        contentPadding = PaddingValues(18.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
          Icon(Icons.Rounded.Favorite, null, tint = palette.danger)
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text("Steps & Active Burn Check-in", color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
            Text("Today: $todaySteps steps · +$todayBurn kcal burn", color = palette.textSecondary, fontSize = 12.sp)
          }
          Icon(Icons.Rounded.ChevronRight, null, tint = palette.textSecondary)
        }
      }
    }

    item {
      LiquidGlassSurface(
        cornerRadius = 26.dp,
        interactive = true,
        onClick = { showAiConfigDialog = true },
        contentPadding = PaddingValues(18.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
          Icon(Icons.Rounded.CloudSync, null, tint = palette.secondary)
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text("AI & Cloud Sync", color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
            val connected = state.profile.geminiApiKey.isNotBlank() || state.profile.supabaseUrl.isNotBlank()
            Text(
              if (connected) "Connected on this device" else "Device storage · offline food database",
              color = if (connected) palette.accent else palette.textSecondary,
              fontSize = 12.sp,
            )
          }
          Icon(Icons.Rounded.ChevronRight, null, tint = palette.textSecondary)
        }
      }
    }

    item {
      LiquidGlassSurface(
        cornerRadius = 26.dp,
        tintColor = palette.accentDeep.copy(alpha = if (palette.isLight) 0.14f else 0.24f),
        interactive = true,
        onClick = onOpenSettings,
        contentPadding = PaddingValues(18.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
          Icon(Icons.Rounded.Settings, null, tint = palette.accent)
          Spacer(Modifier.width(12.dp))
          Column(modifier = Modifier.weight(1f)) {
            Text("Appearance & Settings", color = palette.textPrimary, fontWeight = FontWeight.Bold)
            Text(
              "${state.profile.themeId.label} · ${weightUnit.unitSuffix} · ${state.profile.macroPreset.label}",
              color = palette.textSecondary,
              fontSize = 12.sp,
            )
          }
          Icon(Icons.Rounded.ChevronRight, null, tint = palette.textSecondary)
        }
      }
    }

    item {
      OutlinedButton(
        onClick = onOpenOnboarding,
        modifier = Modifier.fillMaxWidth().height(48.dp),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.dp, palette.textPrimary.copy(alpha = 0.18f)),
      ) {
        Text("Edit Initial Setup", color = palette.secondary, fontWeight = FontWeight.SemiBold)
      }
    }

    if (state.savedFavorites.isNotEmpty()) {
      item {
        Text("SAVED FAVORITE MEALS", color = palette.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
      }
      items(state.savedFavorites, key = { it.id }) { fav ->
        LiquidGlassSurface(
          cornerRadius = 20.dp,
          contentPadding = PaddingValues(14.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
              Text(fav.title, color = palette.textPrimary, fontWeight = FontWeight.Bold)
              Text("${fav.category.label} · ${fav.totalKcal} kcal · P ${fav.totalP}g", color = palette.textSecondary, fontSize = 12.sp)
            }
            TextButton(onClick = { onLogFavorite(fav) }) { Text("Log", color = palette.accent) }
            IconButton(onClick = { onDeleteFavorite(fav.id) }) {
              Icon(Icons.Rounded.DeleteOutline, null, tint = palette.textSecondary)
            }
          }
        }
      }
    }
  }

  if (showCalibrator) {
    GoalCalibratorDialog(
      profile = state.profile,
      currentWeightKg = currentWeightKg,
      onDismiss = { showCalibrator = false },
      onSave = { updated ->
        onUpdateProfile(updated)
        showCalibrator = false
      },
    )
  }

  if (showActivityDialog) {
    var stepsStr by remember(todaySteps) { mutableStateOf(todaySteps.toString()) }
    var burnStr by remember(todayBurn) { mutableStateOf(todayBurn.toString()) }
    TandrustSymmetricDialog(
      title = "Daily Activity",
      subtitle = "Update step count and manual energy burn",
      onDismiss = { showActivityDialog = false },
      confirmLabel = "Save",
      onConfirm = {
        onUpdateActivity(stepsStr.toIntOrNull() ?: 0, burnStr.toIntOrNull() ?: 0)
        showActivityDialog = false
      },
    ) {
      OutlinedTextField(
        value = stepsStr,
        onValueChange = { stepsStr = it.filter(Char::isDigit) },
        label = { Text("Steps Today") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = symmetricFieldColors(),
      )
      OutlinedTextField(
        value = burnStr,
        onValueChange = { burnStr = it.filter(Char::isDigit) },
        label = { Text("Manual Active Burn (kcal)") },
        singleLine = true,
        modifier = Modifier.fillMaxWidth(),
        colors = symmetricFieldColors(),
      )
    }
  }

  if (showAiConfigDialog) {
    AiConfigSymmetricDialog(
      profile = state.profile,
      onDismiss = { showAiConfigDialog = false },
      onSave = { updated ->
        onUpdateProfile(updated)
        showAiConfigDialog = false
      },
    )
  }
}

@Composable
private fun GoalCalibratorDialog(
  profile: UserProfile,
  currentWeightKg: Double,
  onDismiss: () -> Unit,
  onSave: (UserProfile) -> Unit,
) {
  val palette = LocalTandrustPalette.current
  var sex by remember { mutableStateOf(profile.sex) }
  var age by remember { mutableIntStateOf(profile.age) }
  var heightCm by remember { mutableDoubleStateOf(profile.heightCm) }
  var targetKg by remember { mutableDoubleStateOf(profile.targetWeightKg) }
  var goal by remember { mutableStateOf(profile.goal) }
  var activity by remember { mutableStateOf(profile.activity) }
  var diet by remember { mutableStateOf(profile.dietaryPref) }
  var macroPreset by remember { mutableStateOf(profile.macroPreset) }

  val draft = profile.copy(
    sex = sex,
    age = age,
    heightCm = heightCm,
    targetWeightKg = targetKg,
    goal = goal,
    activity = activity,
    dietaryPref = diet,
    macroPreset = macroPreset,
  )
  val preview = remember(draft, currentWeightKg) { NutritionEngine.calculateTargets(draft, currentWeightKg) }
  val chipColors = FilterChipDefaults.filterChipColors(
    selectedContainerColor = palette.accentDeep.copy(alpha = if (palette.isLight) 0.18f else 0.36f),
    selectedLabelColor = palette.textPrimary,
    labelColor = palette.textSecondary,
  )
  val sliderColors = SliderDefaults.colors(
    thumbColor = palette.accent,
    activeTrackColor = palette.accent,
    inactiveTrackColor = palette.textPrimary.copy(alpha = 0.16f),
  )

  TandrustSymmetricDialog(
    title = "Calibrate Targets",
    subtitle = "Adjust physiology and macro distribution",
    onDismiss = onDismiss,
    confirmLabel = "Save Targets",
    onConfirm = { onSave(draft) },
  ) {
    LazyColumn(
      modifier = Modifier.heightIn(max = 390.dp).fillMaxWidth(),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      item {
        LiquidGlassSurface(
          modifier = Modifier.fillMaxWidth(),
          cornerRadius = 16.dp,
          tintColor = palette.accentDeep.copy(alpha = if (palette.isLight) 0.14f else 0.28f),
          contentPadding = PaddingValues(12.dp),
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Text("Estimated Daily Targets", color = palette.accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(2.dp))
            Text(
              "${preview.kcal} kcal · P ${preview.proteinG}g · C ${preview.carbsG}g · F ${preview.fatG}g",
              color = palette.textPrimary,
              fontWeight = FontWeight.Bold,
              textAlign = TextAlign.Center,
              fontSize = 13.sp,
            )
          }
        }
      }
      item {
        Text("Sex", color = palette.textSecondary, fontSize = 12.sp)
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          BiologicalSex.entries.forEach { s ->
            SymmetricChoicePill(
              label = s.label,
              selected = sex == s,
              modifier = Modifier.weight(1f),
              onClick = { sex = s },
            )
          }
        }
      }
      item {
        Text("Age: $age yrs", color = palette.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
        Slider(value = age.toFloat(), onValueChange = { age = it.roundToInt() }, valueRange = 16f..80f, colors = sliderColors)
        Text("Height: ${heightCm.roundToInt()} cm", color = palette.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
        Slider(value = heightCm.toFloat(), onValueChange = { heightCm = it.roundToInt().toDouble() }, valueRange = 135f..215f, colors = sliderColors)
        Text("Target Weight: ${formatWeight(targetKg, profile.weightUnit)}", color = palette.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Medium)
        Slider(value = targetKg.toFloat(), onValueChange = { targetKg = (it * 2).roundToInt() / 2.0 }, valueRange = 40f..140f, colors = sliderColors)
      }
      item {
        Text("Goal", color = palette.textSecondary, fontSize = 12.sp)
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          GoalType.entries.forEach { g ->
            SymmetricChoicePill(
              label = g.label,
              selected = goal == g,
              modifier = Modifier.weight(1f),
              onClick = { goal = g },
            )
          }
        }
      }
      item {
        Text("Macro Split", color = palette.textSecondary, fontSize = 12.sp)
        Spacer(Modifier.height(4.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          MacroPreset.entries.forEach { preset ->
            SymmetricChoicePill(
              label = preset.label,
              selected = macroPreset == preset,
              modifier = Modifier.weight(1f),
              onClick = { macroPreset = preset },
            )
          }
        }
      }
      item {
        Text("Activity Level", color = palette.textSecondary, fontSize = 12.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(ActivityLevel.entries) { a ->
            FilterChip(selected = activity == a, onClick = { activity = a }, label = { Text(a.label, fontSize = 11.sp) }, colors = chipColors)
          }
        }
      }
      item {
        Text("Dietary Preference", color = palette.textSecondary, fontSize = 12.sp)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
          items(DietaryPreference.entries) { d ->
            FilterChip(selected = diet == d, onClick = { diet = d }, label = { Text(d.label, fontSize = 11.sp) }, colors = chipColors)
          }
        }
      }
    }
  }
}

@Composable
fun OnboardingDialog(
  initialProfile: UserProfile,
  initialWeightKg: Double,
  onComplete: (UserProfile, Double) -> Unit,
) {
  val palette = LocalTandrustPalette.current
  var sex by remember { mutableStateOf(initialProfile.sex) }
  var age by remember { mutableIntStateOf(initialProfile.age) }
  var heightCm by remember { mutableDoubleStateOf(initialProfile.heightCm) }
  var startWeightKg by remember { mutableDoubleStateOf(initialWeightKg) }
  var targetWeightKg by remember { mutableDoubleStateOf(initialProfile.targetWeightKg) }
  var goal by remember { mutableStateOf(initialProfile.goal) }
  var diet by remember { mutableStateOf(initialProfile.dietaryPref) }
  var macroPreset by remember { mutableStateOf(initialProfile.macroPreset) }

  val draft = initialProfile.copy(
    sex = sex,
    age = age,
    heightCm = heightCm,
    targetWeightKg = targetWeightKg,
    goal = goal,
    dietaryPref = diet,
    macroPreset = macroPreset,
  )
  val targets = remember(draft, startWeightKg) { NutritionEngine.calculateTargets(draft, startWeightKg) }
  val chipColors = FilterChipDefaults.filterChipColors(
    selectedContainerColor = palette.accentDeep.copy(alpha = if (palette.isLight) 0.18f else 0.36f),
    selectedLabelColor = palette.textPrimary,
    labelColor = palette.textSecondary,
  )
  val sliderColors = SliderDefaults.colors(
    thumbColor = palette.accent,
    activeTrackColor = palette.accent,
    inactiveTrackColor = palette.textPrimary.copy(alpha = 0.16f),
  )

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
    LazyColumn(
      modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
      contentPadding = PaddingValues(20.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
          Image(
            painter = painterResource(R.drawable.tandrust_logo),
            contentDescription = "Tandrust Logo",
            modifier = Modifier.size(44.dp),
          )
          Column {
            Text("Welcome to Tandrust", color = palette.textPrimary, fontSize = 25.sp, fontWeight = FontWeight.ExtraBold)
            Text("Set up your calorie, macro, and hydration targets.", color = palette.textSecondary, fontSize = 13.sp)
          }
        }
      }
      item {
        LiquidGlassSurface(
          modifier = Modifier.fillMaxWidth(),
          cornerRadius = 24.dp,
          tintColor = palette.accentDeep.copy(alpha = if (palette.isLight) 0.14f else 0.28f),
          contentPadding = PaddingValues(16.dp),
        ) {
          Column(modifier = Modifier.fillMaxWidth()) {
            Text("DAILY TARGET", color = palette.accent, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
            Spacer(Modifier.height(4.dp))
            Text("${targets.kcal} kcal / day", color = palette.textPrimary, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Text(
              "Protein ${targets.proteinG}g · Carbs ${targets.carbsG}g · Fat ${targets.fatG}g · Water ${formatVolume(targets.waterMl, initialProfile.volumeUnit)}",
              color = palette.textSecondary,
              fontSize = 12.5.sp,
            )
          }
        }
      }
      item {
        Text("Sex & Diet", color = palette.textPrimary, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          BiologicalSex.entries.forEach { s ->
            SymmetricChoicePill(
              label = s.label,
              selected = sex == s,
              modifier = Modifier.weight(1f),
              onClick = { sex = s },
            )
          }
        }
        Spacer(Modifier.height(8.dp))
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(DietaryPreference.entries) { d ->
            FilterChip(selected = diet == d, onClick = { diet = d }, label = { Text(d.label) }, colors = chipColors)
          }
        }
      }
      item {
        Text("Age: $age yrs · Height: ${heightCm.roundToInt()} cm", color = palette.textPrimary, fontWeight = FontWeight.Medium)
        Slider(value = age.toFloat(), onValueChange = { age = it.roundToInt() }, valueRange = 16f..75f, colors = sliderColors)
        Slider(value = heightCm.toFloat(), onValueChange = { heightCm = it.roundToInt().toDouble() }, valueRange = 140f..210f, colors = sliderColors)
      }
      item {
        Text(
          "Current: ${formatWeight(startWeightKg, initialProfile.weightUnit)} · Target: ${formatWeight(targetWeightKg, initialProfile.weightUnit)}",
          color = palette.textPrimary,
          fontWeight = FontWeight.Medium,
        )
        Slider(value = startWeightKg.toFloat(), onValueChange = { startWeightKg = (it * 2).roundToInt() / 2.0 }, valueRange = 40f..140f, colors = sliderColors)
        Slider(value = targetWeightKg.toFloat(), onValueChange = { targetWeightKg = (it * 2).roundToInt() / 2.0 }, valueRange = 40f..140f, colors = sliderColors)
      }
      item {
        Text("Primary Goal", color = palette.textPrimary, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          GoalType.entries.forEach { g ->
            SymmetricChoicePill(
              label = g.label,
              selected = goal == g,
              modifier = Modifier.weight(1f),
              onClick = { goal = g },
            )
          }
        }
      }
      item {
        Text("Macro Split", color = palette.textPrimary, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(6.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          MacroPreset.entries.forEach { preset ->
            SymmetricChoicePill(
              label = preset.label,
              selected = macroPreset == preset,
              modifier = Modifier.weight(1f),
              onClick = { macroPreset = preset },
            )
          }
        }
      }
      item {
        Button(
          onClick = { onComplete(draft, startWeightKg) },
          modifier = Modifier.fillMaxWidth().height(54.dp),
          shape = RoundedCornerShape(22.dp),
          colors = ButtonDefaults.buttonColors(containerColor = palette.accentDeep, contentColor = Color.White),
        ) {
          Text("Continue", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
        }
      }
    }
  }
}
