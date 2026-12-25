package com.tandrust.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.DirectionsWalk
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tandrust.app.core.*
import com.tandrust.app.ui.glass.LiquidGlassRuler
import com.tandrust.app.ui.glass.LiquidGlassSurface
import com.tandrust.app.ui.glass.TandrustSymmetricDialog
import com.tandrust.app.ui.theme.*
import kotlin.math.abs

@Composable
fun DashboardScreen(
  state: AppState,
  currentWeightKg: Double,
  targets: DailyTargets,
  todayMeals: List<MealLog>,
  waterMl: Int,
  steps: Int,
  activeBurn: Int,
  onLogWater: (Int) -> Unit,
  onLogWeight: (Double) -> Unit,
  onOpenLogger: (LoggerMode, MealCategory) -> Unit,
  onEditMeal: (MealLog) -> Unit,
  onDeleteMeal: (MealLog) -> Unit,
  onLogFavorite: (SavedMealTemplate) -> Unit,
) {
  val palette = LocalTandrustPalette.current
  val haptic = LocalHapticFeedback.current
  var openMacro by remember { mutableStateOf<String?>(null) }
  var showWeightSheet by remember { mutableStateOf(false) }

  val eatenKcal = todayMeals.sumOf { it.totalKcal }
  val eatenP = todayMeals.sumOf { it.totalP }
  val eatenC = todayMeals.sumOf { it.totalC }
  val eatenF = todayMeals.sumOf { it.totalF }
  val eatenFiber = todayMeals.sumOf { it.totalFiber }
  val rawDelta = targets.kcal - eatenKcal
  val isOver = rawDelta < 0
  val progress = (eatenKcal.toFloat() / targets.kcal.coerceAtLeast(1)).coerceIn(0f, 1f)
  val animatedProgress by animateFloatAsState(progress, tween(550), label = "ringProg")

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 84.dp, bottom = 122.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // 1. Energy & Macros Hero Card
    item {
      LiquidGlassSurface(
        cornerRadius = 30.dp,
        contentPadding = PaddingValues(20.dp),
      ) {
        Column {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Box(modifier = Modifier.size(112.dp), contentAlignment = Alignment.Center) {
              Canvas(modifier = Modifier.fillMaxSize()) {
                val stroke = 10.dp.toPx()
                val arcSize = Size(size.width - stroke, size.height - stroke)
                val topLeft = Offset(stroke / 2f, stroke / 2f)
                drawArc(
                  color = palette.textPrimary.copy(alpha = 0.10f),
                  startAngle = 0f,
                  sweepAngle = 360f,
                  useCenter = false,
                  topLeft = topLeft,
                  size = arcSize,
                  style = Stroke(width = stroke),
                )
                drawArc(
                  brush = Brush.sweepGradient(
                    if (isOver) listOf(palette.danger, palette.warm, palette.danger)
                    else listOf(palette.accent, palette.secondary, palette.accent)
                  ),
                  startAngle = -90f,
                  sweepAngle = 360f * animatedProgress,
                  useCenter = false,
                  topLeft = topLeft,
                  size = arcSize,
                  style = Stroke(width = stroke, cap = StrokeCap.Round),
                )
              }
              Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                  text = "${abs(rawDelta)}",
                  color = if (isOver) palette.danger else palette.textPrimary,
                  fontSize = 25.sp,
                  fontWeight = FontWeight.ExtraBold,
                )
                Text(
                  text = if (isOver) "kcal over" else "kcal left",
                  color = if (isOver) palette.danger else palette.textSecondary,
                  fontSize = 11.sp,
                )
              }
            }

            Spacer(Modifier.width(18.dp))

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
              Text("Daily Energy", color = palette.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
              StatDotRow(palette.accent, "Eaten", "$eatenKcal / ${targets.kcal}")
              StatDotRow(palette.danger, "Active Burn", "+$activeBurn kcal")
              StatDotRow(palette.secondary, "Fiber", "${eatenFiber}g / ${targets.fiberG}g")
            }
          }

          Spacer(Modifier.height(16.dp))

          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            MacroPill(
              name = "Protein",
              current = eatenP,
              target = targets.proteinG,
              color = palette.secondary,
              selected = openMacro == "Protein",
              modifier = Modifier.weight(1f),
            ) {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              openMacro = if (openMacro == "Protein") null else "Protein"
            }
            MacroPill(
              name = "Carbs",
              current = eatenC,
              target = targets.carbsG,
              color = palette.warm,
              selected = openMacro == "Carbs",
              modifier = Modifier.weight(1f),
            ) {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              openMacro = if (openMacro == "Carbs") null else "Carbs"
            }
            MacroPill(
              name = "Fat",
              current = eatenF,
              target = targets.fatG,
              color = palette.danger,
              selected = openMacro == "Fat",
              modifier = Modifier.weight(1f),
            ) {
              haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
              openMacro = if (openMacro == "Fat") null else "Fat"
            }
          }

          AnimatedVisibility(visible = openMacro != null) {
            val (cur, tgt) = when (openMacro) {
              "Protein" -> eatenP to targets.proteinG
              "Carbs" -> eatenC to targets.carbsG
              else -> eatenF to targets.fatG
            }
            val rem = tgt - cur
            val formattedWt = formatWeight(currentWeightKg, state.profile.weightUnit)
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
                .background(palette.textPrimary.copy(alpha = 0.08f), RoundedCornerShape(14.dp))
                .padding(10.dp),
            ) {
              Text(
                text = if (rem >= 0) "$openMacro: ${rem}g left today ($formattedWt · ${state.profile.goal.label})"
                else "$openMacro: ${abs(rem)}g over ${tgt}g target today.",
                color = palette.textSecondary,
                fontSize = 12.sp,
              )
            }
          }
        }
      }
    }

    // 2. Weight Ruler & Hydration Cards (symmetrical equal-height row)
    item {
      Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        LiquidGlassSurface(
          modifier = Modifier.weight(1f).fillMaxHeight(),
          cornerRadius = 24.dp,
          interactive = true,
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            showWeightSheet = true
          },
          contentPadding = PaddingValues(16.dp),
        ) {
          Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.AutoMirrored.Rounded.DirectionsWalk, null, tint = palette.accent, modifier = Modifier.size(18.dp))
              Spacer(Modifier.width(6.dp))
              Text("$steps steps", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
            }
            Spacer(Modifier.height(8.dp))
            Text(
              text = "Weight: ${formatWeight(currentWeightKg, state.profile.weightUnit)}",
              color = palette.textSecondary,
              fontSize = 13.sp,
            )
            Spacer(Modifier.height(4.dp))
            Text("Update weight", color = palette.accent, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
          }
        }

        val waterFill by animateFloatAsState(
          targetValue = (waterMl.toFloat() / targets.waterMl.coerceAtLeast(250)).coerceIn(0f, 1f),
          animationSpec = tween(420),
          label = "waterFill",
        )
        val unitStepLabel = if (state.profile.volumeUnit == VolumeUnit.OZ) "+8.5 oz" else "+250 ml"
        val undoStepLabel = if (state.profile.volumeUnit == VolumeUnit.OZ) "-8.5 oz" else "-250"
        LiquidGlassSurface(
          modifier = Modifier.weight(1f).fillMaxHeight(),
          cornerRadius = 24.dp,
          interactive = true,
          contentPadding = PaddingValues(0.dp),
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            onLogWater(250)
          },
        ) {
          Box(modifier = Modifier.fillMaxSize()) {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(fraction = waterFill)
                .align(Alignment.BottomCenter)
                .background(palette.secondaryDeep.copy(alpha = if (palette.isLight) 0.16f else 0.28f))
            )
            Column(
              modifier = Modifier.fillMaxSize().padding(16.dp),
              verticalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Rounded.WaterDrop, null, tint = palette.secondary, modifier = Modifier.size(17.dp))
                  Spacer(Modifier.width(4.dp))
                  Text(
                    text = formatVolume(waterMl, state.profile.volumeUnit),
                    color = palette.textPrimary,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                  )
                }
                if (waterMl > 0) {
                  Text(
                    text = undoStepLabel,
                    color = palette.textSecondary,
                    fontSize = 11.sp,
                    modifier = Modifier
                      .clip(RoundedCornerShape(8.dp))
                      .background(palette.textPrimary.copy(alpha = 0.10f))
                      .clickable { onLogWater(-250) }
                      .padding(horizontal = 6.dp, vertical = 2.dp),
                  )
                }
              }
              Spacer(Modifier.height(8.dp))
              Text(
                text = "Goal: ${formatVolume(targets.waterMl, state.profile.volumeUnit)}",
                color = palette.textSecondary,
                fontSize = 13.sp,
              )
              Spacer(Modifier.height(4.dp))
              Text("Tap $unitStepLabel", color = palette.secondary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
            }
          }
        }
      }
    }

    // 3. Saved Favorites Strip (when present)
    if (state.savedFavorites.isNotEmpty()) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text("QUICK FAVORITES", color = palette.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
          LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(state.savedFavorites, key = { it.id }) { fav ->
              LiquidGlassSurface(
                cornerRadius = 18.dp,
                interactive = true,
                onClick = {
                  haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                  onLogFavorite(fav)
                },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
              ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                  Icon(Icons.Rounded.Star, null, tint = palette.warm, modifier = Modifier.size(15.dp))
                  Spacer(Modifier.width(6.dp))
                  Column {
                    Text(fav.title, color = palette.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text("${fav.totalKcal} kcal · ${fav.totalP}g P", color = palette.accent, fontSize = 11.sp)
                  }
                }
              }
            }
          }
        }
      }
    }

    // 4. Today's Meals by Category
    item {
      Row(
        modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text("TODAY'S MEALS", color = palette.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
        TextButton(onClick = { onOpenLogger(LoggerMode.SEARCH, NutritionEngine.defaultCategoryForHour(java.time.LocalTime.now().hour)) }) {
          Icon(Icons.Rounded.Add, null, tint = palette.accent, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Add Food", color = palette.accent, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
        }
      }
    }

    if (todayMeals.isEmpty()) {
      item {
        LiquidGlassSurface(
          cornerRadius = 26.dp,
          contentPadding = PaddingValues(20.dp),
        ) {
          Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
            Icon(Icons.Rounded.RestaurantMenu, null, tint = palette.accent, modifier = Modifier.size(30.dp))
            Spacer(Modifier.height(8.dp))
            Text("No meals logged yet today", color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 15.sp)
            Spacer(Modifier.height(4.dp))
            Text(
              "Search foods, scan a barcode, or describe a meal.",
              color = palette.textSecondary,
              fontSize = 12.5.sp,
              textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(14.dp))
            Button(
              onClick = { onOpenLogger(LoggerMode.SEARCH, MealCategory.BREAKFAST) },
              colors = ButtonDefaults.buttonColors(containerColor = palette.accentDeep, contentColor = Color.White),
            ) {
              Text("Log First Meal")
            }
          }
        }
      }
    } else {
      MealCategory.entries.forEach { cat ->
        val catMeals = todayMeals.filter { it.category == cat }
        if (catMeals.isNotEmpty()) {
          val catKcal = catMeals.sumOf { it.totalKcal }
          item(key = "hdr_${cat.name}") {
            Row(
              modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(cat.label, color = palette.textPrimary, fontSize = 14.sp, fontWeight = FontWeight.Bold)
              Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("$catKcal kcal", color = palette.accent, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                Text(
                  text = "+ Add",
                  color = palette.secondary,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                  modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable { onOpenLogger(LoggerMode.SEARCH, cat) }
                    .padding(horizontal = 6.dp, vertical = 2.dp),
                )
              }
            }
          }
          items(catMeals, key = { it.id }) { meal ->
            LiquidGlassSurface(
              cornerRadius = 22.dp,
              interactive = true,
              onClick = { onEditMeal(meal) },
              contentPadding = PaddingValues(14.dp),
            ) {
              Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                  modifier = Modifier
                    .size(44.dp)
                    .background(palette.accent.copy(alpha = 0.20f), RoundedCornerShape(14.dp)),
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = when (meal.inputMethod) {
                      "barcode" -> Icons.Rounded.QrCodeScanner
                      "ai_photo" -> Icons.Rounded.CameraAlt
                      "ai_voice" -> Icons.Rounded.Mic
                      else -> Icons.Rounded.Restaurant
                    },
                    contentDescription = null,
                    tint = palette.accent,
                    modifier = Modifier.size(21.dp),
                  )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                  Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = meal.title,
                      color = palette.textPrimary,
                      fontSize = 14.5.sp,
                      fontWeight = FontWeight.Bold,
                      maxLines = 1,
                      overflow = TextOverflow.Ellipsis,
                      modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("${meal.totalKcal} kcal", color = palette.accent, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                  }
                  Spacer(Modifier.height(3.dp))
                  Text(
                    text = "P ${meal.totalP}g · C ${meal.totalC}g · F ${meal.totalF}g · ${meal.items.size} item(s)",
                    color = palette.textSecondary,
                    fontSize = 12.sp,
                  )
                }
                IconButton(onClick = { onDeleteMeal(meal) }, modifier = Modifier.size(32.dp)) {
                  Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete", tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                }
              }
            }
          }
        }
      }
    }
  }

  if (showWeightSheet) {
    var pendingKg by remember(currentWeightKg) { mutableDoubleStateOf(currentWeightKg) }
    TandrustSymmetricDialog(
      title = "Log Morning Weight",
      subtitle = "Slide ruler to set today's measurement",
      onDismiss = { showWeightSheet = false },
      confirmLabel = "Save ${formatWeight(pendingKg, state.profile.weightUnit)}",
      onConfirm = {
        onLogWeight(pendingKg)
        showWeightSheet = false
      },
    ) {
      LiquidGlassRuler(
        valueKg = pendingKg,
        weightUnit = state.profile.weightUnit,
        onValueChanged = { pendingKg = it },
      )
    }
  }
}

