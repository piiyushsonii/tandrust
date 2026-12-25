package com.tandrust.app.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.tandrust.app.core.*
import com.tandrust.app.ui.glass.LiquidGlassSurface
import com.tandrust.app.ui.theme.LocalTandrustPalette
import com.tandrust.app.ui.theme.TandrustPalette
import com.tandrust.app.ui.theme.formatWeight
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun ProgressScreen(
  state: AppState,
  targets: DailyTargets,
  streakDays: Int,
  todayKey: String,
) {
  val palette = LocalTandrustPalette.current
  val weightUnit = state.profile.weightUnit
  val haptic = LocalHapticFeedback.current
  val trend = remember(state.weightLogs) { NutritionEngine.computeWeightTrend(state.weightLogs) }
  val etaDays = remember(trend, state.profile) {
    NutritionEngine.estimateGoalEtaDays(trend, state.profile.targetWeightKg, state.profile.goal)
  }

  var activeIdx by remember { mutableStateOf<Int?>(null) }
  var dragPos by remember { mutableStateOf<Offset?>(null) }
  var chartSize by remember { mutableStateOf(IntSize.Zero) }

  val safeIdx = activeIdx?.takeIf { it in trend.indices }
  val focusedPoint = safeIdx?.let { trend[it] } ?: trend.lastOrNull()

  val last7Days = remember(state.mealsByDate, todayKey) {
    val today = runCatching { LocalDate.parse(todayKey) }.getOrElse { LocalDate.now() }
    val fmt = DateTimeFormatter.ofPattern("EEE")
    (6 downTo 0).map { offset ->
      val d = today.minusDays(offset.toLong())
      val k = d.toString()
      val meals = state.mealsByDate[k].orEmpty()
      Triple(d.format(fmt), meals.sumOf { it.totalKcal }, meals.sumOf { it.totalP })
    }
  }

  val loggedDays = last7Days.filter { it.second > 0 }
  val avgKcal = if (loggedDays.isEmpty()) 0 else loggedDays.sumOf { it.second } / loggedDays.size
  val avgProtein = if (loggedDays.isEmpty()) 0 else loggedDays.sumOf { it.third } / loggedDays.size

  LazyColumn(
    modifier = Modifier.fillMaxSize(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 84.dp, bottom = 122.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // 1. Weight Trend + Real Magnifier Loupe Card
    item {
      LiquidGlassSurface(
        cornerRadius = 30.dp,
        contentPadding = PaddingValues(20.dp),
      ) {
        Column {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
          ) {
            Column {
              Text("7-Day Moving Avg", color = palette.textSecondary, fontSize = 12.5.sp)
              Text(
                text = focusedPoint?.let { formatWeight(it.trendKg, weightUnit) } ?: "--",
                color = palette.textPrimary,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
              )
              if (focusedPoint != null) {
                Text(
                  text = "${focusedPoint.dateKey} · Raw ${formatWeight(focusedPoint.rawKg, weightUnit)}",
                  color = palette.accent,
                  fontSize = 12.sp,
                  fontWeight = FontWeight.SemiBold,
                )
              }
            }
            Column(horizontalAlignment = Alignment.End) {
              Text("Goal ${formatWeight(state.profile.targetWeightKg, weightUnit)}", color = palette.secondary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
              if (etaDays != null) {
                Text(
                  text = if (etaDays == 0) "Target reached" else "~${(etaDays / 7.0).roundToInt().coerceAtLeast(1)} wks ETA",
                  color = palette.textSecondary,
                  fontSize = 11.5.sp,
                )
              }
            }
          }

          Spacer(Modifier.height(16.dp))

          if (trend.size < 2) {
            Box(modifier = Modifier.fillMaxWidth().height(150.dp), contentAlignment = Alignment.Center) {
              val note = if (trend.size == 1)
                "Current: ${formatWeight(trend.first().rawKg, weightUnit)} — log another weigh-in on a future day to view your trend."
              else
                "Log 2+ weigh-ins from Today's Weight Ruler to view your trend."
              Text(note, color = palette.textSecondary, fontSize = 13.sp)
            }
          } else {
            Box(
              modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .onSizeChanged { chartSize = it }
                .pointerInput(trend.size) {
                  detectHorizontalDragGestures(
                    onDragStart = { offset ->
                      val idx = ((offset.x / size.width.toFloat()) * (trend.size - 1)).roundToInt().coerceIn(0, trend.size - 1)
                      if (idx != activeIdx) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      activeIdx = idx
                      dragPos = offset
                    },
                    onHorizontalDrag = { change, _ ->
                      change.consume()
                      val idx = ((change.position.x / size.width.toFloat()) * (trend.size - 1)).roundToInt().coerceIn(0, trend.size - 1)
                      if (idx != activeIdx) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                      activeIdx = idx
                      dragPos = change.position
                    },
                    onDragEnd = { activeIdx = null; dragPos = null },
                    onDragCancel = { activeIdx = null; dragPos = null },
                  )
                },
            ) {
              Canvas(modifier = Modifier.fillMaxSize()) {
                drawWeightChart(trend, state.profile.targetWeightKg, safeIdx, size.width, size.height, palette)
              }

              // Magnifying Loupe
              if (dragPos != null && safeIdx != null && chartSize.width > 0) {
                val loupeSizeDp = 96.dp
                val loupePx = with(LocalDensity.current) { loupeSizeDp.toPx() }
                val lx = (dragPos!!.x - loupePx / 2f).coerceIn(0f, (chartSize.width - loupePx).coerceAtLeast(0f))
                val ly = (dragPos!!.y - loupePx - 14f).coerceIn(0f, (chartSize.height - loupePx).coerceAtLeast(0f))
                val pt = trend[safeIdx]

                Box(
                  modifier = Modifier
                    .offset { IntOffset(lx.roundToInt(), ly.roundToInt()) }
                    .size(loupeSizeDp)
                    .clip(CircleShape)
                    .background(palette.dialogBg.copy(alpha = 0.94f))
                    .border(
                      width = 1.6.dp,
                      brush = Brush.linearGradient(listOf(palette.borderLight.copy(alpha = 0.8f), palette.accent, palette.secondary)),
                      shape = CircleShape,
                    ),
                ) {
                  Canvas(modifier = Modifier.fillMaxSize()) {
                    val zoom = 1.65f
                    val focusX = dragPos!!.x.coerceIn(0f, chartSize.width.toFloat())
                    val focusY = (chartSize.height * 0.5f)
                    translate(left = size.width / 2f - focusX * zoom, top = size.height / 2f - focusY * zoom) {
                      scale(scaleX = zoom, scaleY = zoom, pivot = Offset.Zero) {
                        drawWeightChart(
                          trend,
                          state.profile.targetWeightKg,
                          safeIdx,
                          chartSize.width.toFloat(),
                          chartSize.height.toFloat(),
                          palette,
                        )
                      }
                    }
                  }
                  Column(
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                  ) {
                    Text("${formatWeight(pt.trendKg, weightUnit)} avg", color = palette.accent, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                    Text("${formatWeight(pt.rawKg, weightUnit)} raw", color = palette.textPrimary, fontSize = 9.5.sp, fontWeight = FontWeight.SemiBold)
                  }
                }
              }
            }
          }
          Spacer(Modifier.height(6.dp))
          Text("Drag across the chart to inspect individual weigh-ins", color = palette.textSecondary, fontSize = 11.5.sp)
        }
      }
    }

    // 2. 7-Day Calorie Adherence Card
    item {
      LiquidGlassSurface(
        cornerRadius = 28.dp,
        contentPadding = PaddingValues(20.dp),
      ) {
        Column {
          Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
              Text("7-Day Calorie Adherence", color = palette.textPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
              Text("Target: ${targets.kcal} kcal / day", color = palette.textSecondary, fontSize = 12.sp)
            }
            Text("$streakDays d streak", color = palette.warm, fontWeight = FontWeight.ExtraBold, fontSize = 13.sp)
          }

          Spacer(Modifier.height(18.dp))

          val maxBar = max(targets.kcal * 1.25f, (last7Days.maxOfOrNull { it.second } ?: 0).toFloat()).coerceAtLeast(1000f)
          Row(
            modifier = Modifier.fillMaxWidth().height(130.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
          ) {
            last7Days.forEach { (dayLabel, kcal, _) ->
              val ratio = (kcal / maxBar).coerceIn(0.03f, 1f)
              val overTarget = kcal > targets.kcal
              Column(
                modifier = Modifier.weight(1f).fillMaxHeight(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Bottom,
              ) {
                if (kcal > 0) {
                  Text("$kcal", color = palette.textSecondary, fontSize = 9.5.sp)
                  Spacer(Modifier.height(3.dp))
                }
                Box(
                  modifier = Modifier
                    .fillMaxWidth(0.65f)
                    .weight(1f, fill = false)
                    .fillMaxHeight(fraction = if (kcal == 0) 0.06f else ratio)
                    .background(
                      color = when {
                        kcal == 0 -> palette.textPrimary.copy(alpha = 0.12f)
                        overTarget -> palette.danger
                        else -> palette.accent
                      },
                      shape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp),
                    )
                )
                Spacer(Modifier.height(6.dp))
                Text(dayLabel, color = palette.textSecondary, fontSize = 11.sp)
              }
            }
          }
        }
      }
    }

    // 3. Summary Metrics Row
    item {
      Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Max),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
      ) {
        LiquidGlassSurface(
          modifier = Modifier.weight(1f).fillMaxHeight(),
          cornerRadius = 22.dp,
          contentPadding = PaddingValues(16.dp),
        ) {
          Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Text("7-Day Avg Intake", color = palette.textSecondary, fontSize = 12.sp)
            Spacer(Modifier.height(4.dp))
            Text(if (avgKcal == 0) "--" else "$avgKcal kcal", color = palette.textPrimary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
          }
        }
        LiquidGlassSurface(
          modifier = Modifier.weight(1f).fillMaxHeight(),
          cornerRadius = 22.dp,
          contentPadding = PaddingValues(16.dp),
        ) {
          Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
            Text("7-Day Avg Protein", color = palette.textSecondary, fontSize = 12.sp)
            Spacer(Modifier.height(4.dp))
            Text(if (avgProtein == 0) "--" else "${avgProtein}g / day", color = palette.secondary, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
          }
        }
      }
    }
  }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawWeightChart(
  trend: List<WeightPoint>,
  targetWeightKg: Double,
  safeIdx: Int?,
  chartWidth: Float,
  chartHeight: Float,
  palette: TandrustPalette,
) {
  val allVals = trend.flatMap { listOf(it.rawKg, it.trendKg) } + targetWeightKg
  val minV = (allVals.minOrNull() ?: 60.0) - 0.8
  val maxV = (allVals.maxOrNull() ?: 80.0) + 0.8
  val span = max(1.0, maxV - minV)

  fun xy(i: Int, kg: Double): Offset {
    val x = (i.toFloat() / (trend.size - 1).coerceAtLeast(1)) * chartWidth
    val y = chartHeight - (((kg - minV) / span).toFloat() * (chartHeight - 24f)) - 12f
    return Offset(x, y)
  }

  val goalY = xy(0, targetWeightKg).y
  drawLine(
    color = palette.secondary.copy(alpha = 0.52f),
    start = Offset(0f, goalY),
    end = Offset(chartWidth, goalY),
    strokeWidth = 2f,
    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f)),
  )

  val path = Path()
  trend.forEachIndexed { i, pt ->
    drawCircle(palette.textPrimary.copy(alpha = 0.42f), radius = 4.dp.toPx(), center = xy(i, pt.rawKg))
    val p = xy(i, pt.trendKg)
    if (i == 0) path.moveTo(p.x, p.y)
    else {
      val prev = xy(i - 1, trend[i - 1].trendKg)
      path.cubicTo((prev.x + p.x) / 2f, prev.y, (prev.x + p.x) / 2f, p.y, p.x, p.y)
    }
  }
  drawPath(
    path = path,
    brush = Brush.horizontalGradient(listOf(palette.secondary, palette.accent)),
    style = Stroke(width = 3.5.dp.toPx(), cap = StrokeCap.Round),
  )
  safeIdx?.let { idx ->
    val pt = trend[idx]
    drawCircle(palette.warm, radius = 5.dp.toPx(), center = xy(idx, pt.rawKg))
    drawCircle(palette.accent, radius = 6.5.dp.toPx(), center = xy(idx, pt.trendKg))
  }
}
