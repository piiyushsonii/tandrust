package com.tandrust.app.ui.glass

import android.graphics.RenderEffect as AndroidRenderEffect
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.annotation.RequiresApi
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RenderEffect
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.tandrust.app.core.WeightUnit
import com.tandrust.app.ui.theme.LocalTandrustPalette
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

class BackdropSource(
  val layer: GraphicsLayer,
  val rootOffsetProvider: () -> Offset,
)

val LocalAuroraBackdrop = compositionLocalOf<BackdropSource?> { null }
val LocalContentBackdrop = compositionLocalOf<BackdropSource?> { null }

private const val LIQUID_GLASS_RENDER_AGSL = """
uniform shader content;
uniform float2 uSize;
uniform float uCornerRadius;
uniform float uMagnification;
uniform float uRefraction;
uniform float uDispersion;
uniform float uActive;
uniform float4 uTint;
uniform float4 uAccent;

float sdRoundedBox(float2 p, float2 b, float r) {
    float rad = min(r, min(b.x, b.y));
    float2 q = abs(p) - b + float2(rad);
    return min(max(q.x, q.y), 0.0) + length(max(q, 0.0)) - rad;
}

float2 sdNormal(float2 p, float2 b, float r) {
    float e = 1.5;
    return normalize(float2(
        sdRoundedBox(p + float2(e, 0.0), b, r) - sdRoundedBox(p - float2(e, 0.0), b, r),
        sdRoundedBox(p + float2(0.0, e), b, r) - sdRoundedBox(p - float2(0.0, e), b, r)
    ) + float2(0.0001));
}

half4 main(float2 fragCoord) {
    float2 halfSize = max(uSize * 0.5, float2(1.0));
    float2 p = fragCoord - halfSize;
    float d = sdRoundedBox(p, halfSize, uCornerRadius);
    if (d > 0.0) return half4(0.0);

    float edgeDist = max(-d, 0.0);
    float2 n = sdNormal(p, halfSize, uCornerRadius);
    float bezelW = clamp(min(halfSize.x, halfSize.y) * 0.65, 14.0, 52.0);
    float rimCurve = pow(1.0 - clamp(edgeDist / bezelW, 0.0, 1.0), 2.1);

    float mag = max(uMagnification + uActive * 0.06, 0.85);
    float2 samplePos = halfSize + (p / mag) - n * rimCurve * (uRefraction + uActive * 8.0);

    float chroma = rimCurve * (uDispersion + uActive * 3.0);
    float2 minUV = float2(0.5);
    float2 maxUV = max(uSize - float2(0.5), float2(1.0));

    half r = content.eval(clamp(samplePos + n * chroma, minUV, maxUV)).r;
    half g = content.eval(clamp(samplePos, minUV, maxUV)).g;
    half b = content.eval(clamp(samplePos - n * chroma, minUV, maxUV)).b;
    half3 rgb = half3(r, g, b);

    half luma = dot(rgb, half3(0.299, 0.587, 0.114));
    rgb = mix(mix(half3(luma), rgb, 1.18), uTint.rgb, uTint.a);

    float rimMask = smoothstep(4.5, 0.0, edgeDist);
    float topLeftSpec = pow(max(dot(n, normalize(float2(-0.65, -0.75))), 0.0), 2.0);
    float botBounce = max(dot(n, normalize(float2(0.55, 0.82))), 0.0) * 0.32;
    float spec = (topLeftSpec * 0.68 + botBounce) * rimMask * (1.0 + uActive * 0.40);

    rgb += half3(1.0) * spec * 0.62;
    rgb += uAccent.rgb * rimCurve * 0.08;
    return half4(clamp(rgb, 0.0, 1.0), 1.0);
}
"""

