package com.forwarder.smswa.ui

import android.provider.Settings
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.forwarder.smswa.R

/**
 * Two accents carry meaning everywhere in the app:
 *  amber = an SMS coming in, teal = a WhatsApp message going out.
 */
@Immutable
data class RelayColors(
    val sms: Color,
    /** Amber dark enough for text on the page background (4.5:1). */
    val smsInk: Color,
    val smsSoft: Color,
    val wa: Color,
    val waSoft: Color,
    val ink: Color,
    val muted: Color,
    val line: Color,
    val warn: Color,
    val warnSoft: Color,
)

private val LightRelay = RelayColors(
    sms = Color(0xFFE8962E),
    smsInk = Color(0xFF9A5A0C),
    smsSoft = Color(0xFFFBEBD5),
    wa = Color(0xFF0E7C66),
    waSoft = Color(0xFFD6EEE8),
    ink = Color(0xFF14213D),
    muted = Color(0xFF5E6B7A),
    line = Color(0xFFD9DEE5),
    warn = Color(0xFFB5452F),
    warnSoft = Color(0xFFF8E3DD),
)

private val DarkRelay = RelayColors(
    sms = Color(0xFFF2B252),
    smsInk = Color(0xFFF2B252),
    smsSoft = Color(0xFF3A2C17),
    wa = Color(0xFF3CC3A1),
    waSoft = Color(0xFF123A32),
    ink = Color(0xFFE8EDF5),
    muted = Color(0xFF93A0B4),
    line = Color(0xFF26324A),
    warn = Color(0xFFF08D74),
    warnSoft = Color(0xFF3D211B),
)

val LocalRelayColors = compositionLocalOf { LightRelay }
val LocalReduceMotion = compositionLocalOf { false }

@OptIn(ExperimentalTextApi::class)
private fun bricolage(weight: Int, opsz: Float) = Font(
    R.font.bricolage,
    weight = FontWeight(weight),
    variationSettings = FontVariation.Settings(
        FontVariation.weight(weight),
        FontVariation.Setting("opsz", opsz),
    ),
)

private val Display = FontFamily(bricolage(700, 48f))
private val Heading = FontFamily(bricolage(600, 24f))

private val RelayType = Typography(
    displaySmall = TextStyle(
        fontFamily = Display, fontSize = 36.sp, lineHeight = 40.sp, letterSpacing = (-0.02).em
    ),
    headlineMedium = TextStyle(
        fontFamily = Display, fontSize = 28.sp, lineHeight = 33.sp, letterSpacing = (-0.015).em
    ),
    titleLarge = TextStyle(fontFamily = Heading, fontSize = 20.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp
    ),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(
        fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp,
        fontFeatureSettings = "tnum",
    ),
)

/**
 * Urdu and Arabic are joined scripts: tracking breaks the joins and makes Android measure the
 * line too wide, and their tall letterforms need more line height than the Latin display face.
 */
private val JoinedScriptType = RelayType.copy(
    displaySmall = RelayType.displaySmall.copy(letterSpacing = 0.em, lineHeight = 56.sp),
    headlineMedium = RelayType.headlineMedium.copy(letterSpacing = 0.em, lineHeight = 44.sp),
)

@Composable
fun RelayTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val r = if (dark) DarkRelay else LightRelay
    val scheme = if (dark) {
        darkColorScheme(
            primary = r.wa, onPrimary = Color(0xFF04201A),
            primaryContainer = r.waSoft, onPrimaryContainer = r.wa,
            secondary = r.sms, onSecondary = Color(0xFF2A1A05),
            secondaryContainer = r.waSoft, onSecondaryContainer = r.wa,
            tertiary = r.sms, surfaceTint = Color.Transparent,
            background = Color(0xFF0D1422), onBackground = r.ink,
            surface = Color(0xFF0D1422), onSurface = r.ink,
            surfaceContainerLow = Color(0xFF121B2C),
            surfaceContainer = Color(0xFF162033),
            surfaceContainerHigh = Color(0xFF1C2740),
            onSurfaceVariant = r.muted, outline = r.line, outlineVariant = r.line,
            error = r.warn,
        )
    } else {
        lightColorScheme(
            primary = r.wa, onPrimary = Color.White,
            primaryContainer = r.waSoft, onPrimaryContainer = Color(0xFF07473A),
            secondary = r.sms, onSecondary = Color.White,
            secondaryContainer = r.waSoft, onSecondaryContainer = Color(0xFF07473A),
            tertiary = r.sms, surfaceTint = Color.Transparent,
            background = Color(0xFFF2F4F6), onBackground = r.ink,
            surface = Color(0xFFF2F4F6), onSurface = r.ink,
            surfaceContainerLow = Color(0xFFF8F9FB),
            surfaceContainer = Color.White,
            surfaceContainerHigh = Color(0xFFE8EBEF),
            onSurfaceVariant = r.muted, outline = r.line, outlineVariant = r.line,
            error = r.warn,
        )
    }
    val context = LocalContext.current
    // Respect "Remove animations" / animator scale 0 in system settings.
    val reduceMotion = remember {
        Settings.Global.getFloat(
            context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f
        ) == 0f
    }
    androidx.compose.runtime.CompositionLocalProvider(
        LocalRelayColors provides r,
        LocalReduceMotion provides reduceMotion,
    ) {
        val language = androidx.compose.ui.platform.LocalConfiguration.current.locales[0].language
        val type = if (language in setOf("ur", "ar", "fa")) JoinedScriptType else RelayType
        MaterialTheme(colorScheme = scheme, typography = type) {
            // Surface sets the default text/icon colour (onBackground) for everything below.
            androidx.compose.material3.Surface(color = scheme.background, content = content)
        }
    }
}

object Relay {
    val colors: RelayColors
        @Composable get() = LocalRelayColors.current
}
