/**
 * Metrolist Project (C) 2026
 * Licensed under GPL-3.0 | See git history for contributors
 */

package com.auramusic.music.ui.component.tiles

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.auramusic.music.constants.AppFont
import com.auramusic.music.ui.theme.LocalAppFont
import com.auramusic.music.ui.theme.LocalNothingTheme
import com.auramusic.music.ui.theme.geistMonoFontFamily
import com.auramusic.music.ui.theme.ndotFontFamily

val BentoTileRadius = 16.dp
val MediaCardRadius = 12.dp
val GridGap = 12.dp

/**
 * Bold geometric section header used across Bento hubs and tile grids.
 */
@Composable
fun BentoSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    trailingBadge: String? = null,
    onActionClick: (() -> Unit)? = null,
    actionLabel: String? = null,
) {
    val useDotFont = LocalNothingTheme.current || LocalAppFont.current == AppFont.NOTHING_HYBRID
    val badgeFontFamily = if (useDotFont) ndotFontFamily else geistMonoFontFamily

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.weight(1f),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Bold,
                    letterSpacing = if (useDotFont) (-0.8).sp else (-0.3).sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!trailingBadge.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                ) {
                    Text(
                        text = trailingBadge,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFamily = badgeFontFamily,
                            fontFeatureSettings = "tnum",
                            fontWeight = FontWeight.Bold,
                            letterSpacing = if (useDotFont) (-0.5).sp else 0.sp,
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                    )
                }
            }
        }
        if (onActionClick != null && !actionLabel.isNullOrBlank()) {
            Surface(
                onClick = onActionClick,
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.defaultMinSize(minHeight = 36.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                    )
                }
            }
        }
    }
}

/**
 * High-contrast 1-tap Bento tile with icon container, title, live item count/subtitle badge,
 * and optional accent tint. Uses crisp 1dp wireframes in Nothing OS mode and clean borderless
 * tonal elevation in Material You / Aura mode.
 */
@Composable
fun BentoHubTile(
    title: String,
    @DrawableRes iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    countBadge: String? = null,
    accentColor: Color? = null,
    testTag: String? = null,
) {
    val isNothing = LocalNothingTheme.current
    val useDotFont = isNothing || LocalAppFont.current == AppFont.NOTHING_HYBRID
    val badgeFontFamily = if (useDotFont) ndotFontFamily else geistMonoFontFamily

    val containerColor = if (isNothing) {
        Color(0xFF141414)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }
    val tileBorder = if (isNothing) {
        BorderStroke(
            1.dp,
            accentColor?.copy(alpha = 0.45f) ?: Color.White.copy(alpha = 0.16f),
        )
    } else {
        null
    }
    val iconTint = accentColor ?: MaterialTheme.colorScheme.onPrimaryContainer
    val iconContainer = if (accentColor != null) {
        accentColor.copy(alpha = 0.15f)
    } else {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.78f)
    }
    val tileShape = RoundedCornerShape(if (isNothing) BentoTileRadius else 20.dp)

    Surface(
        shape = tileShape,
        color = containerColor,
        border = tileBorder,
        modifier = modifier
            .defaultMinSize(minHeight = 96.dp)
            .clip(tileShape)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
            .clickable(onClick = onClick),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(iconContainer),
                ) {
                    Icon(
                        painter = painterResource(iconRes),
                        contentDescription = title,
                        tint = iconTint,
                        modifier = Modifier.size(20.dp),
                    )
                }

                if (!countBadge.isNullOrBlank()) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.8f),
                        border = if (isNothing) {
                            BorderStroke(0.75.dp, Color.White.copy(alpha = 0.2f))
                        } else {
                            null
                        },
                    ) {
                        Text(
                            text = countBadge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = badgeFontFamily,
                                fontFeatureSettings = "tnum",
                                fontWeight = FontWeight.Bold,
                                letterSpacing = if (useDotFont) (-0.5).sp else 0.sp,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = (-0.15).sp,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}