@RequiresApi(Build.VERSION_CODES.TIRAMISU)
private fun buildLiquidGlassRenderEffect(
  shader: RuntimeShader,
  width: Float,
  height: Float,
  cornerRadiusPx: Float,
  blurRadiusPx: Float,
  magnification: Float,
  refractionPx: Float,
  dispersionPx: Float,
  active: Float,
  tintColor: Color,
  accentColor: Color,
): RenderEffect? {
  if (width <= 1f || height <= 1f) return null
  shader.setFloatUniform("uSize", width, height)
  shader.setFloatUniform("uCornerRadius", cornerRadiusPx)
  shader.setFloatUniform("uMagnification", magnification)
  shader.setFloatUniform("uRefraction", refractionPx)
  shader.setFloatUniform("uDispersion", dispersionPx)
  shader.setFloatUniform("uActive", active)
  shader.setFloatUniform("uTint", tintColor.red, tintColor.green, tintColor.blue, tintColor.alpha)
  shader.setFloatUniform("uAccent", accentColor.red, accentColor.green, accentColor.blue, 1f)

  val shaderEffect = AndroidRenderEffect.createRuntimeShaderEffect(shader, "content")
  return if (blurRadiusPx > 0.5f) {
    val blurEffect = AndroidRenderEffect.createBlurEffect(blurRadiusPx, blurRadiusPx, Shader.TileMode.CLAMP)
    AndroidRenderEffect.createChainEffect(shaderEffect, blurEffect).asComposeRenderEffect()
  } else {
    shaderEffect.asComposeRenderEffect()
  }
}

@Composable
fun AmbientAuroraBackground(
  progress: Float,
  modifier: Modifier = Modifier,
) {
  val palette = LocalTandrustPalette.current
  val inf = rememberInfiniteTransition(label = "aurora")
  val phase by inf.animateFloat(
    initialValue = 0f,
    targetValue = (2f * PI).toFloat(),
    animationSpec = infiniteRepeatable(
      animation = tween(durationMillis = 16000, easing = LinearEasing),
      repeatMode = RepeatMode.Restart,
    ),
    label = "auroraPhase",
  )

  Canvas(modifier = modifier.fillMaxSize()) {
    drawRect(palette.background)
    val clamped = progress.coerceIn(0f, 1f)
    val baseAlpha = if (palette.isLight) 0.42f else 0.40f
    val orbs = listOf(
      Triple(
        Offset(size.width * (0.20f + 0.14f * sin(phase)), size.height * (0.16f + 0.08f * cos(phase))),
        size.width * 0.85f,
        palette.orb1.copy(alpha = baseAlpha + clamped * 0.12f),
      ),
      Triple(
        Offset(size.width * (0.84f + 0.12f * cos(phase * 0.8f)), size.height * (0.40f + 0.10f * sin(phase * 0.8f))),
        size.width * 0.80f,
        palette.orb2.copy(alpha = baseAlpha * 0.90f),
      ),
      Triple(
        Offset(size.width * (0.24f + 0.15f * cos(phase * 1.1f)), size.height * (0.82f + 0.07f * sin(phase * 1.1f))),
        size.width * 0.82f,
        palette.orb3.copy(alpha = baseAlpha * 0.72f),
      ),
      Triple(
        Offset(size.width * (0.86f + 0.10f * sin(phase * 0.7f)), size.height * (0.88f + 0.06f * cos(phase * 0.7f))),
        size.width * 0.68f,
        palette.orb4.copy(alpha = baseAlpha * 0.65f),
      ),
    )
    orbs.forEach { (center, radius, color) ->
      drawCircle(
        brush = Brush.radialGradient(
          colors = listOf(color, color.copy(alpha = 0f)),
          center = center,
          radius = radius,
        ),
        radius = radius,
        center = center,
      )
    }
  }
}

