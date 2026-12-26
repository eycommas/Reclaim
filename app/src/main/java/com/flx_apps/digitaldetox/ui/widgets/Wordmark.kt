package com.flx_apps.digitaldetox.ui.widgets

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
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
) = Text(
    text = "reclaim",
    style = TextStyle(
        fontFamily = WordmarkFamily, fontSize = cappedSp(size), lineHeight = cappedSp(size * 1.2f),
        letterSpacing = (-0.015).em
    ),
    color = color, maxLines = 1, softWrap = false, overflow = TextOverflow.Clip, modifier = modifier
)
