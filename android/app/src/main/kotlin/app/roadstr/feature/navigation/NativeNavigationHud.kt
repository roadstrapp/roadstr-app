package app.roadstr.feature.navigation

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.VolumeUp
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.roadstr.R
import app.roadstr.core.ui.RoadstrGlassBox
import app.roadstr.core.ui.RoadstrGlassLevel
import app.roadstr.core.ui.RoadstrIconButton
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Provider-free Compose counterpart of Flutter's turn-by-turn HUD. */
@Composable
fun NativeNavigationHud(
    snapshot: NativeNavigationHudSnapshot,
    onStop: () -> Unit,
    onToggleVoice: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
    /** Height in pixels of the bottom panel, so the map can keep the vehicle clear above it. */
    onBottomPanelHeight: (Int) -> Unit = {},
) {
    if (snapshot.status == NativeNavigationHudStatus.Hidden) return
    val current = snapshot.current ?: return
    val instruction = currentInstruction(current)
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                paneTitle = instruction
                liveRegion = LiveRegionMode.Polite
            },
    ) {
        val landscape = maxWidth > maxHeight
        // In landscape the summary panel is low, so what sits above it follows its measured height;
        // the fixed offsets are the portrait ones, where the panel is tall.
        var panelHeightPx by remember { mutableIntStateOf(0) }
        val aboveSummary = with(LocalDensity.current) { panelHeightPx.toDp() } + 10.dp
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 10.dp)
                .padding(top = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            NavigationInstructionCard(current, instruction, landscape)
            NavigationSecondaryRow(
                next = snapshot.next,
                voiceMuted = snapshot.voiceMuted,
                onToggleVoice = onToggleVoice,
                onOpenSettings = onOpenSettings,
                landscape = landscape,
            )
        }
        snapshot.altitudeLabel?.let { altitude ->
            AltitudeBadge(
                altitude = altitude,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = 14.dp),
            )
        }
        snapshot.currentStreetName?.let { roadName ->
            CurrentStreetLabel(
                name = roadName,
                maxWidth = maxWidth * 0.52f,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .then(if (landscape) Modifier else Modifier.navigationBarsPadding())
                    .padding(bottom = if (landscape) aboveSummary else 136.dp),
            )
        }
        SpeedLimitSign(
            limit = snapshot.speedLimit,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .then(if (landscape) Modifier else Modifier.navigationBarsPadding())
                .padding(start = 16.dp, bottom = if (landscape) aboveSummary else 150.dp),
        )
        NavigationSummaryPanel(
            snapshot = snapshot,
            onStop = onStop,
            landscape = landscape,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .onSizeChanged {
                    panelHeightPx = it.height
                    onBottomPanelHeight(it.height)
                },
        )
    }
}

/** Six-second, dismissible counterpart of Flutter's post-arrival banner. */
@Composable
fun NativeNavigationArrivalBanner(
    visible: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!visible) return
    val title = stringResource(R.string.native_nav_arrived)
    val close = stringResource(R.string.native_nav_close)
    Box(
        modifier = modifier
            .fillMaxSize()
            .semantics {
                paneTitle = title
                liveRegion = LiveRegionMode.Polite
            },
    ) {
        Surface(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            color = Color(0xFF22_C55E),
            contentColor = Color.White,
            shape = RoundedCornerShape(14.dp),
            shadowElevation = 8.dp,
        ) {
            Row(
                modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                )
                Surface(
                    onClick = onDismiss,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .semantics {
                            role = Role.Button
                            contentDescription = close
                        },
                    color = Color.Transparent,
                    contentColor = Color.White,
                    shape = CircleShape,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("×", style = MaterialTheme.typography.headlineSmall)
                    }
                }
            }
        }
    }
}

