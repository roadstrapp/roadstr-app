package app.roadstr.feature.map

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AddLocationAlt
import androidx.compose.material.icons.outlined.CompassCalibration
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.ReportProblem
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.roadstr.R
import app.roadstr.core.ui.RoadstrGlassBox
import app.roadstr.core.ui.RoadstrGlassLevel
import app.roadstr.core.ui.RoadstrIconButton
import app.roadstr.feature.navigation.NavigationHudMetrics
import app.roadstr.feature.navigation.isDarkHudSurface
import kotlin.math.roundToInt

@Composable
fun NativeMapSearchButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    RoadstrGlassBox(
        modifier = modifier.fillMaxWidth(),
        level = RoadstrGlassLevel.Strong,
        shape = RoundedCornerShape(18.dp),
        padding = 13.dp,
        onClick = onClick,
    ) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                Icons.Outlined.Search,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = androidx.compose.ui.res.stringResource(R.string.native_home_navigate),
                modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.bodyMedium,
            )
            Icon(
                Icons.Outlined.CompassCalibration,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun NativeMapAltitudeBadge(
    altitudeMeters: Double,
    imperial: Boolean,
    modifier: Modifier = Modifier,
) {
    val value = if (imperial) altitudeMeters * 3.28084 else altitudeMeters
    RoadstrGlassBox(
        modifier = modifier,
        level = RoadstrGlassLevel.Medium,
        shape = RoundedCornerShape(12.dp),
        padding = 9.dp,
    ) {
        Text(
            text = "△ ${value.roundToInt()} ${if (imperial) "ft" else "m"}",
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
fun NativeMapNavigationControls(
    headingActive: Boolean,
    /** Read while drawing, so a turning map redraws the needle and nothing else. */
    bearingDegrees: () -> Float,
    onToggleHeading: () -> Unit,
    onRecenter: () -> Unit,
    onReport: () -> Unit,
    onAddWaypoint: () -> Unit,
    modifier: Modifier = Modifier,
    // In landscape there is no room for a column between the guidance buttons and the summary panel.
    horizontal: Boolean = false,
) {
    val darkSurface = isDarkHudSurface()
    val accentTint = NavigationHudMetrics.highContrastAccent(MaterialTheme.colorScheme.primary, darkSurface)
    val reportTint = if (darkSurface) Color(0xFFFB_BF24) else Color(0xFFD9_7706)
    val buttons: @Composable () -> Unit = {
        CompassButton(
            headingUp = headingActive,
            bearingDegrees = bearingDegrees,
            accent = accentTint,
            level = RoadstrGlassLevel.Strong,
            onClick = onToggleHeading,
        )
        MapControlButton(
            description = stringResource(R.string.native_map_my_location),
            level = RoadstrGlassLevel.Strong,
            onClick = onRecenter,
        ) {
            Icon(Icons.Outlined.MyLocation, contentDescription = null, tint = accentTint)
        }
        MapControlButton(
            description = stringResource(R.string.native_map_report_event),
            level = RoadstrGlassLevel.Strong,
            borderColor = reportTint.copy(alpha = 0.62f),
            onClick = onReport,
        ) {
            Icon(Icons.Outlined.ReportProblem, contentDescription = null, tint = reportTint)
        }
        MapControlButton(
            description = stringResource(R.string.native_map_add_stop),
            level = RoadstrGlassLevel.Strong,
            onClick = onAddWaypoint,
        ) {
            Icon(Icons.Outlined.AddLocationAlt, contentDescription = null, tint = accentTint)
        }
    }
    if (horizontal) {
        Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) { buttons() }
    } else {
        Column(
            modifier = modifier,
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.End,
        ) { buttons() }
    }
}

/**
 * Compass and recentre outside navigation, as on the Flutter map: the compass
 * is always there and turns the map between heading-up and north-up, the
 * recentre button appears once the driver has panned away from their position.
 */
@Composable
fun NativeMapFreeDriveControls(
    headingActive: Boolean,
    bearingDegrees: () -> Float,
    showRecenter: Boolean,
    onToggleHeading: () -> Unit,
    onRecenter: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp),
        horizontalAlignment = Alignment.End,
    ) {
        CompassButton(
            headingUp = headingActive,
            bearingDegrees = bearingDegrees,
            accent = MaterialTheme.colorScheme.primary,
            level = RoadstrGlassLevel.Medium,
            onClick = onToggleHeading,
        )
        if (showRecenter) {
            MapControlButton(description = stringResource(R.string.native_map_my_location), onClick = onRecenter) {
                Icon(Icons.Outlined.MyLocation, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
            }
        }
    }
}

/**
 * The compass of both map control stacks: a tap swaps a north-up map and one
 * turned to the direction of travel. The needle and its N turn with the map, so
 * they always point to geographic north; the ring is lit while the map follows
 * the direction of travel.
 */
@Composable
private fun CompassButton(
    headingUp: Boolean,
    bearingDegrees: () -> Float,
    accent: Color,
    level: RoadstrGlassLevel,
    onClick: () -> Unit,
) {
    MapControlButton(
        description = stringResource(R.string.native_map_compass),
        state = stringResource(
            if (headingUp) R.string.native_map_heading_up else R.string.native_map_north_up,
        ),
        level = level,
        onClick = onClick,
    ) {
        CompassGlyph(headingUp = headingUp, bearingDegrees = bearingDegrees, accent = accent)
    }
}

@Composable
private fun CompassGlyph(
    headingUp: Boolean,
    bearingDegrees: () -> Float,
    accent: Color,
) {
    val letter = MaterialTheme.colorScheme.onSurface
    val south = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
    val hub = MaterialTheme.colorScheme.surface
    Canvas(Modifier.size(48.dp)) {
        if (headingUp) {
            drawCircle(
                color = accent,
                radius = size.minDimension / 2f - 2.dp.toPx(),
                style = Stroke(width = 2.5.dp.toPx()),
            )
        }
        rotate(degrees = -bearingDegrees()) {
            fun at(x: Float, y: Float) = Offset(center.x + x.dp.toPx(), center.y + y.dp.toPx())
            fun shape(points: List<Offset>) = Path().apply {
                moveTo(points.first().x, points.first().y)
                points.drop(1).forEach { lineTo(it.x, it.y) }
            }
            // The letter is drawn as three strokes: it must not grow with the
            // system font size inside a button of fixed size.
            drawPath(
                shape(listOf(at(-2.8f, -11f), at(-2.8f, -16.5f), at(2.8f, -11f), at(2.8f, -16.5f))),
                color = letter,
                style = Stroke(width = 1.7.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            drawPath(shape(listOf(at(0f, -9f), at(5.5f, 1f), at(-5.5f, 1f))).apply { close() }, CompassNorthRed)
            drawPath(shape(listOf(at(0f, 13f), at(5.5f, 1f), at(-5.5f, 1f))).apply { close() }, south)
            drawCircle(color = hub, radius = 1.8.dp.toPx(), center = at(0f, 1f))
        }
    }
}

private val CompassNorthRed = Color(0xFFE5_3935)

@Composable
private fun MapControlButton(
    description: String,
    level: RoadstrGlassLevel = RoadstrGlassLevel.Medium,
    borderColor: Color? = null,
    state: String? = null,
    onClick: () -> Unit,
    content: @Composable () -> Unit,
) {
    RoadstrIconButton(
        contentDescription = description,
        level = level,
        borderColor = borderColor,
        onClick = onClick,
        modifier = Modifier.semantics {
            contentDescription = description
            if (state != null) stateDescription = state
        },
    ) { content() }
}
