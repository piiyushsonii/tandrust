package com.tandrust.app

import com.tandrust.app.core.*
import org.junit.Assert.*
import org.junit.Test

class FoodParserTest {

  @Test
  fun explicitGramsOnBowlFoodDoesNotExplodeCalories() {
    val parsed = FoodDatabase.parseMealText("200g rice and 150g dal", MealCategory.LUNCH)
    assertEquals(2, parsed.items.size)
    val rice = parsed.items[0]
    val dal = parsed.items[1]
    assertEquals("200g", rice.quantityLabel)
    assertEquals(260.0, rice.calories, 1.0) // 200/150 * 195 = 260 (NOT 39,000!)
    assertEquals("150g", dal.quantityLabel)
    assertEquals(170.0, dal.calories, 1.0)
  }

  @Test
  fun multipleItemsAndCountsFormatCleanly() {
    val parsed = FoodDatabase.parseMealText("2 phulkas, 100g paneer and 3 eggs", MealCategory.DINNER)
    assertEquals(3, parsed.items.size)
    assertEquals("2 pc", parsed.items[0].quantityLabel)
    assertEquals("100g", parsed.items[1].quantityLabel)
    assertEquals("3 pc", parsed.items[2].quantityLabel)
  }

  @Test
  fun scalingFoodItemUpdatesQuantityLabelAndGrams() {
    val item = FoodItem(
      name = "Paneer",
      quantityLabel = "100g",
      grams = 100.0,
      calories = 265.0,
      proteinG = 18.0,
      carbsG = 4.0,
      fatG = 20.0,
    )
    val doubled = item.scaled(2.0)
    assertEquals("200g", doubled.quantityLabel)
    assertEquals(200.0, doubled.grams, 0.1)
    assertEquals(530.0, doubled.calories, 0.1)
  }

  @Test
  fun openFoodFactsHandlesStringifiedNumbersAndKjFallback() {
    val json = """
      {
        "status": 1,
        "product": {
          "product_name": "Masala Oats",
          "serving_quantity": "40",
          "serving_size": "40 g",
          "nutriments": {
            "energy-kj_100g": "1550",
            "proteins_100g": "11.5",
            "carbohydrates_100g": "66",
            "fat_100g": "7.2"
          }
        }
      }
    """.trimIndent()
    val meal = OpenFoodFactsClient.parseOpenFoodFactsResponse(json, MealCategory.BREAKFAST)
    assertNotNull(meal)
    assertEquals("Masala Oats", meal!!.title)
    assertTrue(meal.totalKcal in 140..160) // 1550 * 0.4 / 4.184 ≈ 148 kcal
  }
}
