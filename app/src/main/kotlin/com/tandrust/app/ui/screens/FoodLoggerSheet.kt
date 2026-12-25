package com.tandrust.app.ui.screens

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.speech.RecognizerIntent
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.scale
import java.io.File
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tandrust.app.core.*
import com.tandrust.app.ui.glass.LiquidGlassSurface
import com.tandrust.app.ui.glass.LiquidMagnifyingPortionSlider
import com.tandrust.app.ui.theme.LocalTandrustPalette
import kotlinx.coroutines.launch
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

enum class LoggerMode(val label: String) {
  SEARCH("Food DB"),
  AI_PHOTO("Photo"),
  BARCODE("Barcode"),
  VOICE_TEXT("Voice/Text"),
}

@Composable
fun FoodLoggerDialog(
  initialMode: LoggerMode,
  initialCategory: MealCategory,
  profile: UserProfile,
  editingMeal: MealLog? = null,
  onDismiss: () -> Unit,
  onSaveMeal: (MealLog, Boolean) -> Unit,
  onSaveFavorite: (MealLog) -> Unit,
) {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val palette = LocalTandrustPalette.current

  BackHandler(onBack = onDismiss)

  var mode by remember { mutableStateOf(initialMode) }
  var category by remember { mutableStateOf(editingMeal?.category ?: initialCategory) }
  var reviewMeal by remember { mutableStateOf(editingMeal) }
  var busy by remember { mutableStateOf(false) }
  var errorMsg by remember { mutableStateOf<String?>(null) }

  // Quick Search DB tray
  var searchQuery by remember { mutableStateOf("") }
  val trayItems = remember { mutableStateListOf<FoodItem>() }

  // Voice / Text state
  var voiceText by remember { mutableStateOf("") }
  val speechLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
    if (result.resultCode == Activity.RESULT_OK) {
      val spoken = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
      if (!spoken.isNullOrBlank()) {
        voiceText = if (voiceText.isBlank()) spoken else "$voiceText, $spoken"
      }
    }
  }

  // Photo / Gallery state
  var photoHint by remember { mutableStateOf("") }
  var pendingPhotoFile by remember { mutableStateOf<File?>(null) }

  fun processPhotoBytes(raw: ByteArray?) {
    if (raw == null || raw.isEmpty()) return
    scope.launch {
      busy = true
      errorMsg = null
      runCatching {
        val decoded = BitmapFactory.decodeByteArray(raw, 0, raw.size)
          ?: throw IllegalStateException("Could not decode image")
        val maxSide = 1024
        val scaledBmp = if (decoded.width > maxSide || decoded.height > maxSide) {
          val ratio = maxSide.toFloat() / maxOf(decoded.width, decoded.height).toFloat()
          decoded.scale((decoded.width * ratio).roundToInt(), (decoded.height * ratio).roundToInt())
        } else decoded
        val out = ByteArrayOutputStream()
        scaledBmp.compress(Bitmap.CompressFormat.JPEG, 80, out)
        val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        AiMealClient.analyzePhoto(b64, photoHint, profile, category)
      }.onSuccess { analyzed ->
        reviewMeal = analyzed
      }.onFailure { err ->
        errorMsg = err.message ?: "Photo analysis failed"
      }
      busy = false
    }
  }

  val takePictureLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { success ->
    val file = pendingPhotoFile
    if (success && file != null && file.exists()) {
      processPhotoBytes(runCatching { file.readBytes() }.getOrNull())
    }
  }

  fun launchCameraCapture() {
    runCatching {
      val dir = File(context.cacheDir, "images").apply { mkdirs() }
      val file = File.createTempFile("meal_", ".jpg", dir)
      pendingPhotoFile = file
      val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      takePictureLauncher.launch(uri)
    }.onFailure {
      errorMsg = "Camera unavailable: ${it.message}"
    }
  }

  val cameraPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
    if (granted) launchCameraCapture()
    else errorMsg = "Camera permission is required to capture meal photos."
  }

  fun requestAndLaunchCamera() {
    errorMsg = null
    val hasPerm = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    if (hasPerm) launchCameraCapture()
    else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
  }

  val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
    if (uri != null) {
      val bytes = runCatching { context.contentResolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
      processPhotoBytes(bytes)
    }
  }

  // Barcode state with cooldown guard to prevent duplicate rapid lookups
  var barcodeInput by remember { mutableStateOf("") }
  var lastLookupCode by remember { mutableStateOf<String?>(null) }
  var lastLookupMs by remember { mutableLongStateOf(0L) }

  fun triggerBarcodeLookup(code: String) {
    val clean = code.trim()
    val now = System.currentTimeMillis()
    if (clean.isEmpty() || busy) return
    if (clean == lastLookupCode && now - lastLookupMs < 3500) return
    lastLookupCode = clean
    lastLookupMs = now

    scope.launch {
      busy = true
      errorMsg = null
      runCatching {
        OpenFoodFactsClient.lookupBarcode(clean, category)
      }.onSuccess { found ->
        if (found != null) {
          reviewMeal = found
        } else {
          errorMsg = "Barcode $clean not found on OpenFoodFacts — switch to Food DB or Voice/Text."
        }
      }.onFailure { err ->
        errorMsg = "Lookup failed: ${err.message}"
      }
      busy = false
    }
  }

  Box(
    modifier = Modifier
      .fillMaxSize()
      .background(palette.background)
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = null,
        onClick = {},
      ),
  ) {
    Column(
      modifier = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .navigationBarsPadding()
        .padding(16.dp),
    ) {
      // Centered Header
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        IconButton(onClick = onDismiss) {
          Icon(Icons.Rounded.Close, contentDescription = "Close", tint = palette.textPrimary)
        }
        Text(
          text = if (reviewMeal != null) (if (editingMeal != null) "Edit Meal" else "Review Meal") else "Log Food",
          color = palette.textPrimary,
          fontSize = 18.sp,
          fontWeight = FontWeight.Bold,
          textAlign = TextAlign.Center,
        )
        Spacer(Modifier.width(48.dp))
      }

      if (reviewMeal != null) {
        MealReviewEditor(
          initialMeal = reviewMeal!!,
          isEditingExisting = editingMeal != null,
          profile = profile,
          onBackToInput = if (editingMeal != null) null else { -> reviewMeal = null },
          onSaveFavorite = onSaveFavorite,
          onConfirm = { finalMeal -> onSaveMeal(finalMeal, editingMeal != null) },
        )
      } else {
        // Meal Category Chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
          items(MealCategory.entries) { cat ->
            val sel = category == cat
            FilterChip(
              selected = sel,
              onClick = { category = cat },
              label = { Text(cat.label) },
              colors = FilterChipDefaults.filterChipColors(
                selectedContainerColor = palette.accentDeep.copy(alpha = if (palette.isLight) 0.18f else 0.35f),
                selectedLabelColor = palette.textPrimary,
                labelColor = palette.textSecondary,
              ),
            )
          }
        }

        Spacer(Modifier.height(10.dp))

        // Mode Switcher
        LiquidGlassSurface(
          cornerRadius = 22.dp,
          contentPadding = PaddingValues(4.dp),
        ) {
          Row(modifier = Modifier.fillMaxWidth()) {
            LoggerMode.entries.forEach { m ->
              val sel = mode == m
              Box(
                modifier = Modifier
                  .weight(1f)
                  .clip(RoundedCornerShape(18.dp))
                  .background(
                    if (sel) palette.accentDeep.copy(alpha = if (palette.isLight) 0.18f else 0.34f)
                    else Color.Transparent
                  )
                  .clickable { mode = m; errorMsg = null }
                  .padding(vertical = 10.dp),
                contentAlignment = Alignment.Center,
              ) {
                Text(
                  text = m.label,
                  color = if (sel) palette.textPrimary else palette.textSecondary,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.Bold,
                  maxLines = 1,
                )
              }
            }
          }
        }

        if (errorMsg != null) {
          Spacer(Modifier.height(10.dp))
          Box(
            modifier = Modifier
              .fillMaxWidth()
              .background(palette.danger.copy(alpha = 0.16f), RoundedCornerShape(14.dp))
              .padding(12.dp),
          ) {
            Text(errorMsg!!, color = palette.danger, fontSize = 12.5.sp)
          }
        }

        Spacer(Modifier.height(12.dp))

        when (mode) {
          LoggerMode.SEARCH -> {
            OutlinedTextField(
              value = searchQuery,
              onValueChange = { searchQuery = it },
              placeholder = { Text("Search phulka, dal, paneer, chicken, oats...") },
              leadingIcon = { Icon(Icons.Rounded.Search, null, tint = palette.accent) },
              singleLine = true,
              modifier = Modifier.fillMaxWidth(),
              shape = RoundedCornerShape(18.dp),
              colors = symmetricFieldColors(),
            )
            Spacer(Modifier.height(10.dp))

            val results = remember(searchQuery, profile.dietaryPref) {
              FoodDatabase.search(searchQuery, profile.dietaryPref)
            }
            LazyColumn(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              items(results, key = { it.id }) { entry ->
                LiquidGlassSurface(
                  cornerRadius = 18.dp,
                  interactive = true,
                  onClick = { trayItems.add(entry.toFoodItem()) },
                  contentPadding = PaddingValues(12.dp),
                ) {
                  Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.weight(1f)) {
                      Text(entry.name, color = palette.textPrimary, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                      Text(
                        "${entry.kcal.roundToInt()} kcal · P ${entry.proteinG.roundToInt()}g · C ${entry.carbsG.roundToInt()}g · F ${entry.fatG.roundToInt()}g / ${entry.unitLabel}",
                        color = palette.textSecondary,
                        fontSize = 11.5.sp,
                      )
                    }
                    Icon(Icons.Rounded.AddCircle, contentDescription = "Add", tint = palette.accent)
                  }
                }
              }
            }

            if (trayItems.isNotEmpty()) {
              Spacer(Modifier.height(10.dp))
              LiquidGlassSurface(
                cornerRadius = 22.dp,
                tintColor = palette.accentDeep.copy(alpha = if (palette.isLight) 0.16f else 0.36f),
                interactive = true,
                onClick = {
                  val title = trayItems.take(3).joinToString(", ") { it.name }
                  reviewMeal = MealLog(
                    dateKey = "",
                    category = category,
                    title = title,
                    confidence = 1.0,
                    items = trayItems.toList(),
                    isOfflineEstimate = false,
                    inputMethod = "manual",
                  )
                },
                contentPadding = PaddingValues(14.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Column {
                    Text("${trayItems.size} food item(s) selected", color = palette.textPrimary, fontWeight = FontWeight.Bold)
                    Text("${trayItems.sumOf { it.calories }.roundToInt()} kcal · P ${trayItems.sumOf { it.proteinG }.roundToInt()}g", color = palette.textSecondary, fontSize = 12.sp)
                  }
                  Text("Review Meal", color = palette.accent, fontWeight = FontWeight.ExtraBold)
                }
              }
            }
          }

          LoggerMode.AI_PHOTO -> {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.Center,
              horizontalAlignment = Alignment.CenterHorizontally,
            ) {
              LiquidGlassSurface(
                cornerRadius = 28.dp,
                contentPadding = PaddingValues(20.dp),
              ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                  Icon(Icons.Rounded.CameraAlt, null, tint = palette.accent, modifier = Modifier.size(42.dp))
                  Spacer(Modifier.height(10.dp))
                  Text("Capture or Pick Meal Photo", color = palette.textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                  Spacer(Modifier.height(6.dp))
                  Text(
                    if (profile.geminiApiKey.isNotBlank() || profile.supabaseUrl.isNotBlank())
                      "Vision analysis is enabled. Add an optional note for serving clarity."
                    else
                      "Add a brief description below to improve offline estimates when no API key is set.",
                    color = palette.textSecondary,
                    fontSize = 12.5.sp,
                    textAlign = TextAlign.Center,
                  )
                  Spacer(Modifier.height(14.dp))
                  OutlinedTextField(
                    value = photoHint,
                    onValueChange = { photoHint = it },
                    placeholder = { Text("Optional note: e.g. 2 phulkas, 1 katori dal, paneer") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = symmetricFieldColors(),
                  )
                  Spacer(Modifier.height(14.dp))
                  Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                      onClick = { requestAndLaunchCamera() },
                      enabled = !busy,
                      modifier = Modifier.weight(1f).height(46.dp),
                      shape = RoundedCornerShape(14.dp),
                      colors = ButtonDefaults.buttonColors(containerColor = palette.accentDeep, contentColor = Color.White),
                    ) {
                      if (busy) CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                      else {
                        Icon(Icons.Rounded.PhotoCamera, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Camera")
                      }
                    }
                    OutlinedButton(
                      onClick = { galleryLauncher.launch("image/*") },
                      enabled = !busy,
                      modifier = Modifier.weight(1f).height(46.dp),
                      shape = RoundedCornerShape(14.dp),
                      border = BorderStroke(1.dp, palette.secondary.copy(alpha = 0.55f)),
                    ) {
                      Icon(Icons.Rounded.PhotoLibrary, null, tint = palette.secondary, modifier = Modifier.size(18.dp))
                      Spacer(Modifier.width(6.dp))
                      Text("Gallery", color = palette.secondary)
                    }
                  }
                }
              }
            }
          }

          LoggerMode.BARCODE -> {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(12.dp)) {
              LiquidGlassSurface(
                cornerRadius = 26.dp,
                contentPadding = PaddingValues(18.dp),
              ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                  Text("OpenFoodFacts Barcode Lookup", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                  OutlinedTextField(
                    value = barcodeInput,
                    onValueChange = { barcodeInput = it },
                    placeholder = { Text("Enter EAN / UPC digits (e.g. 8901058852417)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = symmetricFieldColors(),
                  )
                  Button(
                    onClick = { triggerBarcodeLookup(barcodeInput) },
                    enabled = !busy && barcodeInput.isNotBlank(),
                    modifier = Modifier.fillMaxWidth().height(46.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = palette.secondaryDeep, contentColor = Color.White),
                  ) {
                    if (busy) CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                    else Text("Lookup Nutrition")
                  }
                }
              }

              Text("COMMON BARCODES", color = palette.textSecondary, fontSize = 11.5.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.sp)
              OpenFoodFactsClient.sampleBarcodes.forEach { sample ->
                LiquidGlassSurface(
                  cornerRadius = 18.dp,
                  interactive = true,
                  onClick = {
                    barcodeInput = sample.code
                    triggerBarcodeLookup(sample.code)
                  },
                  contentPadding = PaddingValues(14.dp),
                ) {
                  Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Column {
                      Text(sample.label, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
                      Text(sample.code, color = palette.textSecondary, fontSize = 12.sp)
                    }
                    Icon(Icons.Rounded.QrCode2, null, tint = palette.secondary)
                  }
                }
              }
            }
          }

          LoggerMode.VOICE_TEXT -> {
            Column(
              modifier = Modifier.weight(1f),
              verticalArrangement = Arrangement.Center,
            ) {
              LiquidGlassSurface(
                cornerRadius = 28.dp,
                contentPadding = PaddingValues(20.dp),
              ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                  Text("Speak or Describe Meal", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                  OutlinedTextField(
                    value = voiceText,
                    onValueChange = { voiceText = it },
                    placeholder = { Text("e.g. 2 phulkas, 1 katori dal and 150g paneer") },
                    minLines = 3,
                    maxLines = 5,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = symmetricFieldColors(),
                  )
                  Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    OutlinedButton(
                      onClick = {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                          putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                          putExtra(RecognizerIntent.EXTRA_PROMPT, "Describe your meal...")
                        }
                        runCatching { speechLauncher.launch(intent) }
                          .onFailure { errorMsg = "Voice recognizer unavailable on this device — type your meal above." }
                      },
                      modifier = Modifier.weight(1f).height(46.dp),
                      shape = RoundedCornerShape(14.dp),
                      border = BorderStroke(1.dp, palette.warm.copy(alpha = 0.55f)),
                    ) {
                      Icon(Icons.Rounded.Mic, null, tint = palette.warm, modifier = Modifier.size(18.dp))
                      Spacer(Modifier.width(6.dp))
                      Text("Speak", color = palette.warm)
                    }

                    Button(
                      onClick = {
                        scope.launch {
                          busy = true
                          errorMsg = null
                          runCatching {
                            AiMealClient.analyzeText(voiceText, profile, category)
                          }.onSuccess { res ->
                            reviewMeal = res
                          }.onFailure { err ->
                            errorMsg = err.message
                          }
                          busy = false
                        }
                      },
                      enabled = !busy && voiceText.isNotBlank(),
                      modifier = Modifier.weight(1f).height(46.dp),
                      shape = RoundedCornerShape(14.dp),
                      colors = ButtonDefaults.buttonColors(containerColor = palette.accentDeep, contentColor = Color.White),
                    ) {
                      if (busy) CircularProgressIndicator(modifier = Modifier.size(16.dp), color = Color.White, strokeWidth = 2.dp)
                      else Text("Calculate")
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }
}

@Composable
private fun MealReviewEditor(
  initialMeal: MealLog,
  isEditingExisting: Boolean,
  profile: UserProfile,
  onBackToInput: (() -> Unit)?,
  onSaveFavorite: (MealLog) -> Unit,
  onConfirm: (MealLog) -> Unit,
) {
  val scope = rememberCoroutineScope()
  val palette = LocalTandrustPalette.current
  var currentMeal by remember(initialMeal) { mutableStateOf(initialMeal) }
  var scale by remember { mutableDoubleStateOf(1.0) }
  var selectedCategory by remember(initialMeal) { mutableStateOf(initialMeal.category) }
  var showFix by remember { mutableStateOf(false) }
  var fixPrompt by remember { mutableStateOf("") }
  var fixing by remember { mutableStateOf(false) }
  var favSaved by remember { mutableStateOf(false) }

  val scaledMeal = remember(currentMeal, scale, selectedCategory) {
    currentMeal.scaled(scale).copy(category = selectedCategory)
  }

  Column(modifier = Modifier.fillMaxSize()) {
    LazyColumn(
      modifier = Modifier.weight(1f),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      item {
        LiquidGlassSurface(
          cornerRadius = 26.dp,
          contentPadding = PaddingValues(18.dp),
        ) {
          Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (scaledMeal.isOfflineEstimate) {
              Box(
                modifier = Modifier
                  .background(palette.warm.copy(alpha = 0.16f), RoundedCornerShape(10.dp))
                  .padding(horizontal = 10.dp, vertical = 5.dp),
              ) {
                Text("Local Nutrition Estimate", color = palette.warm, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
              }
            }
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.SpaceBetween,
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Text(scaledMeal.title, color = palette.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
              IconButton(onClick = { showFix = !showFix }) {
                Icon(Icons.Rounded.Tune, contentDescription = "Adjust items", tint = if (showFix) palette.accent else palette.textSecondary)
              }
              IconButton(onClick = { onSaveFavorite(scaledMeal); favSaved = true }) {
                Icon(
                  imageVector = if (favSaved) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                  contentDescription = "Favorite",
                  tint = if (favSaved) palette.warm else palette.textSecondary,
                )
              }
            }
            Text(
              "${scaledMeal.totalKcal} kcal · P ${scaledMeal.totalP}g · C ${scaledMeal.totalC}g · F ${scaledMeal.totalF}g",
              color = palette.secondary,
              fontWeight = FontWeight.Bold,
              fontSize = 14.sp,
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
              items(MealCategory.entries) { cat ->
                FilterChip(
                  selected = selectedCategory == cat,
                  onClick = { selectedCategory = cat },
                  label = { Text(cat.label, fontSize = 12.sp) },
                  colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = palette.accentDeep.copy(alpha = if (palette.isLight) 0.18f else 0.36f),
                    selectedLabelColor = palette.textPrimary,
                    labelColor = palette.textSecondary,
                  ),
                )
              }
            }

            HorizontalDivider(color = palette.textPrimary.copy(alpha = 0.12f))

            scaledMeal.items.forEach { item ->
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text("${item.name} (${item.quantityLabel})", color = palette.textPrimary, fontSize = 13.5.sp)
                  Text(
                    "${item.grams.roundToInt()}g · P ${item.proteinG.roundToInt()}g · C ${item.carbsG.roundToInt()}g · F ${item.fatG.roundToInt()}g",
                    color = palette.textSecondary,
                    fontSize = 11.5.sp,
                  )
                }
                Text("${item.calories.roundToInt()} kcal", color = palette.textPrimary, fontWeight = FontWeight.Bold)
                if (currentMeal.items.size > 1) {
                  IconButton(
                    onClick = {
                      currentMeal = currentMeal.copy(items = currentMeal.items.filterNot { it.id == item.id })
                    },
                    modifier = Modifier.size(28.dp),
                  ) {
                    Icon(Icons.Rounded.Close, null, tint = palette.textSecondary, modifier = Modifier.size(16.dp))
                  }
                }
              }
            }

            Spacer(Modifier.height(4.dp))
            Text("Portion Multiplier", color = palette.textSecondary, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            LiquidMagnifyingPortionSlider(value = scale, onChanged = { scale = it })

            if (showFix) {
              Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                  value = fixPrompt,
                  onValueChange = { fixPrompt = it },
                  placeholder = { Text("e.g. add 1 boiled egg or 200g paneer") },
                  modifier = Modifier.weight(1f),
                  singleLine = true,
                  shape = RoundedCornerShape(14.dp),
                  colors = symmetricFieldColors(),
                )
                IconButton(
                  onClick = {
                    if (fixPrompt.isBlank() || fixing) return@IconButton
                    scope.launch {
                      fixing = true
                      currentMeal = AiMealClient.fixMeal(scaledMeal, fixPrompt, profile)
                      scale = 1.0
                      fixPrompt = ""
                      showFix = false
                      fixing = false
                    }
                  },
                ) {
                  if (fixing) CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = palette.accent)
                  else Icon(Icons.Rounded.Check, null, tint = palette.accent)
                }
              }
            }
          }
        }
      }
    }

    Spacer(Modifier.height(12.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
      OutlinedButton(
        onClick = { if (onBackToInput != null) onBackToInput() else showFix = !showFix },
        modifier = Modifier.weight(1f).height(48.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, palette.textPrimary.copy(alpha = 0.18f)),
      ) {
        Text(
          text = if (onBackToInput != null) "Back" else "Adjust",
          color = palette.textPrimary,
          fontWeight = FontWeight.SemiBold,
        )
      }
      Button(
        onClick = { onConfirm(scaledMeal) },
        modifier = Modifier.weight(1f).height(48.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = palette.accentDeep, contentColor = Color.White),
      ) {
        Text(
          text = if (isEditingExisting) "Save Changes" else "Log Meal",
          fontWeight = FontWeight.Bold,
        )
      }
    }
  }
}
