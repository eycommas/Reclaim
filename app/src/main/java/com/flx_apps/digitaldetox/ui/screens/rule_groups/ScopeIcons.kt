package com.flx_apps.digitaldetox.ui.screens.rule_groups

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.flx_apps.digitaldetox.R
import com.flx_apps.digitaldetox.ui.widgets.AppIcon
import com.flx_apps.digitaldetox.websites.Websites

/** How many app icons a card shows before the rest become "+3". */
private const val CARD_APP_ICONS = 4

/**
 * The first few of a group's apps as icons, then a chip for the websites and one for the rest. A
 * group of all apps but a few shows what it leaves out, marked as such. Used on the group's own
 * edit sheet; the cards say it in words.
 */
@Composable
internal fun ScopeIcons(apps: List<String>, websites: List<String>, allApps: Boolean) {
    val context = LocalContext.current
    val shownApps = apps.take(CARD_APP_ICONS)
    val more = apps.size - shownApps.size
    if (apps.isEmpty() && websites.isEmpty()) {
        Text(
            text = stringResource(
                id = if (allApps) R.string.ruleGroups_scope_allApps else R.string.ruleGroups_scope_nothingYet
            ),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        return
    }
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (allApps) {
            SmallChip(text = stringResource(id = R.string.ruleGroups_card_allExcept), icon = Icons.Outlined.Apps)
        }
        shownApps.forEach { packageName ->
            AppIcon(
                packageName = packageName,
                size = 30.dp,
                modifier = Modifier.clip(RoundedCornerShape(9.dp))
            )
        }
        if (websites.isNotEmpty()) {
            SmallChip(
                text = if (websites.size == 1) {
                    Websites.displayName(context, websites.first())
                } else {
                    websites.size.toString()
                },
                icon = Icons.Default.Language
            )
        }
        if (more > 0) SmallChip(text = "+$more")
    }
}

@Composable
private fun SmallChip(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector? = null) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.height(30.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxHeight()
                .padding(horizontal = 9.dp)
        ) {
            icon?.let {
                Icon(imageVector = it, contentDescription = null, modifier = Modifier.size(13.dp))
                Spacer(modifier = Modifier.width(5.dp))
            }
            Text(text = text, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}
