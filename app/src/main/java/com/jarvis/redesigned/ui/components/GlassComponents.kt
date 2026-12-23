package com.jarvis.redesigned.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.jarvis.redesigned.core.theme.ColorMath
import com.jarvis.redesigned.ui.theme.LocalJarvisColors

@Composable
fun JarvisBackground(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit
) {
    val colors = LocalJarvisColors.current
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(colors.bgTop, colors.bgBottom)
                )
            )
    ) {
        // Ultra-subtle ambient accent glow anchored near top center
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        colors.accent.copy(alpha = if (colors.isLight) 0.07f else 0.08f),
                        Color.Transparent
                    ),
                    center = Offset(size.width * 0.5f, size.height * 0.14f),
                    radius = size.width * 0.85f
                ),
                radius = size.width * 0.85f,
                center = Offset(size.width * 0.5f, size.height * 0.14f)
            )
        }
        content()
    }
}

/**
 * Enhanced dynamic JARVIS Brand Emblem matching the adaptive launcher icon.
 * Automatically adopts the user's chosen or custom accent color.
 */
@Composable
fun JarvisLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 32.dp,
    tint: Color? = null
) {
    val colors = LocalJarvisColors.current
    val primary = tint ?: colors.accent
    val secondary = colors.accentSecondary

    Canvas(modifier = modifier.size(size)) {
        val w = this.size.width
        val h = this.size.height
        val cx = w / 2f
        val cy = h / 2f
        val r = minOf(w, h) * 0.44f
        val cut = r * 0.42f

        // Outer architectural octagon
        val oct = Path().apply {
            moveTo(cx - cut, cy - r)
            lineTo(cx + cut, cy - r)
            lineTo(cx + r, cy - cut)
            lineTo(cx + r, cy + cut)
            lineTo(cx + cut, cy + r)
            lineTo(cx - cut, cy + r)
            lineTo(cx - r, cy + cut)
            lineTo(cx - r, cy - cut)
            close()
        }
        drawPath(
            path = oct,
            color = primary.copy(alpha = 0.88f),
            style = Stroke(width = (w * 0.065f).coerceAtLeast(1.4f), join = StrokeJoin.Round)
        )

        // Inner circular halo
        drawCircle(
            color = secondary.copy(alpha = 0.45f),
            radius = r * 0.62f,
            center = Offset(cx, cy),
            style = Stroke(width = (w * 0.04f).coerceAtLeast(1f))
        )

        // Central faceted diamond core
        val d = r * 0.44f
        val diamond = Path().apply {
            moveTo(cx, cy - d)
            lineTo(cx + d * 0.82f, cy)
            lineTo(cx, cy + d)
            lineTo(cx - d * 0.82f, cy)
            close()
        }
        drawPath(path = diamond, color = primary)

        val upperFacet = Path().apply {
            moveTo(cx, cy - d)
            lineTo(cx + d * 0.82f, cy)
            lineTo(cx, cy)
            close()
        }
        drawPath(path = upperFacet, color = Color.White.copy(alpha = 0.42f))
    }
}

/**
 * Architectural Frosted Glass Panel with crisp top-edge specular border.
 */
@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 20.dp,
    borderColor: Color? = null,
    padding: PaddingValues = PaddingValues(16.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalJarvisColors.current
    val shape = RoundedCornerShape(cornerRadius)
    val cardBrush = Brush.verticalGradient(
        colors = listOf(
            colors.glassSurfaceStrong,
            colors.surfaceElevated.copy(alpha = if (colors.isLight) 0.94f else 0.78f)
        )
    )
    val borderBrush = if (borderColor != null) {
        Brush.verticalGradient(listOf(borderColor, borderColor.copy(alpha = 0.45f)))
    } else {
        Brush.verticalGradient(listOf(colors.glassHighlight, colors.glassBorder))
    }

    val baseModifier = modifier
        .clip(shape)
        .background(cardBrush)
        .border(1.dp, borderBrush, shape)
        .let { if (onClick != null) it.clickable(onClick = onClick) else it }
        .padding(padding)

    Column(modifier = baseModifier, content = content)
}

/**
 * Organized Segmented Category Bar for cleanly allocating screen sections.
 */
