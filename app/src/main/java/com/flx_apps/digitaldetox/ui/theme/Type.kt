package com.flx_apps.digitaldetox.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.flx_apps.digitaldetox.R

/**
 * Bricolage Grotesque, one variable file with a weight and an optical size axis (SIL Open Font
 * License, see licenses/BricolageGrotesque-OFL.txt). The same letters are drawn wider and calmer
 * for running text and tighter for big numbers, so each use names the size it is drawn for.
 */
@OptIn(ExperimentalTextApi::class)
private fun bricolage(opticalSize: Float) = FontFamily(
    listOf(400, 500, 600, 700, 800).map { weight ->
        Font(
            resId = R.font.bricolage_grotesque,
            weight = FontWeight(weight),
            variationSettings = FontVariation.Settings(
                FontVariation.weight(weight),
                FontVariation.Setting("opsz", opticalSize)
            )
        )
    }
)

private val TextFamily = bricolage(15f)
private val TitleFamily = bricolage(28f)

/** For the big numbers: tight, heavy, drawn for the size they are shown at. */
val NumberFamily = bricolage(84f)

private fun text(size: Int, lineHeight: Int, weight: Int) = TextStyle(
    fontFamily = TextFamily, fontWeight = FontWeight(weight),
    fontSize = size.sp, lineHeight = lineHeight.sp, letterSpacing = 0.sp
)

private fun title(size: Int, lineHeight: Int, tracking: Double) = TextStyle(
    fontFamily = TitleFamily, fontWeight = FontWeight.ExtraBold,
    fontSize = size.sp, lineHeight = lineHeight.sp, letterSpacing = tracking.em
)

val Typography = Typography(
    displayLarge = title(56, 60, -0.045).copy(fontFamily = NumberFamily),
    displayMedium = title(44, 50, -0.045).copy(fontFamily = NumberFamily),
    displaySmall = title(36, 42, -0.04).copy(fontFamily = NumberFamily),
    headlineLarge = title(30, 36, -0.035),
    headlineMedium = title(26, 32, -0.03),
    headlineSmall = title(23, 29, -0.025),
    titleLarge = title(21, 27, -0.02),
    titleMedium = text(17, 23, 700),
    titleSmall = text(15, 20, 700),
    bodyLarge = text(16, 23, 500),
    bodyMedium = text(15, 21, 500),
    bodySmall = text(14, 19, 500),
    labelLarge = text(15, 20, 700),
    labelMedium = text(14, 18, 500),
    labelSmall = text(13, 17, 500),
)

val Typography.labelVerySmall: TextStyle
    @Composable get() = Typography.bodySmall.copy(
        fontSize = 11.sp,
        lineHeight = 14.sp,
        color = MaterialTheme.colorScheme.secondary
    )

/** A number the screen is about, [size] tall. */
fun numberStyle(size: TextUnit) = TextStyle(
    fontFamily = NumberFamily, fontWeight = FontWeight.ExtraBold,
    fontSize = size, lineHeight = size * 0.95f, letterSpacing = (-0.05).em
)

/** What keeps the letters of a [numberStyle] apart: tight digits read well, a tight "Kilitli" does not. */
val WordTracking: TextUnit = (-0.012).em

/** [text] for a [numberStyle]: its digits as tight as the style has them, its words less so. */
fun numberText(text: String): AnnotatedString = buildAnnotatedString {
    append(text)
    Regex("""\p{L}{2,}""").findAll(text).forEach {
        // the space after the last letter is the word's own, so the span ends before it
        addStyle(SpanStyle(letterSpacing = WordTracking), it.range.first, it.range.last)
    }
}

/**
 * [size] as a text size that grows with the user's font size only a little: a number that fills a
 * card is easy to read already, and at twice the size it would no longer fit one.
 */
@Composable
fun cappedSp(size: Float): TextUnit {
    // through dp, as newer Android versions scale large text less than small text
    val density = LocalDensity.current
    return with(density) { (size * fontScale.coerceIn(0.9f, 1.15f)).dp.toSp() }
}
