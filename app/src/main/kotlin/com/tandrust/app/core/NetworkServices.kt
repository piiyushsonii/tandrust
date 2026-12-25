package com.tandrust.app.core

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

private val lenientJson = Json {
  ignoreUnknownKeys = true
  isLenient = true
}

data class BarcodeSample(
  val code: String,
  val label: String,
)

object OpenFoodFactsClient {

  val sampleBarcodes = listOf(
    BarcodeSample("8901058852417", "Maggi Masala (India)"),
    BarcodeSample("3017620422003", "Nutella"),
    BarcodeSample("5449000000996", "Coca-Cola Original"),
  )

  private fun JsonObject.readNumber(key: String): Double? {
    val el = this[key] as? JsonPrimitive ?: return null
    el.doubleOrNull?.let { return it }
    val raw = el.contentOrNull?.trim() ?: return null
    return Regex("""\d+(?:\.\d+)?""").find(raw)?.value?.toDoubleOrNull()
  }

  suspend fun lookupBarcode(barcode: String, category: MealCategory): MealLog? = withContext(Dispatchers.IO) {
    val cleanCode = barcode.trim().filter { it.isDigit() }
    if (cleanCode.isEmpty()) return@withContext null

    val url = URL("https://world.openfoodfacts.org/api/v2/product/$cleanCode.json?fields=product_name,brands,nutriments,serving_size,serving_quantity")
    val conn = (url.openConnection() as HttpURLConnection).apply {
      connectTimeout = 6000
      readTimeout = 6000
      requestMethod = "GET"
      setRequestProperty("User-Agent", "TandrustAndroid/1.0 (support@tandrust.app)")
    }

    try {
      if (conn.responseCode != 200) return@withContext null
      val body = conn.inputStream.bufferedReader().use { it.readText() }
      parseOpenFoodFactsResponse(body, category)
    } finally {
      conn.disconnect()
    }
  }