@Composable
fun JarvisSegmentedBar(
    tabs: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalJarvisColors.current
    val outerShape = RoundedCornerShape(16.dp)
    val pillShape = RoundedCornerShape(12.dp)

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(outerShape)
            .background(colors.glassSurfaceStrong)
            .border(1.dp, colors.glassBorder, outerShape)
            .padding(4.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        tabs.forEachIndexed { idx, label ->
            val active = idx == selectedIndex
            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(pillShape)
                    .background(if (active) colors.accent else Color.Transparent)
                    .clickable { onSelect(idx) }
                    .padding(vertical = 9.dp, horizontal = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = if (active) colors.onAccent else colors.textSecondary,
                    fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Uniform Tactile Bento Tile for organized grid layouts.
 */
@Composable
fun BentoTile(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    val colors = LocalJarvisColors.current
    val shape = RoundedCornerShape(18.dp)
    val bg = if (highlight) colors.accent.copy(alpha = 0.14f) else colors.glassSurfaceStrong
    val border = if (highlight) colors.accent.copy(alpha = 0.55f) else colors.glassBorder

    Column(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, border, shape)
            .clickable(onClick = onClick)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(if (highlight) colors.accent.copy(alpha = 0.22f) else colors.glassSurface),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (highlight) colors.accent else colors.textPrimary,
                modifier = Modifier.size(18.dp)
            )
        }
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle != null) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

/**
 * Compact Square Hardware Control Tile for 4-column quick actions.
 */
@Composable
fun CompactTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    val colors = LocalJarvisColors.current
    val shape = RoundedCornerShape(16.dp)
    Column(
        modifier = modifier
            .clip(shape)
            .background(if (highlight) colors.accent.copy(alpha = 0.16f) else colors.glassSurfaceStrong)
            .border(1.dp, if (highlight) colors.accent.copy(alpha = 0.55f) else colors.glassBorder, shape)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (highlight) colors.accent else colors.textPrimary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = if (highlight) colors.accent else colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun GlassActionPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlight: Boolean = false
) {
    val colors = LocalJarvisColors.current
    val shape = RoundedCornerShape(14.dp)
    val borderCol = if (highlight) colors.accent.copy(alpha = 0.65f) else colors.glassBorder
    val bg = if (highlight) colors.accent.copy(alpha = 0.16f) else colors.glassSurfaceStrong

    Row(
        modifier = modifier
            .clip(shape)
            .background(bg)
            .border(1.dp, borderCol, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (highlight) colors.accent else colors.textSecondary,
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textPrimary,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    dotColor: Color,
    modifier: Modifier = Modifier
) {
    val colors = LocalJarvisColors.current
    val shape = RoundedCornerShape(50)
    Row(
        modifier = modifier
            .clip(shape)
            .background(colors.glassSurfaceStrong)
            .border(1.dp, colors.glassBorder, shape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(dotColor)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textPrimary,
            maxLines = 1
        )
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    modifier: Modifier = Modifier
) {
    val colors = LocalJarvisColors.current
    Column(modifier = modifier) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = colors.accent,
            fontWeight = FontWeight.Bold
        )
        if (subtitle != null) {
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary
            )
        }
    }
}

/**
 * Interactive Custom Color Studio (Hue + Saturation + Lightness + Hex Input + Swatches).
 */
@Composable
fun CustomColorStudio(
    currentHex: String,
    onApplyHex: (String) -> Unit
) {
    val colors = LocalJarvisColors.current
    val initialArgb = remember(currentHex) { ColorMath.parseHexToArgb(currentHex) }
    val initialHsl = remember(currentHex) { ColorMath.argbToHsl(initialArgb) }

    var hue by remember(currentHex) { mutableFloatStateOf(initialHsl.hue) }
    var sat by remember(currentHex) { mutableFloatStateOf(initialHsl.saturation.coerceIn(0.15f, 0.95f)) }
    var light by remember(currentHex) { mutableFloatStateOf(initialHsl.lightness.coerceIn(0.32f, 0.78f)) }
    var hexInput by remember(currentHex) { mutableStateOf(ColorMath.normalizeHex(currentHex)) }

    val previewArgb = ColorMath.hslToArgb(hue, sat, light)
    val previewColor = Color(previewArgb.toInt())
    val previewHex = ColorMath.argbToHex(previewArgb)

    val quickSwatches = listOf(
        "#E5A93B", // Stark Amber
        "#E06C75", // Crimson Ember
        "#E08E55", // Terracotta Copper
        "#3CC18A", // Emerald Jade
        "#84CC6C", // Olive Mint
        "#B686F0", // Royal Orchid
        "#E281B6", // Rose Quartz
        "#D4D4D8"  // Titanium Silver
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Live Preview Banner
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(previewColor.copy(alpha = 0.16f))
                .border(1.dp, previewColor.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(previewColor)
                        .border(2.dp, Color.White.copy(alpha = 0.35f), CircleShape)
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text("Custom Accent Preview", style = MaterialTheme.typography.titleMedium, color = colors.textPrimary)
                    Text(previewHex, style = MaterialTheme.typography.labelMedium, color = previewColor)
                }
            }
            Button(
                onClick = { onApplyHex(previewHex) },
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Apply")
            }
        }

        // Quick Non-Blue Luxury Swatches
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(quickSwatches) { swHex ->
                val swArgb = ColorMath.parseHexToArgb(swHex)
                val swColor = Color(swArgb.toInt())
                val selected = swHex.equals(previewHex, ignoreCase = true)
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(swColor)
                        .border(
                            width = if (selected) 2.5.dp else 1.dp,
                            color = if (selected) colors.textPrimary else colors.glassBorder,
                            shape = CircleShape
                        )
                        .clickable {
                            val h = ColorMath.argbToHsl(swArgb)
                            hue = h.hue
                            sat = h.saturation
                            light = h.lightness
                            hexInput = swHex
                            onApplyHex(swHex)
                        }
                )
            }
        }

        // Rainbow Hue Spectrum Track + Slider
        Column {
            Text("Hue (${hue.toInt()}°)", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Spacer(modifier = Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(4.dp))
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                Color(0xFFE05252),
                                Color(0xFFE5A93B),
                                Color(0xFF52C46A),
                                Color(0xFF45B5AA),
                                Color(0xFF9B7CF0),
                                Color(0xFFE066A6),
                                Color(0xFFE05252)
                            )
                        )
                    )
            )
            Slider(
                value = hue,
                onValueChange = {
                    hue = it
                    hexInput = ColorMath.argbToHex(ColorMath.hslToArgb(hue, sat, light))
                },
                valueRange = 0f..360f,
                colors = SliderDefaults.colors(
                    thumbColor = previewColor,
                    activeTrackColor = previewColor,
                    inactiveTrackColor = colors.glassSurface
                )
            )
        }

        // Saturation Slider
        Column {
            Text("Richness (${(sat * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Slider(
                value = sat,
                onValueChange = {
                    sat = it
                    hexInput = ColorMath.argbToHex(ColorMath.hslToArgb(hue, sat, light))
                },
                valueRange = 0.05f..0.95f,
                colors = SliderDefaults.colors(
                    thumbColor = previewColor,
                    activeTrackColor = previewColor,
                    inactiveTrackColor = colors.glassSurface
                )
            )
        }

        // Brightness / Eye-Comfort Slider
        Column {
            Text("Eye-Comfort Brightness (${(light * 100).toInt()}%)", style = MaterialTheme.typography.labelMedium, color = colors.textSecondary)
            Slider(
                value = light,
                onValueChange = {
                    light = it
                    hexInput = ColorMath.argbToHex(ColorMath.hslToArgb(hue, sat, light))
                },
                valueRange = 0.30f..0.80f,
                colors = SliderDefaults.colors(
                    thumbColor = previewColor,
                    activeTrackColor = previewColor,
                    inactiveTrackColor = colors.glassSurface
                )
            )
        }

        // Direct Hex Entry
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = hexInput,
                onValueChange = { input ->
                    hexInput = input.take(7)
                    val norm = ColorMath.normalizeHex(hexInput, "")
                    if (norm.length == 7) {
                        val h = ColorMath.argbToHsl(ColorMath.parseHexToArgb(norm))
                        hue = h.hue
                        sat = h.saturation
                        light = h.lightness
                    }
                },
                label = { Text("Hex Code (#RRGGBB)") },
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            Button(
                onClick = { onApplyHex(ColorMath.normalizeHex(hexInput, previewHex)) },
                shape = RoundedCornerShape(10.dp)
            ) {
                Text("Use Hex")
            }
        }
    }
}
