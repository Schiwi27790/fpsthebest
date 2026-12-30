package com.fpsthebest.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fpsthebest.app.ui.theme.Accent
import com.fpsthebest.app.ui.theme.Bg
import com.fpsthebest.app.ui.theme.Danger
import com.fpsthebest.app.ui.theme.Gray
import com.fpsthebest.app.ui.theme.GrayDark
import com.fpsthebest.app.ui.theme.SurfaceBorder
import com.fpsthebest.app.ui.theme.SurfaceDark
import com.fpsthebest.app.ui.theme.SurfaceHigh
import com.fpsthebest.app.ui.theme.White
import com.fpsthebest.app.ui.theme.Warning

@Composable
fun GameZCard(
    modifier: Modifier = Modifier,
    contentPadding: Int = 16,
    borderColor: Color = SurfaceBorder,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = SurfaceDark,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(
            modifier = Modifier.padding(contentPadding.dp),
            content = content
        )
    }
}

@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier, color: Color = Accent) {
    Text(
        text = text.uppercase(),
        style = MaterialTheme.typography.labelMedium,
        color = color,
        modifier = modifier
    )
}

@Composable
fun ScreenHeader(title: String, subtitle: String = "") {
    Column(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineMedium,
            color = White,
            fontWeight = FontWeight.Black
        )
        if (subtitle.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = Gray)
        }
    }
}

@Composable
fun StatTile(
    label: String,
    value: String,
    accent: Color = White,
    caption: String? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(SurfaceHigh)
            .border(1.dp, SurfaceBorder, RoundedCornerShape(12.dp))
            .padding(horizontal = 12.dp, vertical = 10.dp)
    ) {
        Text(text = label.uppercase(), style = MaterialTheme.typography.labelSmall, color = Gray)
        Spacer(Modifier.height(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            color = accent,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        if (caption != null) {
            Text(text = caption, style = MaterialTheme.typography.bodySmall, color = Gray)
        }
    }
}

@Composable
fun MetricBar(
    fraction: Float,
    modifier: Modifier = Modifier,
    accent: Color = Accent,
    trackColor: Color = SurfaceHigh
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(99.dp))
            .background(trackColor)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth(fraction.coerceIn(0f, 1f))
                .height(6.dp)
                .clip(RoundedCornerShape(99.dp))
                .background(accent)
        )
    }
}

@Composable
fun GameZButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    filled: Boolean = true,
    accent: Color = Accent
) {
    if (filled) {
        Button(
            onClick = onClick,
            enabled = enabled,
            modifier = modifier
                .height(48.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (enabled) accent else SurfaceBorder,
                contentColor = if (enabled) Bg else GrayDark,
                disabledContainerColor = SurfaceBorder,
                disabledContentColor = GrayDark
            )
        ) {
            Text(text = text, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
        }
    } else {
        Surface(
            modifier = modifier
                .height(48.dp)
                .fillMaxWidth(),
            shape = RoundedCornerShape(12.dp),
            color = Color.Transparent,
            border = BorderStroke(1.dp, if (enabled) accent else SurfaceBorder),
            onClick = onClick,
            enabled = enabled
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = text,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = if (enabled) accent else GrayDark,
                    modifier = Modifier.padding(horizontal = 14.dp)
                )
            }
        }
    }
}

@Composable
fun StatusDot(ok: Boolean, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(if (ok) Accent else Warning)
    )
}

@Composable
fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier
            .weight(1f)
            .graphicsLayer { alpha = if (enabled) 1f else 0.5f }
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium, color = White)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = Gray)
        }
        Spacer(Modifier.width(12.dp))
        Switch(
            checked = checked,
            onCheckedChange = if (enabled) onCheckedChange else null,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Bg,
                checkedTrackColor = Accent,
                uncheckedThumbColor = Gray,
                uncheckedTrackColor = SurfaceHigh,
                uncheckedBorderColor = SurfaceBorder,
                disabledCheckedThumbColor = GrayDark,
                disabledCheckedTrackColor = SurfaceBorder,
                disabledUncheckedThumbColor = GrayDark,
                disabledUncheckedTrackColor = SurfaceBorder
            )
        )
    }
}

@Composable
fun InfoRow(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    valueColor: Color = White
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = Gray)
        Spacer(Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = valueColor,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SegmentChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) Accent else SurfaceHigh)
            .border(1.dp, if (selected) Accent else SurfaceBorder, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold,
            color = if (selected) Bg else Gray
        )
    }
}

@Composable
fun SliderRow(
    label: String,
    subtitle: String,
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    min: Float = 0f,
    max: Float = 100f,
    step: Float = 1f
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = label, style = MaterialTheme.typography.titleMedium, color = White)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = Gray)
            }
            Text(
                text = "${value.toInt()}%",
                style = MaterialTheme.typography.labelMedium,
                color = Accent
            )
        }
        androidx.compose.material3.Slider(
            modifier = Modifier
                .fillMaxWidth()
                .graphicsLayer { alpha = if (enabled) 1f else 0.4f }
                .padding(vertical = 4.dp),
            value = value,
            onValueChange = if (enabled) onValueChange else { _ -> },
            valueRange = min..max,
            steps = ((max - min) / step).toInt()
        )
    }
}

fun pingColor(ms: Int?): Color = when {
    ms == null -> Danger
    ms < 60 -> Accent
    ms < 140 -> Color(0xFF38E1FF)
    else -> Warning
}