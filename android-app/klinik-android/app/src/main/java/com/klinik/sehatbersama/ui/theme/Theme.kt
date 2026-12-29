package com.klinik.sehatbersama.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val ClinicalTeal = Color(0xFF0D7366)
val ClinicalTealDark = Color(0xFF084C44)
val ClinicalMint = Color(0xFFE3F4F1)
val ClinicalBg = Color(0xFFF5F7F8)
val ClinicalSurface = Color(0xFFFFFFFF)
val ClinicalBorder = Color(0xFFE2E8F0)
val ClinicalText = Color(0xFF0F172A)
val ClinicalMuted = Color(0xFF64748B)

val StatusSuccessBg = Color(0xFFDCFCE7)
val StatusSuccessFg = Color(0xFF15803D)
val StatusWarningBg = Color(0xFFFEF3C7)
val StatusWarningFg = Color(0xFFB45309)
val StatusDangerBg = Color(0xFFFEE2E2)
val StatusDangerFg = Color(0xFFB91C1C)
val StatusInfoBg = Color(0xFFDBEAFE)
val StatusInfoFg = Color(0xFF1D4ED8)
val StatusNeutralBg = Color(0xFFE2E8F0)
val StatusNeutralFg = Color(0xFF475569)

private val ClinicColorScheme = lightColorScheme(
    primary = ClinicalTeal,
    onPrimary = Color.White,
    primaryContainer = ClinicalMint,
    onPrimaryContainer = ClinicalTealDark,
    secondary = Color(0xFF2563EB),
    onSecondary = Color.White,
    background = ClinicalBg,
    onBackground = ClinicalText,
    surface = ClinicalSurface,
    onSurface = ClinicalText,
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = ClinicalMuted,
    outline = ClinicalBorder,
    inverseSurface = ClinicalTealDark,
    inverseOnSurface = Color.White,
    inversePrimary = ClinicalMint,
    error = StatusDangerFg,
    errorContainer = StatusDangerBg,
    onErrorContainer = StatusDangerFg
)

private val ClinicTypography = Typography(
    headlineSmall = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = ClinicalText),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = ClinicalText),
    titleMedium = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = ClinicalText),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, color = ClinicalText),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, color = ClinicalMuted),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
)

@Composable
fun KlinikTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ClinicColorScheme,
        typography = ClinicTypography,
        content = content
    )
}