  internal fun parseOpenFoodFactsResponse(body: String, category: MealCategory): MealLog? {
    val root = runCatching { lenientJson.parseToJsonElement(body).jsonObject }.getOrNull() ?: return null
    val status = root["status"]?.jsonPrimitive?.intOrNull ?: 0
    if (status != 1) return null

    val product = root["product"] as? JsonObject ?: return null
    val nutriments = product["nutriments"] as? JsonObject ?: JsonObject(emptyMap())
    val servingQty = (product.readNumber("serving_quantity") ?: 100.0).let { if (it > 0.0) it else 100.0 }

    fun pickNutrient(servingKey: String, per100Key: String): Double {
      return nutriments.readNumber(servingKey)
        ?: ((nutriments.readNumber(per100Key) ?: 0.0) * servingQty / 100.0)
    }

    var kcal = pickNutrient("energy-kcal_serving", "energy-kcal_100g")
    if (kcal <= 0.0) {
      val kj = pickNutrient("energy-kj_serving", "energy-kj_100g")
      if (kj > 0.0) kcal = kj / 4.184
    }

    val rawName = (product["product_name"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
    val brand = (product["brands"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
    val title = when {
      rawName.isNotEmpty() -> rawName
      brand.isNotEmpty() -> "$brand Packaged Food"
      else -> "Packaged Food"
    }
    val servingLabel = (product["serving_size"] as? JsonPrimitive)?.contentOrNull?.trim()
      ?.takeIf { it.isNotEmpty() } ?: "${servingQty.roundToInt()}g"

    return MealLog(
      dateKey = "",
      category = category,
      title = title,
      confidence = 1.0,
      inputMethod = "barcode",
      isOfflineEstimate = false,
      items = listOf(
        FoodItem(
          name = title,
          quantityLabel = servingLabel,
          grams = servingQty,
          calories = kcal,
          proteinG = pickNutrient("proteins_serving", "proteins_100g"),
          carbsG = pickNutrient("carbohydrates_serving", "carbohydrates_100g"),
          fatG = pickNutrient("fat_serving", "fat_100g"),
          fiberG = pickNutrient("fiber_serving", "fiber_100g"),
        )
      ),
    )
  }
}

object AiMealClient {

  suspend fun analyzeText(
    text: String,
    profile: UserProfile,
    category: MealCategory,
  ): MealLog {
    val clean = text.trim()
    if (profile.geminiApiKey.isNotBlank()) {
      val live = runCatching {
        callGeminiDirect(
          apiKey = profile.geminiApiKey.trim(),
          prompt = "Analyze this meal and return JSON: $clean",
          imageBase64 = null,
          category = category,
          method = "ai_text",
        )
      }.getOrNull()
      if (live != null) return live
    }
    if (profile.supabaseUrl.isNotBlank() && profile.supabaseAnonKey.isNotBlank()) {
      val live = runCatching {
        callSupabaseEdge(profile, mode = "text_voice", text = clean, imageBase64 = null, previousMeal = null, category = category)
      }.getOrNull()
      if (live != null) return live
    }
    return FoodDatabase.parseMealText(clean, category)
  }

  suspend fun analyzePhoto(
    imageBase64: String,
    captionHint: String,
    profile: UserProfile,
    category: MealCategory,
  ): MealLog {
    if (profile.geminiApiKey.isNotBlank()) {
      val live = callGeminiDirect(
        apiKey = profile.geminiApiKey.trim(),
        prompt = if (captionHint.isBlank()) "Analyze the food in this meal photo." else "Analyze the food in this meal photo. Context: $captionHint",
        imageBase64 = imageBase64,
        category = category,
        method = "ai_photo",
      )
      if (live != null) return live
    }
    if (profile.supabaseUrl.isNotBlank() && profile.supabaseAnonKey.isNotBlank()) {
      val live = callSupabaseEdge(profile, mode = "photo", text = captionHint.ifBlank { null }, imageBase64 = imageBase64, previousMeal = null, category = category)
      if (live != null) return live
    }
    // Offline/fallback when no Gemini/Supabase keys are configured
    val hint = captionHint.trim().ifEmpty { "2 phulkas, 1 katori dal and 100g paneer" }
    return FoodDatabase.parseMealText(hint, category).copy(inputMethod = "ai_photo")
  }

  suspend fun fixMeal(
    previous: MealLog,
    correction: String,
    profile: UserProfile,
  ): MealLog {
    if (profile.geminiApiKey.isNotBlank()) {
      val prevJson = buildJsonObject {
        put("meal_title", previous.title)
        put("items", buildJsonArray {
          previous.items.forEach { item ->
            add(buildJsonObject {
              put("name", item.name)
              put("quantity_label", item.quantityLabel)
              put("grams", item.grams)
              put("calories", item.calories)
              put("protein_g", item.proteinG)
              put("carbs_g", item.carbsG)
              put("fat_g", item.fatG)
            })
          }
        })
      }
      val live = runCatching {
        callGeminiDirect(
          apiKey = profile.geminiApiKey.trim(),
          prompt = "Adjust ONLY what the user asked from PREVIOUS_MEAL_JSON:\n$prevJson\nCORRECTION: $correction",
          imageBase64 = null,
          category = previous.category,
          method = previous.inputMethod,
        )
      }.getOrNull()
      if (live != null) return live
    }
    // Offline fallback: re-parse correction or replace/append cleanly
    val parsed = FoodDatabase.parseMealText(correction, previous.category)
    return if (correction.lowercase().startsWith("add ") || correction.lowercase().startsWith("+")) {
      previous.copy(
        items = previous.items + parsed.items,
        title = (previous.items + parsed.items).take(3).joinToString(", ") { it.name },
        isOfflineEstimate = true,
      )
    } else {
      parsed.copy(id = previous.id, dateKey = previous.dateKey, category = previous.category)
    }
  }

  private suspend fun callGeminiDirect(
    apiKey: String,
    prompt: String,
    imageBase64: String?,
    category: MealCategory,
    method: String,
  ): MealLog? = withContext(Dispatchers.IO) {
    val url = URL("https://generativelanguage.googleapis.com/v1beta/models/gemini-2.5-flash:generateContent")
    val parts = buildJsonArray {
      if (!imageBase64.isNullOrBlank()) {
        add(buildJsonObject {
          put("inlineData", buildJsonObject {
            put("mimeType", "image/jpeg")
            put("data", imageBase64)
          })
        })
      }
      add(buildJsonObject { put("text", prompt) })
    }
    val payload = buildJsonObject {
      put("systemInstruction", buildJsonObject {
        put("parts", buildJsonArray {
          add(buildJsonObject {
            put("text", "You are Tandrust AI, an expert registered dietitian for global and Indian meals. Return strict JSON with keys: is_food (bool), meal_title (string), confidence (number 0..1), health_tip (string), items (array of {name, quantity_label, grams, calories, protein_g, carbs_g, fat_g}).")
          })
        })
      })
      put("contents", buildJsonArray {
        add(buildJsonObject {
          put("role", "user")
          put("parts", parts)
        })
      })
      put("generationConfig", buildJsonObject {
        put("temperature", 0.2)
        put("responseMimeType", "application/json")
      })
    }

    val conn = (url.openConnection() as HttpURLConnection).apply {
      connectTimeout = 15000
      readTimeout = 20000
      requestMethod = "POST"
      doOutput = true
      setRequestProperty("Content-Type", "application/json")
      setRequestProperty("x-goog-api-key", apiKey)
    }
    try {
      conn.outputStream.bufferedWriter().use { it.write(payload.toString()) }
      if (conn.responseCode !in 200..299) return@withContext null
      val text = conn.inputStream.bufferedReader().use { it.readText() }
      val resp = lenientJson.parseToJsonElement(text).jsonObject
      val raw = resp["candidates"]?.jsonArray?.firstOrNull()?.jsonObject
        ?.get("content")?.jsonObject
        ?.get("parts")?.jsonArray?.firstOrNull()?.jsonObject
        ?.get("text")?.jsonPrimitive?.contentOrNull ?: return@withContext null
      parseAiMealJson(raw, category, method)
    } finally {
      conn.disconnect()
    }
  }

  private suspend fun callSupabaseEdge(
    profile: UserProfile,
    mode: String,
    text: String?,
    imageBase64: String?,
    previousMeal: JsonObject?,
    category: MealCategory,
  ): MealLog? = withContext(Dispatchers.IO) {
    val base = profile.supabaseUrl.trim().trimEnd('/')
    val url = URL("$base/functions/v1/analyze-meal")
    val body = buildJsonObject {
      put("mode", mode)
      if (!text.isNullOrBlank()) put("text", text)
      if (!imageBase64.isNullOrBlank()) {
        put("imageBase64", imageBase64)
        put("mimeType", "image/jpeg")
      }
      if (previousMeal != null) put("previousMeal", previousMeal)
    }
    val conn = (url.openConnection() as HttpURLConnection).apply {
      connectTimeout = 15000
      readTimeout = 20000
      requestMethod = "POST"
      doOutput = true
      setRequestProperty("Content-Type", "application/json")
      setRequestProperty("apikey", profile.supabaseAnonKey.trim())
      setRequestProperty("Authorization", "Bearer ${profile.supabaseAnonKey.trim()}")
    }
    try {
      conn.outputStream.bufferedWriter().use { it.write(body.toString()) }
      if (conn.responseCode !in 200..299) return@withContext null
      val respText = conn.inputStream.bufferedReader().use { it.readText() }
      parseAiMealJson(respText, category, if (mode == "photo") "ai_photo" else "ai_text")
    } finally {
      conn.disconnect()
    }
  }

  private fun parseAiMealJson(rawJson: String, category: MealCategory, method: String): MealLog? {
    val obj = runCatching { lenientJson.parseToJsonElement(rawJson).jsonObject }.getOrNull() ?: return null
    val isFood = obj["is_food"]?.jsonPrimitive?.booleanOrNull ?: true
    val title = obj["meal_title"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() } ?: "Meal"
    val conf = obj["confidence"]?.jsonPrimitive?.doubleOrNull ?: 0.9
    val tip = obj["health_tip"]?.jsonPrimitive?.contentOrNull
    val arr = obj["items"] as? JsonArray ?: JsonArray(emptyList())
    val items = arr.mapNotNull { el ->
      val item = el as? JsonObject ?: return@mapNotNull null
      FoodItem(
        name = item["name"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null,
        quantityLabel = item["quantity_label"]?.jsonPrimitive?.contentOrNull ?: "1 serving",
        grams = item["grams"]?.jsonPrimitive?.doubleOrNull ?: 100.0,
        calories = item["calories"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
        proteinG = item["protein_g"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
        carbsG = item["carbs_g"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
        fatG = item["fat_g"]?.jsonPrimitive?.doubleOrNull ?: 0.0,
      )
    }
    if (!isFood || items.isEmpty()) return null
    return MealLog(
      dateKey = "",
      category = category,
      title = title,
      confidence = conf,
      items = items,
      healthTip = tip,
      isOfflineEstimate = false,
      inputMethod = method,
    )
  }
}
