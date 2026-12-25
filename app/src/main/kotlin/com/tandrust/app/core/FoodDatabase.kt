package com.tandrust.app.core

import kotlin.math.abs
import kotlin.math.roundToInt

data class FoodCatalogEntry(
  val id: String,
  val name: String,
  val keywords: List<String>,
  val unitLabel: String,
  val baseGrams: Double,
  val kcal: Double,
  val proteinG: Double,
  val carbsG: Double,
  val fatG: Double,
  val fiberG: Double,
  val isGramBasedDefault: Boolean = false,
  val isVeg: Boolean = true,
  val isVegan: Boolean = false,
  val hasEgg: Boolean = false,
) {
  fun toFoodItem(qtyOrGrams: Double? = null, explicitWeightUnit: Boolean = false): FoodItem {
    val valNum = qtyOrGrams ?: if (isGramBasedDefault) baseGrams else 1.0
    val useGrams = explicitWeightUnit || (isGramBasedDefault && valNum >= 10.0)
    val mult = if (useGrams) (valNum / baseGrams) else valNum
    val label = if (useGrams) {
      val suffix = if (unitLabel.equals("ml", ignoreCase = true) || unitLabel.contains("cup", true)) {
        if (name.contains("Milk", true) || name.contains("Chai", true) || name.contains("Coffee", true)) "ml" else "g"
      } else {
        "g"
      }
      "${valNum.roundToInt()}$suffix"
    } else {
      val cleanUnit = if (isGramBasedDefault) "serving (${baseGrams.roundToInt()}g)" else unitLabel
      val qtyStr = if (abs(valNum - valNum.roundToInt()) < 0.05) "${valNum.roundToInt()}" else String.format("%.1f", valNum)
      "$qtyStr $cleanUnit"
    }
    return FoodItem(
      name = name,
      quantityLabel = label,
      grams = (baseGrams * mult * 10.0).roundToInt() / 10.0,
      calories = kcal * mult,
      proteinG = proteinG * mult,
      carbsG = carbsG * mult,
      fatG = fatG * mult,
      fiberG = fiberG * mult,
    )
  }
}

object FoodDatabase {