/** Dismissible foreground warning for an OSM restricted street or zone. */
@Composable
fun NativeZtlWarningBanner(
    visible: Boolean,
    inside: Boolean,
    name: String?,
    acronym: String?,
    navigating: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    if (!visible) return
    val label = name?.takeIf(String::isNotBlank) ?: acronym
    val insideText = stringResource(R.string.native_ztl_inside)
    val text = when {
        inside && label != null -> "⚠ $label — $insideText"
        inside -> insideText
        label != null -> stringResource(R.string.native_ztl_nearby_named, label)
        else -> insideText
    }
    val close = stringResource(R.string.native_nav_close)
    Box(modifier = modifier.fillMaxSize()) {
        Surface(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = if (navigating) 176.dp else 104.dp)
                .semantics {
                    liveRegion = LiveRegionMode.Assertive
                    contentDescription = text
                },
            color = if (inside) Color(0xFFE5_3935) else Color(0xFFF5_9E0B),
            contentColor = Color.White,
            shape = RoundedCornerShape(14.dp),
            shadowElevation = 8.dp,
        ) {
            Row(
                modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = text,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                )
                Surface(
                    onClick = onDismiss,
                    modifier = Modifier
                        .sizeIn(minWidth = 48.dp, minHeight = 48.dp)
                        .semantics { role = Role.Button; contentDescription = close },
                    color = Color.Transparent,
                    contentColor = Color.White,
                    shape = CircleShape,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text("×", style = MaterialTheme.typography.headlineSmall)
                    }
                }
            }
        }
    }
}

/** Pure contrast and typography helpers for the driving HUD. */
internal object NavigationHudMetrics {
    data class DistanceLabelParts(
        val primary: String,
        val unit: String?,
    )

    private val numericDistanceRegex = Regex("^([0-9]+(?:[.,][0-9]+)?)\\s+(\\S+)$")

    /**
     * Splits formatted distances like "600 m" or "1.3 km" so the number can stand out at full
     * instrument size while the unit sits cleanly beside it. Non-numeric labels ("Now", "Ora")
     * stay intact as [primary].
     */
    fun splitDistanceLabel(label: String): DistanceLabelParts {
        val trimmed = label.trim()
        val match = numericDistanceRegex.matchEntire(trimmed)
            ?: return DistanceLabelParts(primary = trimmed, unit = null)
        return DistanceLabelParts(primary = match.groupValues[1], unit = match.groupValues[2])
    }

    /** True when [surface] is dark enough that the HUD should use its dark-mode contrast colours. */
    fun isDarkSurface(surface: Color): Boolean = surface.luminance() < 0.5f

    /** High-contrast foreground colour on top of a solid theme accent surface. */
    fun onAccentColor(accent: Color): Color =
        if (accent.luminance() > 0.36f) Color(0xFF1A_1A2E) else Color.White

    /**
     * Background of the roundabout exit chip on the maneuver tile. Under white ink it is the
     * accent darkened a little, so the exit number on Nostr purple clears 4.5:1. Under dark ink
     * it is the accent itself, because darkening Bitcoin orange would cost contrast instead.
     */
    fun maneuverExitChipColor(accent: Color): Color =
        if (onAccentColor(accent) == Color.White) lerp(accent, Color.Black, 0.14f) else accent

    /**
     * Ensures accent text and icons stay legible on light glass panels (notably Bitcoin orange
     * on white) without altering Nostr purple or dark-mode accents.
     */
    fun highContrastAccent(accent: Color, darkSurface: Boolean): Color =
        if (!darkSurface && accent.luminance() > 0.28f) {
            lerp(accent, Color(0xFF5A_2A00), 0.34f)
        } else {
            accent
        }
}

/** Whether the current theme's surface is dark, by the one rule every HUD element shares. */
@Composable
internal fun isDarkHudSurface(): Boolean =
    NavigationHudMetrics.isDarkSurface(MaterialTheme.colorScheme.surface)

