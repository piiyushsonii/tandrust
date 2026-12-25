package com.tandrust.app.core

import kotlinx.serialization.Serializable
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

@Serializable
enum class BiologicalSex(val label: String) {
  MALE("Male"),
  FEMALE("Female"),
  OTHER("Other")
}

@Serializable
enum class GoalType(val label: String) {
  LOSE("Fat Loss"),
  MAINTAIN("Maintain"),
  GAIN("Lean Gain")
}

@Serializable
enum class ActivityLevel(val label: String, val multiplier: Double) {
  SEDENTARY("Sedentary", 1.2),
  LIGHT("Light (1-2x/wk)", 1.375),
  MODERATE("Moderate (3-4x/wk)", 1.55),
  ACTIVE("Active (5-6x/wk)", 1.725),
  ATHLETE("Athlete (2x/day)", 1.9)
}

@Serializable
enum class DietaryPreference(val label: String) {
  ALL("All Foods"),
  VEGETARIAN("Vegetarian"),
  EGGETARIAN("Eggetarian"),
  VEGAN("Vegan")
}

@Serializable
enum class MealCategory(val label: String) {
  BREAKFAST("Breakfast"),
  LUNCH("Lunch"),
  DINNER("Dinner"),
  SNACK("Snacks")
}

@Serializable
enum class AppThemeId(val label: String) {
  OBSIDIAN("Obsidian"),
  MIDNIGHT("Midnight"),
  EMBER("Ember"),
  FOREST("Forest"),
  DAYLIGHT("Daylight")
}

@Serializable
enum class WeightUnit(val label: String, val unitSuffix: String) {
  KG("Kilograms (kg)", "kg"),
  LBS("Pounds (lbs)", "lbs")
}

@Serializable
enum class VolumeUnit(val label: String) {
  ML("Metric (L / ml)"),
  OZ("US (fl oz)")
}

@Serializable
enum class MacroPreset(val label: String) {
  BALANCED("Balanced"),
  HIGH_PROTEIN("High Protein"),
  LOW_CARB("Lower Carb")
}

@Serializable
data class UserProfile(
  val sex: BiologicalSex = BiologicalSex.MALE,
  val age: Int = 26,
  val heightCm: Double = 175.0,
  val targetWeightKg: Double = 68.0,
  val goal: GoalType = GoalType.LOSE,
  val activity: ActivityLevel = ActivityLevel.MODERATE,
  val dietaryPref: DietaryPreference = DietaryPreference.ALL,
  val macroPreset: MacroPreset = MacroPreset.BALANCED,
  val themeId: AppThemeId = AppThemeId.OBSIDIAN,
  val weightUnit: WeightUnit = WeightUnit.KG,
  val volumeUnit: VolumeUnit = VolumeUnit.ML,
  val onboardingCompleted: Boolean = false,
  val supabaseUrl: String = "",
  val supabaseAnonKey: String = "",
  val geminiApiKey: String = "",
)

@Serializable
data class DailyTargets(
  val kcal: Int,
  val proteinG: Int,
  val carbsG: Int,
  val fatG: Int,
  val fiberG: Int,
  val waterMl: Int,
)

@Serializable
data class FoodItem(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val quantityLabel: String,
  val grams: Double,
  val calories: Double,
  val proteinG: Double,
  val carbsG: Double,
  val fatG: Double,
  val fiberG: Double = 0.0,
) {
  fun scaled(factor: Double): FoodItem {
    val f = factor.coerceIn(0.1, 10.0)
    if (abs(f - 1.0) < 1e-4) return this
    val nextGrams = (grams * f * 10.0).roundToInt() / 10.0
    val nextLabel = formatScaledQuantity(quantityLabel, nextGrams, f)
    return copy(
      quantityLabel = nextLabel,
      grams = nextGrams,
      calories = calories * f,
      proteinG = proteinG * f,
      carbsG = carbsG * f,
      fatG = fatG * f,
      fiberG = fiberG * f,
    )
  }

  companion object {
    private val GRAM_ONLY_RX = Regex("""^\d+(?:\.\d+)?\s*(g|gm|grams?|ml)$""", RegexOption.IGNORE_CASE)
    private val LEADING_NUM_RX = Regex("""^(\d+(?:\.\d+)?)\s+(.+)$""")

    fun formatScaledQuantity(original: String, nextGrams: Double, factor: Double): String {
      val trimmed = original.trim()
      val gramMatch = GRAM_ONLY_RX.matchEntire(trimmed)
      if (gramMatch != null) {
        val unit = if (gramMatch.groupValues[1].equals("ml", ignoreCase = true)) "ml" else "g"
        return "${nextGrams.roundToInt()}$unit"
      }
      val numMatch = LEADING_NUM_RX.matchEntire(trimmed)
      if (numMatch != null) {
        val baseQty = numMatch.groupValues[1].toDoubleOrNull()
        val unitPart = numMatch.groupValues[2]
        if (baseQty != null) {
          val scaledQty = baseQty * factor
          val qtyStr = if (abs(scaledQty - scaledQty.roundToInt()) < 0.08) {
            "${scaledQty.roundToInt()}"
          } else {
            String.format("%.1f", scaledQty)
          }
          return "$qtyStr $unitPart"
        }
      }
      val factorStr = if (abs(factor - factor.roundToInt()) < 0.05) {
        "${factor.roundToInt()}x"
      } else {
        String.format("%.2fx", factor).trimEnd('0').trimEnd('.')
      }
      return "$factorStr $trimmed (${nextGrams.roundToInt()}g)"
    }
  }
}