  val catalog: List<FoodCatalogEntry> = listOf(
    FoodCatalogEntry("phulka", "Whole Wheat Phulka", listOf("phulka", "pulka", "fulka"), "pc", 30.0, 85.0, 3.0, 17.0, 0.5, 2.5, isVegan = true),
    FoodCatalogEntry("roti", "Whole Wheat Roti", listOf("roti", "chapati", "chapatti"), "pc", 35.0, 95.0, 3.3, 19.0, 0.8, 2.8, isVegan = true),
    FoodCatalogEntry("paratha", "Aloo / Ghee Paratha", listOf("paratha", "parantha"), "pc", 85.0, 240.0, 5.2, 34.0, 9.0, 3.2),
    FoodCatalogEntry("dal", "Dal Tadka", listOf("dal", "daal", "tadka", "lentil"), "katori", 150.0, 170.0, 9.0, 22.0, 5.0, 5.5, isVegan = true),
    FoodCatalogEntry("dal_makhani", "Dal Makhani", listOf("dal makhani", "makhani"), "katori", 160.0, 265.0, 9.5, 24.0, 14.0, 5.0),
    FoodCatalogEntry("rajma", "Rajma Masala", listOf("rajma", "kidney beans"), "katori", 160.0, 210.0, 10.5, 31.0, 4.5, 8.0, isVegan = true),
    FoodCatalogEntry("chole", "Chole / Chana Masala", listOf("chole", "chana", "chickpea"), "katori", 160.0, 225.0, 9.5, 32.0, 6.0, 7.5, isVegan = true),
    FoodCatalogEntry("paneer", "Paneer", listOf("paneer", "cottage cheese"), "100g", 100.0, 265.0, 18.0, 4.0, 20.0, 0.0, isGramBasedDefault = true),
    FoodCatalogEntry("paneer_bhurji", "Paneer Bhurji", listOf("paneer bhurji", "bhurji"), "katori", 140.0, 290.0, 17.5, 7.0, 21.0, 1.5),
    FoodCatalogEntry("tofu", "Firm Tofu", listOf("tofu"), "100g", 100.0, 144.0, 15.8, 2.8, 8.7, 2.3, isGramBasedDefault = true, isVegan = true),
    FoodCatalogEntry("rice", "Steamed White Rice", listOf("rice", "chawal"), "katori", 150.0, 195.0, 4.0, 43.0, 0.5, 0.6, isVegan = true),
    FoodCatalogEntry("brown_rice", "Steamed Brown Rice", listOf("brown rice"), "katori", 150.0, 175.0, 4.2, 36.0, 1.4, 2.7, isVegan = true),
    FoodCatalogEntry("biryani_chicken", "Chicken Biryani", listOf("chicken biryani", "biryani"), "plate", 300.0, 480.0, 26.0, 54.0, 17.0, 2.5, isVeg = false),
    FoodCatalogEntry("khichdi", "Moong Dal Khichdi", listOf("khichdi"), "bowl", 220.0, 260.0, 9.5, 42.0, 5.5, 4.0),
    FoodCatalogEntry("poha", "Kanda Poha", listOf("poha"), "plate", 180.0, 250.0, 5.2, 44.0, 6.0, 2.8, isVegan = true),
    FoodCatalogEntry("idli", "Steamed Idli", listOf("idli", "idly"), "pc", 45.0, 58.0, 2.0, 12.0, 0.2, 0.8, isVegan = true),
    FoodCatalogEntry("dosa", "Masala Dosa", listOf("masala dosa", "dosa"), "pc", 160.0, 325.0, 7.0, 50.0, 11.0, 3.5, isVegan = true),
    FoodCatalogEntry("upma", "Rava Upma", listOf("upma"), "katori", 160.0, 215.0, 5.0, 33.0, 7.0, 2.2, isVegan = true),
    FoodCatalogEntry("curd", "Plain Curd / Dahi", listOf("curd", "dahi", "yogurt"), "katori", 120.0, 78.0, 4.2, 5.4, 4.2, 0.0),
    FoodCatalogEntry("greek_yogurt", "Greek Yogurt", listOf("greek yogurt", "hung curd"), "cup", 150.0, 105.0, 15.0, 6.0, 2.0, 0.0),
    FoodCatalogEntry("egg", "Whole Egg", listOf("egg", "eggs", "anda"), "pc", 50.0, 78.0, 6.3, 0.6, 5.3, 0.0, hasEgg = true),
    FoodCatalogEntry("egg_white", "Egg White", listOf("egg white", "egg whites"), "pc", 33.0, 17.0, 3.6, 0.2, 0.1, 0.0, hasEgg = true),
    FoodCatalogEntry("omelette", "2-Egg Masala Omelette", listOf("omelette", "omelet"), "serving", 120.0, 195.0, 13.0, 3.0, 14.5, 0.5, hasEgg = true),
    FoodCatalogEntry("chicken", "Grilled Chicken Breast", listOf("chicken breast", "chicken", "grilled chicken"), "100g", 100.0, 165.0, 31.0, 0.0, 3.6, 0.0, isGramBasedDefault = true, isVeg = false),
    FoodCatalogEntry("salmon", "Baked Salmon", listOf("salmon", "fish"), "100g", 100.0, 208.0, 20.4, 0.0, 13.4, 0.0, isGramBasedDefault = true, isVeg = false),
    FoodCatalogEntry("whey", "Whey Protein Scoop", listOf("whey", "protein shake", "protein powder"), "scoop", 30.0, 120.0, 24.0, 3.0, 1.5, 0.5),
    FoodCatalogEntry("oats", "Rolled Oats", listOf("oats", "oatmeal"), "50g", 50.0, 190.0, 6.5, 33.0, 3.5, 5.0, isGramBasedDefault = true, isVegan = true),
    FoodCatalogEntry("milk", "Toned Milk", listOf("milk", "doodh"), "cup", 200.0, 118.0, 6.2, 9.6, 6.0, 0.0),
    FoodCatalogEntry("chai", "Masala Milk Chai", listOf("chai", "tea"), "cup", 150.0, 95.0, 3.0, 13.0, 3.5, 0.0),
    FoodCatalogEntry("coffee", "Black Coffee / Americano", listOf("black coffee", "coffee", "americano"), "cup", 240.0, 5.0, 0.3, 0.8, 0.0, 0.0, isVegan = true),
    FoodCatalogEntry("banana", "Banana", listOf("banana", "kela"), "pc", 118.0, 105.0, 1.3, 27.0, 0.4, 3.1, isVegan = true),
    FoodCatalogEntry("apple", "Apple", listOf("apple", "seb"), "pc", 180.0, 95.0, 0.5, 25.0, 0.3, 4.4, isVegan = true),
    FoodCatalogEntry("almonds", "Almonds (10 pcs)", listOf("almond", "almonds", "badam"), "serving", 14.0, 82.0, 3.0, 3.0, 7.0, 1.7, isVegan = true),
    FoodCatalogEntry("peanut_butter", "Peanut Butter", listOf("peanut butter", "pb"), "tbsp", 16.0, 95.0, 4.0, 3.5, 8.0, 1.2, isVegan = true),
    FoodCatalogEntry("toast", "Whole Wheat Toast", listOf("toast", "bread"), "slice", 32.0, 82.0, 3.5, 14.5, 1.2, 2.0, isVegan = true),
    FoodCatalogEntry("avocado_toast", "Avocado Toast", listOf("avocado toast"), "slice", 110.0, 210.0, 5.5, 20.0, 12.5, 6.5, isVegan = true),
    FoodCatalogEntry("protein_bar", "Protein Bar", listOf("protein bar"), "bar", 60.0, 220.0, 20.0, 22.0, 7.0, 4.0),
    FoodCatalogEntry("salad", "Garden Salad Bowl", listOf("salad"), "bowl", 200.0, 95.0, 3.5, 14.0, 3.0, 5.0, isVegan = true),
    FoodCatalogEntry("samosa", "Crispy Samosa", listOf("samosa"), "pc", 90.0, 260.0, 5.0, 32.0, 13.0, 3.0, isVegan = true),
  )

