package com.sxsbsxs.biliandyt.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.sxsbsxs.biliandyt.ui.theme.EditorialEyebrowStyle
import com.sxsbsxs.biliandyt.ui.theme.Ink
import com.sxsbsxs.biliandyt.ui.theme.InkBlue
import com.sxsbsxs.biliandyt.ui.theme.InkBlueDeep
import com.sxsbsxs.biliandyt.ui.theme.InkLine
import com.sxsbsxs.biliandyt.ui.theme.InkMuted
import com.sxsbsxs.biliandyt.ui.theme.InkRaised
import com.sxsbsxs.biliandyt.ui.theme.InkText

@Composable
fun StudioEyebrow(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.primary,
    lineColor: Color = color.copy(alpha = 0.6f)
) {
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.width(16.dp).height(1.5.dp).background(lineColor))
        Text(text, style = EditorialEyebrowStyle, color = color)
    }
}

@Composable
fun InkPanel(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(30.dp),
    content: @Composable BoxScope.() -> Unit
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(
                Brush.linearGradient(
                    listOf(Color(0xFF1B2432), Ink, Ink)
                )
            )
            .border(1.dp, InkLine.copy(alpha = 0.9f), shape)
    ) {
        // Soft blue pin-light in the upper-right corner: a quiet bit of polish.
        Box(
            Modifier.matchParentSize().background(
                Brush.radialGradient(
                    colors = listOf(InkBlueDeep.copy(alpha = 0.24f), Color.Transparent),
                    radius = 560f
                )
            )
        )
        content()
    }
}

@Composable
fun EditorialPageHeader(
    eyebrow: String,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: (@Composable () -> Unit)? = null
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            StudioEyebrow(eyebrow)
            Text(title, style = MaterialTheme.typography.headlineLarge)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        if (trailing != null) {
            Spacer(Modifier.width(12.dp))
            trailing()
        }
    }
}

@Composable
fun InkActionButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    loading: Boolean = false,
    icon: ImageVector? = null
) {
    Surface(
        onClick = onClick,
        enabled = enabled && !loading,
        modifier = modifier.height(56.dp),
        shape = RoundedCornerShape(18.dp),
        color = if (enabled) InkText else InkText.copy(alpha = 0.32f),
        contentColor = Ink
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(17.dp), strokeWidth = 2.dp, color = Ink)
            } else if (icon != null) {
                Icon(icon, contentDescription = null, modifier = Modifier.size(19.dp), tint = Ink)
            }
            Text(
                if (loading) "处理中…" else text,
                modifier = Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
            Box(
                Modifier.size(38.dp).clip(CircleShape).background(Ink.copy(alpha = 0.08f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    Icons.AutoMirrored.Outlined.ArrowForward,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = if (enabled) Ink else Ink.copy(alpha = 0.45f)
                )
            }
        }
    }
}

@Composable
fun InkQuietButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    icon: ImageVector? = null
) {
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(48.dp),
        shape = RoundedCornerShape(15.dp),
        color = InkRaised.copy(alpha = 0.7f),
        contentColor = InkText,
        border = BorderStroke(1.dp, InkLine)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            // Icon and label sit close together, centered inside the quiet control.
            if (icon != null) Spacer(Modifier.width(0.dp))
            if (icon != null) {
                Icon(icon, null, modifier = Modifier.size(17.dp), tint = InkBlue)
                Spacer(Modifier.width(7.dp))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, color = InkText)
        }
    }
}

@Composable
fun EditorialSectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    actionText: String? = null,
    onAction: (() -> Unit)? = null
) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            if (eyebrow != null) StudioEyebrow(eyebrow, color = MaterialTheme.colorScheme.onSurfaceVariant, lineColor = MaterialTheme.colorScheme.outline)
            Text(title, style = MaterialTheme.typography.titleLarge)
        }
        if (actionText != null && onAction != null) {
            Surface(
                onClick = onAction,
                shape = RoundedCornerShape(999.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Text(
                    actionText,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    style = MaterialTheme.typography.labelMedium
                )
            }
        }
    }
}

@Composable
fun IconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    container: Color = MaterialTheme.colorScheme.surfaceVariant,
    tint: Color = MaterialTheme.colorScheme.primary,
    size: Dp = 44.dp,
    iconSize: Dp = 21.dp,
    shape: RoundedCornerShape = RoundedCornerShape(14.dp)
) {
    Box(
        modifier.size(size).clip(shape).background(container),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(iconSize))
    }
}

@Composable
fun MetricNumber(value: String, label: String, modifier: Modifier = Modifier, color: Color = InkText) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            value,
            style = MaterialTheme.typography.headlineMedium,
            color = color
        )
        Text(
            label,
            style = EditorialEyebrowStyle,
            color = if (color == InkText) InkMuted else MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
