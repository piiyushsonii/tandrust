package com.tandrust.app.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.graphics.Color
import com.tandrust.app.core.AppThemeId
import com.tandrust.app.core.VolumeUnit
import com.tandrust.app.core.WeightUnit
import kotlin.math.roundToInt

@Immutable
data class TandrustPalette(
  val id: AppThemeId,
  val isLight: Boolean,
  val background: Color,
  val dialogBg: Color,
  val surfaceTint: Color,
  val dockTint: Color,
  val lensTint: Color,
  val textPrimary: Color,
  val textSecondary: Color,
  val accent: Color,
  val accentDeep: Color,
  val secondary: Color,
  val secondaryDeep: Color,
  val warm: Color,
  val danger: Color,
  val borderLight: Color,
  val orb1: Color,
  val orb2: Color,
  val orb3: Color,
  val orb4: Color,
)

fun paletteFor(id: AppThemeId): TandrustPalette = when (id) {
  AppThemeId.OBSIDIAN -> TandrustPalette(
    id = id,
    isLight = false,
    background = Color(0xFF060911),
    dialogBg = Color(0xFF0C1424),
    surfaceTint = Color(0x2E0B1322),
    dockTint = Color(0x660A1120),
    lensTint = Color(0x2AFFFFFF),
    textPrimary = Color.White,
    textSecondary = Color(0xB3FFFFFF),
    accent = Color(0xFF34D399),
    accentDeep = Color(0xFF10B981),
    secondary = Color(0xFF38BDF8),
    secondaryDeep = Color(0xFF0EA5E9),
    warm = Color(0xFFFBBF24),
    danger = Color(0xFFFB7185),
    borderLight = Color.White,
    orb1 = Color(0xFF10B981),
    orb2 = Color(0xFF0EA5E9),
    orb3 = Color(0xFFF59E0B),
    orb4 = Color(0xFFF43F5E),
  )

  AppThemeId.MIDNIGHT -> TandrustPalette(
    id = id,
    isLight = false,
    background = Color(0xFF050816),
    dialogBg = Color(0xFF0C1229),
    surfaceTint = Color(0x300B1128),
    dockTint = Color(0x680A1026),
    lensTint = Color(0x2CFFFFFF),
    textPrimary = Color.White,
    textSecondary = Color(0xB3E2E8F0),
    accent = Color(0xFF38BDF8),
    accentDeep = Color(0xFF0284C7),
    secondary = Color(0xFFA78BFA),
    secondaryDeep = Color(0xFF7C3AED),
    warm = Color(0xFFFBBF24),
    danger = Color(0xFFF472B6),
    borderLight = Color(0xFFE0F2FE),
    orb1 = Color(0xFF2563EB),
    orb2 = Color(0xFF7C3AED),
    orb3 = Color(0xFF06B6D4),
    orb4 = Color(0xFFEC4899),
  )

  AppThemeId.EMBER -> TandrustPalette(
    id = id,
    isLight = false,
    background = Color(0xFF120809),
    dialogBg = Color(0xFF1E1012),
    surfaceTint = Color(0x321D0E10),
    dockTint = Color(0x6A1B0C0E),
    lensTint = Color(0x2AFFFFFF),
    textPrimary = Color.White,
    textSecondary = Color(0xB8FDE6D8),
    accent = Color(0xFFFB923C),
    accentDeep = Color(0xFFEA580C),
    secondary = Color(0xFFFBBF24),
    secondaryDeep = Color(0xFFD97706),
    warm = Color(0xFFFDE047),
    danger = Color(0xFFFB7185),
    borderLight = Color(0xFFFFEDD5),
    orb1 = Color(0xFFEA580C),
    orb2 = Color(0xFFE11D48),
    orb3 = Color(0xFFF59E0B),
    orb4 = Color(0xFF9333EA),
  )

  AppThemeId.FOREST -> TandrustPalette(
    id = id,
    isLight = false,
    background = Color(0xFF050F0B),
    dialogBg = Color(0xFF0B1C16),
    surfaceTint = Color(0x300A1B14),
    dockTint = Color(0x68081711),
    lensTint = Color(0x2AFFFFFF),
    textPrimary = Color.White,
    textSecondary = Color(0xB8D1FAE5),
    accent = Color(0xFF4ADE80),
    accentDeep = Color(0xFF16A34A),
    secondary = Color(0xFF2DD4BF),
    secondaryDeep = Color(0xFF0D9488),
    warm = Color(0xFFFACC15),
    danger = Color(0xFFFB7185),
    borderLight = Color(0xFFD1FAE5),
    orb1 = Color(0xFF16A34A),
    orb2 = Color(0xFF0D9488),
    orb3 = Color(0xFF84CC16),
    orb4 = Color(0xFFEAB308),
  )

  AppThemeId.DAYLIGHT -> TandrustPalette(
    id = id,
    isLight = true,
    background = Color(0xFFEEF4FB),
    dialogBg = Color(0xFFF8FAFC),
    surfaceTint = Color(0xAAFFFFFF),
    dockTint = Color(0xCCFFFFFF),
    lensTint = Color(0x2A059669),
    textPrimary = Color(0xFF0F172A),
    textSecondary = Color(0xFF475569),
    accent = Color(0xFF059669),
    accentDeep = Color(0xFF047857),
    secondary = Color(0xFF0284C7),
    secondaryDeep = Color(0xFF0369A1),
    warm = Color(0xFFD97706),
    danger = Color(0xFFE11D48),
    borderLight = Color.White,
    orb1 = Color(0xFF6EE7B7),
    orb2 = Color(0xFF7DD3FC),
    orb3 = Color(0xFFFDE68A),
    orb4 = Color(0xFFFDA4AF),
  )
}

val LocalTandrustPalette = compositionLocalOf { paletteFor(AppThemeId.OBSIDIAN) }

fun formatWeight(kg: Double, unit: WeightUnit): String = when (unit) {
  WeightUnit.KG -> "${String.format("%.1f", kg)} kg"
  WeightUnit.LBS -> "${String.format("%.1f", kg * 2.20462)} lbs"
}

fun formatVolume(ml: Int, unit: VolumeUnit): String = when (unit) {
  VolumeUnit.ML -> "${String.format("%.2f", ml / 1000.0)} L"
  VolumeUnit.OZ -> "${(ml / 29.5735).roundToInt()} oz"
}