  private val WEIGHT_UNIT_RX = Regex("""\b(\d+(?:\.\d+)?)\s*(g|gm|gms|grams?|ml)\b""", RegexOption.IGNORE_CASE)
  private val COUNT_UNIT_RX = Regex("""\b(\d+(?:\.\d+)?)\s*(?:katori|cups?|pcs?|pieces?|scoops?|slices?|plates?|bowls?|tbsp|bars?)?\b""", RegexOption.IGNORE_CASE)
  private val SPLIT_RX = Regex("""(?:\s*,\s*|\s*\+\s*|\s+and\s+|\s*&\s*|\n+)""", RegexOption.IGNORE_CASE)

  fun search(query: String, pref: DietaryPreference = DietaryPreference.ALL): List<FoodCatalogEntry> {
    val q = query.trim().lowercase()
    return catalog.filter { entry ->
      val fitsDiet = when (pref) {
        DietaryPreference.ALL -> true
        DietaryPreference.VEGETARIAN -> entry.isVeg && !entry.hasEgg
        DietaryPreference.EGGETARIAN -> entry.isVeg
        DietaryPreference.VEGAN -> entry.isVegan
      }
      val fitsQuery = q.isEmpty() ||
        entry.name.lowercase().contains(q) ||
        entry.keywords.any { it.contains(q) }
      fitsDiet && fitsQuery
    }
  }

  /**
   * Parses multi-item meal descriptions such as "2 phulkas, 1 katori dal and 150g paneer"
   * or "200g rice and 100g chicken" accurately without gram/count explosion.
   */
  fun parseMealText(input: String, category: MealCategory = MealCategory.LUNCH): MealLog {
    val trimmed = input.trim()
    val chunks = trimmed.split(SPLIT_RX).map { it.trim() }.filter { it.isNotEmpty() }
    val items = mutableListOf<FoodItem>()

    for (chunk in chunks) {
      val lower = chunk.lowercase()
      // Prefer longest keyword match first (e.g. "brown rice" before "rice", "egg white" before "egg")
      val matched = catalog
        .flatMap { entry -> entry.keywords.map { kw -> kw to entry } }
        .sortedByDescending { it.first.length }
        .firstOrNull { (kw, _) -> Regex("""\b${Regex.escape(kw)}s?\b""").containsMatchIn(lower) }
        ?.second

      if (matched != null) {
        val weightMatch = WEIGHT_UNIT_RX.find(lower)
        if (weightMatch != null) {
          val gramsOrMl = weightMatch.groupValues[1].toDoubleOrNull() ?: matched.baseGrams
          items.add(matched.toFoodItem(qtyOrGrams = gramsOrMl, explicitWeightUnit = true))
        } else {
          val countMatch = COUNT_UNIT_RX.find(lower)
          val count = countMatch?.groupValues?.get(1)?.toDoubleOrNull()
          items.add(matched.toFoodItem(qtyOrGrams = count, explicitWeightUnit = false))
        }
      }
    }

    if (items.isEmpty() && trimmed.isNotEmpty()) {
      items.add(
        FoodItem(
          name = trimmed.replaceFirstChar { it.uppercase() },
          quantityLabel = "1 serving (est.)",
          grams = 200.0,
          calories = 310.0,
          proteinG = 14.0,
          carbsG = 38.0,
          fatG = 10.5,
          fiberG = 4.0,
        )
      )
    }

    val title = if (items.isNotEmpty()) {
      items.take(3).joinToString(", ") { it.name }
    } else {
      "Meal"
    }

    return MealLog(
      dateKey = "",
      category = category,
      title = title,
      confidence = if (items.any { it.quantityLabel.contains("est.") }) 0.65 else 0.85,
      items = items,
      isOfflineEstimate = true,
      inputMethod = "ai_text",
    )
  }
}