@Composable
private fun StatDotRow(color: Color, label: String, value: String) {
  val palette = LocalTandrustPalette.current
  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
    Box(modifier = Modifier.size(8.dp).background(color, CircleShape))
    Spacer(Modifier.width(8.dp))
    Text(label, color = palette.textSecondary, fontSize = 13.sp, modifier = Modifier.weight(1f))
    Text(value, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
  }
}

@Composable
private fun MacroPill(
  name: String,
  current: Int,
  target: Int,
  color: Color,
  selected: Boolean,
  modifier: Modifier = Modifier,
  onClick: () -> Unit,
) {
  val palette = LocalTandrustPalette.current
  Column(
    modifier = modifier
      .clip(RoundedCornerShape(18.dp))
      .background(if (selected) color.copy(alpha = if (palette.isLight) 0.14f else 0.22f) else palette.textPrimary.copy(alpha = 0.06f))
      .border(1.dp, if (selected) color else palette.textPrimary.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
      .clickable(onClick = onClick)
      .padding(10.dp),
  ) {
    Text(name, color = palette.textSecondary, fontSize = 11.sp)
    Text("${current}g", color = palette.textPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold)
    Spacer(Modifier.height(5.dp))
    LinearProgressIndicator(
      progress = { (current.toFloat() / target.coerceAtLeast(1)).coerceIn(0f, 1f) },
      modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp)),
      color = color,
      trackColor = palette.textPrimary.copy(alpha = 0.12f),
    )
  }
}