@Composable
fun LiquidGlassSurface(
  modifier: Modifier = Modifier,
  cornerRadius: Dp = 24.dp,
  tintColor: Color? = null,
  blurRadius: Dp = 14.dp,
  magnification: Float = 1.04f,
  refraction: Dp = 16.dp,
  dispersion: Dp = 2.5.dp,
  borderAlpha: Float = 0.28f,
  useContentBackdrop: Boolean = false,
  interactive: Boolean = false,
  onClick: (() -> Unit)? = null,
  contentPadding: PaddingValues = PaddingValues(0.dp),
  content: @Composable BoxScope.() -> Unit,
) {
  val palette = LocalTandrustPalette.current
  val resolvedTint = tintColor ?: palette.surfaceTint
  val interactionSource = remember { MutableInteractionSource() }
  val isPressed by interactionSource.collectIsPressedAsState()
  val activeFloat by animateFloatAsState(
    targetValue = if (isPressed && (interactive || onClick != null)) 1f else 0f,
    animationSpec = spring(stiffness = 500f, dampingRatio = 0.75f),
    label = "glassPress",
  )
  val scale = 1f + activeFloat * 0.016f
  val shape = RoundedCornerShape(cornerRadius)
  val density = LocalDensity.current
  val cornerPx = with(density) { cornerRadius.toPx() }
  val blurPx = with(density) { blurRadius.toPx() }
  val refractionPx = with(density) { refraction.toPx() }
  val dispersionPx = with(density) { dispersion.toPx() }

  val backdrop = if (useContentBackdrop) LocalContentBackdrop.current else LocalAuroraBackdrop.current
  var boxPosInRoot by remember { mutableStateOf(Offset.Zero) }

  val runtimeShader = remember {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
      runCatching { RuntimeShader(LIQUID_GLASS_RENDER_AGSL) }.getOrNull()
    } else null
  }

  val clickModifier = if (onClick != null) {
    Modifier.clickable(
      interactionSource = interactionSource,
      indication = null,
      onClick = onClick,
    )
  } else {
    Modifier
  }

  Box(
    modifier = modifier
      .graphicsLayer {
        scaleX = scale
        scaleY = scale
      }
      .onGloballyPositioned { coords ->
        if (coords.isAttached) boxPosInRoot = coords.positionInRoot()
      }
      .clip(shape)
      .then(clickModifier),
  ) {
    Box(
      modifier = Modifier
        .matchParentSize()
        .graphicsLayer {
          clip = true
          this.shape = shape
          if (backdrop != null && runtimeShader != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            renderEffect = buildLiquidGlassRenderEffect(
              shader = runtimeShader,
              width = size.width,
              height = size.height,
              cornerRadiusPx = cornerPx,
              blurRadiusPx = blurPx,
              magnification = magnification,
              refractionPx = refractionPx,
              dispersionPx = dispersionPx,
              active = activeFloat,
              tintColor = resolvedTint,
              accentColor = palette.accent,
            )
          }
        }
        .drawBehind {
          if (backdrop != null) {
            val rootPos = backdrop.rootOffsetProvider()
            val dx = boxPosInRoot.x - rootPos.x
            val dy = boxPosInRoot.y - rootPos.y
            clipRect {
              translate(-dx, -dy) {
                drawLayer(backdrop.layer)
              }
            }
            if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
              drawRect(resolvedTint)
            }
          } else {
            drawRect(resolvedTint)
          }
        },
    )

    Box(
      modifier = Modifier
        .matchParentSize()
        .border(
          width = 0.95.dp,
          brush = Brush.linearGradient(
            colors = if (palette.isLight) {
              listOf(
                Color.White.copy(alpha = 0.90f),
                palette.textPrimary.copy(alpha = 0.12f),
                palette.secondary.copy(alpha = 0.30f),
              )
            } else {
              listOf(
                palette.borderLight.copy(alpha = (borderAlpha + 0.24f + activeFloat * 0.15f).coerceAtMost(0.85f)),
                palette.borderLight.copy(alpha = borderAlpha * 0.32f),
                palette.secondary.copy(alpha = borderAlpha * 0.65f),
              )
            },
            start = Offset.Zero,
            end = Offset(450f, 450f),
          ),
          shape = shape,
        ),
    )

    Box(modifier = Modifier.padding(contentPadding), content = content)
  }
}

/**
 * Extremely symmetrical dialog container with centered header, uniform padding,
 * and exact 50/50 split action buttons.
 */
