package com.tandrust.app

import com.tandrust.app.core.*
import com.tandrust.app.data.TandrustStore
import org.junit.Assert.*
import org.junit.Test

class TandrustStoreTest {

  @Test
  fun newDayStartsCleanWithoutAutoSeedingFakeBreakfastAndSupportsMidnightRollover() {
    var fakeToday = "2026-12-15"
    val store = TandrustStore(context = null, todayProvider = { fakeToday })

    assertTrue("Fresh day must start empty unless user loads sample", store.todayMeals().isEmpty())
    assertEquals(0, store.todayWaterMl())

    store.addMeal(FoodDatabase.parseMealText("2 phulkas", MealCategory.LUNCH))
    store.addWater(500)
    assertEquals(1, store.todayMeals().size)
    assertEquals(500, store.todayWaterMl())

    // Simulate midnight rollover
    fakeToday = "2026-12-16"
    store.ensureCurrentDate()
    assertTrue("New day must not inherit yesterday's meals", store.todayMeals().isEmpty())
    assertEquals(0, store.todayWaterMl())
    assertEquals(1, store.state.value.mealsByDate["2026-12-15"]?.size)
  }

  @Test
  fun workoutCompletionCalculatesBurnAndRecordsPR() {
    val store = TandrustStore(context = null, todayProvider = { "2026-12-15" })
    val firstEx = store.state.value.activeWorkoutExercises.first()
    firstEx.sets.forEach { st ->
      store.updateSet(firstEx.id, st.id, toggleDone = true)
    }
    val session = store.completeWorkoutSession()
    assertNotNull(session)
    assertTrue(session!!.estimatedBurnKcal > 0)
    assertTrue(store.todayActiveBurn() >= session.estimatedBurnKcal)
    assertTrue(store.state.value.exercisePRs.containsKey(firstEx.name))
  }
}
