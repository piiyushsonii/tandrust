package com.tandrust.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tandrust.app.core.*
import com.tandrust.app.ui.glass.LiquidGlassSurface
import com.tandrust.app.ui.glass.TandrustSymmetricDialog
import com.tandrust.app.ui.theme.LocalTandrustPalette
import com.tandrust.app.ui.theme.formatWeight
import kotlinx.coroutines.delay

@Composable
fun WorkoutScreen(
  state: AppState,
  onSwitchTemplate: (WorkoutTemplate) -> Unit,
  onAddExercise: (ExerciseTemplate) -> Unit,
  onRemoveExercise: (String) -> Unit,
  onAddSet: (String) -> Unit,
  onDeleteSet: (String, String) -> Unit,
  onUpdateSet: (String, String, Double, Int, Boolean) -> Unit,
  isNewPR: (String, WorkoutSet) -> Boolean,
  onCompleteWorkout: () -> WorkoutSession?,
) {
  val palette = LocalTandrustPalette.current
  val haptic = LocalHapticFeedback.current
  var restSeconds by remember { mutableIntStateOf(0) }
  var showExercisePicker by remember { mutableStateOf(false) }
  var completedBanner by remember { mutableStateOf<WorkoutSession?>(null) }

  LaunchedEffect(restSeconds) {
    if (restSeconds > 0) {
      delay(1000)
      if (restSeconds == 1) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
      restSeconds -= 1
    }
  }

  val totalDoneSets = state.activeWorkoutExercises.sumOf { ex -> ex.sets.count { it.done } }

  Box(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
      modifier = Modifier.fillMaxSize(),
      contentPadding = PaddingValues(
        start = 16.dp,
        end = 16.dp,
        top = if (restSeconds > 0) 144.dp else 84.dp,
        bottom = 122.dp,
      ),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      item {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Text(state.activeWorkoutTitle, color = palette.textPrimary, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            TextButton(onClick = { showExercisePicker = true }) {
              Icon(Icons.Rounded.Add, null, tint = palette.secondary, modifier = Modifier.size(16.dp))
              Spacer(Modifier.width(4.dp))
              Text("Exercise", color = palette.secondary, fontWeight = FontWeight.Bold)
            }
          }

          LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(WorkoutCatalog.templates) { tpl ->
              val sel = state.activeWorkoutTitle == tpl.title
              FilterChip(
                selected = sel,
                onClick = { onSwitchTemplate(tpl) },
                label = { Text(tpl.title, fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                  selectedContainerColor = palette.accentDeep.copy(alpha = if (palette.isLight) 0.18f else 0.35f),
                  selectedLabelColor = palette.textPrimary,
                  labelColor = palette.textSecondary,
                ),
              )
            }
          }
        }
      }

      if (completedBanner != null) {
        item {
          LiquidGlassSurface(
            cornerRadius = 22.dp,
            tintColor = palette.accentDeep.copy(alpha = if (palette.isLight) 0.16f else 0.36f),
            contentPadding = PaddingValues(14.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
              Icon(Icons.Rounded.EmojiEvents, null, tint = palette.warm)
              Spacer(Modifier.width(10.dp))
              Column(modifier = Modifier.weight(1f)) {
                Text("Workout Saved", color = palette.textPrimary, fontWeight = FontWeight.Bold)
                Text(
                  "${completedBanner!!.completedSetsCount} sets · +${completedBanner!!.estimatedBurnKcal} kcal added to Today",
                  color = palette.textSecondary,
                  fontSize = 12.sp,
                )
              }
              IconButton(onClick = { completedBanner = null }) {
                Icon(Icons.Rounded.Close, null, tint = palette.textPrimary, modifier = Modifier.size(18.dp))
              }
            }
          }
        }
      }

      items(state.activeWorkoutExercises, key = { it.id }) { exercise ->
        val pr = state.exercisePRs[exercise.name]
        LiquidGlassSurface(
          cornerRadius = 26.dp,
          contentPadding = PaddingValues(16.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(exercise.name, color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                  Text(exercise.muscleGroup, color = palette.secondary, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                  if (pr != null) {
                    Text(
                      "Best: ${formatWeight(pr.bestWeightKg, state.profile.weightUnit)} × ${pr.bestReps}",
                      color = palette.warm,
                      fontSize = 11.5.sp,
                    )
                  }
                }
              }
              if (state.activeWorkoutExercises.size > 1) {
                IconButton(onClick = { onRemoveExercise(exercise.id) }, modifier = Modifier.size(30.dp)) {
                  Icon(Icons.Rounded.DeleteOutline, null, tint = palette.textSecondary, modifier = Modifier.size(18.dp))
                }
              }
            }

            exercise.sets.forEachIndexed { idx, set ->
              val setPr = isNewPR(exercise.name, set)
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth(),
              ) {
                Text("${idx + 1}", color = palette.textSecondary, fontWeight = FontWeight.Bold, modifier = Modifier.width(18.dp))
                StepperPill(
                  label = formatWeight(set.weightKg, state.profile.weightUnit),
                  onDec = { onUpdateSet(exercise.id, set.id, -2.5, 0, false) },
                  onInc = { onUpdateSet(exercise.id, set.id, 2.5, 0, false) },
                  modifier = Modifier.weight(1f),
                )
                StepperPill(
                  label = "${set.reps}r",
                  onDec = { onUpdateSet(exercise.id, set.id, 0.0, -1, false) },
                  onInc = { onUpdateSet(exercise.id, set.id, 0.0, 1, false) },
                  modifier = Modifier.weight(0.85f),
                )
                Box(
                  modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(if (set.done) palette.accentDeep else palette.textPrimary.copy(alpha = 0.12f))
                    .clickable {
                      haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                      val becomingDone = !set.done
                      onUpdateSet(exercise.id, set.id, 0.0, 0, true)
                      if (becomingDone) restSeconds = 90
                    },
                  contentAlignment = Alignment.Center,
                ) {
                  Icon(
                    imageVector = if (setPr) Icons.Rounded.EmojiEvents else Icons.Rounded.Check,
                    contentDescription = "Complete Set",
                    tint = if (set.done) Color.White else palette.textSecondary,
                    modifier = Modifier.size(19.dp),
                  )
                }
                if (exercise.sets.size > 1) {
                  IconButton(
                    onClick = { onDeleteSet(exercise.id, set.id) },
                    modifier = Modifier.size(26.dp),
                  ) {
                    Icon(Icons.Rounded.Close, null, tint = palette.textSecondary, modifier = Modifier.size(15.dp))
                  }
                }
              }
            }

            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
              TextButton(onClick = { onAddSet(exercise.id) }) {
                Text("+ Add Set", color = palette.secondary, fontWeight = FontWeight.SemiBold)
              }
            }
          }
        }
      }

      item {
        Button(
          onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            val logged = onCompleteWorkout()
            if (logged != null) {
              restSeconds = 0
              completedBanner = logged
            }
          },
          enabled = totalDoneSets > 0,
          modifier = Modifier.fillMaxWidth().height(50.dp),
          shape = RoundedCornerShape(20.dp),
          colors = ButtonDefaults.buttonColors(containerColor = palette.accentDeep, contentColor = Color.White),
        ) {
          Text(
            text = if (totalDoneSets > 0) "Finish Workout ($totalDoneSets sets)" else "Check off sets to finish workout",
            fontWeight = FontWeight.ExtraBold,
          )
        }
      }

      if (state.workoutHistory.isNotEmpty()) {
        item {
          Text("RECENT SESSIONS", color = palette.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
        }
        items(state.workoutHistory.take(5), key = { it.id }) { session ->
          LiquidGlassSurface(
            cornerRadius = 20.dp,
            contentPadding = PaddingValues(14.dp),
          ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
              Column {
                Text(session.title, color = palette.textPrimary, fontWeight = FontWeight.Bold)
                Text(
                  "${session.dateKey} · ${session.completedSetsCount} sets · ${formatWeight(session.totalVolumeKg, state.profile.weightUnit)} vol",
                  color = palette.textSecondary,
                  fontSize = 12.sp,
                )
              }
              Text("+${session.estimatedBurnKcal} kcal", color = palette.danger, fontWeight = FontWeight.Bold)
            }
          }
        }
      }
    }

    // Floating Rest Timer
    AnimatedVisibility(
      visible = restSeconds > 0,
      modifier = Modifier
        .align(Alignment.TopCenter)
        .padding(top = 80.dp, start = 20.dp, end = 20.dp),
    ) {
      LiquidGlassSurface(
        cornerRadius = 26.dp,
        tintColor = palette.secondaryDeep.copy(alpha = if (palette.isLight) 0.20f else 0.45f),
        borderAlpha = 0.40f,
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
      ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
          Icon(Icons.Rounded.Timer, null, tint = palette.textPrimary, modifier = Modifier.size(18.dp))
          Spacer(Modifier.width(8.dp))
          Text(
            text = "Rest ${String.format("%02d:%02d", restSeconds / 60, restSeconds % 60)}",
            color = palette.textPrimary,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 15.sp,
          )
          Spacer(Modifier.weight(1f))
          TextButton(onClick = { restSeconds = (restSeconds - 15).coerceAtLeast(1) }) { Text("-15s", color = palette.textPrimary) }
          TextButton(onClick = { restSeconds += 15 }) { Text("+15s", color = palette.textPrimary) }
          TextButton(onClick = { restSeconds = 0 }) { Text("Skip", color = palette.danger, fontWeight = FontWeight.Bold) }
        }
      }
    }
  }

  if (showExercisePicker) {
    TandrustSymmetricDialog(
      title = "Add Exercise",
      subtitle = "Tap a movement to append to this workout",
      onDismiss = { showExercisePicker = false },
      dismissLabel = "Close",
    ) {
      LazyColumn(modifier = Modifier.heightIn(max = 340.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items(WorkoutCatalog.exerciseLibrary) { ex ->
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .clip(RoundedCornerShape(14.dp))
              .background(palette.textPrimary.copy(alpha = 0.06f))
              .clickable {
                onAddExercise(ex)
                showExercisePicker = false
              }
              .padding(12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
          ) {
            Column {
              Text(ex.name, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
              Text(ex.muscleGroup, color = palette.secondary, fontSize = 11.5.sp)
            }
            Icon(Icons.Rounded.Add, null, tint = palette.accent)
          }
        }
      }
    }
  }
}

@Composable
private fun StepperPill(
  label: String,
  onDec: () -> Unit,
  onInc: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalTandrustPalette.current
  val haptic = LocalHapticFeedback.current
  Row(
    modifier = modifier
      .height(36.dp)
      .clip(RoundedCornerShape(12.dp))
      .background(palette.textPrimary.copy(alpha = 0.08f)),
    verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(
      modifier = Modifier
        .fillMaxHeight()
        .clickable { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onDec() }
        .padding(horizontal = 8.dp),
      contentAlignment = Alignment.Center,
    ) {
      Icon(Icons.Rounded.Remove, null, tint = palette.textSecondary, modifier = Modifier.size(15.dp))
    }
    Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
      Text(label, color = palette.textPrimary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, maxLines = 1)
    }
    Box(
      modifier = Modifier
        .fillMaxHeight()
        .clickable { haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove); onInc() }
        .padding(horizontal = 8.dp),
      contentAlignment = Alignment.Center,
    ) {
      Icon(Icons.Rounded.Add, null, tint = palette.textSecondary, modifier = Modifier.size(15.dp))
    }
  }
}
