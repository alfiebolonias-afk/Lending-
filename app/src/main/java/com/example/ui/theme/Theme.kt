package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

@Immutable
data class LedgerSemanticColors(
    val lent: Color,
    val lentContainer: Color,
    val borrowed: Color,
    val borrowedContainer: Color,
    val overdue: Color,
    val overdueContainer: Color,
    val paidOff: Color,
    val paidOffContainer: Color
)

private val LightSemanticColors = LedgerSemanticColors(
    lent = LentEmeraldLight,
    lentContainer = LentEmeraldContainerLight,
    borrowed = BorrowedCopperLight,
    borrowedContainer = BorrowedCopperContainerLight,
    overdue = OverdueCrimsonLight,
    overdueContainer = OverdueCrimsonContainerLight,
    paidOff = PaidBlueLight,
    paidOffContainer = PaidBlueContainerLight
)

private val DarkSemanticColors = LedgerSemanticColors(
    lent = LentEmeraldDark,
    lentContainer = LentEmeraldContainerDark,
    borrowed = BorrowedCopperDark,
    borrowedContainer = BorrowedCopperContainerDark,
    overdue = OverdueCrimsonDark,
    overdueContainer = OverdueCrimsonContainerDark,
    paidOff = PaidBlueDark,
    paidOffContainer = PaidBlueContainerDark
)

val LocalLedgerColors = staticCompositionLocalOf { LightSemanticColors }

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = OnEmerald,
    primaryContainer = EmeraldContainer,
    onPrimaryContainer = OnEmeraldContainer,
    secondary = CopperSecondary,
    onSecondary = OnCopper,
    secondaryContainer = CopperContainer,
    onSecondaryContainer = OnCopperContainer,
    tertiary = SlateTertiary,
    onTertiary = OnSlate,
    tertiaryContainer = SlateContainer,
    onTertiaryContainer = OnSlateContainer,
    background = IvoryBackground,
    onBackground = InkOnSurface,
    surface = PaperSurface,
    onSurface = InkOnSurface,
    surfaceVariant = WarmSurfaceContainer,
    onSurfaceVariant = MutedInk,
    surfaceContainerLowest = PaperSurface,
    surfaceContainerLow = IvoryBackground,
    surfaceContainer = WarmSurfaceContainer,
    surfaceContainerHigh = WarmSurfaceContainerHigh,
    outline = LedgerOutline,
    outlineVariant = LedgerOutlineVariant,
    error = OverdueCrimsonLight,
    onError = Color.White,
    errorContainer = OverdueCrimsonContainerLight,
    onErrorContainer = Color(0xFF410002)
)

private val DarkColorScheme = darkColorScheme(
    primary = MintPrimary,
    onPrimary = OnMint,
    primaryContainer = MintContainer,
    onPrimaryContainer = OnMintContainer,
    secondary = AmberSecondary,
    onSecondary = OnAmber,
    secondaryContainer = AmberContainer,
    onSecondaryContainer = OnAmberContainer,
    tertiary = MistTertiary,
    onTertiary = OnMist,
    tertiaryContainer = MistContainer,
    onTertiaryContainer = OnMistContainer,
    background = ObsidianBackground,
    onBackground = ObsidianOnSurface,
    surface = ObsidianSurface,
    onSurface = ObsidianOnSurface,
    surfaceVariant = ObsidianSurfaceContainer,
    onSurfaceVariant = ObsidianMuted,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = ObsidianSurface,
    surfaceContainer = ObsidianSurfaceContainer,
    surfaceContainerHigh = ObsidianSurfaceContainerHigh,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
    error = OverdueCrimsonDark,
    onError = Color(0xFF690005),
    errorContainer = OverdueCrimsonContainerDark,
    onErrorContainer = Color(0xFFFFDAD6)
)

val LoanLedgerShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun LoanLedgerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalLedgerColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LoanLedgerTypography,
            shapes = LoanLedgerShapes,
            content = content
        )
    }
}