@Composable
fun TandrustSymmetricDialog(
  title: String,
  subtitle: String? = null,
  onDismiss: () -> Unit,
  confirmLabel: String? = null,
  onConfirm: (() -> Unit)? = null,
  confirmEnabled: Boolean = true,
  confirmColor: Color? = null,
  dismissLabel: String = "Cancel",
  content: @Composable ColumnScope.() -> Unit,
) {
  val palette = LocalTandrustPalette.current
  Dialog(
    onDismissRequest = onDismiss,
    properties = DialogProperties(usePlatformDefaultWidth = false),
  ) {
    Box(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp),
      contentAlignment = Alignment.Center,
    ) {
      LiquidGlassSurface(
        modifier = Modifier
          .fillMaxWidth()
          .widthIn(max = 380.dp),
        cornerRadius = 28.dp,
        tintColor = palette.dialogBg.copy(alpha = if (palette.isLight) 0.96f else 0.92f),
        blurRadius = 18.dp,
        magnification = 1.02f,
        refraction = 14.dp,
        borderAlpha = 0.34f,
        contentPadding = PaddingValues(24.dp),
      ) {
        Column(
          modifier = Modifier.fillMaxWidth(),
          horizontalAlignment = Alignment.CenterHorizontally,
        ) {
          Text(
            text = title,
            color = palette.textPrimary,
            fontSize = 19.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
          )
          if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
              text = subtitle,
              color = palette.textSecondary,
              fontSize = 12.5.sp,
              textAlign = TextAlign.Center,
              modifier = Modifier.fillMaxWidth(),
            )
          }
          Spacer(Modifier.height(14.dp))
          HorizontalDivider(color = palette.textPrimary.copy(alpha = 0.08f))
          Spacer(Modifier.height(16.dp))

          Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content,
          )

          Spacer(Modifier.height(20.dp))

          if (confirmLabel != null && onConfirm != null) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
              OutlinedButton(
                onClick = onDismiss,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, palette.textPrimary.copy(alpha = 0.18f)),
              ) {
                Text(dismissLabel, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
              }
              Button(
                onClick = onConfirm,
                enabled = confirmEnabled,
                modifier = Modifier.weight(1f).height(48.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                  containerColor = confirmColor ?: palette.accentDeep,
                  contentColor = Color.White,
                ),
              ) {
                Text(confirmLabel, fontWeight = FontWeight.Bold)
              }
            }
          } else {
            OutlinedButton(
              onClick = onDismiss,
              modifier = Modifier.fillMaxWidth().height(48.dp),
              shape = RoundedCornerShape(16.dp),
              border = BorderStroke(1.dp, palette.textPrimary.copy(alpha = 0.18f)),
            ) {
              Text(dismissLabel, color = palette.textPrimary, fontWeight = FontWeight.SemiBold)
            }
          }
        }
      }
    }
  }
}

enum class TandrustQuickAction {
  AI_PHOTO, BARCODE, VOICE_TEXT, WORKOUT
}

private data class NavTabItem(val icon: ImageVector, val label: String)

private val NAV_TABS = listOf(
  NavTabItem(Icons.Rounded.Home, "Today"),
  NavTabItem(Icons.Rounded.FitnessCenter, "Workouts"),
  NavTabItem(Icons.AutoMirrored.Rounded.ShowChart, "Progress"),
  NavTabItem(Icons.Rounded.Person, "Profile"),
)