@Serializable
data class MealLog(
  val id: String = UUID.randomUUID().toString(),
  val dateKey: String,
  val category: MealCategory = MealCategory.LUNCH,
  val title: String,
  val confidence: Double = 1.0,
  val items: List<FoodItem>,
  val healthTip: String? = null,
  val isOfflineEstimate: Boolean = false,
  val inputMethod: String = "manual",
  val loggedAtEpochMs: Long = System.currentTimeMillis(),
) {
  val totalKcal: Int get() = items.sumOf { it.calories }.roundToInt()
  val totalP: Int get() = items.sumOf { it.proteinG }.roundToInt()
  val totalC: Int get() = items.sumOf { it.carbsG }.roundToInt()
  val totalF: Int get() = items.sumOf { it.fatG }.roundToInt()
  val totalFiber: Int get() = items.sumOf { it.fiberG }.roundToInt()

  fun scaled(factor: Double): MealLog {
    val scaledItems = items.map { it.scaled(factor) }
    return copy(items = scaledItems)
  }
}

@Serializable
data class SavedMealTemplate(
  val id: String = UUID.randomUUID().toString(),
  val title: String,
  val category: MealCategory,
  val items: List<FoodItem>,
) {
  val totalKcal: Int get() = items.sumOf { it.calories }.roundToInt()
  val totalP: Int get() = items.sumOf { it.proteinG }.roundToInt()
}

@Serializable
data class WeightEntry(
  val dateKey: String,
  val kg: Double,
)

data class WeightPoint(
  val dateKey: String,
  val rawKg: Double,
  val trendKg: Double,
)

@Serializable
data class WorkoutSet(
  val id: String = UUID.randomUUID().toString(),
  val weightKg: Double,
  val reps: Int,
  val done: Boolean = false,
)

@Serializable
data class WorkoutExercise(
  val id: String = UUID.randomUUID().toString(),
  val name: String,
  val muscleGroup: String,
  val sets: List<WorkoutSet>,
)

@Serializable
data class ExercisePR(
  val bestWeightKg: Double,
  val bestReps: Int,
  val bestEstimated1RM: Double,
)

@Serializable
data class WorkoutSession(
  val id: String = UUID.randomUUID().toString(),
  val dateKey: String,
  val title: String,
  val exercises: List<WorkoutExercise>,
  val durationMinutes: Int,
  val estimatedBurnKcal: Int,
  val completedAtEpochMs: Long = System.currentTimeMillis(),
) {
  val totalVolumeKg: Double
    get() = exercises.sumOf { ex -> ex.sets.filter { it.done }.sumOf { it.weightKg * it.reps } }
  val completedSetsCount: Int
    get() = exercises.sumOf { ex -> ex.sets.count { it.done } }
}

@Serializable
data class AppState(
  val profile: UserProfile = UserProfile(),
  val mealsByDate: Map<String, List<MealLog>> = emptyMap(),
  val waterByDate: Map<String, Int> = emptyMap(),
  val stepsByDate: Map<String, Int> = emptyMap(),
  val manualBurnByDate: Map<String, Int> = emptyMap(),
  val weightLogs: List<WeightEntry> = emptyList(),
  val savedFavorites: List<SavedMealTemplate> = emptyList(),
  val activeWorkoutTitle: String = "Upper Push / Pull",
  val activeWorkoutExercises: List<WorkoutExercise> = emptyList(),
  val workoutHistory: List<WorkoutSession> = emptyList(),
  val exercisePRs: Map<String, ExercisePR> = emptyMap(),
  val lastActiveDateKey: String = "",
)
