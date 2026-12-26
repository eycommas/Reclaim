package com.flx_apps.digitaldetox.ui.widgets

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.ui.theme.cappedSp

/**
 * Gloock, for the name alone: the file holds the letters of "Reclaim" and no others (SIL Open Font
 * License, see licenses/Gloock-OFL.txt).
 */
private val WordmarkFamily = FontFamily(Font(R.font.gloock_wordmark))

/** The app's name as its own sign. Not translated, and in no other text style. */
@Composable
fun Wordmark(
    size: Float,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
) = Wordmark(cappedSp(size), modifier, color)

/** The name as wide as [width], whatever the user's text size: here it is a picture, not text. */
@Composable
fun WordmarkAcross(
    width: Dp,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
) = Wordmark(with(LocalDensity.current) { (width / WORDMARK_WIDTH).toSp() }, modifier, color)

/** How many times its text size the name is wide, with a little to spare. */
private const val WORDMARK_WIDTH = 3.5f

@Composable
private fun Wordmark(size: TextUnit, modifier: Modifier, color: Color) = Text(
    text = "reclaim",
    style = TextStyle(
        fontFamily = WordmarkFamily, fontSize = size, lineHeight = size * 1.2f, letterSpacing = (-0.015).em
    ),
    color = color, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, modifier = modifier
)
