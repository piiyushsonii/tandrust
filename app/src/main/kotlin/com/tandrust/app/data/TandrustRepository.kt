package com.tandrust.app.data

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import com.tandrust.app.core.*
import com.tandrust.app.widget.TandrustWidgetProvider
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.time.LocalDate
import kotlin.math.roundToInt

class TandrustStore(
  private val context: Context?,
  private val todayProvider: () -> String = { LocalDate.now().toString() },
) {
  private val json = Json {
    ignoreUnknownKeys = true
    prettyPrint = false
  }

  private val stateFile: File? = context?.let { File(it.filesDir, "tandrust_state_v2.json") }

  private val _state = MutableStateFlow(loadInitialState())
  val state: StateFlow<AppState> = _state.asStateFlow()

  private fun loadInitialState(): AppState {
    val today = todayProvider()
    val loaded = stateFile?.takeIf { it.exists() }?.let { file ->
      runCatching { json.decodeFromString<AppState>(file.readText()) }.getOrNull()
    }
    if (loaded != null) {
      return loaded.copy(lastActiveDateKey = today)
    }

    val defaultTemplate = WorkoutCatalog.templates.first()
    return AppState(
      profile = UserProfile(onboardingCompleted = false),
      weightLogs = emptyList(),
      activeWorkoutTitle = defaultTemplate.title,
      activeWorkoutExercises = WorkoutCatalog.instantiateExercises(defaultTemplate),
      lastActiveDateKey = today,
    )
  }

  fun ensureCurrentDate() {
    val today = todayProvider()
    if (_state.value.lastActiveDateKey != today) {
      _state.update { it.copy(lastActiveDateKey = today) }
      persistAndSyncWidget()
    }
  }

  fun currentDateKey(): String {
    ensureCurrentDate()
    return _state.value.lastActiveDateKey
  }

  fun currentWeightKg(s: AppState = _state.value): Double =
    s.weightLogs.maxByOrNull { it.dateKey }?.kg ?: 72.4

  fun targetsFor(s: AppState = _state.value): DailyTargets =
    NutritionEngine.calculateTargets(s.profile, currentWeightKg(s))

  fun todayMeals(s: AppState = _state.value): List<MealLog> =
    s.mealsByDate[s.lastActiveDateKey].orEmpty()

  fun todayWaterMl(s: AppState = _state.value): Int =
    s.waterByDate[s.lastActiveDateKey] ?: 0

  fun todaySteps(s: AppState = _state.value): Int =
    s.stepsByDate[s.lastActiveDateKey] ?: 0

  fun todayActiveBurn(s: AppState = _state.value): Int {
    val key = s.lastActiveDateKey
    val manual = s.manualBurnByDate[key] ?: 0
    val workout = s.workoutHistory.filter { it.dateKey == key }.sumOf { it.estimatedBurnKcal }
    return manual + workout
  }

  fun addMeal(meal: MealLog) {
    val key = currentDateKey()
    val stamped = meal.copy(dateKey = key, loggedAtEpochMs = System.currentTimeMillis())
    _state.update { s ->
      val current = s.mealsByDate[key].orEmpty()
      s.copy(mealsByDate = s.mealsByDate + (key to (listOf(stamped) + current)))
    }
    persistAndSyncWidget()
  }

  fun updateMeal(updated: MealLog) {
    val key = updated.dateKey.ifEmpty { currentDateKey() }
    _state.update { s ->
      val list = s.mealsByDate[key].orEmpty().map { if (it.id == updated.id) updated else it }
      s.copy(mealsByDate = s.mealsByDate + (key to list))
    }
    persistAndSyncWidget()
  }

  fun deleteMeal(mealId: String, dateKey: String = currentDateKey()) {
    _state.update { s ->
      val list = s.mealsByDate[dateKey].orEmpty().filterNot { it.id == mealId }
      s.copy(mealsByDate = s.mealsByDate + (dateKey to list))
    }
    persistAndSyncWidget()
  }

  fun saveFavoriteMeal(meal: MealLog) {
    _state.update { s ->
      val existing = s.savedFavorites.any { it.title.equals(meal.title, ignoreCase = true) }
      if (existing) return@update s
      val tpl = SavedMealTemplate(title = meal.title, category = meal.category, items = meal.items)
      s.copy(savedFavorites = listOf(tpl) + s.savedFavorites)
    }
    persistAndSyncWidget()
  }

  fun deleteFavoriteMeal(id: String) {
    _state.update { s -> s.copy(savedFavorites = s.savedFavorites.filterNot { it.id == id }) }
    persistAndSyncWidget()
  }

  fun logFavoriteMeal(fav: SavedMealTemplate) {
    addMeal(
      MealLog(
        dateKey = currentDateKey(),
        category = fav.category,
        title = fav.title,
        confidence = 1.0,
        items = fav.items.map { it.copy(id = java.util.UUID.randomUUID().toString()) },
        inputMethod = "favorite",
        isOfflineEstimate = false,
      )
    )
  }

  fun addWater(deltaMl: Int) {
    val key = currentDateKey()
    _state.update { s ->
      val next = ((s.waterByDate[key] ?: 0) + deltaMl).coerceIn(0, 6000)
      s.copy(waterByDate = s.waterByDate + (key to next))
    }
    persistAndSyncWidget()
  }

  fun logWeight(kg: Double) {
    val key = currentDateKey()
    val cleanKg = (kg.coerceIn(30.0, 250.0) * 10.0).roundToInt() / 10.0
    _state.update { s ->
      val filtered = s.weightLogs.filterNot { it.dateKey == key }
      s.copy(weightLogs = (filtered + WeightEntry(key, cleanKg)).sortedBy { it.dateKey })
    }
    persistAndSyncWidget()
  }

  fun updateDailyActivity(steps: Int, manualBurnKcal: Int) {
    val key = currentDateKey()
    _state.update { s ->
      s.copy(
        stepsByDate = s.stepsByDate + (key to steps.coerceIn(0, 100000)),
        manualBurnByDate = s.manualBurnByDate + (key to manualBurnKcal.coerceIn(0, 5000)),
      )
    }
    persistAndSyncWidget()
  }

  fun updateProfile(profile: UserProfile) {
    _state.update { it.copy(profile = profile) }
    persistAndSyncWidget()
  }

  fun completeOnboarding(profile: UserProfile, startingWeightKg: Double) {
    updateProfile(profile.copy(onboardingCompleted = true))
    logWeight(startingWeightKg)
  }

  fun clearTodayLogs() {
    val key = currentDateKey()
    _state.update { s ->
      s.copy(
        mealsByDate = s.mealsByDate - key,
        waterByDate = s.waterByDate - key,
        stepsByDate = s.stepsByDate - key,
        manualBurnByDate = s.manualBurnByDate - key,
      )
    }
    persistAndSyncWidget()
  }

  fun resetAllData() {
    val today = currentDateKey()
    val defaultTemplate = WorkoutCatalog.templates.first()
    _state.value = AppState(
      profile = UserProfile(onboardingCompleted = false),
      weightLogs = emptyList(),
      activeWorkoutTitle = defaultTemplate.title,
      activeWorkoutExercises = WorkoutCatalog.instantiateExercises(defaultTemplate),
      lastActiveDateKey = today,
    )
    persistAndSyncWidget()
  }

  // --- Workout Builder & PR Tracking ---

  fun switchWorkoutTemplate(template: WorkoutTemplate) {
    _state.update { s ->
      s.copy(
        activeWorkoutTitle = template.title,
        activeWorkoutExercises = WorkoutCatalog.instantiateExercises(template),
      )
    }
    persistAndSyncWidget()
  }

  fun addExerciseToActive(template: ExerciseTemplate) {
    val prev = _state.value.exercisePRs[template.name]
    val weight = prev?.bestWeightKg ?: template.defaultWeightKg
    val reps = prev?.bestReps ?: template.defaultReps
    val exercise = WorkoutExercise(
      name = template.name,
      muscleGroup = template.muscleGroup,
      sets = listOf(WorkoutSet(weightKg = weight, reps = reps), WorkoutSet(weightKg = weight, reps = reps)),
    )
    _state.update { s -> s.copy(activeWorkoutExercises = s.activeWorkoutExercises + exercise) }
    persistAndSyncWidget()
  }

  fun removeExerciseFromActive(exerciseId: String) {
    _state.update { s ->
      s.copy(activeWorkoutExercises = s.activeWorkoutExercises.filterNot { it.id == exerciseId })
    }
    persistAndSyncWidget()
  }

  fun addSet(exerciseId: String) {
    _state.update { s ->
      val updated = s.activeWorkoutExercises.map { ex ->
        if (ex.id != exerciseId) ex
        else {
          val last = ex.sets.lastOrNull() ?: WorkoutSet(weightKg = 20.0, reps = 10)
          ex.copy(sets = ex.sets + WorkoutSet(weightKg = last.weightKg, reps = last.reps))
        }
      }
      s.copy(activeWorkoutExercises = updated)
    }
    persistAndSyncWidget()
  }

  fun deleteSet(exerciseId: String, setId: String) {
    _state.update { s ->
      val updated = s.activeWorkoutExercises.map { ex ->
        if (ex.id != exerciseId) ex
        else ex.copy(sets = ex.sets.filterNot { it.id == setId })
      }
      s.copy(activeWorkoutExercises = updated)
    }
    persistAndSyncWidget()
  }

  fun updateSet(exerciseId: String, setId: String, deltaWeight: Double = 0.0, deltaReps: Int = 0, toggleDone: Boolean = false) {
    _state.update { s ->
      val updated = s.activeWorkoutExercises.map { ex ->
        if (ex.id != exerciseId) ex
        else ex.copy(
          sets = ex.sets.map { st ->
            if (st.id != setId) st
            else st.copy(
              weightKg = (st.weightKg + deltaWeight).coerceIn(0.0, 400.0),
              reps = (st.reps + deltaReps).coerceIn(1, 100),
              done = if (toggleDone) !st.done else st.done,
            )
          }
        )
      }
      s.copy(activeWorkoutExercises = updated)
    }
    persistAndSyncWidget()
  }

  fun isNewPR(exerciseName: String, set: WorkoutSet): Boolean {
    if (!set.done || set.weightKg <= 0.0) return false
    val est = NutritionEngine.estimate1RM(set.weightKg, set.reps)
    val prev = _state.value.exercisePRs[exerciseName] ?: return true
    return est > prev.bestEstimated1RM + 0.2
  }

  fun completeWorkoutSession(): WorkoutSession? {
    val s = _state.value
    val key = currentDateKey()
    val doneCount = s.activeWorkoutExercises.sumOf { ex -> ex.sets.count { it.done } }
    if (doneCount == 0) return null

    val burn = NutritionEngine.estimateWorkoutBurnKcal(s.activeWorkoutExercises, currentWeightKg(s))
    val durationMin = (doneCount * 3).coerceIn(12, 120)
    val session = WorkoutSession(
      dateKey = key,
      title = s.activeWorkoutTitle,
      exercises = s.activeWorkoutExercises.filter { ex -> ex.sets.any { it.done } },
      durationMinutes = durationMin,
      estimatedBurnKcal = burn,
    )

    val nextPRs = s.exercisePRs.toMutableMap()
    session.exercises.forEach { ex ->
      ex.sets.filter { it.done && it.weightKg > 0.0 }.forEach { st ->
        val est = NutritionEngine.estimate1RM(st.weightKg, st.reps)
        val cur = nextPRs[ex.name]
        if (cur == null || est > cur.bestEstimated1RM) {
          nextPRs[ex.name] = ExercisePR(
            bestWeightKg = st.weightKg,
            bestReps = st.reps,
            bestEstimated1RM = est,
          )
        }
      }
    }

    // Reset done flags on active template ready for next workout
    val resetExercises = s.activeWorkoutExercises.map { ex ->
      ex.copy(sets = ex.sets.map { it.copy(done = false) })
    }

    _state.update {
      it.copy(
        workoutHistory = listOf(session) + it.workoutHistory,
        exercisePRs = nextPRs,
        activeWorkoutExercises = resetExercises,
      )
    }
    persistAndSyncWidget()
    return session
  }

  private fun persistAndSyncWidget() {
    val snapshot = _state.value
    stateFile?.let { file ->
      runCatching { file.writeText(json.encodeToString(snapshot)) }
    }
    context?.let { ctx ->
      val targets = targetsFor(snapshot)
      val eatenKcal = todayMeals(snapshot).sumOf { it.totalKcal }
      val kcalLeft = (targets.kcal - eatenKcal).coerceAtLeast(0)
      val proteinG = todayMeals(snapshot).sumOf { it.totalP }
      val waterMl = todayWaterMl(snapshot)
      TandrustWidgetSync.push(ctx, kcalLeft, proteinG, waterMl)
    }
  }
}

object TandrustWidgetSync {
  private const val PREFS_NAME = "tandrust_widget_prefs"

  fun push(context: Context, kcalLeft: Int, proteinG: Int, waterMl: Int) {
    runCatching {
      context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
        .putInt("kcal_left", kcalLeft)
        .putInt("protein_g", proteinG)
        .putInt("water_ml", waterMl)
        .apply()
      val mgr = AppWidgetManager.getInstance(context)
      val ids = mgr.getAppWidgetIds(ComponentName(context, TandrustWidgetProvider::class.java))
      if (ids.isNotEmpty()) {
        val intent = Intent(context, TandrustWidgetProvider::class.java).apply {
          action = AppWidgetManager.ACTION_APPWIDGET_UPDATE
          putExtra(AppWidgetManager.EXTRA_APPWIDGET_IDS, ids)
        }
        context.sendBroadcast(intent)
      }
    }
  }
}