@Composable
fun LiquidMagnifyingNavBar(
  currentTab: Int,
  morphOpen: Boolean,
  onToggleMorph: () -> Unit,
  onDismissMorph: () -> Unit,
  onTabChanged: (Int) -> Unit,
  onQuickAction: (TandrustQuickAction) -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalTandrustPalette.current
  val haptic = LocalHapticFeedback.current
  val density = LocalDensity.current
  var barWidthPx by remember { mutableFloatStateOf(0f) }
  var dragging by remember { mutableStateOf(false) }
  var dragPos by remember { mutableFloatStateOf(currentTab.toFloat()) }

  val animatedTab by animateFloatAsState(
    targetValue = if (dragging) dragPos else currentTab.toFloat(),
    animationSpec = if (dragging) tween(0) else spring(dampingRatio = 0.68f, stiffness = 400f),
    label = "navLens",
  )

  Column(
    modifier = modifier
      .fillMaxWidth()
      .navigationBarsPadding()
      .padding(horizontal = 16.dp, vertical = 12.dp),
    horizontalAlignment = Alignment.End,
  ) {
    AnimatedVisibility(
      visible = morphOpen,
      enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.72f, animationSpec = spring(dampingRatio = 0.7f)),
      exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.75f, animationSpec = tween(140)),
    ) {
      LiquidGlassSurface(
        modifier = Modifier.padding(bottom = 12.dp),
        cornerRadius = 26.dp,
        tintColor = if (palette.isLight) Color(0xECFFFFFF) else Color(0xDC09101E),
        blurRadius = 18.dp,
        magnification = 1.05f,
        refraction = 20.dp,
        dispersion = 3.dp,
        borderAlpha = 0.36f,
        useContentBackdrop = true,
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
      ) {
        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
          QuickActionChip(Icons.Rounded.CameraAlt, "Photo", palette.accent) {
            onDismissMorph(); onQuickAction(TandrustQuickAction.AI_PHOTO)
          }
          QuickActionChip(Icons.Rounded.QrCodeScanner, "Barcode", palette.secondary) {
            onDismissMorph(); onQuickAction(TandrustQuickAction.BARCODE)
          }
          QuickActionChip(Icons.Rounded.Mic, "Voice", palette.warm) {
            onDismissMorph(); onQuickAction(TandrustQuickAction.VOICE_TEXT)
          }
          QuickActionChip(Icons.Rounded.Bolt, "Workout", palette.danger) {
            onDismissMorph(); onQuickAction(TandrustQuickAction.WORKOUT)
          }
        }
      }
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Box(
        modifier = Modifier
          .weight(1f)
          .height(64.dp)
          .onSizeChanged { barWidthPx = it.width.toFloat() }
          .pointerInput(currentTab) {
            detectHorizontalDragGestures(
              onDragStart = { offset ->
                onDismissMorph()
                dragging = true
                if (barWidthPx > 0f) {
                  val slotW = barWidthPx / NAV_TABS.size
                  val raw = ((offset.x - slotW / 2f) / slotW).coerceIn(0f, (NAV_TABS.size - 1).toFloat())
                  dragPos = raw
                  val nearest = raw.roundToInt()
                  if (nearest != currentTab) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTabChanged(nearest)
                  }
                }
              },
              onHorizontalDrag = { change, _ ->
                change.consume()
                if (barWidthPx > 0f) {
                  val slotW = barWidthPx / NAV_TABS.size
                  val raw = ((change.position.x - slotW / 2f) / slotW).coerceIn(0f, (NAV_TABS.size - 1).toFloat())
                  dragPos = raw
                  val nearest = raw.roundToInt()
                  if (nearest != currentTab) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onTabChanged(nearest)
                  }
                }
              },
              onDragEnd = { dragging = false },
              onDragCancel = { dragging = false },
            )
          },
      ) {
        // Frosted dock shell
        LiquidGlassSurface(
          modifier = Modifier.fillMaxSize(),
          cornerRadius = 32.dp,
          tintColor = palette.dockTint,
          blurRadius = 16.dp,
          magnification = 1.03f,
          refraction = 16.dp,
          dispersion = 2.dp,
          borderAlpha = 0.28f,
          useContentBackdrop = true,
        ) {
          Row(modifier = Modifier.fillMaxSize()) {
            NAV_TABS.forEachIndexed { idx, item ->
              Box(
                modifier = Modifier
                  .weight(1f)
                  .fillMaxHeight()
                  .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                  ) {
                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onDismissMorph()
                    onTabChanged(idx)
                  },
                contentAlignment = Alignment.Center,
              ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                  Icon(
                    imageVector = item.icon,
                    contentDescription = item.label,
                    tint = palette.textSecondary.copy(alpha = 0.72f),
                    modifier = Modifier.size(17.dp),
                  )
                  Text(
                    text = item.label,
                    color = palette.textSecondary.copy(alpha = 0.72f),
                    fontSize = 9.5.sp,
                    lineHeight = 11.sp,
                  )
                }
              }
            }
          }
        }

        // Compact floating inner liquid droplet capsule (much sleeker & inset inside dock!)
        if (barWidthPx > 0f) {
          val slotW = barWidthPx / NAV_TABS.size
          val barWidthDp = with(density) { barWidthPx.toDp() }
          val slotWidthDp = with(density) { slotW.toDp() }
          val lensInsetH = 10.dp
          val lensScale by animateFloatAsState(if (dragging) 1.08f else 1.0f, spring(dampingRatio = 0.65f), label = "lensS")
          val contentMagScale by animateFloatAsState(if (dragging) 1.22f else 1.08f, spring(dampingRatio = 0.68f), label = "magContent")
          val lensHeight by animateDpAsState(if (dragging) 50.dp else 44.dp, label = "lensH")
          val offsetX = (animatedTab * slotW).roundToInt()
          val lensCenterX = animatedTab * slotW + slotW / 2f

          Box(
            modifier = Modifier
              .offset { IntOffset(offsetX, 0) }
              .align(Alignment.CenterStart)
              .padding(horizontal = lensInsetH)
              .width((slotWidthDp - lensInsetH * 2).coerceAtLeast(36.dp))
              .height(lensHeight)
              .graphicsLayer {
                scaleX = lensScale
                scaleY = lensScale
              },
            contentAlignment = Alignment.Center,
          ) {
            LiquidGlassSurface(
              modifier = Modifier.fillMaxSize(),
              cornerRadius = 23.dp,
              tintColor = palette.lensTint,
              blurRadius = 0.dp,
              magnification = if (dragging) 1.32f else 1.18f,
              refraction = if (dragging) 20.dp else 12.dp,
              dispersion = if (dragging) 4.dp else 2.2.dp,
              borderAlpha = if (dragging) 0.58f else 0.38f,
              useContentBackdrop = true,
            ) {}

            Box(
              modifier = Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(23.dp)),
              contentAlignment = Alignment.Center,
            ) {
              Row(
                modifier = Modifier
                  .requiredWidth(barWidthDp)
                  .requiredHeight(64.dp)
                  .graphicsLayer {
                    val pivot = barWidthPx / 2f
                    translationX = (pivot - lensCenterX) * contentMagScale
                    scaleX = contentMagScale
                    scaleY = contentMagScale
                  },
              ) {
                NAV_TABS.forEach { item ->
                  Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.Center,
                  ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                      Icon(
                        imageVector = item.icon,
                        contentDescription = null,
                        tint = palette.textPrimary,
                        modifier = Modifier.size(17.dp),
                      )
                      Text(
                        text = item.label,
                        color = palette.textPrimary,
                        fontSize = 9.5.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Bold,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }

      Spacer(Modifier.width(12.dp))

      val rotation by animateFloatAsState(
        targetValue = if (morphOpen) 45f else 0f,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 420f),
        label = "plusRot",
      )
      LiquidGlassSurface(
        modifier = Modifier.size(64.dp),
        cornerRadius = 32.dp,
        tintColor = palette.accentDeep.copy(alpha = 0.52f),
        blurRadius = 10.dp,
        magnification = 1.14f,
        refraction = 18.dp,
        dispersion = 3.5.dp,
        borderAlpha = 0.45f,
        useContentBackdrop = true,
        interactive = true,
        onClick = {
          haptic.performHapticFeedback(HapticFeedbackType.LongPress)
          onToggleMorph()
        },
      ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.Add,
            contentDescription = "Quick Log",
            tint = Color.White,
            modifier = Modifier
              .size(28.dp)
              .graphicsLayer { rotationZ = rotation },
          )
        }
      }
    }
  }
}

