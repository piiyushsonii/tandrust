package com.tandrust.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.tandrust.app.core.*
import com.tandrust.app.data.TandrustStore
import com.tandrust.app.ui.glass.*
import com.tandrust.app.ui.screens.*
import com.tandrust.app.ui.theme.LocalTandrustPalette
import com.tandrust.app.ui.theme.TandrustTheme
import com.tandrust.app.ui.theme.paletteFor

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge(
      statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
      navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
    )

    val store = TandrustStore(applicationContext)
    setContent {
      val state by store.state.collectAsState()
      val palette = remember(state.profile.themeId) { paletteFor(state.profile.themeId) }

      LaunchedEffect(palette.isLight) {
        enableEdgeToEdge(
          statusBarStyle = if (palette.isLight) {
            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
          } else {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
          },
          navigationBarStyle = if (palette.isLight) {
            SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
          } else {
            SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
          },
        )
      }

      TandrustTheme(themeId = state.profile.themeId) {
        TandrustRootApp(store, state)
      }
    }
  }
}

@Composable
fun TandrustRootApp(store: TandrustStore, state: AppState) {
  val palette = LocalTandrustPalette.current
  val lifecycleOwner = LocalLifecycleOwner.current

  DisposableEffect(lifecycleOwner) {
    val observer = LifecycleEventObserver { _, event ->
      if (event == Lifecycle.Event.ON_RESUME) {
        store.ensureCurrentDate()
      }
    }
    lifecycleOwner.lifecycle.addObserver(observer)
    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
  }

  var currentTab by remember { mutableIntStateOf(0) }
  var morphOpen by remember { mutableStateOf(false) }
  var showOnboarding by remember(state.profile.onboardingCompleted) {
    mutableStateOf(!state.profile.onboardingCompleted)
  }
  var showSettings by remember { mutableStateOf(false) }

  var loggerVisible by remember { mutableStateOf(false) }
  var loggerMode by remember { mutableStateOf(LoggerMode.SEARCH) }
  var loggerCategory by remember { mutableStateOf(MealCategory.LUNCH) }
  var editingMeal by remember { mutableStateOf<MealLog?>(null) }

  val todayKey = state.lastActiveDateKey
  val currentWeightKg = store.currentWeightKg(state)
  val targets = remember(state.profile, currentWeightKg) { store.targetsFor(state) }
  val todayMeals = store.todayMeals(state)
  val todayWater = store.todayWaterMl(state)
  val todaySteps = store.todaySteps(state)
  val todayBurn = store.todayActiveBurn(state)
  val eatenKcal = todayMeals.sumOf { it.totalKcal }
  val streakDays = remember(state.mealsByDate, state.workoutHistory, todayKey) {
    NutritionEngine.computeStreakDays(state.mealsByDate, state.workoutHistory, todayKey)
  }

  val tabTitle = when (currentTab) {
    0 -> "Tandrust · Today"
    1 -> "Workouts"
    2 -> "Progress"
    else -> "Profile"
  }

  val auroraLayer = rememberGraphicsLayer()
  val contentLayer = rememberGraphicsLayer()
  var auroraRootPos by remember { mutableStateOf(Offset.Zero) }
  var contentRootPos by remember { mutableStateOf(Offset.Zero) }

  val auroraBackdrop = remember(auroraLayer) { BackdropSource(auroraLayer) { auroraRootPos } }
  val contentBackdrop = remember(contentLayer) { BackdropSource(contentLayer) { contentRootPos } }

  CompositionLocalProvider(
    LocalAuroraBackdrop provides auroraBackdrop,
    LocalContentBackdrop provides contentBackdrop,
  ) {
    Box(modifier = Modifier.fillMaxSize()) {
      // Layer 0 + 1 recorded into contentLayer for floating overlays (Nav bar, lens, header, rest timer)
      Box(
        modifier = Modifier
          .fillMaxSize()
          .onGloballyPositioned { if (it.isAttached) contentRootPos = it.positionInRoot() }
          .drawWithContent {
            contentLayer.record {
              this@drawWithContent.drawContent()
            }
            drawLayer(contentLayer)
          },
      ) {
        // Layer 0: Aurora background recorded into auroraLayer for scrollable glass cards
        Box(
          modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { if (it.isAttached) auroraRootPos = it.positionInRoot() }
            .drawWithContent {
              auroraLayer.record {
                this@drawWithContent.drawContent()
              }
              drawLayer(auroraLayer)
            },
        ) {
          AmbientAuroraBackground(
            progress = (eatenKcal.toFloat() / targets.kcal.coerceAtLeast(1)).coerceIn(0f, 1f),
          )
        }

        // Layer 1: Active Screen Content
        when (currentTab) {
          0 -> DashboardScreen(
            state = state,
            currentWeightKg = currentWeightKg,
            targets = targets,
            todayMeals = todayMeals,
            waterMl = todayWater,
            steps = todaySteps,
            activeBurn = todayBurn,
            onLogWater = store::addWater,
            onLogWeight = store::logWeight,
            onOpenLogger = { mode, cat ->
              editingMeal = null
              loggerMode = mode
              loggerCategory = cat
              loggerVisible = true
            },
            onEditMeal = { meal ->
              editingMeal = meal
              loggerMode = LoggerMode.SEARCH
              loggerCategory = meal.category
              loggerVisible = true
            },
            onDeleteMeal = { meal -> store.deleteMeal(meal.id, meal.dateKey) },
            onLogFavorite = store::logFavoriteMeal,
          )
          1 -> WorkoutScreen(
            state = state,
            onSwitchTemplate = store::switchWorkoutTemplate,
            onAddExercise = store::addExerciseToActive,
            onRemoveExercise = store::removeExerciseFromActive,
            onAddSet = store::addSet,
            onDeleteSet = store::deleteSet,
            onUpdateSet = store::updateSet,
            isNewPR = store::isNewPR,
            onCompleteWorkout = store::completeWorkoutSession,
          )
          2 -> ProgressScreen(
            state = state,
            targets = targets,
            streakDays = streakDays,
            todayKey = todayKey,
          )
          3 -> ProfileScreen(
            state = state,
            currentWeightKg = currentWeightKg,
            targets = targets,
            todaySteps = todaySteps,
            todayBurn = todayBurn,
            onUpdateProfile = store::updateProfile,
            onUpdateActivity = store::updateDailyActivity,
            onDeleteFavorite = store::deleteFavoriteMeal,
            onLogFavorite = store::logFavoriteMeal,
            onOpenOnboarding = { showOnboarding = true },
            onOpenSettings = { showSettings = true },
          )
        }
      }

      // Layer 2: Floating Glass Header Pill + Streak & Settings Controls
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .statusBarsPadding()
          .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        LiquidGlassSurface(
          cornerRadius = 24.dp,
          tintColor = palette.dockTint,
          blurRadius = 14.dp,
          magnification = 1.08f,
          refraction = 18.dp,
          dispersion = 3.dp,
          useContentBackdrop = true,
          contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Image(
              painter = painterResource(R.drawable.tandrust_logo),
              contentDescription = "Tandrust",
              modifier = Modifier.size(22.dp),
            )
            Text(tabTitle, color = palette.textPrimary, fontWeight = FontWeight.Bold, fontSize = 14.sp)
          }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
          LiquidGlassSurface(
            cornerRadius = 24.dp,
            tintColor = palette.warm.copy(alpha = if (palette.isLight) 0.18f else 0.24f),
            blurRadius = 12.dp,
            magnification = 1.12f,
            refraction = 16.dp,
            dispersion = 3.dp,
            useContentBackdrop = true,
            interactive = true,
            onClick = { currentTab = 2 },
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
          ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
              Icon(Icons.Rounded.LocalFireDepartment, null, tint = palette.warm, modifier = Modifier.size(17.dp))
              Spacer(Modifier.width(4.dp))
              Text("$streakDays", color = palette.textPrimary, fontWeight = FontWeight.ExtraBold, fontSize = 13.5.sp)
            }
          }

          LiquidGlassSurface(
            cornerRadius = 24.dp,
            tintColor = palette.dockTint,
            blurRadius = 12.dp,
            magnification = 1.10f,
            refraction = 16.dp,
            dispersion = 3.dp,
            useContentBackdrop = true,
            interactive = true,
            onClick = { showSettings = true },
            contentPadding = PaddingValues(9.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.Settings,
              contentDescription = "Settings",
              tint = palette.textPrimary,
              modifier = Modifier.size(19.dp),
            )
          }
        }
      }

      if (morphOpen) {
        Box(
          modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = if (palette.isLight) 0.24f else 0.56f))
            .clickable(
              interactionSource = remember { MutableInteractionSource() },
              indication = null,
            ) { morphOpen = false }
        )
      }

      LiquidMagnifyingNavBar(
        currentTab = currentTab,
        morphOpen = morphOpen,
        onToggleMorph = { morphOpen = !morphOpen },
        onDismissMorph = { morphOpen = false },
        onTabChanged = { currentTab = it },
        onQuickAction = { action ->
          when (action) {
            TandrustQuickAction.WORKOUT -> currentTab = 1
            TandrustQuickAction.AI_PHOTO -> {
              editingMeal = null
              loggerMode = LoggerMode.AI_PHOTO
              loggerCategory = NutritionEngine.defaultCategoryForHour(java.time.LocalTime.now().hour)
              loggerVisible = true
            }
            TandrustQuickAction.BARCODE -> {
              editingMeal = null
              loggerMode = LoggerMode.BARCODE
              loggerCategory = NutritionEngine.defaultCategoryForHour(java.time.LocalTime.now().hour)
              loggerVisible = true
            }
            TandrustQuickAction.VOICE_TEXT -> {
              editingMeal = null
              loggerMode = LoggerMode.VOICE_TEXT
              loggerCategory = NutritionEngine.defaultCategoryForHour(java.time.LocalTime.now().hour)
              loggerVisible = true
            }
          }
        },
        modifier = Modifier.align(Alignment.BottomCenter),
      )

      if (loggerVisible) {
        FoodLoggerDialog(
          initialMode = loggerMode,
          initialCategory = loggerCategory,
          profile = state.profile,
          editingMeal = editingMeal,
          onDismiss = { loggerVisible = false; editingMeal = null },
          onSaveMeal = { meal, isEdit ->
            if (isEdit) store.updateMeal(meal) else store.addMeal(meal)
            loggerVisible = false
            editingMeal = null
            currentTab = 0
          },
          onSaveFavorite = store::saveFavoriteMeal,
        )
      }

      if (showOnboarding) {
        OnboardingDialog(
          initialProfile = state.profile,
          initialWeightKg = currentWeightKg,
          onComplete = { profile, startKg ->
            store.completeOnboarding(profile, startKg)
            showOnboarding = false
          },
        )
      }

      if (showSettings) {
        SettingsDialog(
          profile = state.profile,
          currentWeightKg = currentWeightKg,
          onUpdateProfile = store::updateProfile,
          onClearTodayLogs = store::clearTodayLogs,
          onResetAllData = {
            store.resetAllData()
            currentTab = 0
          },
          onReopenOnboarding = { showOnboarding = true },
          onDismiss = { showSettings = false },
        )
      }
    }
  }
}
