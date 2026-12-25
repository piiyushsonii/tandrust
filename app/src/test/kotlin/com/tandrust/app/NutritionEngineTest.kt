package com.tandrust.app

import com.tandrust.app.core.*
import org.junit.Assert.*
import org.junit.Test
import kotlin.math.abs

class NutritionEngineTest {

  @Test
  fun targetsStayConsistentAtSafetyFloorEvenForHeavierProfiles() {
    val profile = UserProfile(
      sex = BiologicalSex.FEMALE,
      age = 45,
      heightCm = 158.0,
      targetWeightKg = 80.0,
      goal = GoalType.LOSE,
      activity = ActivityLevel.SEDENTARY,
    )
    val t = NutritionEngine.calculateTargets(profile, currentWeightKg = 95.0)
    assertTrue("Calories should respect female floor", t.kcal >= 1200)
    val macroKcal = t.proteinG * 4 + t.carbsG * 4 + t.fatG * 9
    assertTrue(
      "Macro kcal ($macroKcal) should closely match target kcal (${t.kcal})",
      abs(macroKcal - t.kcal) <= 50,
    )
    assertTrue(t.carbsG >= 50)
    assertEquals(0, t.waterMl % 250)
  }

  @Test
  fun streakCountsConsecutiveLoggedDaysEndingTodayOrYesterday() {
    val meal = MealLog(
      dateKey = "2026-12-15",
      title = "Oats",
      items = listOf(FoodItem(name = "Oats", quantityLabel = "50g", grams = 50.0, calories = 190.0, proteinG = 6.5, carbsG = 33.0, fatG = 3.5)),
    )
    val map = mapOf(
      "2026-12-15" to listOf(meal),
      "2026-12-14" to listOf(meal),
      "2026-12-13" to listOf(meal),
      "2026-12-11" to listOf(meal),
    )
    assertEquals(3, NutritionEngine.computeStreakDays(map, emptyList(), "2026-12-15"))
  }

  @Test
  fun weightTrendSmoothsAndEstimatesEta() {
    val pts = NutritionEngine.computeWeightTrend(
      listOf(
        WeightEntry("2026-12-01", 75.0),
        WeightEntry("2026-12-08", 74.0),
        WeightEntry("2026-12-15", 73.0),
      )
    )
    assertEquals(3, pts.size)
    assertEquals(75.0, pts.first().trendKg, 0.01)
    assertTrue(pts.last().trendKg < 75.0)
    val eta = NutritionEngine.estimateGoalEtaDays(pts, 70.0, GoalType.LOSE)
    assertNotNull(eta)
    assertTrue(eta!! > 0)
  }

  @Test
  fun macroPresetsShiftProteinFatAndCarbsConsistently() {
    val base = UserProfile(
      sex = BiologicalSex.MALE,
      age = 27,
      heightCm = 178.0,
      targetWeightKg = 74.0,
      goal = GoalType.MAINTAIN,
      activity = ActivityLevel.MODERATE,
    )
    val balanced = NutritionEngine.calculateTargets(base.copy(macroPreset = MacroPreset.BALANCED), currentWeightKg = 76.0)
    val highProtein = NutritionEngine.calculateTargets(base.copy(macroPreset = MacroPreset.HIGH_PROTEIN), currentWeightKg = 76.0)
    val lowCarb = NutritionEngine.calculateTargets(base.copy(macroPreset = MacroPreset.LOW_CARB), currentWeightKg = 76.0)

    assertEquals(balanced.kcal, highProtein.kcal)
    assertEquals(balanced.kcal, lowCarb.kcal)
    assertTrue("High protein preset should yield more protein than balanced", highProtein.proteinG > balanced.proteinG)
    assertTrue("Low carb preset should yield fewer carbs than balanced", lowCarb.carbsG < balanced.carbsG)
    assertTrue("Low carb preset should allocate more fat than balanced", lowCarb.fatG > balanced.fatG)

    listOf(balanced, highProtein, lowCarb).forEach { target ->
      val macroKcal = target.proteinG * 4 + target.carbsG * 4 + target.fatG * 9
      assertTrue(
        "Macro kcal ($macroKcal) should closely match target kcal (${target.kcal})",
        abs(macroKcal - target.kcal) <= 50,
      )
    }
  }
}
