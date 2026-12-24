package com.brailleokuyucu.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.brailleokuyucu.app.R

// Az gören kullanıcılar için koyu zemin: tüm metinler zeminiyle en az 7:1 karşıtlıkta.
// Sarı yalnızca ana işlem, seçili ayar ve okunan kelime içindir.
val Ink = Color(0xFF0C2B30)
val InkRaised = Color(0xFF14393F)
val Line = Color(0xFF7FA3A6)
val Paper = Color(0xFFF4F8F6)
val PaperDim = Color(0xFFBDD2D1)
val Signal = Color(0xFFFFCB47)
val Alert = Color(0xFFFFC0B0)

@OptIn(ExperimentalTextApi::class)
private fun atkinson(weight: FontWeight) = Font(
    R.font.atkinson_next,
    weight = weight,
    variationSettings = FontVariation.Settings(FontVariation.weight(weight.weight)),
)

/** Braille Institute'un az görenler için tasarladığı yazı tipi (OFL lisanslı). */
private val Atkinson = FontFamily(
    atkinson(FontWeight.Normal), atkinson(FontWeight.SemiBold), atkinson(FontWeight.Bold),
)

private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) =
    TextStyle(fontFamily = Atkinson, fontSize = size.sp, lineHeight = line.sp, fontWeight = weight)

private val AppTypography = Typography(
    headlineMedium = style(28, 34, FontWeight.Bold),
    titleLarge = style(24, 30, FontWeight.Bold),
    titleMedium = style(20, 26, FontWeight.SemiBold),
    bodyLarge = style(18, 26),
    bodyMedium = style(16, 23),
    bodySmall = style(14, 20),
    labelLarge = style(18, 24, FontWeight.SemiBold),
)

/** Okunan metnin kendisi: ekrandaki en büyük yazı. */
val ReadingStyle = style(32, 46)

@Composable
fun AppTheme(content: @Composable () -> Unit) = MaterialTheme(
    colorScheme = darkColorScheme(
        primary = Signal,
        onPrimary = Ink,
        background = Ink,
        onBackground = Paper,
        surface = Ink,
        onSurface = Paper,
        surfaceVariant = InkRaised,
        onSurfaceVariant = PaperDim,
        outline = Line,
        outlineVariant = Line.copy(alpha = 0.4f),
        error = Alert,
    ),
    typography = AppTypography,
    content = content,
)