@Composable
private fun NavigationInstructionCard(
    current: NativeNavigationStepPresentation,
    instruction: String,
    landscape: Boolean,
) {
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val darkSurface = isDarkHudSurface()
    val readableAccent = NavigationHudMetrics.highContrastAccent(primary, darkSurface)
    val separateRoad = current.roadName
        ?.takeUnless { instruction.contains(it, ignoreCase = true) }

    RoadstrGlassBox(
        modifier = Modifier.fillMaxWidth(),
        level = RoadstrGlassLevel.Strong,
        shape = RoundedCornerShape(22.dp),
        padding = 0.dp,
        borderColor = if (current.imminentDistance) primary.copy(alpha = 0.85f) else null,
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = 16.dp,
                vertical = if (landscape) 10.dp else 14.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NativeManeuverSymbol(
                visual = current.maneuver,
                modifier = Modifier.size(if (landscape) 60.dp else 86.dp),
            )
            Spacer(modifier = Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                ManeuverDistanceReadout(
                    distanceLabel = current.distanceLabel,
                    imminent = current.imminentDistance,
                    prominentStraight = current.prominentDistance,
                    readableAccent = readableAccent,
                    darkSurface = darkSurface,
                    landscape = landscape,
                )
                Spacer(modifier = Modifier.height(if (landscape) 2.dp else 4.dp))
                Text(
                    text = instruction,
                    modifier = Modifier.semantics { heading() },
                    maxLines = when {
                        landscape -> 1
                        separateRoad != null -> 2
                        else -> 3
                    },
                    overflow = TextOverflow.Ellipsis,
                    color = onSurface,
                    style = if (landscape) {
                        MaterialTheme.typography.titleMedium.copy(
                            fontSize = 16.sp,
                            lineHeight = 20.sp,
                        )
                    } else {
                        MaterialTheme.typography.titleLarge.copy(
                            fontSize = 19.sp,
                            lineHeight = 23.sp,
                        )
                    },
                    fontWeight = FontWeight.Bold,
                )
                separateRoad?.let { road ->
                    Spacer(modifier = Modifier.height(5.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                    ) {
                        Text(
                            text = road,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = onSurface,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ManeuverDistanceReadout(
    distanceLabel: String,
    imminent: Boolean,
    prominentStraight: Boolean,
    readableAccent: Color,
    darkSurface: Boolean,
    landscape: Boolean,
) {
    val parts = remember(distanceLabel) { NavigationHudMetrics.splitDistanceLabel(distanceLabel) }
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val tightLine = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)
    val valueSize = when {
        landscape && imminent -> 21.sp
        landscape -> 23.sp
        imminent -> 29.sp
        else -> 32.sp
    }
    val unitSize = if (landscape) 15.sp else 20.sp
    val lineHeight = if (landscape) 24.sp else 34.sp

    val textColor = when {
        imminent -> NavigationHudMetrics.onAccentColor(primary)
        prominentStraight -> readableAccent
        else -> onSurface
    }
    val unitColor = if (imminent) textColor.copy(alpha = 0.90f) else readableAccent

    val formatted = buildAnnotatedString {
        if (prominentStraight && !imminent) {
            withStyle(SpanStyle(color = readableAccent, fontSize = unitSize, fontWeight = FontWeight.ExtraBold)) {
                append("↑ ")
            }
        }
        withStyle(SpanStyle(color = textColor, fontSize = valueSize, fontWeight = FontWeight.ExtraBold)) {
            append(parts.primary)
        }
        parts.unit?.let { unit ->
            withStyle(SpanStyle(color = unitColor, fontSize = unitSize, fontWeight = FontWeight.Bold)) {
                append(" $unit")
            }
        }
    }

    val readout: @Composable (Modifier) -> Unit = { textModifier ->
        Text(
            text = formatted,
            modifier = textModifier,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = TextStyle(
                fontFeatureSettings = "tnum",
                lineHeight = lineHeight,
                lineHeightStyle = tightLine,
            ),
        )
    }

    when {
        imminent -> Surface(
            color = primary,
            shape = RoundedCornerShape(10.dp),
            shadowElevation = 2.dp,
        ) {
            readout(Modifier.padding(horizontal = 10.dp, vertical = 2.dp))
        }
        prominentStraight -> Surface(
            color = primary.copy(alpha = if (darkSurface) 0.22f else 0.12f),
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, primary.copy(alpha = 0.38f)),
        ) {
            readout(Modifier.padding(horizontal = 9.dp, vertical = 2.dp))
        }
        else -> readout(Modifier)
    }
}

@Composable
private fun NavigationSecondaryRow(
    next: NativeNavigationStepPresentation?,
    voiceMuted: Boolean,
    onToggleVoice: () -> Unit,
    onOpenSettings: () -> Unit,
    landscape: Boolean,
) {
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val darkSurface = isDarkHudSurface()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            contentAlignment = Alignment.CenterStart,
        ) {
            next?.let { value ->
                RoadstrGlassBox(
                    modifier = if (landscape) Modifier.widthIn(max = 320.dp) else Modifier,
                    level = RoadstrGlassLevel.Strong,
                    shape = RoundedCornerShape(16.dp),
                    padding = 0.dp,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (landscape) 30.dp else 36.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(primary.copy(alpha = if (darkSurface) 0.22f else 0.13f))
                                .border(
                                    width = 0.8.dp,
                                    color = primary.copy(alpha = 0.32f),
                                    shape = RoundedCornerShape(10.dp),
                                )
                                .padding(3.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            NativeManeuverSymbol(
                                visual = value.maneuver,
                                showBackground = false,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f, fill = false)) {
                            Text(
                                text = stringResource(R.string.native_nav_then, value.instruction),
                                maxLines = if (landscape) 1 else 2,
                                overflow = TextOverflow.Ellipsis,
                                color = onSurface,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Surface(
                                color = primary.copy(alpha = if (darkSurface) 0.24f else 0.13f),
                                shape = RoundedCornerShape(7.dp),
                                border = BorderStroke(0.8.dp, primary.copy(alpha = 0.36f)),
                            ) {
                                Text(
                                    text = value.distanceLabel,
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                                    color = onSurface,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFeatureSettings = "tnum",
                                    ),
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false,
                                )
                            }
                        }
                    }
                }
            }
        }
        HudAction(
            symbol = "⚙",
            description = stringResource(R.string.native_nav_settings),
            onClick = onOpenSettings,
        )
        Spacer(modifier = Modifier.width(8.dp))
        HudAction(
            symbol = if (voiceMuted) "⊘" else "◖))",
            description = stringResource(R.string.native_nav_voice),
            onClick = onToggleVoice,
            subdued = voiceMuted,
        )
    }
}

@Composable
private fun HudAction(
    symbol: String,
    description: String,
    onClick: () -> Unit,
    subdued: Boolean = false,
) {
    val darkSurface = isDarkHudSurface()
    val mutedTint = if (darkSurface) Color(0xFFF8_7171) else Color(0xFFDC_2626)
    RoadstrIconButton(
        contentDescription = description,
        level = RoadstrGlassLevel.Strong,
        borderColor = if (subdued) mutedTint.copy(alpha = 0.55f) else null,
        onClick = onClick,
    ) {
        val icon = if (symbol == "⚙") Icons.Outlined.Settings
        else if (subdued) Icons.Outlined.VolumeOff else Icons.Outlined.VolumeUp
        Icon(
            imageVector = icon,
            contentDescription = description,
            tint = if (subdued) mutedTint else MaterialTheme.colorScheme.onSurface,
        )
    }
}

@Composable
private fun AltitudeBadge(altitude: String, modifier: Modifier) {
    val description = stringResource(R.string.native_nav_altitude)
    RoadstrGlassBox(
        modifier = modifier.semantics {
            contentDescription = description
        },
        level = RoadstrGlassLevel.Strong,
        shape = RoundedCornerShape(14.dp),
        padding = 0.dp,
    ) {
        Text(
            text = "△  $altitude",
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
            color = MaterialTheme.colorScheme.onSurface,
            style = MaterialTheme.typography.labelLarge.copy(fontFeatureSettings = "tnum"),
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun NavigationSummaryPanel(
    snapshot: NativeNavigationHudSnapshot,
    onStop: () -> Unit,
    landscape: Boolean,
    modifier: Modifier,
) {
    val stopDescription = stringResource(R.string.native_nav_exit)
    val onSurface = MaterialTheme.colorScheme.onSurface
    val darkSurface = isDarkHudSurface()
    val remainingDistance = snapshot.remainingDistanceLabel?.takeIf(String::isNotBlank)
    val etaLabel = snapshot.etaLabel?.takeIf(String::isNotBlank)
    RoadstrGlassBox(
        modifier = modifier
            .fillMaxWidth(),
        level = RoadstrGlassLevel.Strong,
        shape = RoundedCornerShape(topStart = 26.dp, topEnd = 26.dp),
        padding = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .navigationBarsPadding()
                .padding(
                    start = 16.dp,
                    end = 14.dp,
                    top = if (landscape) 6.dp else 12.dp,
                    bottom = if (landscape) 7.dp else 12.dp,
                ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            NativeSpeedometer(snapshot, if (landscape) 66.dp else 88.dp)
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = durationLabel(snapshot),
                    color = onSurface,
                    style = (if (landscape) {
                        MaterialTheme.typography.headlineSmall
                    } else {
                        MaterialTheme.typography.headlineMedium
                    }).copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(if (landscape) 2.dp else 4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    remainingDistance?.let { dist ->
                        Text(
                            text = dist,
                            maxLines = 1,
                            softWrap = false,
                            color = onSurface,
                            style = TextStyle(
                                fontSize = if (landscape) 14.sp else 16.sp,
                                fontWeight = FontWeight.Bold,
                                fontFeatureSettings = "tnum",
                            ),
                        )
                    }
                    if (remainingDistance != null && etaLabel != null) {
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    etaLabel?.let { eta ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = RoundedCornerShape(8.dp),
                            border = BorderStroke(0.8.dp, MaterialTheme.colorScheme.outline),
                        ) {
                            Text(
                                text = stringResource(R.string.native_nav_eta, eta),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                color = onSurface,
                                style = TextStyle(
                                    fontSize = if (landscape) 13.sp else 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFeatureSettings = "tnum",
                                ),
                            )
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                onClick = onStop,
                modifier = Modifier
                    .size(
                        width = if (landscape) 48.dp else 52.dp,
                        height = if (landscape) 54.dp else 64.dp,
                    )
                    .semantics {
                        role = Role.Button
                        contentDescription = stopDescription
                    },
                color = if (darkSurface) Color(0xFF99_1B1B) else Color(0xFFB9_1C1C),
                contentColor = Color.White,
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.dp, Color(0xFFEF_4444).copy(alpha = 0.65f)),
                shadowElevation = 4.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    androidx.compose.material3.Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stopDescription,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun durationLabel(snapshot: NativeNavigationHudSnapshot): String =
    if (snapshot.durationMinutes < 60) {
        stringResource(R.string.native_nav_duration_min, snapshot.durationMinutes)
    } else {
        stringResource(
            R.string.native_nav_duration_hour_min,
            snapshot.durationHours,
            snapshot.durationMinuteRemainder,
        )
    }

@Composable
private fun currentInstruction(current: NativeNavigationStepPresentation): String =
    when (current.arrivalSide) {
        NativeArrivalSide.None -> current.instruction
        NativeArrivalSide.Ahead -> stringResource(R.string.native_nav_arrival_ahead)
        NativeArrivalSide.Left -> stringResource(R.string.native_nav_arrival_left)
        NativeArrivalSide.Right -> stringResource(R.string.native_nav_arrival_right)
    }

/** Geometry of the white speed-limit disc and the text that has to fit in its red ring. */
internal object SpeedLimitSignMetrics {
    /** Disc diameter and ring thickness; the ring leaves a 66 dp white circle. */
    val SIZE = 78.dp
    val RING = 6.dp

    /** The number is drawn this much larger than the title style it started from. */
    const val TEXT_SCALE = 1.4f

    /** Widest text kept inside the ring: the white circle's chord at digit height, less a margin. */
    val TEXT_MAX_WIDTH = 54.dp

    /** Factor to apply to the font so a text [measuredWidth] wide fits in [availableWidth]; never enlarges. */
    fun fitScale(measuredWidth: Float, availableWidth: Float): Float {
        if (measuredWidth <= availableWidth || measuredWidth <= 0f) return 1f
        return availableWidth / measuredWidth
    }
}

@Composable
private fun SpeedLimitSign(limit: Int?, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.native_nav_speed_limit)
    val text = limit?.toString() ?: "–"
    val density = LocalDensity.current
    val measurer = rememberTextMeasurer()
    val titleLarge = MaterialTheme.typography.titleLarge
    // A three-digit limit (100, 110, 130) is wider than the ring allows at the full size: it is measured
    // with the real font and shrunk just enough, which also covers a large system font scale.
    val style = remember(text, titleLarge, density) {
        val full = titleLarge.copy(
            fontSize = titleLarge.fontSize * SpeedLimitSignMetrics.TEXT_SCALE,
            lineHeight = TextUnit.Unspecified,
            fontWeight = FontWeight.Black,
            textAlign = TextAlign.Center,
        )
        val measured = measurer.measure(text, full, softWrap = false, maxLines = 1).size.width
        val available = with(density) { SpeedLimitSignMetrics.TEXT_MAX_WIDTH.toPx() }
        full.copy(fontSize = full.fontSize * SpeedLimitSignMetrics.fitScale(measured.toFloat(), available))
    }
    Surface(
        modifier = modifier
            .size(SpeedLimitSignMetrics.SIZE)
            .semantics {
                contentDescription = description
            },
        shape = CircleShape,
        color = Color.White,
        contentColor = Color.Black,
        border = BorderStroke(SpeedLimitSignMetrics.RING, Color.Red),
        shadowElevation = 4.dp,
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = text,
                style = style,
                maxLines = 1,
                softWrap = false,
            )
        }
    }
}

@Composable
private fun CurrentStreetLabel(
    name: String,
    maxWidth: androidx.compose.ui.unit.Dp,
    modifier: Modifier = Modifier,
) {
    val accent = MaterialTheme.colorScheme.primary
    Surface(
        modifier = modifier.widthIn(max = maxWidth),
        shape = RoundedCornerShape(14.dp),
        color = accent,
        contentColor = NavigationHudMetrics.onAccentColor(accent),
        border = BorderStroke(1.5.dp, MaterialTheme.colorScheme.surface.copy(alpha = 0.92f)),
        shadowElevation = 6.dp,
    ) {
        Text(
            text = name,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            style = MaterialTheme.typography.labelLarge.copy(fontSize = 15.sp),
            fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun NativeSpeedometer(snapshot: NativeNavigationHudSnapshot, dimension: androidx.compose.ui.unit.Dp) {
    val accent = if (snapshot.overSpeedLimit) Color(0xFFEF_5350) else MaterialTheme.colorScheme.primary
    // Main's tokens: surface2 is `surface`, surface3 is `surfaceVariant`,
    // the hairline colour is `outline` and secondary text `onSurfaceVariant`.
    val surface2 = MaterialTheme.colorScheme.surface
    val surface3 = MaterialTheme.colorScheme.surfaceVariant
    val outline = MaterialTheme.colorScheme.outline
    val secondaryText = MaterialTheme.colorScheme.onSurfaceVariant
    val darkSurface = NavigationHudMetrics.isDarkSurface(surface2)
    val maxSpeed = if (snapshot.speedUnit == "mph") 130f else 200f
    val progress = (snapshot.speed / maxSpeed).coerceIn(0f, 1f)
    val shape = if (snapshot.speedometerStyle == NativeSpeedometerStyle.Digital) {
        RoundedCornerShape(dimension * .24f)
    } else {
        CircleShape
    }
    val background = when (snapshot.speedometerStyle) {
        NativeSpeedometerStyle.Digital -> surface2
        NativeSpeedometerStyle.Sport -> Color(0xFF11_1522).copy(alpha = if (darkSurface) .94f else .9f)
        NativeSpeedometerStyle.Minimal -> surface2.copy(alpha = .86f)
        NativeSpeedometerStyle.Analog -> surface2.copy(alpha = .96f)
        else -> surface2.copy(alpha = .92f)
    }
    val digitalBrush = Brush.linearGradient(listOf(surface3, surface2, accent.copy(alpha = .12f)))
    Box(
        modifier = Modifier
            .size(dimension)
            .shadow(
                elevation = if (snapshot.speedometerStyle == NativeSpeedometerStyle.Minimal) 0.dp else 12.dp,
                shape = shape,
                // Sport glows in the accent colour instead of casting a grey shadow.
                ambientColor = if (snapshot.speedometerStyle == NativeSpeedometerStyle.Sport) accent else Color.Black,
                spotColor = if (snapshot.speedometerStyle == NativeSpeedometerStyle.Sport) accent else Color.Black,
            )
            .then(
                if (snapshot.speedometerStyle == NativeSpeedometerStyle.Digital) {
                    Modifier.background(digitalBrush, shape)
                } else {
                    Modifier.background(background, shape)
                },
            )
            .border(
                width = when (snapshot.speedometerStyle) {
                    NativeSpeedometerStyle.Digital -> 1.4.dp
                    NativeSpeedometerStyle.Sport, NativeSpeedometerStyle.Analog -> 1.2.dp
                    NativeSpeedometerStyle.Classic -> if (snapshot.overSpeedLimit) 1.5.dp else .5.dp
                    NativeSpeedometerStyle.Minimal -> .6.dp
                },
                color = when (snapshot.speedometerStyle) {
                    NativeSpeedometerStyle.Digital -> accent.copy(alpha = .8f)
                    NativeSpeedometerStyle.Sport -> accent.copy(alpha = .75f)
                    NativeSpeedometerStyle.Analog, NativeSpeedometerStyle.Classic ->
                        if (snapshot.overSpeedLimit) accent else outline
                    NativeSpeedometerStyle.Minimal -> outline.copy(alpha = .7f)
                },
                shape = shape,
            )
            .semantics { contentDescription = "${snapshot.speed} ${snapshot.speedUnit}" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            when (snapshot.speedometerStyle) {
                NativeSpeedometerStyle.Classic -> {
                    val inset = 12.dp.toPx()
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    drawArc(surface3, 135f, 270f, false, Offset(inset, inset), arcSize, style = Stroke(8.dp.toPx(), cap = StrokeCap.Round))
                    if (progress > 0f) drawArc(accent, 135f, 270f * progress, false, Offset(inset, inset), arcSize, style = Stroke(8.dp.toPx(), cap = StrokeCap.Round))
                }
                NativeSpeedometerStyle.Digital -> {
                    val grid = outline.copy(alpha = .45f)
                    val thin = maxOf(1f, size.width * .008f)
                    drawLine(grid, Offset(size.width * .14f, size.height * .28f), Offset(size.width * .86f, size.height * .28f), thin)
                    drawLine(grid, Offset(size.width * .14f, size.height * .72f), Offset(size.width * .86f, size.height * .72f), thin)
                    val barTop = size.height * .82f
                    val barHeight = size.height * .035f
                    drawRoundRect(grid.copy(alpha = .4f), Offset(size.width * .14f, barTop), Size(size.width * .72f, barHeight), androidx.compose.ui.geometry.CornerRadius(barHeight * .5f))
                    if (progress > 0f) drawRoundRect(accent, Offset(size.width * .14f, barTop), Size(size.width * .72f * progress, barHeight), androidx.compose.ui.geometry.CornerRadius(barHeight * .5f))
                }
                NativeSpeedometerStyle.Analog -> {
                    val center = this.center
                    val radius = size.minDimension * .39f
                    for (index in 0..20) {
                        val angle = (135.0 + 270.0 * index / 20.0) * PI / 180.0
                        val outer = Offset((center.x + radius * cos(angle)).toFloat(), (center.y + radius * sin(angle)).toFloat())
                        val innerRadius = radius - size.minDimension * if (index % 5 == 0) .095f else .055f
                        val inner = Offset((center.x + innerRadius * cos(angle)).toFloat(), (center.y + innerRadius * sin(angle)).toFloat())
                        drawLine(if (index / 20f <= progress) accent else secondaryText.copy(alpha = .5f), inner, outer, size.minDimension * if (index % 5 == 0) .024f else .012f, StrokeCap.Round)
                    }
                    val needle = (135.0 + 270.0 * progress) * PI / 180.0
                    drawLine(accent, center, Offset((center.x + radius * .7f * cos(needle)).toFloat(), (center.y + radius * .7f * sin(needle)).toFloat()), size.minDimension * .035f, StrokeCap.Round)
                    drawCircle(surface3, size.minDimension * .075f, center)
                    drawCircle(accent, size.minDimension * .035f, center)
                }
                NativeSpeedometerStyle.Sport -> {
                    for (index in 0 until 28) {
                        drawArc(
                            if ((index + 1) / 28f <= progress) accent else Color(0xFF31_394C),
                            129.6f + 280.8f * index / 28f,
                            280.8f / 28f - 1.432f,
                            false,
                            topLeft = Offset(size.width * .1f, size.height * .1f),
                            size = Size(size.width * .8f, size.height * .8f),
                            style = Stroke(size.minDimension * .065f, cap = StrokeCap.Butt),
                        )
                    }
                }
                NativeSpeedometerStyle.Minimal -> {
                    val inset = size.minDimension * .07f
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    val stroke = size.minDimension * .025f
                    drawArc(secondaryText.copy(alpha = .18f), 117f, 306f, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                    if (progress > 0f) {
                        drawArc(accent, 117f, 306f * progress, false, Offset(inset, inset), arcSize, style = Stroke(stroke, cap = StrokeCap.Round))
                        val angle = (117.0 + 306.0 * progress) * PI / 180.0
                        val radius = size.minDimension * .43f
                        drawCircle(accent, size.minDimension * .035f, Offset((center.x + radius * cos(angle)).toFloat(), (center.y + radius * sin(angle)).toFloat()))
                    }
                }
            }
        }
        if (snapshot.speedometerStyle == NativeSpeedometerStyle.Analog) {
            val analogTextColor = if (snapshot.overSpeedLimit) {
                accent
            } else {
                NavigationHudMetrics.highContrastAccent(accent, darkSurface)
            }
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = dimension * .18f),
                shape = RoundedCornerShape(dimension * .06f),
                color = surface3,
                border = BorderStroke(.5.dp, outline),
            ) {
                Text(
                    text = snapshot.speed.toString(),
                    modifier = Modifier.padding(horizontal = dimension * .085f, vertical = dimension * .025f),
                    color = analogTextColor,
                    fontSize = (dimension.value * .17f).sp,
                    fontWeight = FontWeight.ExtraBold,
                    lineHeight = (dimension.value * .17f).sp,
                    style = TextStyle(fontFeatureSettings = "tnum"),
                )
            }
        } else {
            val speedColor = when {
                snapshot.overSpeedLimit -> accent
                snapshot.speedometerStyle == NativeSpeedometerStyle.Minimal -> MaterialTheme.colorScheme.onSurface
                snapshot.speedometerStyle == NativeSpeedometerStyle.Sport -> accent
                else -> NavigationHudMetrics.highContrastAccent(accent, darkSurface)
            }
            val fontFactor = when (snapshot.speedometerStyle) {
                NativeSpeedometerStyle.Classic -> .30f
                NativeSpeedometerStyle.Digital -> .32f
                NativeSpeedometerStyle.Sport -> .30f
                NativeSpeedometerStyle.Minimal -> .31f
                NativeSpeedometerStyle.Analog -> .17f
            }
            // The figure sits on the exact centre of the dial and the unit hangs below it: stacking
            // both in one centred Column pushed the figure up by half the unit's height.
            val figureSize = dimension.value * fontFactor
            val unitSize = figureSize * .33f
            val tightLine = LineHeightStyle(LineHeightStyle.Alignment.Center, LineHeightStyle.Trim.Both)
            Text(
                text = snapshot.speed.toString(),
                color = speedColor,
                fontSize = figureSize.sp,
                fontWeight = FontWeight.ExtraBold,
                lineHeight = figureSize.sp,
                letterSpacing = if (snapshot.speedometerStyle == NativeSpeedometerStyle.Digital) 1.2.sp else TextUnit.Unspecified,
                style = TextStyle(fontFeatureSettings = "tnum", lineHeightStyle = tightLine),
            )
            Text(
                text = snapshot.speedUnit,
                modifier = Modifier
                    .align(Alignment.Center)
                    .offset(y = (figureSize * .56f).dp),
                color = if (snapshot.speedometerStyle == NativeSpeedometerStyle.Sport) {
                    Color(0xFFB8_C2D8)
                } else {
                    MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                },
                fontSize = unitSize.sp,
                fontWeight = FontWeight.SemiBold,
                lineHeight = unitSize.sp,
                style = TextStyle(lineHeightStyle = tightLine),
            )
        }
    }
}