@Composable
private fun QuickActionChip(
  icon: ImageVector,
  label: String,
  color: Color,
  onClick: () -> Unit,
) {
  val palette = LocalTandrustPalette.current
  val haptic = LocalHapticFeedback.current
  Column(
    modifier = Modifier
      .clip(RoundedCornerShape(18.dp))
      .clickable {
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        onClick()
      }
      .padding(horizontal = 12.dp, vertical = 8.dp),
    horizontalAlignment = Alignment.CenterHorizontally,
  ) {
    Icon(icon, contentDescription = label, tint = color, modifier = Modifier.size(21.dp))
    Spacer(Modifier.height(3.dp))
    Text(label, color = palette.textPrimary, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
  }
}

@Composable
fun LiquidGlassRuler(
  valueKg: Double,
  weightUnit: WeightUnit = WeightUnit.KG,
  minKg: Double = 35.0,
  maxKg: Double = 160.0,
  onValueChanged: (Double) -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalTandrustPalette.current
  val haptic = LocalHapticFeedback.current
  val textMeasurer: TextMeasurer = rememberTextMeasurer()
  val totalTicks = remember(minKg, maxKg) { ((maxKg - minKg) * 10).roundToInt() }
  val initialTick = remember(valueKg) { ((valueKg.coerceIn(minKg, maxKg) - minKg) * 10).roundToInt() }
  val listState = rememberLazyListState(initialFirstVisibleItemIndex = initialTick)
  val tickWidthDp = 12.dp
  val tickWidthPx = with(LocalDensity.current) { tickWidthDp.toPx() }
  var lastTick by remember { mutableIntStateOf(initialTick) }
  var exactTick by remember { mutableFloatStateOf(initialTick.toFloat()) }

  LaunchedEffect(listState.firstVisibleItemIndex, listState.firstVisibleItemScrollOffset) {
    exactTick = (listState.firstVisibleItemIndex + (listState.firstVisibleItemScrollOffset / tickWidthPx)).coerceIn(0f, totalTicks.toFloat())
    val currentTick = exactTick.roundToInt().coerceIn(0, totalTicks)
    if (currentTick != lastTick) {
      lastTick = currentTick
      haptic.performHapticFeedback(
        if (currentTick % 10 == 0) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove
      )
      onValueChanged((minKg * 10 + currentTick) / 10.0)
    }
  }

  val liveKg = (minKg * 10 + lastTick) / 10.0
  val displayNum = if (weightUnit == WeightUnit.LBS) String.format("%.1f", liveKg * 2.20462) else String.format("%.1f", liveKg)

  Column(modifier = modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
    Row(verticalAlignment = Alignment.Bottom) {
      Text(
        text = displayNum,
        color = palette.textPrimary,
        fontSize = 40.sp,
        fontWeight = FontWeight.ExtraBold,
      )
      Spacer(Modifier.width(6.dp))
      Text(
        text = weightUnit.unitSuffix,
        color = palette.accent,
        fontSize = 18.sp,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(bottom = 7.dp),
      )
    }
    Spacer(Modifier.height(14.dp))
    BoxWithConstraints(
      modifier = Modifier
        .fillMaxWidth()
        .height(84.dp),
      contentAlignment = Alignment.Center,
    ) {
      val halfPad = (maxWidth - tickWidthDp) / 2
      LazyRow(
        state = listState,
        contentPadding = PaddingValues(horizontal = halfPad),
        modifier = Modifier.fillMaxSize(),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        items(totalTicks + 1) { idx ->
          val major = idx % 10 == 0
          val mid = idx % 5 == 0 && !major
          Column(
            modifier = Modifier.width(tickWidthDp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Box(
              modifier = Modifier
                .width(if (major) 2.2.dp else 1.2.dp)
                .height(if (major) 32.dp else if (mid) 21.dp else 12.dp)
                .background(
                  color = if (major) palette.accent.copy(alpha = 0.85f) else palette.textPrimary.copy(alpha = if (mid) 0.45f else 0.22f),
                  shape = RoundedCornerShape(1.dp),
                )
            )
            Spacer(Modifier.height(6.dp))
            Box(modifier = Modifier.height(16.dp), contentAlignment = Alignment.Center) {
              if (major) {
                val kgVal = (minKg + idx * 0.1).roundToInt()
                val numText = if (weightUnit == WeightUnit.LBS) "${(kgVal * 2.20462).roundToInt()}" else "$kgVal"
                Text(
                  text = numText,
                  color = palette.textSecondary,
                  fontSize = 10.sp,
                  maxLines = 1,
                )
              }
            }
          }
        }
      }

      Box(
        modifier = Modifier
          .size(width = 86.dp, height = 82.dp)
          .clip(RoundedCornerShape(24.dp))
          .background(palette.dialogBg.copy(alpha = 0.94f))
          .border(
            width = 1.4.dp,
            brush = Brush.linearGradient(
              colors = listOf(palette.textPrimary.copy(alpha = 0.55f), palette.accent.copy(alpha = 0.65f), palette.secondary.copy(alpha = 0.60f))
            ),
            shape = RoundedCornerShape(24.dp),
          ),
        contentAlignment = Alignment.Center,
      ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
          val cx = size.width / 2f
          val magSpacing = tickWidthPx * 1.40f
          val startTick = (exactTick - 5).toInt().coerceAtLeast(0)
          val endTick = (exactTick + 5).toInt().coerceAtMost(totalTicks)
          for (t in startTick..endTick) {
            val dx = (t - exactTick) * magSpacing
            val x = cx + dx
            if (x < -10f || x > size.width + 10f) continue
            val major = t % 10 == 0
            val mid = t % 5 == 0 && !major
            val barH = if (major) 34.dp.toPx() else if (mid) 24.dp.toPx() else 14.dp.toPx()
            val yTop = (size.height - barH) / 2f - 8.dp.toPx()
            drawLine(
              color = if (major) palette.accent else palette.textPrimary.copy(alpha = if (mid) 0.78f else 0.42f),
              start = Offset(x, yTop),
              end = Offset(x, yTop + barH),
              strokeWidth = if (major) 2.6.dp.toPx() else 1.5.dp.toPx(),
            )
            if (major) {
              val kgVal = (minKg + t * 0.1).roundToInt()
              val label = if (weightUnit == WeightUnit.LBS) "${(kgVal * 2.20462).roundToInt()}" else "$kgVal"
              val measured = textMeasurer.measure(
                label,
                style = TextStyle(color = palette.textPrimary, fontSize = 12.5.sp, fontWeight = FontWeight.Bold),
              )
              drawText(
                measured,
                topLeft = Offset(x - measured.size.width / 2f, size.height - 21.dp.toPx()),
              )
            }
          }
          drawLine(
            color = palette.accent,
            start = Offset(cx, 10.dp.toPx()),
            end = Offset(cx, size.height - 24.dp.toPx()),
            strokeWidth = 3.dp.toPx(),
          )
        }
      }
    }
  }
}

@Composable
fun LiquidMagnifyingPortionSlider(
  value: Double,
  onChanged: (Double) -> Unit,
  modifier: Modifier = Modifier,
) {
  val palette = LocalTandrustPalette.current
  val haptic = LocalHapticFeedback.current
  var dragging by remember { mutableStateOf(false) }
  var lastStep by remember { mutableIntStateOf((value * 4).roundToInt()) }

  fun updateFromX(x: Float, width: Float) {
    if (width <= 0f) return
    val ratio = (x / width).coerceIn(0f, 1f)
    val raw = 0.25 + ratio * 2.75
    val stepIndex = (raw * 4.0).roundToInt().coerceIn(1, 12)
    if (stepIndex != lastStep) {
      lastStep = stepIndex
      haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
      onChanged(stepIndex / 4.0)
    }
  }

  val pct = ((value - 0.25) / 2.75).toFloat().coerceIn(0f, 1f)
  val beadScaleX by animateFloatAsState(if (dragging) 1.22f else 1.0f, spring(dampingRatio = 0.6f), label = "beadSX")
  val beadScaleY by animateFloatAsState(if (dragging) 1.15f else 1.0f, spring(dampingRatio = 0.6f), label = "beadSY")
  val displayLabel = remember(value) {
    val rounded = (value * 100).roundToInt() / 100.0
    when {
      abs(rounded - rounded.roundToInt()) < 0.01 -> "${rounded.roundToInt()}.0×"
      abs(rounded * 10 - (rounded * 10).roundToInt()) < 0.01 -> String.format("%.1f×", rounded)
      else -> String.format("%.2f×", rounded)
    }
  }

  BoxWithConstraints(
    modifier = modifier
      .fillMaxWidth()
      .height(50.dp)
      .pointerInput(Unit) {
        detectTapGestures { offset -> updateFromX(offset.x, size.width.toFloat()) }
      }
      .pointerInput(Unit) {
        detectHorizontalDragGestures(
          onDragStart = { offset -> dragging = true; updateFromX(offset.x, size.width.toFloat()) },
          onHorizontalDrag = { change, _ -> change.consume(); updateFromX(change.position.x, size.width.toFloat()) },
          onDragEnd = { dragging = false },
          onDragCancel = { dragging = false },
        )
      },
    contentAlignment = Alignment.CenterStart,
  ) {
    val beadW = 60.dp
    val maxOffsetPx = with(LocalDensity.current) { (maxWidth - beadW).toPx().coerceAtLeast(0f) }

    Box(
      modifier = Modifier
        .fillMaxWidth()
        .height(6.dp)
        .background(palette.textPrimary.copy(alpha = 0.12f), RoundedCornerShape(3.dp))
    )
    Box(
      modifier = Modifier
        .fillMaxWidth(fraction = pct.coerceAtLeast(0.01f))
        .height(6.dp)
        .background(Brush.horizontalGradient(listOf(palette.accentDeep, palette.secondary)), RoundedCornerShape(3.dp))
    )
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.SpaceBetween,
      verticalAlignment = Alignment.CenterVertically,
    ) {
      repeat(12) { idx ->
        Box(
          modifier = Modifier
            .width(2.dp)
            .height(if (idx % 3 == 0) 14.dp else 8.dp)
            .background(palette.textPrimary.copy(alpha = 0.30f))
        )
      }
    }

    LiquidGlassSurface(
      modifier = Modifier
        .offset { IntOffset((pct * maxOffsetPx).roundToInt(), 0) }
        .size(width = beadW, height = 36.dp)
        .graphicsLayer {
          scaleX = beadScaleX
          scaleY = beadScaleY
        },
      cornerRadius = 18.dp,
      tintColor = palette.dialogBg.copy(alpha = 0.92f),
      blurRadius = 0.dp,
      magnification = if (dragging) 1.28f else 1.15f,
      refraction = if (dragging) 18.dp else 12.dp,
      dispersion = if (dragging) 4.dp else 2.dp,
      borderAlpha = if (dragging) 0.60f else 0.40f,
    ) {
      Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(
          text = displayLabel,
          color = palette.textPrimary,
          fontSize = if (dragging) 12.5.sp else 11.5.sp,
          fontWeight = FontWeight.ExtraBold,
        )
      }
    }
  }
}
