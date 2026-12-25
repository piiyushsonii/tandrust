package com.tandrust.app.core

import java.time.LocalDate
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

object NutritionEngine {

  /**
   * Calculates daily calorie, macro, fiber, and water targets using Mifflin-St Jeor,
   * guaranteeing that (proteinG * 4 + carbsG * 4 + fatG * 9) remains consistent with [DailyTargets.kcal]
   * even for heavier users hitting the calorie safety floor.
   */
  fun calculateTargets(
    profile: UserProfile,
    currentWeightKg: Double,
  ): DailyTargets {
    val safeAge = profile.age.coerceIn(13, 100)
    val safeHeight = profile.heightCm.coerceIn(120.0, 230.0)
    val safeWeight = currentWeightKg.coerceIn(30.0, 250.0)
    val safeTarget = profile.targetWeightKg.coerceIn(30.0, 250.0)

    val sexOffset = when (profile.sex) {
      BiologicalSex.MALE -> 5.0
      BiologicalSex.FEMALE -> -161.0
      BiologicalSex.OTHER -> -78.0
    }
    val bmr = (10.0 * safeWeight) + (6.25 * safeHeight) - (5.0 * safeAge) + sexOffset
    val tdee = bmr * profile.activity.multiplier
    val rawKcal = when (profile.goal) {
      GoalType.LOSE -> tdee - 500.0
      GoalType.MAINTAIN -> tdee
      GoalType.GAIN -> tdee + 320.0
    }
    val floor = when (profile.sex) {
      BiologicalSex.MALE -> 1500.0
      BiologicalSex.FEMALE -> 1200.0
      BiologicalSex.OTHER -> 1350.0
    }
    val kcal = max(rawKcal, floor).roundToInt()

    // Use lean-oriented reference weight to avoid prescribing excessive protein on high-BMI profiles.
    val refW = min(safeWeight, safeTarget + 15.0).coerceAtLeast(40.0)
    val proteinPerKg = when (profile.macroPreset) {
      MacroPreset.BALANCED -> if (profile.goal == GoalType.LOSE) 1.8 else 1.6
      MacroPreset.HIGH_PROTEIN -> 2.1
      MacroPreset.LOW_CARB -> 1.9
    }
    val fatFraction = when (profile.macroPreset) {
      MacroPreset.BALANCED -> 0.23
      MacroPreset.HIGH_PROTEIN -> 0.22
      MacroPreset.LOW_CARB -> 0.35
    }
    var proteinG = (refW * proteinPerKg)
      .roundToInt()
      .coerceIn(60, 240)
    var fatG = max((refW * 0.70).roundToInt(), (kcal * fatFraction / 9.0).roundToInt())
      .coerceAtLeast(35)

    // Guarantee room for >= 50g carbs without inflating macro calories above kcal target.
    val minCarbs = if (profile.macroPreset == MacroPreset.LOW_CARB) 35 else 50
    val availableForPF = kcal - minCarbs * 4
    if (proteinG * 4 + fatG * 9 > availableForPF) {
      val minFat = max(30, (kcal * 0.20 / 9.0).roundToInt())
      fatG = min(fatG, minFat)
      val maxProtein = ((availableForPF - fatG * 9) / 4.0).roundToInt().coerceAtLeast(50)
      proteinG = min(proteinG, maxProtein)
      if (proteinG * 4 + fatG * 9 > availableForPF) {
        fatG = ((availableForPF - proteinG * 4) / 9.0).roundToInt().coerceAtLeast(25)
      }
    }

    val carbsG = max(minCarbs, ((kcal - proteinG * 4 - fatG * 9) / 4.0).roundToInt())
    val fiberG = max(22, ((kcal / 1000.0) * 14.0).roundToInt())
    val waterMl = (((safeWeight * 35.0).roundToInt().coerceIn(2000, 4500)) / 250.0).roundToInt() * 250

    return DailyTargets(
      kcal = kcal,
      proteinG = proteinG,
      carbsG = carbsG,
      fatG = fatG,
      fiberG = fiberG,
      waterMl = waterMl,
    )
  }

  fun computeWeightTrend(logs: List<WeightEntry>): List<WeightPoint> {
    if (logs.isEmpty()) return emptyList()
    val sorted = logs.sortedBy { it.dateKey }
    val alpha = 0.25
    var ema = sorted.first().kg
    return sorted.mapIndexed { idx, entry ->
      ema = if (idx == 0) entry.kg else (entry.kg * alpha + ema * (1.0 - alpha))
      val roundedTrend = (ema * 100.0).roundToInt() / 100.0
      WeightPoint(dateKey = entry.dateKey, rawKg = entry.kg, trendKg = roundedTrend)
    }
  }

  fun computeStreakDays(
    mealsByDate: Map<String, List<MealLog>>,
    workoutHistory: List<WorkoutSession>,
    todayKey: String,
  ): Int {
    val activeDates = buildSet {
      mealsByDate.forEach { (date, list) -> if (list.isNotEmpty()) add(date) }
      workoutHistory.forEach { add(it.dateKey) }
    }
    if (activeDates.isEmpty()) return 0

    val today = runCatching { LocalDate.parse(todayKey) }.getOrNull() ?: return 0
    var cursor = if (activeDates.contains(todayKey)) today else today.minusDays(1)
    if (!activeDates.contains(cursor.toString())) return 0

    var streak = 0
    while (activeDates.contains(cursor.toString())) {
      streak++
      cursor = cursor.minusDays(1)
    }
    return streak
  }

  fun estimateGoalEtaDays(
    trend: List<WeightPoint>,
    targetWeightKg: Double,
    goal: GoalType,
  ): Int? {
    if (trend.size < 2 || goal == GoalType.MAINTAIN) return null
    val first = trend.first()
    val last = trend.last()
    val days = runCatching {
      val d1 = LocalDate.parse(first.dateKey)
      val d2 = LocalDate.parse(last.dateKey)
      java.time.temporal.ChronoUnit.DAYS.between(d1, d2).toInt().coerceAtLeast(1)
    }.getOrDefault(trend.size - 1)

    val dailyDelta = (last.trendKg - first.trendKg) / days.toDouble()
    val remaining = targetWeightKg - last.trendKg
    if (abs(remaining) < 0.2) return 0
    // Only project when trend moves toward the target
    if (remaining * dailyDelta <= 0.005) return null
    return (remaining / dailyDelta).roundToInt().coerceIn(1, 730)
  }

  fun estimate1RM(weightKg: Double, reps: Int): Double {
    if (weightKg <= 0.0 || reps <= 0) return 0.0
    if (reps == 1) return weightKg
    return weightKg * (1.0 + reps / 30.0)
  }

  fun estimateWorkoutBurnKcal(exercises: List<WorkoutExercise>, bodyWeightKg: Double): Int {
    val doneSets = exercises.sumOf { ex -> ex.sets.count { it.done } }
    if (doneSets == 0) return 0
    val volume = exercises.sumOf { ex -> ex.sets.filter { it.done }.sumOf { it.weightKg * it.reps } }
    val minutes = (doneSets * 2.5).coerceAtLeast(10.0)
    val metKcal = (5.0 * 3.5 * bodyWeightKg / 200.0) * minutes
    val volumeBonus = volume * 0.015
    return (metKcal + volumeBonus).roundToInt().coerceIn(40, 1200)
  }

  fun defaultCategoryForHour(hour: Int): MealCategory = when (hour) {
    in 5..10 -> MealCategory.BREAKFAST
    in 11..15 -> MealCategory.LUNCH
    in 16..18 -> MealCategory.SNACK
    else -> MealCategory.DINNER
  }
}
