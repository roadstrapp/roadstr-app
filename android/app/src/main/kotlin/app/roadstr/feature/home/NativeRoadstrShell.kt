package app.roadstr.feature.home

import android.app.Activity
import android.content.res.Configuration
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import android.content.Context
import android.content.ClipboardManager
import android.content.ClipData
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import android.widget.Toast
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.roadstr.R
import app.roadstr.core.intent.NativeExternalDestinationRequest
import app.roadstr.core.intent.NativeExternalRequest
import app.roadstr.core.intent.NativeExternalSearchRequest
import app.roadstr.core.geo.GeoPoint
import app.roadstr.core.network.SearchResponsePoint
import app.roadstr.feature.saved.NativeSavedPlacesStatus
import app.roadstr.feature.settings.NativeSettingsBooleanKey
import app.roadstr.core.protocol.nostr.NostrNip19
import app.roadstr.service.hazards.NativeOsmHazard
import app.roadstr.service.hazards.NativeOsmHazardKind
import app.roadstr.service.hazards.NativeOsmHazardService
import app.roadstr.service.hazards.NativeOsmSpeedCamera
import app.roadstr.service.hazards.NativeOsmSpeedCameraService
import app.roadstr.service.hazards.NativeZtlService
import app.roadstr.service.hazards.NativeZtlSnapshot
import app.roadstr.core.ui.theme.RoadstrTheme
import app.roadstr.core.ui.theme.RoadstrThemeId
import app.roadstr.core.ui.theme.RoadstrThemeTokens
import app.roadstr.feature.activity.NativeActivityInboxPanel
import app.roadstr.feature.activity.NativeActivityInboxSession
import app.roadstr.feature.map.NativeMapCameraSession
import app.roadstr.feature.map.NativeMapCursorSession
import app.roadstr.feature.map.NativeMapCursorStyle
import app.roadstr.feature.map.NativeMapInteraction
import app.roadstr.feature.map.NativeMapLibreHost
import app.roadstr.feature.map.NativeMapPoint
import app.roadstr.feature.map.NativeCompassSensor
import app.roadstr.feature.map.NativeMapFreeDriveControls
import app.roadstr.feature.map.NativeMapNavigationControls
import app.roadstr.feature.map.NativeMapPointOverlayKind
import app.roadstr.feature.map.NativeMapPointOverlayMarker
import app.roadstr.feature.map.NativeMapPointOverlaySession
import app.roadstr.feature.map.NativeMapSearchButton
import app.roadstr.feature.map.NativeMapAltitudeBadge
import app.roadstr.feature.map.NativeMapStyle
import app.roadstr.feature.map.NativeTileUrlPolicy
import app.roadstr.feature.map.NativeRouteOverlaySession
import app.roadstr.feature.map.NativeTransitOverlaySession
import app.roadstr.feature.navigation.NativeActiveNavigationSession
import app.roadstr.feature.navigation.NativeNavigationHost
import app.roadstr.feature.navigation.NativeNavigationArrivalBanner
import app.roadstr.feature.navigation.NativeZtlWarningBanner
import app.roadstr.feature.navigation.NativeNavigationHud
import app.roadstr.feature.navigation.NativeNavigationHudSession
import app.roadstr.feature.navigation.NativeRerouteBackoff
import app.roadstr.feature.onboarding.NativeOnboardingFlow
import app.roadstr.feature.onboarding.NativeOnboardingInput
import app.roadstr.feature.onboarding.NativeOnboardingLocationStatus
import app.roadstr.feature.onboarding.NativeOnboardingSession
import app.roadstr.feature.onboarding.NativeOnboardingVoiceStatus
import app.roadstr.feature.onboarding.NativeMigrationReadiness
import app.roadstr.feature.performance.NativePerformanceRuntimePolicy
import app.roadstr.feature.performance.NativePerformanceDiagnostics
import app.roadstr.feature.offline.NativeOfflinePackagesGateway
import app.roadstr.feature.offline.NativeOfflinePackagesPanel
import app.roadstr.feature.offline.NativeOfflinePackagesSnapshot
import app.roadstr.feature.offline.OfflineGeographicCatalog
import app.roadstr.feature.offline.OfflineMapProvider
import app.roadstr.feature.place.NativePlaceDetailsPanel
import app.roadstr.feature.place.NativePlaceSession
import app.roadstr.feature.profile.NativeProfilePanel
import app.roadstr.feature.profile.NativeProfileSession
import app.roadstr.feature.profile.NativeIdentityGateway
import app.roadstr.feature.profile.NativeIdentitySnapshot
import app.roadstr.feature.profile.NativeBunkerLoginResult
import app.roadstr.feature.profile.NativeProfileMetadata
import app.roadstr.feature.report.NativeRoadEventPanels
import app.roadstr.feature.report.NativeRoadEventSession
import app.roadstr.feature.route.NativeRoutePlanningPanel
import app.roadstr.feature.route.NativeRoutePlanningSession
import app.roadstr.feature.route.NativeRoutePlanningStatus
import app.roadstr.feature.saved.NativeSavedPlacesPanel
import app.roadstr.feature.saved.NativeSavedPlace
import app.roadstr.core.discovery.RoadstrPlace
import app.roadstr.core.journey.JourneySnapshot
import app.roadstr.core.journey.JourneySyncSnapshot
import app.roadstr.core.discovery.web.ConnectionTest
import app.roadstr.core.discovery.web.WebDiscoverySettings
import app.roadstr.core.protocol.nostr.Nip58BadgeReference
import app.roadstr.feature.discovery.DiscoveryPresentation
import app.roadstr.feature.discovery.NativeDiscoverySnapshot
import app.roadstr.feature.history.NativeRouteHistoryEntry
import app.roadstr.feature.history.NativeRouteHistoryPanel
import app.roadstr.feature.history.NativeRouteHistoryProtocol
import app.roadstr.feature.journey.NativeJourneyPanel
import app.roadstr.feature.journey.JourneyPublicBadgePhase
import app.roadstr.feature.journey.JourneyPublicBadgeState
import app.roadstr.feature.saved.NativeMapContextMenu
import app.roadstr.feature.saved.NativeParkingPanel
import app.roadstr.feature.saved.NativeParkingPosition
import app.roadstr.feature.saved.NativeSavedPlacesProtocol
import app.roadstr.feature.saved.NativeSavedPlacesSession
import app.roadstr.feature.savedroute.NativeSavedRoute
import app.roadstr.feature.savedroute.NativeSavedRouteProtocol
import app.roadstr.feature.savedroute.NativeSavedRoutesPanel
import app.roadstr.feature.savedtransit.NativeSavedTransitJourney
import app.roadstr.feature.savedtransit.NativeSavedTransitJourneysPanel
import app.roadstr.feature.savedtransit.NativeSavedTransitProtocol
import app.roadstr.feature.search.NativeSearchFavorite
import app.roadstr.feature.search.NativeSearchNearbyCategory
import app.roadstr.feature.search.NativeSearchPresenter
import app.roadstr.feature.search.NativeSearchOverlay
import app.roadstr.feature.search.NativeSearchSession
import app.roadstr.feature.search.NativeSearchSpeechTranscript
import app.roadstr.feature.search.NativeSearchUiStatus
import app.roadstr.feature.settings.NativeSettingsPanel
import app.roadstr.feature.web.NativeWebBrowserScreen
import app.roadstr.feature.web.SystemBrowserHost
import app.roadstr.feature.web.WebBrowserHost
import app.roadstr.feature.web.WebBrowserState
import app.roadstr.feature.settings.NativeWebSearchEditor
import app.roadstr.feature.settings.NativeWebSearchPanel
import app.roadstr.feature.settings.NativeWebSearchStatus
import app.roadstr.feature.settings.runWebConnectionTest
import app.roadstr.feature.settings.NativeSettingsSession
import app.roadstr.feature.settings.NativeSettingsUiAction
import app.roadstr.feature.settings.NativeSettingsStatus
import app.roadstr.feature.settings.NativeSettingsCursorColor
import app.roadstr.feature.settings.NativeSettingsCursorStyle
import app.roadstr.feature.settings.NativeSettingsFavorite
import app.roadstr.feature.settings.NativeSettingsInput
import app.roadstr.feature.settings.NativeSettingsVoiceGender
import app.roadstr.feature.settings.NativeSettingsVoiceModelStatus
import app.roadstr.feature.speech.NativeSpeechGateway
import app.roadstr.feature.speech.withSpeech
import app.roadstr.feature.transit.NativeTransitItinerariesPanel
import app.roadstr.feature.transit.NativeTransitJourneySession
import app.roadstr.feature.transit.NativeTransitNavigationHud
import app.roadstr.feature.transit.NativeTransitNavigationSession
import app.roadstr.feature.transit.NativeTransitNavigationStage
import app.roadstr.feature.transit.NativeTransitVoiceCueKind
import app.roadstr.feature.transit.NativeTransitStopBoardPanel
import app.roadstr.feature.transit.NativeTransitStopBoardSession
import app.roadstr.feature.transit.NativeTransitStopBoardStatus
import app.roadstr.feature.transit.NativeTransitTransportMode
import app.roadstr.feature.transit.NativeTransitOperationalDetailsPanel
import app.roadstr.feature.transit.NativeTransitOperationalSession
import app.roadstr.feature.transit.NativeTransitOperationalStatus
import app.roadstr.feature.wikipedia.NativeWikipediaReader
import app.roadstr.feature.wikipedia.NativeWikipediaSession
import app.roadstr.feature.voice.NativeVoiceCatalog
import app.roadstr.service.nostr.NativeRoadEvent
import app.roadstr.service.offline.OfflineDownloadRejection
import app.roadstr.service.offline.OfflineInstallOutcome
import app.roadstr.service.offline.OfflinePackageArtifact
import app.roadstr.service.offline.OfflinePackageManifestProtocol
import app.roadstr.feature.voice.NativeVoiceGateway
import app.roadstr.feature.voice.NativeVoiceGender
import app.roadstr.feature.voice.NativeVoiceRuntimeStatus
import app.roadstr.service.transit.NativeTransitData
import app.roadstr.service.transit.NativeTransitDataFailure
import app.roadstr.service.transit.NativeTransitDataUnavailable
import app.roadstr.service.transit.NativeTransitDataUnsupported
import app.roadstr.service.transit.NativeTransitPlan
import app.roadstr.service.transit.NativeTransitFailure
import app.roadstr.service.transit.NativeTransitUnavailable
import java.util.Locale
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class NativeShellMode {
    Canary,
    RoadTest,
    App,
}

/** Shared entrance/exit language for full-screen destinations opened over the map. */
@Composable
private fun RoadstrScreenReveal(
    visible: Boolean,
    content: @Composable BoxScope.() -> Unit,
) {
    AnimatedVisibility(
        visible = visible,
        modifier = Modifier.fillMaxSize(),
        enter = fadeIn(tween(250)) + slideInHorizontally(tween(420)) { it / 5 } +
            scaleIn(tween(420), initialScale = .985f),
        exit = fadeOut(tween(170)) + slideOutHorizontally(tween(290)) { it / 8 } +
            scaleOut(tween(260), targetScale = .99f),
    ) {
        Box(modifier = Modifier.fillMaxSize(), content = content)
    }
}

private const val ARRIVAL_BANNER_MILLIS = 6_000L
private const val HAZARD_POLL_MILLIS = 4_000L

private fun hazardMarker(hazard: NativeOsmHazard): NativeMapPointOverlayMarker =
    NativeMapPointOverlayMarker(
        id = when (hazard.kind) {
            NativeOsmHazardKind.TrafficLight -> "osm-light-${hazard.id}"
            NativeOsmHazardKind.Crosswalk -> "osm-crossing-${hazard.id}"
            NativeOsmHazardKind.SpeedBump -> "osm-bump-${hazard.id}"
        },
        point = NativeMapPoint(hazard.latitude, hazard.longitude),
        kind = when (hazard.kind) {
            NativeOsmHazardKind.TrafficLight -> NativeMapPointOverlayKind.TrafficLight
            NativeOsmHazardKind.Crosswalk -> NativeMapPointOverlayKind.Crosswalk
            NativeOsmHazardKind.SpeedBump -> NativeMapPointOverlayKind.SpeedBump
        },
    )

private fun speedCameraMarker(camera: NativeOsmSpeedCamera): NativeMapPointOverlayMarker =
    NativeMapPointOverlayMarker(
        id = "osm-camera-${camera.id}",
        point = NativeMapPoint(camera.latitude, camera.longitude),
        kind = NativeMapPointOverlayKind.OsmSpeedCamera,
    )

private fun effectiveThemeId(
    selected: RoadstrThemeId,
    autoDarkEnabled: Boolean,
    systemDark: Boolean,
): RoadstrThemeId {
    val dark = if (autoDarkEnabled) systemDark else selected.dark
    val bitcoin = selected == RoadstrThemeId.LightBitcoin || selected == RoadstrThemeId.DarkBitcoin
    return when {
        bitcoin && dark -> RoadstrThemeId.DarkBitcoin
        bitcoin -> RoadstrThemeId.LightBitcoin
        dark -> RoadstrThemeId.DarkNostr
        else -> RoadstrThemeId.LightNostr
    }
}

private fun cursorStyle(value: NativeSettingsCursorStyle): NativeMapCursorStyle = when (value) {
    NativeSettingsCursorStyle.Arrow -> NativeMapCursorStyle.Arrow
    NativeSettingsCursorStyle.Formula1 -> NativeMapCursorStyle.Formula1
    NativeSettingsCursorStyle.Suv -> NativeMapCursorStyle.Suv
    NativeSettingsCursorStyle.Racing -> NativeMapCursorStyle.Racing
    NativeSettingsCursorStyle.Electric -> NativeMapCursorStyle.Electric
    NativeSettingsCursorStyle.City -> NativeMapCursorStyle.City
    NativeSettingsCursorStyle.Classic500 -> NativeMapCursorStyle.Classic500
}

private fun cursorColor(value: NativeSettingsCursorColor): Long = when (value) {
    NativeSettingsCursorColor.Violet -> 0xFF8B3DFF
    NativeSettingsCursorColor.Indigo -> 0xFF5856D6
    NativeSettingsCursorColor.Blue -> 0xFF0A84FF
    NativeSettingsCursorColor.Green -> 0xFF34C759
    NativeSettingsCursorColor.Yellow -> 0xFFFFCC00
    NativeSettingsCursorColor.Orange -> 0xFFFF9500
    NativeSettingsCursorColor.Red -> 0xFFFF3B30
}

private fun submitNavigationFix(
    activeNavigationSession: NativeActiveNavigationSession,
    fix: NativeShellGpsFix,
    headingDegrees: Double,
) {
    activeNavigationSession.submitFix(
        sequence = fix.sequence,
        point = fix.point,
        speedMetersPerSecond = fix.speedMetersPerSecond,
        altitudeMeters = fix.altitudeMeters,
        accuracyMeters = fix.accuracyMeters,
        headingDegrees = headingDegrees,
    )
}

/**
 * Dormant native UI boundary used to prove Compose and MapLibre packaging.
 *
 * It owns no storage, sensor or migration adapter. The production package does
 * not launch it; the separate road-test APK can inject a value-only GPS feed
 * and host it directly without Flutter. Live journey providers can only enter
 * through the explicit value-only gateway; the production canary injects none.
 * Product screens replace this boundary incrementally after their parity gates
 * are green.
 */
/** Panel heights closer than this share one camera fit. */
private const val ROUTE_FIT_INSET_BUCKET_PX = 32

@Composable
fun NativeRoadstrShell(
    mode: NativeShellMode = NativeShellMode.Canary,
    gpsSnapshot: NativeShellGpsSnapshot = NativeShellGpsSnapshot.Disabled,
    journeyGateway: NativeShellJourneyGateway? = null,
    voiceGateway: NativeVoiceGateway? = null,
    onGpsAction: () -> Unit = {},
    /** Asks the GPS owner to re-read the permission and the device's location switch. */
    onGpsRecheck: () -> Unit = {},
    onLocationIntervalChanged: (Long) -> Unit = {},
    performanceDiagnosticsEnabled: Boolean = false,
    onPerformanceDiagnostic: (String) -> Unit = {},
    identityGateway: NativeIdentityGateway? = null,
    onAmberLogin: (Long) -> Unit = {},
    onOpenExternal: (String) -> Unit = {},
    searchSpeechTranscript: NativeSearchSpeechTranscript? = null,
    onSearchSpeechRequested: () -> Unit = {},
    speechGateway: NativeSpeechGateway? = null,
    onboardingCompleted: Boolean = false,
    onOnboardingCompleted: () -> Unit = {},
    initialParking: NativeParkingPosition? = null,
    onParkingChanged: (NativeParkingPosition?) -> Unit = {},
    initialRouteHistory: List<NativeRouteHistoryEntry> = emptyList(),
    onRouteHistoryChanged: (List<NativeRouteHistoryEntry>) -> Unit = {},
    initialSavedRoutes: List<NativeSavedRoute> = emptyList(),
    onSavedRoutesChanged: (List<NativeSavedRoute>) -> Boolean = { true },
    initialSavedTransitJourneys: List<NativeSavedTransitJourney> = emptyList(),
    onSavedTransitJourneysChanged: (List<NativeSavedTransitJourney>) -> Boolean = { true },
    initialWebSearch: WebDiscoverySettings = WebDiscoverySettings(),
    onWebSearchChanged: (WebDiscoverySettings) -> Unit = {},
    /** Where web pages open: the user's browser, or the optional in-app browser. */
    webBrowser: WebBrowserHost? = null,
    initialFavorites: List<NativeSavedPlace> = emptyList(),
    onFavoritesChanged: (List<NativeSavedPlace>) -> Unit = {},
    initialSettings: NativeSettingsInput = NativeSettingsInput(),
    onSettingsChanged: (NativeSettingsInput) -> Unit = {},
    journeySnapshot: JourneySnapshot? = null,
    journeySyncSnapshot: JourneySyncSnapshot? = null,
    onJourneyClear: () -> Unit = {},
    onJourneyUnlocksSeen: () -> Unit = {},
    onJourneySync: () -> Unit = {},
    offlinePackagesGateway: NativeOfflinePackagesGateway? = null,
    onNwcChanged: (String) -> Boolean = { false },
    /** Stores the routing API key protected; an empty value removes it. False if it could not be stored. */
    onRoutingKeyChanged: (String) -> Boolean = { false },
    hazardService: NativeOsmHazardService? = null,
    speedCameraService: NativeOsmSpeedCameraService? = null,
    ztlService: NativeZtlService? = null,
    nostr: NativeShellNostr? = null,
    /** The optional MeshCore radio support; null where the build has none. */
    mesh: NativeShellMesh? = null,
    /**
     * Owner of the trip sessions. When the host passes one, a trip is moved along, spoken and rerouted
     * by it, with or without this screen; without one the shell keeps its own sessions and does that itself.
     */
    navigationHost: NativeNavigationHost? = null,
    /** Process-owned transit guidance; when present it advances outside the Compose lifecycle. */
    transitNavigationHostSession: NativeTransitNavigationSession? = null,
    /** Latest explicit JSON destination delivered by the Android launcher. */
    externalRequest: NativeExternalRequest? = null,
    onExternalRequestConsumed: (Long) -> Unit = {},
) {
    val settingsSession = remember(initialSettings) { NativeSettingsSession(initialSettings) }
    val settingsState by settingsSession.state.collectAsState()
    val performanceProfile = settingsState.values.performanceProfile
    val performanceDiagnostics = remember { NativePerformanceDiagnostics() }
    LaunchedEffect(settingsState.status, settingsState.values) {
        if (settingsState.status == NativeSettingsStatus.Ready) {
            onSettingsChanged(settingsState.values)
        }
    }
    val themeId = effectiveThemeId(
        selected = settingsState.values.themeId,
        autoDarkEnabled = settingsState.values.autoDarkEnabled,
        systemDark = isSystemInDarkTheme(),
    )
    val baseContext = LocalContext.current
    // Kept before the language override below: createConfigurationContext returns a plain
    // Context, so `LocalContext.current as? Activity` is null once a language is chosen, and
    // FLAG_SECURE, keep-screen-on, the brightness floor and status-bar colours silently stop.
    val hostActivity = remember(baseContext) { baseContext.findActivity() }
    val baseConfiguration = LocalConfiguration.current
    val localizedContext = remember(baseContext, baseConfiguration, settingsState.values.languageCode) {
        val language = settingsState.values.languageCode
        if (language == null) {
            baseContext
        } else {
            val localizedConfiguration = Configuration(baseConfiguration).apply {
                setLocale(Locale.forLanguageTag(language))
            }
            baseContext.createConfigurationContext(localizedConfiguration)
        }
    }
    CompositionLocalProvider(
        LocalContext provides localizedContext,
        LocalConfiguration provides localizedContext.resources.configuration,
    ) {
    RoadstrTheme(themeId = themeId) {
        val view = LocalView.current
        val context = LocalContext.current
        val configuration = LocalConfiguration.current
        val density = LocalDensity.current
        val screenHeightPixels = LocalWindowInfo.current.containerSize.height.toDouble()
        val routePanelBottomInsetPixels = with(density) { 390.dp.roundToPx() }
            .coerceAtMost((screenHeightPixels * 0.55).toInt())
        // The route sheet changes height (stops, alternatives, avoidance), so
        // the framing follows the measured panel instead of a fixed guess:
        // the route is centred in the map that is actually visible.
        var routePanelHeightPixels by remember { mutableIntStateOf(0) }
        val routeFitBottomInsetPixels = if (routePanelHeightPixels > 0) {
            (routePanelHeightPixels + with(density) { 20.dp.roundToPx() })
                .coerceAtMost((screenHeightPixels * 0.8).toInt())
        } else {
            routePanelBottomInsetPixels
        }
        val routeFitTopInsetPixels = WindowInsets.statusBars.getTop(density) +
            with(density) { 56.dp.roundToPx() }
        SideEffect {
            val activity = hostActivity ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(activity.window, view)
            controller.isAppearanceLightStatusBars = !themeId.dark
            controller.isAppearanceLightNavigationBars = !themeId.dark
        }
        val shellDescription = stringResource(
            when (mode) {
                NativeShellMode.Canary -> R.string.native_shell_description
                NativeShellMode.RoadTest -> R.string.native_road_test_description
                NativeShellMode.App -> R.string.native_app_description
            },
        )
        val palette = RoadstrThemeTokens.palette(themeId)
        val routeSession = navigationHost?.routeSession ?: remember { NativeRouteOverlaySession(themeId.accentArgb) }
        val routePlanningSession = remember(routeSession) {
            NativeRoutePlanningSession(routeSession)
        }
        val routePlanningState by routePlanningSession.state.collectAsState()
        LaunchedEffect(routeSession, themeId.accentArgb) {
            routeSession.updateAccent(themeId.accentArgb)
        }
        val routeState by routeSession.state.collectAsState()
        val transitSession = remember {
            NativeTransitOverlaySession(
                initialAccentArgb = palette.accentArgb,
                initialTextSecondaryArgb = palette.textSecondaryArgb,
            )
        }
        LaunchedEffect(transitSession, palette.accentArgb, palette.textSecondaryArgb) {
            transitSession.updateTheme(palette.accentArgb, palette.textSecondaryArgb)
        }
        val transitState by transitSession.state.collectAsState()
        val transitJourneySession = remember(transitSession) {
            NativeTransitJourneySession(
                overlaySession = transitSession,
                initialAccentArgb = palette.accentArgb,
            )
        }
        LaunchedEffect(transitJourneySession, palette.accentArgb, settingsState.values.imperialUnits) {
            transitJourneySession.updatePresentation(
                accentArgb = palette.accentArgb,
                imperial = settingsState.values.imperialUnits,
            )
        }
        val transitUiState by transitJourneySession.state.collectAsState()
        val transitNavigationSession = transitNavigationHostSession ?: remember { NativeTransitNavigationSession() }
        val transitNavigationState by transitNavigationSession.state.collectAsState()
        LaunchedEffect(transitNavigationHostSession, transitNavigationState.active) {
            if (transitNavigationHostSession == null || !transitNavigationState.active) return@LaunchedEffect
            val itinerary = transitNavigationSession.itinerarySnapshot() ?: return@LaunchedEffect
            val providerId = itinerary.id?.providerId
                ?: itinerary.transitLegs.firstNotNullOfOrNull { it.tripId?.providerId ?: it.routeId?.providerId }
                ?: "transit"
            val revision = transitNavigationState.revision.coerceAtLeast(0L)
            val label = itinerary.legs.lastOrNull()?.toName
            if (transitJourneySession.begin(revision, label)) {
                transitJourneySession.submitPlan(
                    revision,
                    app.roadstr.core.network.TransitParsedPlan(
                        itineraries = listOf(itinerary),
                        provider = app.roadstr.core.network.TransitProvider(providerId, providerId, null),
                        searchedAt = java.time.Instant.now(),
                        origin = null,
                        destination = null,
                        requestedDeparture = itinerary.startTime,
                    ),
                    label,
                )
            }
        }
        val transitAlternativeOverlay = remember {
            NativeTransitOverlaySession(
                initialAccentArgb = palette.accentArgb,
                initialTextSecondaryArgb = palette.textSecondaryArgb,
            )
        }
        val transitAlternativeSession = remember(transitAlternativeOverlay) {
            NativeTransitJourneySession(
                overlaySession = transitAlternativeOverlay,
                initialAccentArgb = palette.accentArgb,
            )
        }
        val transitAlternativeState by transitAlternativeSession.state.collectAsState()
        // The transit sheets and transit guidance own the screen like the road planner does.
        val transitOwnsScreen = transitUiState.status != app.roadstr.feature.transit.NativeTransitUiStatus.Hidden ||
            transitAlternativeState.status != app.roadstr.feature.transit.NativeTransitUiStatus.Hidden ||
            transitNavigationState.active
        var transitReplanRevision by remember { mutableLongStateOf(-1L) }
        var transitUpdateJob by remember { mutableStateOf<Job?>(null) }
        LaunchedEffect(transitAlternativeSession, palette.accentArgb, settingsState.values.imperialUnits) {
            transitAlternativeSession.updatePresentation(
                accentArgb = palette.accentArgb,
                imperial = settingsState.values.imperialUnits,
            )
        }
        DisposableEffect(transitNavigationSession) {
            onDispose { transitUpdateJob?.cancel() }
        }
        var transitMode by remember { mutableStateOf(NativeTransitTransportMode.Transit) }
        val cameraSession = remember { NativeMapCameraSession() }
        val cameraState by cameraSession.state.collectAsState()
        // The bearing the map is really drawn at: the compass needle reads north from it.
        val mapBearingDegrees = remember { mutableFloatStateOf(0f) }
        val orientationToast = remember { arrayOfNulls<Toast>(1) }
        val toggleMapOrientation: (Boolean) -> Unit = { navigating ->
            val headingUp = cameraSession.toggleOrientation(
                navigating = navigating,
                screenHeightPixels = screenHeightPixels,
                nowMillis = SystemClock.elapsedRealtime(),
            )
            // Standing still, or already heading north, the map barely moves: say which mode is
            // on. Not during a trip, where the message would sit on the arrival time.
            orientationToast[0]?.cancel()
            if (!navigating) {
                orientationToast[0] = Toast.makeText(
                    context,
                    if (headingUp) R.string.native_map_heading_up else R.string.native_map_north_up,
                    Toast.LENGTH_SHORT,
                ).also(Toast::show)
            }
        }
        // The planner revision a tap on “My location” is waiting for a position for.
        var myLocationRequest by remember { mutableStateOf<Long?>(null) }
        val cursorSession = remember { NativeMapCursorSession() }
        val cursorState by cursorSession.state.collectAsState()
        val pointOverlaySession = remember { NativeMapPointOverlaySession() }
        val pointOverlayState by pointOverlaySession.state.collectAsState()
        var parkingPosition by remember { mutableStateOf(initialParking) }
        var favorites by remember(initialFavorites) { mutableStateOf(initialFavorites) }
        var trafficLights by remember { mutableStateOf<List<NativeOsmHazard>>(emptyList()) }
        var crossingHazards by remember { mutableStateOf<List<NativeOsmHazard>>(emptyList()) }
        var speedCameras by remember { mutableStateOf<List<NativeOsmSpeedCamera>>(emptyList()) }
        var ztlSnapshot by remember { mutableStateOf(NativeZtlSnapshot()) }
        val latestFix by rememberUpdatedState(gpsSnapshot.fix)
        // The service decides whether a refetch is due (moved far enough, or
        // data too old), so this only has to ask now and then. A plain effect
        // keyed on the fix would be cancelled by the next fix half a second
        // later, and no request would ever complete.
        LaunchedEffect(hazardService, settingsState.values.showTrafficLights) {
            val service = hazardService
            if (service == null || !settingsState.values.showTrafficLights) {
                trafficLights = emptyList()
                return@LaunchedEffect
            }
            while (true) {
                latestFix?.let { fix ->
                    trafficLights = service.trafficLights(
                        GeoPoint(fix.point.latitude, fix.point.longitude),
                    )
                }
                delay(HAZARD_POLL_MILLIS)
            }
        }
        LaunchedEffect(hazardService, settingsState.values.showCrosswalks) {
            val service = hazardService
            if (service == null || !settingsState.values.showCrosswalks) {
                crossingHazards = emptyList()
                return@LaunchedEffect
            }
            while (true) {
                latestFix?.let { fix ->
                    crossingHazards = service.crossingsAndBumps(
                        GeoPoint(fix.point.latitude, fix.point.longitude),
                    )
                }
                delay(HAZARD_POLL_MILLIS)
            }
        }
        // Speed cameras are the OSM baseline already present in the Flutter
        // line. They are independent of the denser crossing overlays and are
        // therefore fetched with their own bounded cache.
        LaunchedEffect(speedCameraService) {
            val service = speedCameraService
            if (service == null) {
                speedCameras = emptyList()
                return@LaunchedEffect
            }
            while (true) {
                latestFix?.let { fix ->
                    speedCameras = service.update(
                        GeoPoint(fix.point.latitude, fix.point.longitude),
                    )
                }
                delay(HAZARD_POLL_MILLIS)
            }
        }
        LaunchedEffect(ztlService) {
            val service = ztlService
            if (service == null) {
                ztlSnapshot = NativeZtlSnapshot()
                return@LaunchedEffect
            }
            while (true) {
                latestFix?.let { fix ->
                    ztlSnapshot = service.update(GeoPoint(fix.point.latitude, fix.point.longitude))
                }
                delay(HAZARD_POLL_MILLIS)
            }
        }
        val searchSession = remember { NativeSearchSession(initialImperial = settingsState.values.imperialUnits) }
        val searchState by searchSession.state.collectAsState()
        val journeyScope = rememberCoroutineScope()
        val transitStopBoardSession = remember { NativeTransitStopBoardSession() }
        val transitStopBoardState by transitStopBoardSession.state.collectAsState()
        var transitStopBoardJob by remember { mutableStateOf<Job?>(null) }
        val transitOperationalSession = remember { NativeTransitOperationalSession() }
        val transitOperationalState by transitOperationalSession.state.collectAsState()
        var transitOperationalJob by remember { mutableStateOf<Job?>(null) }
        val loadTransitStopBoard: (app.roadstr.core.network.TransitStopReference) -> Unit = loadBoard@{ stop ->
            val gateway = journeyGateway ?: return@loadBoard
            transitStopBoardJob?.cancel()
            val revision = transitStopBoardState.revision.coerceAtLeast(0L) + 1L
            if (!transitStopBoardSession.begin(revision, stop)) return@loadBoard
            transitStopBoardJob = journeyScope.launch {
                val result = gateway.transitDepartures(
                    stop = stop,
                    at = java.time.Instant.now(),
                    languageCode = settingsState.values.languageCode ?: Locale.getDefault().language,
                )
                transitStopBoardSession.submit(revision, result)
            }
        }
        DisposableEffect(transitStopBoardSession) {
            onDispose {
                transitStopBoardJob?.cancel()
                transitOperationalJob?.cancel()
            }
        }
        var offlinePackagesVisible by remember { mutableStateOf(false) }
        var journeyVisible by remember { mutableStateOf(false) }
        var journeyCatalogVisible by remember { mutableStateOf(false) }
        var publicBadgeStates by remember(nostr?.badgeIssuerPubkey) {
            mutableStateOf<Map<String, JourneyPublicBadgeState>>(emptyMap())
        }
        var offlinePackagesState by remember(offlinePackagesGateway) {
            mutableStateOf(
                NativeOfflinePackagesSnapshot(
                    installed = offlinePackagesGateway?.installed().orEmpty(),
                    availableBytes = offlinePackagesGateway?.availableBytes() ?: 0L,
                ),
            )
        }
        var offlineDownloadJob by remember { mutableStateOf<Job?>(null) }
        var offlineProviderRefreshKey by remember { mutableStateOf(0) }
        LaunchedEffect(offlinePackagesVisible, offlinePackagesState.provider, offlineProviderRefreshKey) {
            if (!offlinePackagesVisible) {
                offlineDownloadJob?.cancel()
                offlineDownloadJob = null
                offlinePackagesState = offlinePackagesState.copy(
                    busyPackageId = null,
                    progress = 0.0,
                    progressReceivedBytes = 0L,
                    progressTotalBytes = 0L,
                    activeArtifactLabel = null,
                )
            } else if (offlinePackagesState.provider == OfflineMapProvider.Geofabrik) {
                val gateway = offlinePackagesGateway ?: return@LaunchedEffect
                offlinePackagesState = offlinePackagesState.copy(
                    busyPackageId = "provider-catalog",
                    messageResource = null,
                )
                val result = runCatching { gateway.loadProvider(OfflineMapProvider.Geofabrik) }
                result.exceptionOrNull()?.let { failure ->
                    // Debug builds only, like every other diagnostic: a release build writes nothing
                    // to the system log, where a bug report or an adb session would pick it up.
                    val debuggable = context.applicationInfo.flags and
                        android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0
                    if (debuggable) Log.e("RoadstrOffline", "Geofabrik catalog refresh failed", failure)
                }
                val catalog = result.getOrNull()
                offlinePackagesState = offlinePackagesState.copy(
                    busyPackageId = null,
                    catalogRoot = catalog?.root ?: OfflineGeographicCatalog.world(),
                    manifest = catalog?.manifest,
                    providerLoadedFromCache = catalog?.loadedFromCache == true,
                    messageResource = if (result.isFailure) R.string.native_offline_download_failed else null,
                )
            }
        }
        var speedLimitJob by remember { mutableStateOf<Job?>(null) }
        val identityState = identityGateway?.state?.collectAsState()?.value ?: NativeIdentitySnapshot()
        var profileMetadata by remember(identityState.pubkeyHex) {
            mutableStateOf<NativeProfileMetadata?>(null)
        }
        LaunchedEffect(identityState.pubkeyHex, identityGateway) {
            profileMetadata = identityState.pubkeyHex?.let { pubkey ->
                identityGateway?.fetchProfileMetadata(pubkey)
            }
        }
        var bunkerDialogVisible by remember { mutableStateOf(false) }
        var bunkerInput by remember { mutableStateOf("") }
        var bunkerBusy by remember { mutableStateOf(false) }
        var bunkerMessage by remember { mutableStateOf<Int?>(null) }
        // Read once, and kept across a rotation: the notice that a private-key login was not carried over.
        var loginNoticeVisible by rememberSaveable { mutableStateOf(identityGateway?.consumeLoginNotice() == true) }
        var routingKeyPrompt by remember { mutableStateOf<NativeShellPrompt?>(null) }
        var nwcDialogVisible by remember { mutableStateOf(false) }
        var nwcInput by remember { mutableStateOf("") }
        var nwcError by remember { mutableStateOf(false) }
        val journeyLanguage = settingsState.values.languageCode
            ?: configuration.locales[0].language
        // The places the latest natural-language search found, pinned on the map, and the
        // end of the current trip for "near my destination".
        var discovery by remember { mutableStateOf(NativeDiscoverySnapshot.Empty) }
        var tripDestination by remember { mutableStateOf<SearchResponsePoint?>(null) }
        // The average seconds per metre of the route on the map, for "open when I get there".
        var tripPace by remember { mutableStateOf<Double?>(null) }
        // What the user chose about web results; the host keeps it (the address, encrypted).
        var webSettings by remember { mutableStateOf(initialWebSearch) }
        var webPanelVisible by remember { mutableStateOf(false) }
        var webStatus by remember { mutableStateOf<NativeWebSearchStatus>(NativeWebSearchStatus.Idle) }
        var webEditCount by remember { mutableIntStateOf(0) }
        val browserState = webBrowser?.state?.collectAsState()?.value ?: WebBrowserState()
        val updateWebSettings: (WebDiscoverySettings) -> Unit = { next ->
            webSettings = next
            // A result about the old address must not stay on screen next to the new one.
            webEditCount += 1
            webStatus = NativeWebSearchStatus.Idle
            onWebSearchChanged(next)
        }
        val journeyCoordinator = remember(
            journeyGateway,
            journeyScope,
            searchSession,
            routePlanningSession,
            transitJourneySession,
            journeyLanguage,
        ) {
            journeyGateway?.let { gateway ->
                NativeShellJourneyCoordinator(
                    gateway = gateway,
                    scope = journeyScope,
                    searchSession = searchSession,
                    routeSession = routePlanningSession,
                    transitSession = transitJourneySession,
                    languageCode = journeyLanguage,
                    // Saved places are listed in the search menu, as on the Flutter map.
                    favorites = {
                        favorites.map { place ->
                            NativeSearchFavorite(
                                label = place.label,
                                address = place.address,
                                position = SearchResponsePoint(place.point.latitude, place.point.longitude),
                            )
                        }
                    },
                    destination = { tripDestination },
                    onDiscovery = { revision, places ->
                        discovery = NativeDiscoverySnapshot(revision, places)
                    },
                    webSettings = { webSettings },
                    routeAhead = {
                        routeState.snapshot.activeRuns.flatMap { run ->
                            run.points.map { GeoPoint(it.latitude, it.longitude) }
                        }
                    },
                    routePace = { tripPace },
                )
            }
        }
        DisposableEffect(journeyCoordinator) {
            onDispose { journeyCoordinator?.close() }
        }
        LaunchedEffect(searchSpeechTranscript?.revision, journeyCoordinator) {
            val transcript = searchSpeechTranscript ?: return@LaunchedEffect
            if (searchState.status != NativeSearchUiStatus.Hidden && transcript.text.isNotBlank()) {
                journeyCoordinator?.updateSearchQuery(transcript.text)
            }
        }
        val myLocationLabel = stringResource(R.string.native_route_my_location)
        val gpsSearchPoint = gpsSnapshot.fix?.point?.let { point ->
            SearchResponsePoint(point.latitude, point.longitude)
        }
        val hasGpsFix = gpsSearchPoint != null
        LaunchedEffect(hasGpsFix, myLocationLabel, routePlanningState.revision) {
            routePlanningSession.syncGps(hasGpsFix, myLocationLabel)
        }
        LaunchedEffect(routePlanningState.status, routePlanningState.revision) {
            val requested = myLocationRequest ?: return@LaunchedEffect
            if (
                routePlanningState.status != NativeRoutePlanningStatus.Planner ||
                routePlanningState.revision != requested
            ) {
                myLocationRequest = null
            }
        }
        // A map link the user confirmed inside a page becomes the destination, as a tap on the map would.
        DisposableEffect(webBrowser, journeyCoordinator, gpsSearchPoint, myLocationLabel) {
            webBrowser?.onDestination = { latitude, longitude ->
                webBrowser.close()
                journeyCoordinator?.selectDestination(
                    label = String.format(java.util.Locale.ROOT, "%.5f, %.5f", latitude, longitude),
                    point = SearchResponsePoint(latitude, longitude),
                    gpsPoint = gpsSearchPoint,
                    myLocationLabel = myLocationLabel,
                )
            }
            onDispose { webBrowser?.onDestination = null }
        }
        // What a page says about its own place is judged against the current search.
        DisposableEffect(webBrowser, journeyCoordinator) {
            webBrowser?.pageResolver = { page, structured -> journeyCoordinator?.pagePlace(page, structured) }
            onDispose { webBrowser?.pageResolver = null }
        }
        val voiceRuntimeState = voiceGateway?.state?.collectAsState()?.value
        val speechRuntimeState = speechGateway?.state?.collectAsState()?.value
        val voiceLanguage = journeyLanguage
        val transitVoiceApproachStop = stringResource(R.string.native_transit_voice_approach_stop)
        val transitVoicePrepareBoard = stringResource(R.string.native_transit_voice_prepare_board)
        val transitVoiceConnection = stringResource(R.string.native_transit_voice_connection)
        val transitVoiceContinueWalk = stringResource(R.string.native_transit_voice_continue_walk)
        val transitVoiceArrived = stringResource(R.string.native_transit_voice_arrived)
        val transitDestinationFallback = stringResource(R.string.native_transit_destination)
        val transitVoiceTakeLine = stringResource(
            R.string.native_transit_voice_take_line,
            transitNavigationState.voiceCue?.line.orEmpty(),
        )
        val transitVoiceAlight = stringResource(
            R.string.native_transit_voice_alight,
            transitNavigationState.voiceCue?.stopName.orEmpty(),
        )
        LaunchedEffect(
            voiceGateway,
            voiceLanguage,
            settingsState.values.voiceGender,
            settingsState.values.voiceSpeedStage,
            settingsState.values.voiceVolume,
        ) {
            voiceGateway?.configure(
                languageCode = voiceLanguage,
                gender = when (settingsState.values.voiceGender) {
                    NativeSettingsVoiceGender.Female -> NativeVoiceGender.Female
                    NativeSettingsVoiceGender.Male -> NativeVoiceGender.Male
                },
                speed = NativeVoiceCatalog.speedForStage(settingsState.values.voiceSpeedStage),
                volume = settingsState.values.voiceVolume,
            )
        }
        LaunchedEffect(routePlanningState.status, settingsState.values.voiceEnabled, voiceGateway) {
            if (
                routePlanningState.status == NativeRoutePlanningStatus.Alternatives &&
                settingsState.values.voiceEnabled
            ) {
                voiceGateway?.prewarmStart()
            }
        }
        LaunchedEffect(speechRuntimeState) {
            // Read the session, not the composed copy: the voice effect below may have just
            // refreshed it in this same frame, and this one must not undo that.
            val current = settingsSession.state.value
            if (current.status != NativeSettingsStatus.Ready) return@LaunchedEffect
            settingsSession.refresh(current.revision, current.values.withSpeech(speechRuntimeState))
        }
        LaunchedEffect(voiceRuntimeState) {
            if (settingsState.status != NativeSettingsStatus.Ready) return@LaunchedEffect
            val voiceState = voiceRuntimeState ?: return@LaunchedEffect
            settingsSession.refresh(
                settingsSession.state.value.revision,
                settingsSession.state.value.values.copy(
                    voiceModelStatus = when (voiceState.status) {
                        NativeVoiceRuntimeStatus.MissingAssets,
                        NativeVoiceRuntimeStatus.Failed,
                        -> NativeSettingsVoiceModelStatus.NotDownloaded
                        NativeVoiceRuntimeStatus.Downloading -> NativeSettingsVoiceModelStatus.Downloading
                        NativeVoiceRuntimeStatus.Ready,
                        NativeVoiceRuntimeStatus.Speaking,
                        -> NativeSettingsVoiceModelStatus.Ready
                    },
                    voiceDownloadProgress = voiceState.downloadFraction,
                    voiceGenderChoiceAvailable = NativeVoiceCatalog.selection(
                        voiceLanguage,
                        NativeVoiceGender.Male,
                    )?.genderChoiceAvailable ?: false,
                ),
            )
        }
        val showSettings = {
            val voiceState = voiceRuntimeState
            val revision = settingsState.revision + 1L
            if (settingsSession.reopen(revision)) {
                settingsSession.refresh(
                    revision = revision,
                    input = settingsSession.state.value.values.copy(
                        favoritesCount = favorites.size,
                        favoritePlaces = favorites.map { NativeSettingsFavorite(it.label, it.address) },
                        syncIdentityAvailable = identityGateway?.let { identityState.loggedIn } == true,
                        voiceModelStatus = when (voiceState?.status) {
                            NativeVoiceRuntimeStatus.Downloading -> NativeSettingsVoiceModelStatus.Downloading
                            NativeVoiceRuntimeStatus.Ready,
                            NativeVoiceRuntimeStatus.Speaking,
                            -> NativeSettingsVoiceModelStatus.Ready
                            NativeVoiceRuntimeStatus.MissingAssets,
                            NativeVoiceRuntimeStatus.Failed,
                            null,
                            -> NativeSettingsVoiceModelStatus.NotDownloaded
                        },
                        voiceDownloadProgress = voiceState?.downloadFraction ?: 0.0,
                    ).withSpeech(speechRuntimeState),
                )
            }
            Unit
        }
        val placeSession = remember { NativePlaceSession() }
        val placeState by placeSession.state.collectAsState()
        val showSearchPlace: (String, String?, SearchResponsePoint, String?) -> Unit = { label, address, point, openingHours ->
            val revision = placeSession.state.value.revision.coerceAtLeast(0L) + 1L
            if (placeSession.begin(revision, point, address = address, name = label)) {
                journeyCoordinator?.closeSearchForPlace()
                // First reveal the spatial relationship with the current fix,
                // then land smoothly on the selected POI above its place card.
                journeyScope.launch {
                    val destination = NativeMapPoint(point.latitude, point.longitude)
                    val origin = gpsSnapshot.fix?.point
                    if (origin != null) {
                        cameraSession.fitRoute(
                            points = listOf(origin, destination),
                            nowMillis = SystemClock.elapsedRealtime(),
                            bottomInsetPixels = routePanelBottomInsetPixels,
                        )
                        delay(460)
                    }
                    cameraSession.focus(destination, SystemClock.elapsedRealtime())
                }
                // Search already supplied the label/address. Enrich Wikipedia
                // by text so this flow does not disclose another exact point.
                journeyScope.launch {
                    val article = runCatching {
                        journeyGateway?.wikipediaArticle(label, voiceLanguage)
                    }.getOrNull()
                    placeSession.submit(
                        revision = revision,
                        article = article,
                        address = address,
                        wikiQuery = label,
                        openingHours = openingHours,
                        closedOnArrival = journeyCoordinator
                            ?.closedOnArrival(openingHours, point, gpsSearchPoint) ?: { false },
                    )
                }
            }
        }
        // A point on the map, from a tap or from "What's here?": the address and
        // opening hours from the reverse lookup, then a short Wikipedia
        // description found by the place's name, so the exact spot is never sent
        // to Wikipedia.
        val inspectPlace: (NativeMapPoint) -> Unit = { mapPoint ->
            val revision = placeSession.state.value.revision.coerceAtLeast(0L) + 1L
            val point = SearchResponsePoint(mapPoint.latitude, mapPoint.longitude)
            if (placeSession.begin(revision, point)) {
                journeyScope.launch {
                    val detail = runCatching {
                        journeyGateway?.reverseGeocode(point = point, languageCode = voiceLanguage)
                    }.getOrNull()
                    // Only a real place gets a description: for a plain address the
                    // query is the neighbourhood, and its article would mislead.
                    val article = detail?.wikiQuery?.takeIf { detail.poiName != null }?.let { query ->
                        runCatching { journeyGateway?.wikipediaArticle(query, voiceLanguage) }.getOrNull()
                    }
                    placeSession.submit(
                        revision = revision,
                        article = article,
                        address = detail?.display,
                        wikiQuery = detail?.wikiQuery,
                        openingHours = detail?.openingHours,
                        closedOnArrival = journeyCoordinator
                            ?.closedOnArrival(detail?.openingHours, point, gpsSearchPoint) ?: { false },
                    )
                }
            }
        }
        // Results of a natural-language search open a sheet with the facts OpenStreetMap
        // already gave (hours, phone, website, cuisine), not a second lookup.
        var fittedDiscoveryRevision by remember { mutableStateOf(-1L) }
        val showDiscoveryPlace: (RoadstrPlace) -> Unit = { place ->
            fittedDiscoveryRevision = discovery.revision
            val revision = placeSession.state.value.revision.coerceAtLeast(0L) + 1L
            val point = SearchResponsePoint(place.position.latitude, place.position.longitude)
            val title = DiscoveryPresentation.title(place, voiceLanguage)
            if (placeSession.begin(revision, point, address = place.address ?: title)) {
                journeyCoordinator?.closeSearchForPlace()
                journeyScope.launch {
                    cameraSession.focus(NativeMapPoint(point.latitude, point.longitude), SystemClock.elapsedRealtime())
                }
                placeSession.submit(
                    revision = revision,
                    details = DiscoveryPresentation.details(place, voiceLanguage),
                    address = place.address ?: title,
                    openingHours = place.openingHours,
                    closedOnArrival = journeyCoordinator
                        ?.closedOnArrival(place.openingHours, point, gpsSearchPoint) ?: { false },
                )
            }
        }
        var parkingPanelVisible by remember { mutableStateOf(false) }
        // The routes the driver started, kept by the host encrypted on the device.
        var routeHistory by remember { mutableStateOf(initialRouteHistory) }
        var historyVisible by remember { mutableStateOf(false) }
        val updateRouteHistory: (List<NativeRouteHistoryEntry>) -> Unit = { next ->
            routeHistory = next
            onRouteHistoryChanged(next)
        }
        var savedRoutes by remember(initialSavedRoutes) { mutableStateOf(initialSavedRoutes) }
        var savedRoutesVisible by remember { mutableStateOf(false) }
        var savedTransitJourneys by remember(initialSavedTransitJourneys) {
            mutableStateOf(initialSavedTransitJourneys)
        }
        var savedTransitVisible by remember { mutableStateOf(false) }
        var selectedSavedTransit by remember { mutableStateOf<NativeSavedTransitJourney?>(null) }
        var savedTransitVerifyJob by remember { mutableStateOf<Job?>(null) }
        var editingSavedRoute by remember { mutableStateOf<NativeSavedRoute?>(null) }
        var saveRouteDialogVisible by remember { mutableStateOf(false) }
        var renameSavedRoute by remember { mutableStateOf<NativeSavedRoute?>(null) }
        var savedRouteName by remember { mutableStateOf("") }
        var startingSavedRoute by remember { mutableStateOf(false) }
        val updateSavedRoutes: (List<NativeSavedRoute>) -> Boolean = { next ->
            val stored = onSavedRoutesChanged(next)
            if (stored) savedRoutes = next
            stored
        }
        val updateSavedTransit: (List<NativeSavedTransitJourney>) -> Boolean = { next ->
            val stored = onSavedTransitJourneysChanged(next)
            if (stored) savedTransitJourneys = next
            stored
        }
        var contextMenuPoint by remember { mutableStateOf<NativeMapPoint?>(null) }
        val parkingLabel = stringResource(R.string.native_saved_parking_title)
        val navigateToParking: (NativeParkingPosition) -> Unit = { parking ->
            journeyCoordinator?.selectDestination(
                label = parkingLabel,
                point = SearchResponsePoint(parking.point.latitude, parking.point.longitude),
                gpsPoint = gpsSearchPoint,
                myLocationLabel = myLocationLabel,
            )
        }
        val saveParking: (NativeMapPoint) -> Unit = { point ->
            val next = NativeParkingPosition(point = point, savedAtEpochMillis = System.currentTimeMillis())
            parkingPosition = next
            onParkingChanged(next)
            Toast.makeText(context, R.string.native_parking_saved, Toast.LENGTH_SHORT).show()
        }
        val profileSession = remember { NativeProfileSession() }
        val profileState by profileSession.state.collectAsState()
        LaunchedEffect(profileState.revision, profileState.status, identityState, settingsState.values.profilePublic) {
            if (profileState.status == app.roadstr.feature.profile.NativeProfileStatus.Loading ||
                profileState.status == app.roadstr.feature.profile.NativeProfileStatus.LoggedOut
            ) {
                val pubkey = identityState.pubkeyHex
                val flavor = identityState.flavor
                if (identityState.loggedIn && pubkey != null && flavor != null) {
                    val metadata = profileMetadata ?: identityGateway?.fetchProfileMetadata(pubkey)
                    profileSession.showProfile(
                        revision = profileState.revision,
                        input = app.roadstr.feature.profile.NativeProfileInput(
                            pubkeyHex = pubkey,
                            ownProfile = true,
                            profilePublic = settingsState.values.profilePublic,
                            flavor = flavor,
                            displayName = metadata?.displayName,
                            name = metadata?.name,
                            pictureUrl = metadata?.pictureUrl,
                        ),
                        nowSeconds = System.currentTimeMillis() / 1_000L,
                    )
                } else {
                    profileSession.showLoggedOut(profileState.revision)
                }
            }
        }
        val savedPlacesSession = remember { NativeSavedPlacesSession() }
        val savedPlacesState by savedPlacesSession.state.collectAsState()
        var favoriteEditorVisible by remember { mutableStateOf(false) }
        var favoriteEditorIndex by remember { mutableStateOf<Int?>(null) }
        var favoriteEditorLabel by remember { mutableStateOf("") }
        var favoriteEditorAddress by remember { mutableStateOf("") }
        var favoriteEditorOriginalAddress by remember { mutableStateOf("") }
        var favoriteEditorError by remember { mutableStateOf(false) }
        var favoriteEditorBusy by remember { mutableStateOf(false) }
        // The editor was opened from the settings list: the saved-places sheet stays out of sight meanwhile.
        var favoriteEditorFromSettings by remember { mutableStateOf(false) }
        LaunchedEffect(favorites) {
            if (settingsState.status != NativeSettingsStatus.Ready) return@LaunchedEffect
            settingsSession.refresh(
                settingsState.revision,
                settingsState.values.copy(
                    favoritesCount = favorites.size,
                    favoritePlaces = favorites.map { NativeSettingsFavorite(it.label, it.address) },
                ),
            )
        }
        LaunchedEffect(favoriteEditorVisible) {
            if (favoriteEditorVisible || !favoriteEditorFromSettings) return@LaunchedEffect
            favoriteEditorFromSettings = false
            savedPlacesSession.hide(savedPlacesState.revision)
        }
        val activityInboxSession = remember { NativeActivityInboxSession() }
        val activityInboxState by activityInboxSession.state.collectAsState()
        val roadEventSession = remember { NativeRoadEventSession() }
        val roadEventState by roadEventSession.state.collectAsState()
        val nostrHost = rememberNativeShellNostrHost(
            nostr = nostr,
            settingsSession = settingsSession,
            roadEventSession = roadEventSession,
            identityPubkey = identityState.pubkeyHex,
            favorites = favorites,
            onMergeFavorites = { incoming ->
                favorites = NativeSavedPlacesProtocol.mergeByLabel(favorites, incoming)
                onFavoritesChanged(favorites)
                if (savedPlacesSession.state.value.status != NativeSavedPlacesStatus.Hidden) {
                    savedPlacesSession.show(
                        savedPlacesSession.state.value.revision + 1L,
                        favorites,
                        parkingPosition,
                    )
                }
            },
            currentPoint = { latestFix?.point },
        )
        // Every dialog that shows or takes a secret keeps it out of screenshots and the
        // recents thumbnail: bunker URI, NWC string, routing API key, and the nostr host's
        // secret prompts (sync passphrase, favourites export/import password, retries).
        val sensitiveDialogVisible = bunkerDialogVisible || nwcDialogVisible ||
            routingKeyPrompt?.secret == true || nostrHost?.prompt?.secret == true
        DisposableEffect(sensitiveDialogVisible, hostActivity) {
            val window = hostActivity?.window
            val secureFlag = WindowManager.LayoutParams.FLAG_SECURE
            val alreadySecure = window == null || (window.attributes.flags and secureFlag) != 0
            if (sensitiveDialogVisible && !alreadySecure) window?.addFlags(secureFlag)
            onDispose {
                if (sensitiveDialogVisible && !alreadySecure) window?.clearFlags(secureFlag)
            }
        }
        val meshHost = rememberNativeShellMeshHost(
            mesh = mesh,
            settingsSession = settingsSession,
            nostrHost = nostrHost,
            currentPoint = { latestFix?.point },
        )
        // The account's own reports and zap balance come from the relays after the
        // profile is up, so the screen opens at once and fills in.
        var myReports by remember { mutableStateOf<List<NativeRoadEvent>>(emptyList()) }
        var reportsLoadedFor by remember { mutableLongStateOf(-1L) }
        LaunchedEffect(profileState.revision, profileState.status, identityState.pubkeyHex) {
            val ownerPubkey = identityState.pubkeyHex ?: return@LaunchedEffect
            val bridge = nostrHost?.nostr ?: return@LaunchedEffect
            val reportsService = bridge.userReports ?: return@LaunchedEffect
            val snapshot = profileState
            if (snapshot.status != app.roadstr.feature.profile.NativeProfileStatus.Ready ||
                !snapshot.ownProfile ||
                reportsLoadedFor == snapshot.revision
            ) {
                return@LaunchedEffect
            }
            reportsLoadedFor = snapshot.revision
            val flavor = snapshot.flavor ?: return@LaunchedEffect
            fun input(
                reports: List<NativeRoadEvent>,
                loading: Boolean,
                balanceMsat: Long?,
            ) = app.roadstr.feature.profile.NativeProfileInput(
                pubkeyHex = ownerPubkey,
                ownProfile = true,
                // Read now, not from the snapshot taken before the relay queries: a switch
                // flipped while reports load would otherwise jump back when they arrive.
                profilePublic = profileSession.state.value.profilePublic,
                flavor = flavor,
                displayName = snapshot.displayName,
                pictureUrl = snapshot.pictureUrl,
                reports = reports.map { event ->
                    app.roadstr.feature.profile.NativeProfileReportInput(
                        id = event.id,
                        category = event.category,
                        createdAtSeconds = event.createdAt,
                        comment = event.comment,
                        confirmations = event.confirmations,
                        denials = event.denials,
                    )
                },
                reportsLoading = loading,
                balanceMsat = balanceMsat,
            )
            profileSession.showProfile(snapshot.revision, input(emptyList(), true, null), System.currentTimeMillis() / 1_000L)
            val (events, balance) = coroutineScope {
                val reports = async { reportsService.userEvents(ownerPubkey) }
                val zapped = async { bridge.zaps?.balanceMsat(ownerPubkey) }
                reports.await() to zapped.await()
            }
            myReports = events
            profileSession.showProfile(
                snapshot.revision,
                input(events, false, balance),
                System.currentTimeMillis() / 1_000L,
            )
        }
        // Every panel that prints a distance or a speed follows the units switch:
        // each session was created metric and only ever told otherwise here.
        LaunchedEffect(settingsState.values.imperialUnits) {
            val imperial = settingsState.values.imperialUnits
            routePlanningSession.updateUnits(imperial)
            searchSession.updateUnits(imperial)
            roadEventSession.updateUnits(imperial)
        }
        // One composition of everything drawn as a point: parking, OSM hazards
        // and community road reports replace each other in a single overlay.
        val roadMarkers = nostrHost?.markers.orEmpty()
        LaunchedEffect(parkingPosition, trafficLights, crossingHazards, speedCameras, roadMarkers, discovery) {
            pointOverlaySession.replace(
                revision = pointOverlayState.revision + 1L,
                markers = buildList {
                    parkingPosition?.let { add(NativeSavedPlacesProtocol.parkingMarker(it)) }
                    trafficLights.forEach { add(hazardMarker(it)) }
                    crossingHazards.forEach { add(hazardMarker(it)) }
                    speedCameras.forEach { add(speedCameraMarker(it)) }
                    addAll(roadMarkers)
                    addAll(DiscoveryPresentation.pins(discovery.places))
                },
            )
        }
        // Once the search list is closed, show every place it found.
        val searchClosed = searchState.status == NativeSearchUiStatus.Hidden
        LaunchedEffect(discovery.revision, searchClosed) {
            val places = discovery.places
            if (!searchClosed || places.isEmpty() || fittedDiscoveryRevision == discovery.revision) {
                return@LaunchedEffect
            }
            fittedDiscoveryRevision = discovery.revision
            val points = places.map { NativeMapPoint(it.place.position.latitude, it.place.position.longitude) } +
                listOfNotNull(gpsSnapshot.fix?.point)
            cameraSession.fitRoute(points, SystemClock.elapsedRealtime(), routePanelBottomInsetPixels)
        }
        val navigationHudSession = navigationHost?.hudSession ?: remember { NativeNavigationHudSession() }
        val navigationHudState by navigationHudSession.state.collectAsState()
        val activeNavigationSession = navigationHost?.session ?: remember(navigationHudSession, routeSession) {
            NativeActiveNavigationSession(navigationHudSession, routeSession)
        }
        val activeNavigationState by activeNavigationSession.state.collectAsState()
        LaunchedEffect(
            activeNavigationState.active,
            activeNavigationState.revision,
            routePlanningState.revision,
            routePlanningState.status,
            routePlanningState.selectedIndex,
        ) {
            tripPace = activeNavigationSession.averageSecondsPerMeter()
                ?: routePlanningSession.selectedRoute(routePlanningState.revision)
                    ?.let { it.totalDurationS / it.totalDistanceM }
        }
        LaunchedEffect(journeySnapshot?.newlyUnlocked) {
            val unlocked = journeySnapshot?.newlyUnlocked.orEmpty()
            if (unlocked.isNotEmpty()) {
                Toast.makeText(
                    context,
                    context.getString(R.string.native_journey_unlocked_message, unlocked.last().name),
                    Toast.LENGTH_LONG,
                ).show()
                onJourneyUnlocksSeen()
            }
        }
        LaunchedEffect(
            ztlSnapshot.revision,
            routeState.revision,
            routeState.selectedAlternativeIndex,
            activeNavigationState.revision,
        ) {
            val (revision, points) = routeSession.classificationTarget() ?: return@LaunchedEffect
            val restricted = withContext(Dispatchers.Default) { ztlSnapshot.classify(points) }
            if (activeNavigationState.active && activeNavigationState.revision == revision) {
                activeNavigationSession.updateRestrictions(revision, restricted)
            } else {
                routeSession.updateRestrictions(revision, restricted, cursorRestricted = false)
            }
        }
        val currentZtlPoint = gpsSnapshot.fix?.point?.let { GeoPoint(it.latitude, it.longitude) }
        val insideZtl = currentZtlPoint?.let(ztlSnapshot::isInside) == true
        val nearbyZtl = currentZtlPoint?.let { point ->
            if (insideZtl) null else ztlSnapshot.nearestRestrictedWay(point)
        }
        val ztlName = currentZtlPoint?.let(ztlSnapshot::nameAt) ?: nearbyZtl?.name
        val ztlAcronym = currentZtlPoint?.let { NativeZtlSnapshot.officialAcronym(it) }
        val ztlWarningKey = if (insideZtl || nearbyZtl != null) {
            "${if (insideZtl) "inside" else "near"}:${ztlName.orEmpty()}:${ztlSnapshot.revision}"
        } else {
            null
        }
        var dismissedZtlWarning by rememberSaveable { mutableStateOf<String?>(null) }
        // Screen-wake and brightness-floor policy, same as the Flutter map screens.
        val wantsScreenOn = settingsState.values.keepScreenOnAlways ||
            ((activeNavigationState.active || transitNavigationState.active) && settingsState.values.keepScreenOn)
        val brightnessFloor = settingsState.values.minimumBrightness
        DisposableEffect(wantsScreenOn, brightnessFloor) {
            val window = hostActivity?.window
            if (window != null) {
                if (wantsScreenOn) {
                    window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                } else {
                    window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                }
                window.attributes = window.attributes.also {
                    it.screenBrightness = if (brightnessFloor > 0.0) {
                        brightnessFloor.toFloat()
                    } else {
                        android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                    }
                }
            }
            onDispose {
                window?.clearFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                window?.attributes = window?.attributes?.also {
                    it.screenBrightness = android.view.WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                }
            }
        }
        // "Center on my position at launch" off: leave the map where it is until
        // the driver asks for the GPS button.
        LaunchedEffect(Unit) {
            if (!initialSettings.autoCenterOnLaunch) cameraSession.onUserGesture()
        }
        var exitNavigationDialogVisible by remember { mutableStateOf(false) }
        val stopNavigation: () -> Unit = {
            // A restored transit-only journey has no road revision (it remains -1).
            // Do not feed that sentinel into the road session's strict API when the
            // shared exit dialog is used for public transport.
            val roadStopped = activeNavigationState.active &&
                activeNavigationSession.stop(activeNavigationState.revision)
            val transitStopped = transitNavigationSession.stop()
            if (roadStopped || transitStopped) {
                journeyCoordinator?.cancelReroute()
                voiceGateway?.stop()
                if (transitStopped && transitUiState.revision >= 0) {
                    transitJourneySession.clear(transitUiState.revision)
                }
                if (transitAlternativeState.revision >= 0) {
                    transitAlternativeSession.clear(transitAlternativeState.revision)
                    transitReplanRevision = -1L
                }
                cameraSession.configure(
                    headingUp = true,
                    navigating = false,
                    zoom = NativeMapCameraSession.DEFAULT_ZOOM,
                    pitchDegrees = NativeMapCameraSession.FREE_DRIVE_PITCH,
                    screenHeightPixels = screenHeightPixels,
                )
                cameraSession.recenter(SystemClock.elapsedRealtime())
            }
            exitNavigationDialogVisible = false
        }
        LaunchedEffect(
            activeNavigationSession,
            activeNavigationState.revision,
            settingsState.values.showAltitude,
            settingsState.values.imperialUnits,
            settingsState.values.speedometerStyle,
        ) {
            activeNavigationSession.updatePresentationSettings(
                revision = activeNavigationState.revision,
                showAltitude = settingsState.values.showAltitude,
                imperialUnits = settingsState.values.imperialUnits,
                speedometerStyle = settingsState.values.speedometerStyle,
            )
        }
        LaunchedEffect(
            cursorSession,
            settingsState.values.cursorStyle,
            settingsState.values.cursorColor,
        ) {
            cursorSession.updateStyle(cursorStyle(settingsState.values.cursorStyle))
            cursorSession.updateColor(cursorColor(settingsState.values.cursorColor))
        }
        val walkingCursor = activeNavigationState.mode == app.roadstr.feature.route.NativeRouteTransportMode.Walking ||
            (!activeNavigationState.active &&
                routePlanningState.status != NativeRoutePlanningStatus.Hidden &&
                routePlanningState.mode == app.roadstr.feature.route.NativeRouteTransportMode.Walking)
        LaunchedEffect(
            cursorSession,
            walkingCursor,
            gpsSnapshot.fix?.speedMetersPerSecond,
        ) {
            cursorSession.updateMotion(
                walkingMode = walkingCursor,
                speedMetersPerSecond = gpsSnapshot.fix?.speedMetersPerSecond ?: 0.0,
            )
        }
        val navigationNowLabel = stringResource(R.string.native_nav_now)
        val headingTracker = remember { NativeShellHeadingTracker() }
        // The vehicle sits just above the bottom panel, as on the Flutter map:
        // that panel's height, a 24dp gap and a tenth of the screen, measured on
        // the real window instead of guessed. (A camera padding of P puts the
        // target at (P + H) / 2, hence the 2x.)
        var navPanelHeightPixels by remember { mutableIntStateOf(0) }
        val windowHeightPixels = LocalWindowInfo.current.containerSize.height
        val landscapeLayout = LocalWindowInfo.current.containerSize.let { it.width > it.height }
        val navigationDensity = LocalDensity.current
        LaunchedEffect(navPanelHeightPixels, windowHeightPixels) {
            if (navPanelHeightPixels <= 0 || windowHeightPixels <= 0) return@LaunchedEffect
            val height = windowHeightPixels.toDouble()
            val gap = with(navigationDensity) { 24.dp.toPx() } + height * 0.10
            val target = height - navPanelHeightPixels - gap
            cameraSession.setNavigationTopPadding((2.0 * target - height).coerceIn(0.0, height * 0.7))
        }
        // At a standstill outside navigation the phone's compass keeps the
        // cursor pointed where the user faces (in north-up too) and turns the
        // map in heading-up; in motion the GPS course and route take over.
        val compassWanted = !activeNavigationState.active
        val compassLifecycle = LocalLifecycleOwner.current
        DisposableEffect(compassWanted, compassLifecycle, performanceProfile) {
            if (!compassWanted) {
                cameraSession.setCompassHeading(null)
                return@DisposableEffect onDispose {}
            }
            val sensor = NativeCompassSensor(
                context = context,
                samplingPeriodMicros = performanceProfile.orientationIntervalMicros,
            ) { azimuth ->
                if (headingTracker.isMoving) {
                    cameraSession.setCompassHeading(null)
                } else {
                    headingTracker.adopt(azimuth)
                    cameraSession.setCompassHeading(azimuth)
                    cursorSession.updateHeading(azimuth)
                }
            }
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> sensor.start()
                    Lifecycle.Event.ON_STOP -> {
                        sensor.stop()
                        cameraSession.setCompassHeading(null)
                    }
                    else -> Unit
                }
            }
            compassLifecycle.lifecycle.addObserver(observer)
            if (compassLifecycle.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) sensor.start()
            onDispose {
                compassLifecycle.lifecycle.removeObserver(observer)
                sensor.stop()
                cameraSession.setCompassHeading(null)
            }
        }
        val rerouteBackoff = remember { NativeRerouteBackoff() }
        // One owner per fix, in the Flutter screen's order: route progress and
        // off-route checks see the previous heading, then the filter resolves
        // this fix's heading (nudged toward the route's own direction while
        // navigating) for the cursor and the camera.
        LaunchedEffect(gpsSnapshot.fix?.sequence) {
            val fix = gpsSnapshot.fix ?: return@LaunchedEffect
            if (transitNavigationHostSession == null && transitNavigationSession.state.value.active) {
                transitNavigationSession.submitLocation(
                    point = app.roadstr.core.network.TransitResponsePoint(
                        fix.point.latitude,
                        fix.point.longitude,
                    ),
                    now = java.time.Instant.now(),
                )
            }
            val navigating = activeNavigationSession.state.value.active
            if (navigating && navigationHost == null) {
                submitNavigationFix(activeNavigationSession, fix, headingTracker.headingDegrees)
                if (speedLimitJob?.isActive != true && journeyGateway != null) {
                    val point = SearchResponsePoint(fix.point.latitude, fix.point.longitude)
                    speedLimitJob = journeyScope.launch {
                        // Out-of-range values (0, a 3 km/h living street) would trip the
                        // session's require() inside this coroutine and crash the app.
                        val limit = runCatching { journeyGateway.speedLimit(point) }.getOrNull()
                            ?.takeIf { it in 5..300 }
                        activeNavigationSession.updateExternalSpeedLimit(
                            activeNavigationSession.state.value.revision,
                            limit,
                        )
                    }
                }
            }
            val heading = headingTracker.update(
                point = fix.point,
                speedMetersPerSecond = fix.speedMetersPerSecond,
                accuracyMeters = fix.accuracyMeters,
                providerHeadingDegrees = fix.headingDegrees,
                navigating = navigating,
                routeLocalBearingAt = if (navigating) {
                    activeNavigationSession::routeLocalBearingAt
                } else {
                    null
                },
            )
            cameraSession.submitFix(
                sequence = fix.sequence,
                point = fix.point,
                headingDegrees = heading,
                // Dead reckoning runs only while really moving: a stopped phone
                // still reports a fraction of a metre per second, which would
                // otherwise creep the map and the cursor along the old heading.
                speedMetersPerSecond = if (headingTracker.isMoving) fix.speedMetersPerSecond else 0.0,
                receivedAtMillis = fix.receivedAtElapsedRealtimeMillis,
            )
            cursorSession.submitPosition(fix.sequence, fix.point, heading)
        }
        LaunchedEffect(activeNavigationState.active) {
            if (!activeNavigationState.active) {
                speedLimitJob?.cancel()
                speedLimitJob = null
                tripDestination = null
            }
        }
        LaunchedEffect(activeNavigationState.active) {
            if (!activeNavigationState.active) return@LaunchedEffect
            headingTracker.resetReversal()
            if (navigationHost != null) return@LaunchedEffect
            rerouteBackoff.reset()
            val fix = gpsSnapshot.fix ?: return@LaunchedEffect
            submitNavigationFix(activeNavigationSession, fix, headingTracker.headingDegrees)
        }
        // The host answers an off-route request while the screen is off; the planning session only has
        // to follow the trip to its new revision, as it did right after a reroute here.
        LaunchedEffect(activeNavigationState.revision, activeNavigationState.active) {
            if (navigationHost != null && activeNavigationState.active) {
                routePlanningSession.synchronizeNavigationRevision(activeNavigationState.revision)
            }
        }
        LaunchedEffect(activeNavigationState.rerouteRequest?.sequence) {
            if (navigationHost != null) return@LaunchedEffect
            val request = activeNavigationState.rerouteRequest ?: return@LaunchedEffect
            val accepted = journeyCoordinator?.reroute(
                request = request,
                avoidUnpavedRoads = settingsState.values.avoidUnpavedRoads,
                onSuccess = { sequence, route ->
                    rerouteBackoff.reset()
                    activeNavigationSession.completeReroute(sequence, route)
                    routePlanningSession.synchronizeNavigationRevision(
                        activeNavigationSession.state.value.revision,
                    )
                },
                onFailure = { sequence ->
                    // The request stays pending through the wait, so the
                    // session raises no new one until it is released.
                    val wait = rerouteBackoff.nextDelayMillis()
                    journeyScope.launch {
                        delay(wait)
                        activeNavigationSession.failReroute(sequence)
                    }
                },
            ) ?: false
            if (!accepted) activeNavigationSession.failReroute(request.sequence)
        }
        LaunchedEffect(activeNavigationState.voiceCue?.sequence) {
            if (navigationHost != null) return@LaunchedEffect
            val cue = activeNavigationState.voiceCue ?: return@LaunchedEffect
            voiceGateway?.announceManeuver(
                instruction = cue.instruction,
                distanceMeters = cue.distanceMeters,
                nowMillis = SystemClock.elapsedRealtime(),
                imperial = settingsState.values.imperialUnits,
            )
        }
        LaunchedEffect(transitNavigationState.voiceCue?.sequence) {
            if (transitNavigationHostSession != null) return@LaunchedEffect
            val cue = transitNavigationState.voiceCue ?: return@LaunchedEffect
            if (!settingsState.values.voiceEnabled) return@LaunchedEffect
            val instruction = when (cue.kind) {
                NativeTransitVoiceCueKind.ApproachStop -> transitVoiceApproachStop
                NativeTransitVoiceCueKind.PrepareToBoard -> transitVoicePrepareBoard
                NativeTransitVoiceCueKind.BoardLine -> transitVoiceTakeLine
                NativeTransitVoiceCueKind.PrepareToAlight -> transitVoiceAlight
                NativeTransitVoiceCueKind.PrepareConnection -> transitVoiceConnection
                NativeTransitVoiceCueKind.ContinueOnFoot -> transitVoiceContinueWalk
                NativeTransitVoiceCueKind.Arrived -> transitVoiceArrived
            }
            if (cue.kind == NativeTransitVoiceCueKind.Arrived) {
                voiceGateway?.announceArrival()
            } else {
                voiceGateway?.announceManeuver(
                    instruction = instruction,
                    distanceMeters = 0,
                    nowMillis = SystemClock.elapsedRealtime(),
                    imperial = settingsState.values.imperialUnits,
                )
            }
        }
        LaunchedEffect(transitNavigationSession, transitNavigationState.active) {
            if (transitNavigationHostSession != null) return@LaunchedEffect
            while (transitNavigationSession.state.value.active) {
                delay(30_000L)
                transitNavigationSession.tick(java.time.Instant.now())
            }
        }
        LaunchedEffect(transitNavigationState.verifySequence) {
            if (transitNavigationState.verifySequence <= 0L) return@LaunchedEffect
            val gateway = journeyGateway ?: return@LaunchedEffect
            val reference = transitNavigationSession.itineraryReference()
            transitUpdateJob?.cancel()
            transitUpdateJob = journeyScope.launch {
                val result = reference?.let {
                    gateway.transitRefresh(
                        reference = it,
                        languageCode = settingsState.values.languageCode ?: Locale.getDefault().language,
                    )
                } ?: NativeTransitDataUnsupported
                when (result) {
                    is NativeTransitData -> {
                        transitNavigationSession.dataRestored()
                        transitNavigationSession.refreshSameItinerary(result.value)
                    }
                    is NativeTransitDataFailure,
                    NativeTransitDataUnavailable,
                    -> transitNavigationSession.dataUnavailable()
                    NativeTransitDataUnsupported -> Unit
                }
                val assessment = transitNavigationSession.assessUpcomingConnection(java.time.Instant.now())
                if (assessment.status == app.roadstr.feature.transit.NativeTransitConnectionStatus.Missed) {
                    transitNavigationSession.markMissed()
                }
            }
        }
        LaunchedEffect(transitNavigationState.replanSequence) {
            if (transitNavigationState.replanSequence <= 0L) return@LaunchedEffect
            val gateway = journeyGateway ?: return@LaunchedEffect
            val gps = gpsSnapshot.fix?.point
            val context = transitNavigationSession.replanContext(
                currentPosition = gps?.let {
                    app.roadstr.core.network.TransitResponsePoint(it.latitude, it.longitude)
                },
                now = java.time.Instant.now(),
            ) ?: return@LaunchedEffect
            transitUpdateJob?.cancel()
            val revision = maxOf(
                transitUiState.revision,
                transitAlternativeState.revision,
                transitReplanRevision,
                0L,
            ) + 1L
            transitReplanRevision = revision
            transitAlternativeSession.begin(revision, transitUiState.destinationLabel)
            transitUpdateJob = journeyScope.launch {
                when (
                    val result = gateway.transitReplan(
                        origin = SearchResponsePoint(context.origin.latitude, context.origin.longitude),
                        destination = SearchResponsePoint(
                            context.destination.latitude,
                            context.destination.longitude,
                        ),
                        earliestDeparture = context.earliestDeparture,
                        providerId = context.providerId,
                        languageCode = settingsState.values.languageCode ?: Locale.getDefault().language,
                    )
                ) {
                    is NativeTransitPlan -> transitAlternativeSession.submitPlan(
                        revision = revision,
                        plan = result.plan,
                        destinationLabel = transitUiState.destinationLabel,
                    )
                    is NativeTransitFailure -> transitAlternativeSession.submitFailure(revision)
                    NativeTransitUnavailable -> transitAlternativeSession.submitUnavailable(revision)
                }
            }
        }
        val transitNavigationLifecycle = LocalLifecycleOwner.current
        DisposableEffect(transitNavigationLifecycle, transitNavigationSession) {
            val observer = LifecycleEventObserver { _, event ->
                when (event) {
                    Lifecycle.Event.ON_START -> {
                        if (transitNavigationHostSession == null && transitNavigationSession.resume()) {
                            transitNavigationSession.requestVerification()
                        } else if (transitNavigationHostSession != null && transitNavigationSession.state.value.active) {
                            transitNavigationSession.requestVerification()
                        }
                    }
                    Lifecycle.Event.ON_STOP -> if (transitNavigationHostSession == null) {
                        transitNavigationSession.suspend()
                    }
                    else -> Unit
                }
            }
            transitNavigationLifecycle.lifecycle.addObserver(observer)
            onDispose { transitNavigationLifecycle.lifecycle.removeObserver(observer) }
        }
        LaunchedEffect(activeNavigationState.arrived, activeNavigationState.revision) {
            if (!activeNavigationState.arrived) return@LaunchedEffect
            journeyCoordinator?.cancelReroute()
            if (navigationHost == null) voiceGateway?.announceArrival()
            cameraSession.configure(
                headingUp = true,
                navigating = false,
                zoom = NativeMapCameraSession.DEFAULT_ZOOM,
                pitchDegrees = NativeMapCameraSession.FREE_DRIVE_PITCH,
                screenHeightPixels = screenHeightPixels,
            )
            cameraSession.recenter(SystemClock.elapsedRealtime())
            delay(ARRIVAL_BANNER_MILLIS)
            activeNavigationSession.dismissArrival(activeNavigationState.revision)
        }
        val onboardingSession = remember { NativeOnboardingSession() }
        val onboardingState by onboardingSession.state.collectAsState()
        // What another app handed over takes the screen: close whatever would cover the planner or the
        // search, also when Roadstr was already alive under singleTop.
        val closeTransientSurfaces: () -> Unit = {
            offlinePackagesVisible = false
            webPanelVisible = false
            if (browserState.open) webBrowser?.close()
            parkingPanelVisible = false
            historyVisible = false
            savedRoutesVisible = false
            contextMenuPoint = null
            bunkerDialogVisible = false
            nwcDialogVisible = false
            routingKeyPrompt = null
            journeyVisible = false
            journeyCatalogVisible = false
            if (settingsState.status != NativeSettingsStatus.Hidden) {
                settingsSession.hide(settingsState.revision)
            }
            if (profileState.status != app.roadstr.feature.profile.NativeProfileStatus.Hidden) {
                profileSession.hide(profileState.revision)
            }
            if (placeState.status != app.roadstr.feature.place.NativePlaceUiStatus.Hidden) {
                placeSession.hide(placeState.revision)
            }
            if (savedPlacesState.status != app.roadstr.feature.saved.NativeSavedPlacesStatus.Hidden) {
                savedPlacesSession.hide(savedPlacesState.revision)
            }
        }
        val takeExternalDestination: (NativeExternalDestinationRequest) -> Unit = take@{ request ->
            val coordinator = journeyCoordinator ?: return@take
            closeTransientSurfaces()
            val destination = request.destination
            val point = SearchResponsePoint(destination.latitude, destination.longitude)
            // During a trip a confirmed link opens the planner, as a search result does.
            val accepted = if (gpsSearchPoint == null || (request.confirm && activeNavigationState.active)) {
                coordinator.selectDestination(destination.label, point, gpsSearchPoint, myLocationLabel)
            } else {
                coordinator.selectDestinationAndCalculate(
                    label = destination.label,
                    point = point,
                    gpsPoint = gpsSearchPoint,
                    myLocationLabel = myLocationLabel,
                    avoidUnpavedRoads = settingsState.values.avoidUnpavedRoads,
                )
            }
            // A link that was answered is answered, whatever became of the route.
            if (accepted || request.confirm) onExternalRequestConsumed(request.revision)
        }
        // A link that opens Roadstr for the first time waits for the end of the introduction.
        val shellReady = onboardingState.status == app.roadstr.feature.onboarding.NativeStartupGateStatus.Ready
        LaunchedEffect(externalRequest?.revision, journeyCoordinator, shellReady) {
            when (val request = externalRequest) {
                null -> Unit
                // An explicit hand-off means “take me here”.
                is NativeExternalDestinationRequest -> if (!request.confirm) takeExternalDestination(request)
                is NativeExternalSearchRequest -> {
                    val coordinator = journeyCoordinator
                    if (coordinator != null && shellReady) {
                        closeTransientSurfaces()
                        // The sheet of a route still being chosen would cover the results.
                        if (routePlanningState.status != NativeRoutePlanningStatus.Hidden ||
                            (transitUiState.status != app.roadstr.feature.transit.NativeTransitUiStatus.Hidden &&
                                transitNavigationState.stage == NativeTransitNavigationStage.Ended)
                        ) {
                            coordinator.cancelRoute()
                        }
                        coordinator.openSearch(gpsSearchPoint != null)
                        coordinator.submitSearch(request.query, gpsSearchPoint)
                        onExternalRequestConsumed(request.revision)
                    }
                }
            }
        }
        LaunchedEffect(onboardingSession) {
            onboardingSession.begin(
                revision = 0L,
                input = NativeOnboardingInput(
                    protectedStorageAvailable = true,
                    migrationReadiness = NativeMigrationReadiness.Ready,
                    privacyDisclosureV2 = onboardingCompleted,
                    profilePublic = settingsState.values.profilePublic,
                    locationStatus = if (gpsSnapshot.phase == NativeShellGpsPhase.Active) {
                        NativeOnboardingLocationStatus.Granted
                    } else {
                        NativeOnboardingLocationStatus.Required
                    },
                    voiceStatus = when (voiceRuntimeState?.status) {
                        NativeVoiceRuntimeStatus.Downloading -> NativeOnboardingVoiceStatus.Downloading
                        NativeVoiceRuntimeStatus.Ready,
                        NativeVoiceRuntimeStatus.Speaking,
                        -> NativeOnboardingVoiceStatus.Ready
                        NativeVoiceRuntimeStatus.MissingAssets,
                        NativeVoiceRuntimeStatus.Failed,
                        null,
                        -> NativeOnboardingVoiceStatus.NotDownloaded
                    },
                    voiceProgress = voiceRuntimeState?.downloadFraction ?: 0.0,
                ),
            )
        }
        LaunchedEffect(gpsSnapshot.phase, voiceRuntimeState?.status, voiceRuntimeState?.downloadFraction) {
            val revision = onboardingSession.state.value.revision
            if (revision < 0L) return@LaunchedEffect
            if (onboardingSession.state.value.status != app.roadstr.feature.onboarding.NativeStartupGateStatus.Onboarding) {
                return@LaunchedEffect
            }
            onboardingSession.updateLocation(
                revision,
                if (gpsSnapshot.phase == NativeShellGpsPhase.Active) {
                    NativeOnboardingLocationStatus.Granted
                } else {
                    NativeOnboardingLocationStatus.Required
                },
            )
            val voiceStatus = when (voiceRuntimeState?.status) {
                NativeVoiceRuntimeStatus.Downloading -> NativeOnboardingVoiceStatus.Downloading
                NativeVoiceRuntimeStatus.Ready,
                NativeVoiceRuntimeStatus.Speaking,
                -> NativeOnboardingVoiceStatus.Ready
                else -> NativeOnboardingVoiceStatus.NotDownloaded
            }
            onboardingSession.updateVoice(
                revision,
                voiceStatus,
                voiceRuntimeState?.downloadFraction ?: 0.0,
            )
        }
        // Read the session itself, not the collected delegate: in the first frame after begin()
        // the delegate still holds the hidden snapshot (revision -1), the effect would skip, and
        // an already connected Amber or bunker account would show as disconnected.
        LaunchedEffect(identityState, onboardingState.revision) {
            val onboarding = onboardingSession.state.value
            if (onboarding.status == app.roadstr.feature.onboarding.NativeStartupGateStatus.Onboarding &&
                onboarding.revision >= 0L
            ) {
                onboardingSession.updateIdentity(
                    revision = onboarding.revision,
                    status = if (identityState.loggedIn) {
                        app.roadstr.feature.onboarding.NativeOnboardingIdentityStatus.Connected
                    } else {
                        app.roadstr.feature.onboarding.NativeOnboardingIdentityStatus.Disconnected
                    },
                    label = if (identityState.loggedIn) "Nostr" else null,
                )
            }
        }
        val homeSession = remember { NativeHomeSession() }
        val homeState by homeSession.state.collectAsState()
        val wikipediaSession = remember { NativeWikipediaSession() }
        val wikipediaState by wikipediaSession.state.collectAsState()
        LaunchedEffect(
            searchState.status,
            routePlanningState.status,
            placeState.status,
            activeNavigationState.active,
            nostrHost?.activityUnread,
            favorites,
            transitOwnsScreen,
        ) {
            homeSession.replace(
                revision = homeSession.state.value.revision + 1L,
                input = NativeHomeInput(
                    navigating = activeNavigationState.active,
                    searchVisible = searchState.status != NativeSearchUiStatus.Hidden,
                    placeVisible = placeState.status != app.roadstr.feature.place.NativePlaceUiStatus.Hidden,
                    plannerVisible = routePlanningState.status == NativeRoutePlanningStatus.Planner,
                    previewVisible = routePlanningState.status == NativeRoutePlanningStatus.Preview,
                    alternativesVisible = routePlanningState.status == NativeRoutePlanningStatus.Alternatives,
                    calculating = routePlanningState.status == NativeRoutePlanningStatus.Loading,
                    hasRoute = routePlanningState.status == NativeRoutePlanningStatus.Alternatives ||
                        routePlanningState.status == NativeRoutePlanningStatus.Preview,
                    transitVisible = transitOwnsScreen,
                    unreadActivityCount = nostrHost?.activityUnread ?: 0,
                    favorites = favorites.mapIndexed { index, place -> NativeHomeFavorite("$index:${place.label}", place.label) },
                ),
            )
        }
        // A new map engine starts from its own default view: bring it back to
        // the driver instead of leaving it on the engine's initial position.
        val selectedMapEngine = performanceProfile.mapEngine
        var shownMapEngine by remember { mutableStateOf(selectedMapEngine) }
        LaunchedEffect(selectedMapEngine) {
            if (shownMapEngine == selectedMapEngine) return@LaunchedEffect
            shownMapEngine = selectedMapEngine
            gpsSnapshot.fix?.point?.let { point ->
                cameraSession.focus(point, SystemClock.elapsedRealtime())
            }
        }
        LaunchedEffect(cameraSession, cameraState.frameActive, performanceProfile) {
            while (cameraSession.state.value.frameActive) {
                delay(performanceProfile.trackingIntervalMillis)
                if (performanceDiagnosticsEnabled) performanceDiagnostics.recordTrackingTick()
                if (cameraSession.advanceFrame(SystemClock.elapsedRealtime()) && performanceDiagnosticsEnabled) {
                    performanceDiagnostics.recordCameraUpdate()
                }
            }
        }
        LaunchedEffect(performanceDiagnosticsEnabled, gpsSnapshot.fix?.sequence) {
            if (performanceDiagnosticsEnabled && gpsSnapshot.fix != null) {
                performanceDiagnostics.recordGpsFix()
            }
        }
        LaunchedEffect(performanceDiagnosticsEnabled, routeState.revision, transitState) {
            if (performanceDiagnosticsEnabled) performanceDiagnostics.recordLayerUpdate()
        }
        LaunchedEffect(performanceDiagnosticsEnabled, performanceProfile) {
            if (!performanceDiagnosticsEnabled) return@LaunchedEffect
            performanceDiagnostics.reset()
            while (true) {
                delay(10_000L)
                onPerformanceDiagnostic(performanceDiagnostics.sample(performanceProfile).asLogLine())
            }
        }
        var adaptiveGpsBoosted by remember { mutableStateOf(false) }
        LaunchedEffect(
            performanceProfile,
            activeNavigationState.active,
            gpsSnapshot.fix?.sequence,
        ) {
            val fix = gpsSnapshot.fix
            val interval = NativePerformanceRuntimePolicy.gpsIntervalMillis(
                profile = performanceProfile,
                navigating = activeNavigationState.active,
                speedMetersPerSecond = fix?.speedMetersPerSecond ?: 0.0,
                accuracyMeters = fix?.accuracyMeters ?: 0.0,
                wasBoosted = adaptiveGpsBoosted,
            )
            adaptiveGpsBoosted = interval == NativePerformanceRuntimePolicy.TWO_HERTZ_MILLIS
            onLocationIntervalChanged(interval)
        }
        LaunchedEffect(
            routePlanningState.status,
            routeState.revision,
            routeState.selectedAlternativeIndex,
            routeState.snapshot.activeRuns.size,
            routeState.snapshot.completedPoints.size,
            routeFitBottomInsetPixels / ROUTE_FIT_INSET_BUCKET_PX,
        ) {
            if (activeNavigationState.active) return@LaunchedEffect
            if (
                routePlanningState.status != NativeRoutePlanningStatus.Alternatives &&
                routePlanningState.status != NativeRoutePlanningStatus.Preview
            ) {
                return@LaunchedEffect
            }
            val routePoints = buildList {
                // Frame the selected journey, not the union of every muted
                // alternative. A wide detour otherwise pushes the highlighted
                // route to one side of the screen (most visible on long trips).
                routeState.snapshot.activeRuns.forEach { addAll(it.points) }
                addAll(routeState.snapshot.completedPoints)
            }.distinct()
            if (routePoints.isNotEmpty()) {
                // Let the sheet finish laying out so one smooth fit replaces a
                // series of small corrections.
                delay(120)
                cameraSession.fitRoute(
                    points = routePoints,
                    nowMillis = SystemClock.elapsedRealtime(),
                    bottomInsetPixels = routeFitBottomInsetPixels,
                    topInsetPixels = routeFitTopInsetPixels,
                )
            }
        }
        BackHandler(
            enabled = (
                browserState.open ||
                    journeyVisible ||
                    webPanelVisible ||
                    parkingPanelVisible ||
                    historyVisible ||
                    savedRoutesVisible ||
                    savedTransitVisible ||
                    contextMenuPoint != null ||
                    settingsState.status != NativeSettingsStatus.Hidden ||
                    profileState.status != app.roadstr.feature.profile.NativeProfileStatus.Hidden ||
                    placeState.status != app.roadstr.feature.place.NativePlaceUiStatus.Hidden ||
                    savedPlacesState.status != app.roadstr.feature.saved.NativeSavedPlacesStatus.Hidden ||
                    activityInboxState.status != app.roadstr.feature.activity.NativeActivityInboxStatus.Hidden ||
                    roadEventState.surface != app.roadstr.feature.report.NativeRoadEventSurface.Hidden ||
                    wikipediaState.status != app.roadstr.feature.wikipedia.NativeWikipediaStatus.Hidden ||
                    transitUiState.status != app.roadstr.feature.transit.NativeTransitUiStatus.Hidden ||
                    transitAlternativeState.status != app.roadstr.feature.transit.NativeTransitUiStatus.Hidden ||
                    transitStopBoardState.status != NativeTransitStopBoardStatus.Hidden ||
                    transitOperationalState.status != NativeTransitOperationalStatus.Hidden ||
                    transitNavigationState.stage != NativeTransitNavigationStage.Ended ||
                    searchState.status != NativeSearchUiStatus.Hidden ||
                    routePlanningState.status != NativeRoutePlanningStatus.Hidden ||
                    activeNavigationState.active
                ),
        ) {
            when {
                browserState.open -> webBrowser?.close()
                journeyVisible -> {
                    if (journeyCatalogVisible) journeyCatalogVisible = false else journeyVisible = false
                }
                webPanelVisible -> webPanelVisible = false
                contextMenuPoint != null -> contextMenuPoint = null
                parkingPanelVisible -> parkingPanelVisible = false
                savedTransitVisible -> {
                    savedTransitVerifyJob?.cancel()
                    savedTransitVisible = false
                    selectedSavedTransit = null
                }
                savedRoutesVisible -> savedRoutesVisible = false
                historyVisible -> historyVisible = false
                wikipediaState.status != app.roadstr.feature.wikipedia.NativeWikipediaStatus.Hidden -> {
                    wikipediaSession.hide(wikipediaState.revision)
                }
                roadEventState.surface != app.roadstr.feature.report.NativeRoadEventSurface.Hidden -> {
                    roadEventSession.hide(roadEventState.revision)
                }
                activityInboxState.status != app.roadstr.feature.activity.NativeActivityInboxStatus.Hidden -> {
                    activityInboxSession.hide(activityInboxState.revision)
                }
                savedPlacesState.status != app.roadstr.feature.saved.NativeSavedPlacesStatus.Hidden -> {
                    savedPlacesSession.hide(savedPlacesState.revision)
                }
                profileState.status != app.roadstr.feature.profile.NativeProfileStatus.Hidden -> {
                    profileSession.hide(profileState.revision)
                }
                placeState.status != app.roadstr.feature.place.NativePlaceUiStatus.Hidden -> {
                    placeSession.hide(placeState.revision)
                }
                transitAlternativeState.status != app.roadstr.feature.transit.NativeTransitUiStatus.Hidden -> {
                    transitUpdateJob?.cancel()
                    transitAlternativeSession.clear(transitAlternativeState.revision)
                    transitReplanRevision = -1L
                }
                transitNavigationState.stage != NativeTransitNavigationStage.Ended -> {
                    exitNavigationDialogVisible = true
                }
                transitUiState.status != app.roadstr.feature.transit.NativeTransitUiStatus.Hidden -> {
                    transitJourneySession.clear(transitUiState.revision)
                }
                transitOperationalState.status != NativeTransitOperationalStatus.Hidden -> {
                    transitOperationalJob?.cancel()
                    transitOperationalSession.hide()
                }
                transitStopBoardState.status != NativeTransitStopBoardStatus.Hidden -> {
                    transitStopBoardJob?.cancel()
                    transitStopBoardSession.hide(transitStopBoardState.revision)
                }
                settingsState.status != NativeSettingsStatus.Hidden -> {
                    settingsSession.hide(settingsState.revision)
                }
                searchState.status != NativeSearchUiStatus.Hidden -> {
                    journeyCoordinator?.dismissSearch()
                }
                routePlanningState.status != NativeRoutePlanningStatus.Hidden -> {
                    journeyCoordinator?.cancelRoute()
                }
                activeNavigationState.active -> {
                    exitNavigationDialogVisible = true
                }
            }
        }
        val startSelectedRoute: () -> Unit = {
            val revision = routePlanningSession.state.value.revision
            val mode = routePlanningSession.state.value.mode
            val destinationLabel = routePlanningSession.state.value.destinationLabel
            routePlanningSession.selectedNavigationRoute(revision)?.let { route ->
                val destination = journeyCoordinator?.navigationDestination(revision) ?: return@let
                if (
                    activeNavigationSession.start(
                        revision = revision,
                        route = route,
                        destination = NativeMapPoint(destination.latitude, destination.longitude),
                        mode = mode,
                        nowLabel = navigationNowLabel,
                    )
                ) {
                    if (routePlanningSession.beginNavigation(revision)) {
                        if (startingSavedRoute) {
                            Toast.makeText(
                                context,
                                R.string.native_saved_routes_online_reroute,
                                Toast.LENGTH_LONG,
                            ).show()
                        }
                        startingSavedRoute = false
                        voiceGateway?.setMuted(!settingsState.values.voiceEnabled)
                        if (settingsState.values.voiceEnabled) voiceGateway?.announceStart()
                        discovery = NativeDiscoverySnapshot.Empty
                        tripDestination = destination
                        val target = NativeMapPoint(destination.latitude, destination.longitude)
                        updateRouteHistory(
                            NativeRouteHistoryProtocol.record(
                                routeHistory,
                                NativeRouteHistoryEntry(
                                    label = destinationLabel
                                        ?.takeIf(String::isNotBlank)
                                        ?: String.format(Locale.ROOT, "%.5f, %.5f", target.latitude, target.longitude),
                                    point = target,
                                    startedAtEpochMillis = System.currentTimeMillis(),
                                ),
                            ),
                        )
                        cameraSession.configure(
                            headingUp = true,
                            navigating = true,
                            zoom = NativeMapCameraSession.DEFAULT_ZOOM,
                            pitchDegrees = NativeMapCameraSession.NAVIGATION_PITCH,
                            screenHeightPixels = screenHeightPixels,
                        )
                        cameraSession.recenter(SystemClock.elapsedRealtime())
                    } else {
                        startingSavedRoute = false
                        activeNavigationSession.stop(revision)
                    }
                }
            }
        }
        Scaffold(
            modifier = Modifier
                .fillMaxSize()
                .semantics { contentDescription = shellDescription },
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                NativeMapLibreHost(
                    // Theme darkness belongs to app chrome. Keep the map in its
                    // normal daytime style, matching the stable Flutter shell.
                    dark = settingsState.values.darkMapEnabled,
                    mapEngine = performanceProfile.mapEngine,
                    maximumFps = performanceProfile.maximumFps,
                    tileUrl = remember(settingsState.values.mapTileUrl) {
                        // A custom source the policy refuses falls back to the default
                        // instead of leaving the map blank.
                        runCatching { NativeTileUrlPolicy.requireAccepted(settingsState.values.mapTileUrl) }
                            .getOrDefault(NativeMapStyle.DEFAULT_TILE_URL)
                    },
                    offlineMapPackages = offlinePackagesState.installed.filter {
                        it.artifact.datasetType == app.roadstr.service.offline.OfflineDatasetType.PmTilesMap ||
                            it.artifact.datasetType == app.roadstr.service.offline.OfflineDatasetType.MbTilesMap
                    },
                    routeOverlay = routeState.snapshot,
                    transitOverlay = transitState,
                    cameraCommand = cameraState.command,
                    // The vehicle is drawn where the camera frame says it is.
                    cursorSnapshot = remember(cursorState, cameraState.displaySequence) {
                        val drawn = cameraState.displayPoint
                        if (drawn == null || cursorState.point == null) cursorState else cursorState.copy(point = drawn)
                    },
                    pointOverlay = pointOverlayState,
                    onCameraGesture = cameraSession::onUserGesture,
                    onBearingChanged = { mapBearingDegrees.floatValue = it },
                    onMapInteraction = { interaction ->
                        when (interaction) {
                            is NativeMapInteraction.MapTap -> {
                                val selectedAlternative = routePlanningSession.selectAlternativeAt(
                                    revision = routePlanningState.revision,
                                    point = interaction.point,
                                ) || routeSession.selectAlternativeAt(
                                    revision = routeSession.state.value.revision,
                                    tap = interaction.point,
                                )
                                if (!selectedAlternative && !activeNavigationState.active) {
                                    inspectPlace(interaction.point)
                                }
                            }
                            is NativeMapInteraction.MapLongPress -> {
                                // A long press asks what to do there rather than
                                // guessing: park here, or find out what is there.
                                parkingPanelVisible = false
                                contextMenuPoint = interaction.point
                            }
                            is NativeMapInteraction.PlaceMarkerTap -> {
                                DiscoveryPresentation.placeForPin(interaction.markerId, discovery.places)
                                    ?.let(showDiscoveryPlace)
                            }
                            is NativeMapInteraction.RoadEventTap -> {
                                nostrHost?.eventForMarker(interaction.markerId)?.let { event ->
                                    nostrHost.reports.showEvent(event)
                                }
                            }
                        }
                    },
                    modifier = Modifier.fillMaxSize(),
                )
                if (
                    homeState.visible &&
                    searchState.status == NativeSearchUiStatus.Hidden &&
                    placeState.status == app.roadstr.feature.place.NativePlaceUiStatus.Hidden &&
                    routePlanningState.status == NativeRoutePlanningStatus.Hidden &&
                    !activeNavigationState.active
                ) {
                    NativeHomeChrome(
                        snapshot = homeState,
                        profilePictureUrl = if (identityState.loggedIn) profileMetadata?.pictureUrl else null,
                        onToggleExpanded = homeSession::toggleExpanded,
                        onAction = { revision, action ->
                            when (homeSession.action(revision, action)) {
                            NativeHomeAction.Navigate -> {
                                journeyCoordinator?.openSearch(gpsSearchPoint != null)
                            }
                            NativeHomeAction.Locate -> {
                                if (gpsSnapshot.phase == NativeShellGpsPhase.Active) {
                                    cameraSession.recenter(SystemClock.elapsedRealtime())
                                } else {
                                    onGpsAction()
                                }
                            }
                            NativeHomeAction.Menu -> showSettings()
                            NativeHomeAction.Parking -> {
                                // Only the parking spot: saved places have their own panel.
                                contextMenuPoint = null
                                parkingPanelVisible = true
                            }
                            NativeHomeAction.Activity -> {
                                contextMenuPoint = null
                                parkingPanelVisible = false
                                historyVisible = true
                            }
                            NativeHomeAction.Notifications -> {
                                val nextRevision = activityInboxState.revision.coerceAtLeast(0L) + 1L
                                val pubkey = identityState.pubkeyHex
                                if (pubkey == null) {
                                    activityInboxSession.showLoggedOut(nextRevision)
                                } else {
                                    activityInboxSession.show(nextRevision, pubkey, nostrHost?.inboxFor(pubkey))
                                }
                            }
                            // The road-event panel remains packaging-only until
                            // disclosure persistence, signer, relay and offline
                            // queue ownership enter together. Opening it with a
                            // live fix now would present a publish flow that can
                            // only discard the user's report.
                            NativeHomeAction.Events -> {
                                gpsSnapshot.fix?.point?.let { point -> nostrHost?.openReport(point) }
                            }
                            null -> Unit
                            NativeHomeAction.Profile -> {
                                val revision = profileState.revision.coerceAtLeast(0L) + 1L
                                profileSession.begin(revision, ownProfile = true)
                            }
                            }
                        },
                        onFavorite = { revision, id ->
                            val chosen = homeSession.selectFavorite(revision, id)
                            val place = chosen?.let { favorite ->
                                favorites.getOrNull(favorite.id.substringBefore(':').toIntOrNull() ?: -1)
                                    ?.takeIf { it.label == favorite.label }
                            }
                            if (place != null) {
                                val point = SearchResponsePoint(place.point.latitude, place.point.longitude)
                                if (activeNavigationState.active) {
                                    journeyCoordinator?.selectDestination(place.label, point, gpsSearchPoint, myLocationLabel)
                                } else {
                                    showSearchPlace(place.label, place.address, point, null)
                                }
                            }
                        },
                    )
                }
                if (!activeNavigationState.active &&
                    !transitOwnsScreen &&
                    searchState.status == NativeSearchUiStatus.Hidden &&
                    placeState.status == app.roadstr.feature.place.NativePlaceUiStatus.Hidden &&
                    routePlanningState.status == NativeRoutePlanningStatus.Hidden
                ) {
                    NativeMapSearchButton(
                        onClick = { journeyCoordinator?.openSearch(gpsSearchPoint != null) },
                        modifier = Modifier
                            .align(Alignment.TopCenter)
                            .statusBarsPadding()
                            .padding(start = 12.dp, end = 12.dp, top = 12.dp),
                    )
                    if (settingsState.values.showAltitude) {
                        gpsSnapshot.fix?.let { fix ->
                            NativeMapAltitudeBadge(
                                altitudeMeters = fix.altitudeMeters,
                                imperial = settingsState.values.imperialUnits,
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .statusBarsPadding()
                                    .padding(top = 76.dp, end = 12.dp),
                            )
                        }
                    }
                }
                if (
                    activeNavigationState.active &&
                    searchState.status == NativeSearchUiStatus.Hidden &&
                    placeState.status == app.roadstr.feature.place.NativePlaceUiStatus.Hidden &&
                    routePlanningState.status == NativeRoutePlanningStatus.Hidden &&
                    wikipediaState.status == app.roadstr.feature.wikipedia.NativeWikipediaStatus.Hidden
                ) {
                    NativeMapNavigationControls(
                        headingActive = cameraState.headingUp,
                        bearingDegrees = { mapBearingDegrees.floatValue },
                        onToggleHeading = { toggleMapOrientation(true) },
                        onRecenter = { cameraSession.recenter(SystemClock.elapsedRealtime()) },
                        onReport = {
                            gpsSnapshot.fix?.point?.let { point -> nostrHost?.openReport(point) }
                        },
                        onAddWaypoint = { journeyCoordinator?.openSearch(gpsSearchPoint != null) },
                        horizontal = landscapeLayout,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .then(if (landscapeLayout) Modifier else Modifier.navigationBarsPadding())
                            .padding(
                                end = 12.dp,
                                // Landscape: just above the summary panel, whose height is measured.
                                bottom = if (landscapeLayout) {
                                    with(density) { navPanelHeightPixels.toDp() } + 10.dp
                                } else {
                                    154.dp
                                },
                            ),
                    )
                }
                if (
                    !activeNavigationState.active &&
                    !transitOwnsScreen &&
                    !homeState.expanded &&
                    searchState.status == NativeSearchUiStatus.Hidden &&
                    placeState.status == app.roadstr.feature.place.NativePlaceUiStatus.Hidden &&
                    routePlanningState.status == NativeRoutePlanningStatus.Hidden &&
                    wikipediaState.status == app.roadstr.feature.wikipedia.NativeWikipediaStatus.Hidden &&
                    settingsState.status == NativeSettingsStatus.Hidden &&
                    profileState.status == app.roadstr.feature.profile.NativeProfileStatus.Hidden &&
                    savedPlacesState.status == NativeSavedPlacesStatus.Hidden &&
                    activityInboxState.status == app.roadstr.feature.activity.NativeActivityInboxStatus.Hidden &&
                    roadEventState.surface == app.roadstr.feature.report.NativeRoadEventSurface.Hidden
                ) {
                    NativeMapFreeDriveControls(
                        headingActive = cameraState.headingUp,
                        bearingDegrees = { mapBearingDegrees.floatValue },
                        showRecenter = !cameraState.followEnabled,
                        onToggleHeading = { toggleMapOrientation(false) },
                        onRecenter = { cameraSession.recenter(SystemClock.elapsedRealtime()) },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .navigationBarsPadding()
                            .padding(end = 12.dp, bottom = 190.dp),
                    )
                }
                val chooseFavorite: (String, String, SearchResponsePoint) -> Unit = { label, address, position ->
                    if (activeNavigationState.active) {
                        journeyCoordinator?.selectDestination(label, position, gpsSearchPoint, myLocationLabel)
                    } else {
                        showSearchPlace(label, address, position, null)
                    }
                }
                NativeSearchOverlay(
                    snapshot = searchState,
                    onQueryChanged = { query ->
                        journeyCoordinator?.updateSearchQuery(query)
                    },
                    onSubmit = { query ->
                        // A saved place that matches what was typed wins over a web
                        // search, as on the Flutter map.
                        val saved = if (query.isBlank()) {
                            null
                        } else {
                            NativeSearchPresenter.favorites(
                                favorites.map { place ->
                                    NativeSearchFavorite(
                                        place.label,
                                        place.address,
                                        SearchResponsePoint(place.point.latitude, place.point.longitude),
                                    )
                                },
                                query.trim(),
                            ).firstOrNull()
                        }
                        if (saved != null) {
                            chooseFavorite(saved.label, saved.address, saved.position)
                        } else {
                            journeyCoordinator?.submitSearch(query, gpsSearchPoint)
                        }
                    },
                    onClearQuery = {
                        journeyCoordinator?.updateSearchQuery("")
                    },
                    onVoiceInput = onSearchSpeechRequested,
                    onDismiss = {
                        journeyCoordinator?.dismissSearch()
                    },
                    onNearby = { category ->
                        journeyCoordinator?.submitNearby(category, gpsSearchPoint)
                    },
                    onExplore = { category -> journeyCoordinator?.changeExploreCategory(category) },
                    onSearchWeb = { journeyCoordinator?.searchWeb() },
                    onConfirmWeb = { journeyCoordinator?.confirmWeb() },
                    onDeclineWeb = { journeyCoordinator?.declineWeb() },
                    onOpenWebResult = { url ->
                        // The host applies the navigation policy; an address it refuses is not
                        // handed to another browser behind its back. Without an in-app browser the
                        // system-browser host applies the same policy before anything leaves the app.
                        (webBrowser ?: SystemBrowserHost(onOpenExternal)).open(url)
                    },
                    onOpenWebPlace = { id -> journeyCoordinator?.webPlace(id)?.let(showDiscoveryPlace) },
                    onSelectResult = { result ->
                        val explicitTransitBrowse = searchState.selectedNearby ==
                            NativeSearchNearbyCategory.Transit && searchState.query.isBlank()
                        if (result.transitStop != null && explicitTransitBrowse && !activeNavigationState.active) {
                            journeyCoordinator?.closeSearchForPlace()
                            loadTransitStopBoard(result.transitStop)
                            return@NativeSearchOverlay
                        }
                        val discovered = DiscoveryPresentation.placeAt(
                            result.position.latitude, result.position.longitude, discovery.places,
                        )
                        if (discovered != null && !activeNavigationState.active) {
                            showDiscoveryPlace(discovered)
                        } else if (activeNavigationState.active) {
                            cameraSession.focus(
                                point = NativeMapPoint(result.position.latitude, result.position.longitude),
                                nowMillis = SystemClock.elapsedRealtime(),
                            )
                            journeyCoordinator?.selectDestination(result, gpsSearchPoint, myLocationLabel)
                        } else {
                            showSearchPlace(result.title, result.subtitle, result.position, result.openingHours)
                        }
                    },
                    onSelectFavorite = { favorite ->
                        chooseFavorite(favorite.label, favorite.address, favorite.position)
                    },
                    onSelectHistory = { history ->
                        if (activeNavigationState.active) {
                            journeyCoordinator?.selectDestination(
                                history.fullLabel, history.position, gpsSearchPoint, myLocationLabel,
                            )
                        } else {
                            showSearchPlace(history.title, history.subtitle, history.position, null)
                        }
                    },
                    onClearHistory = {
                        journeyCoordinator?.clearSearchHistory()
                            ?: searchSession.clearHistory(searchState.revision)
                    },
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(start = 12.dp, end = 12.dp, top = 12.dp),
                )
                NativeSettingsPanel(
                    snapshot = settingsState,
                    onAction = { revision, action ->
                        when (action) {
                            NativeSettingsUiAction.Close -> settingsSession.hide(revision)
                            is NativeSettingsUiAction.BooleanChanged -> {
                                if (action.key.isMeshRadioFeature() && meshHost != null) {
                                    meshHost.toggle(action.key, action.value)
                                    return@NativeSettingsPanel
                                }
                                settingsSession.updateBoolean(revision, action.key, action.value)
                                if (action.key.storageKey == "voiceEnabled") {
                                    voiceGateway?.setMuted(!action.value)
                                }
                                if (action.key == NativeSettingsBooleanKey.ProfilePublic) {
                                    nostrHost?.visibilityChanged(action.value)
                                }
                            }
                            is NativeSettingsUiAction.ThemeChanged -> {
                                settingsSession.updateTheme(revision, action.value)
                            }
                            is NativeSettingsUiAction.LanguageChanged -> {
                                settingsSession.updateLanguage(revision, action.value)
                            }
                            is NativeSettingsUiAction.PerformanceProfileChanged -> {
                                settingsSession.updatePerformanceProfile(revision, action.value)
                            }
                            is NativeSettingsUiAction.BrightnessChanged -> {
                                settingsSession.updateBrightness(revision, action.value)
                            }
                            is NativeSettingsUiAction.TileUrlChanged -> {
                                settingsSession.updateMapTileUrl(revision, action.value)
                            }
                            is NativeSettingsUiAction.RoutingProviderChanged -> {
                                settingsSession.updateRoutingProvider(revision, action.value)
                            }
                            is NativeSettingsUiAction.GraphHopperServerChanged -> {
                                settingsSession.updateGraphHopperServer(revision, action.value)
                            }
                            is NativeSettingsUiAction.SpeedometerChanged -> {
                                settingsSession.updateSpeedometer(revision, action.value)
                            }
                            is NativeSettingsUiAction.CursorStyleChanged -> {
                                settingsSession.updateCursorStyle(revision, action.value)
                            }
                            is NativeSettingsUiAction.CursorColorChanged -> {
                                settingsSession.updateCursorColor(revision, action.value)
                            }
                            is NativeSettingsUiAction.SearchEngineChanged -> {
                                settingsSession.updateSearchEngine(revision, action.value)
                            }
                            is NativeSettingsUiAction.VoiceGenderChanged -> {
                                settingsSession.updateVoiceGender(revision, action.value)
                            }
                            is NativeSettingsUiAction.VoiceSpeedChanged -> {
                                settingsSession.updateVoiceSpeedStage(revision, action.stage)
                            }
                            is NativeSettingsUiAction.VoiceVolumeChanged -> {
                                settingsSession.updateVoiceVolume(revision, action.value)
                            }
                            NativeSettingsUiAction.OpenMapsAttribution ->
                                onOpenExternal("https://www.openstreetmap.org/copyright")
                            NativeSettingsUiAction.OpenOfflinePackages -> {
                                offlinePackagesState = offlinePackagesState.copy(
                                    installed = offlinePackagesGateway?.installed().orEmpty(),
                                    availableBytes = offlinePackagesGateway?.availableBytes() ?: 0L,
                                    messageResource = null,
                                )
                                offlinePackagesVisible = true
                                settingsSession.hide(revision)
                            }
                            NativeSettingsUiAction.ExportFavorites ->
                                nostrHost?.exportFavorites() ?: run {
                                    val nextRevision = savedPlacesState.revision.coerceAtLeast(0L) + 1L
                                    savedPlacesSession.show(nextRevision, favorites, parkingPosition)
                                    settingsSession.hide(revision)
                                }
                            NativeSettingsUiAction.ImportFavorites ->
                                nostrHost?.requestImport() ?: run {
                                    val nextRevision = savedPlacesState.revision.coerceAtLeast(0L) + 1L
                                    savedPlacesSession.show(nextRevision, favorites, parkingPosition)
                                    settingsSession.hide(revision)
                                }
                            NativeSettingsUiAction.MeshPickDevice -> meshHost?.pickDevice()
                            NativeSettingsUiAction.MeshForgetDevice -> meshHost?.forgetDevice()
                            NativeSettingsUiAction.MeshConfigureChannel -> meshHost?.configureChannel()
                            NativeSettingsUiAction.MeshClearQueue -> meshHost?.clearQueue()
                            NativeSettingsUiAction.MeshOpenLocalApiApp -> meshHost?.openLocalApiApp()
                            NativeSettingsUiAction.SyncPush -> nostrHost?.push()
                            NativeSettingsUiAction.SyncPull -> nostrHost?.pull()
                            NativeSettingsUiAction.EditSyncPassphrase -> nostrHost?.editSyncPassphrase()
                            NativeSettingsUiAction.EditSyncRelay -> nostrHost?.editSyncRelay()
                            NativeSettingsUiAction.ConfigureRoutingKey -> {
                                routingKeyPrompt = NativeShellPrompt(
                                    title = R.string.native_settings_api_key_hint,
                                    hint = R.string.native_settings_api_key_hint,
                                    secret = true,
                                    confirmLabel = R.string.native_settings_nwc_save,
                                    removeLabel = if (settingsState.values.routingApiKeyConfigured) {
                                        R.string.native_settings_nwc_remove
                                    } else {
                                        null
                                    },
                                    onResult = { result ->
                                        if (result != null && onRoutingKeyChanged(result)) {
                                            settingsSession.refresh(
                                                settingsSession.state.value.revision,
                                                settingsSession.state.value.values.copy(
                                                    routingApiKeyConfigured = result.isNotEmpty(),
                                                ),
                                            )
                                        }
                                    },
                                )
                            }
                            NativeSettingsUiAction.TestGraphHopper -> {
                                val server = settingsState.values.graphHopperServer.trim()
                                if (server.isEmpty()) {
                                    Toast.makeText(context, R.string.native_settings_gh_url_required, Toast.LENGTH_SHORT).show()
                                } else {
                                    journeyScope.launch {
                                        val reachable = journeyGateway?.probeRoutingServer(server, null) == true
                                        Toast.makeText(
                                            context,
                                            if (reachable) R.string.native_settings_gh_reachable else R.string.native_settings_gh_unreachable,
                                            Toast.LENGTH_LONG,
                                        ).show()
                                    }
                                }
                            }
                            NativeSettingsUiAction.ConfigureNwc -> {
                                nwcInput = ""
                                nwcError = false
                                nwcDialogVisible = true
                            }
                            NativeSettingsUiAction.OpenSource ->
                                onOpenExternal("https://github.com/roadstrapp/roadstr-app")
                            NativeSettingsUiAction.SupportRoadstr ->
                                onOpenExternal("lightning:lwb89@blink.sv")
                            NativeSettingsUiAction.OpenSavedPlaces -> {
                                val nextRevision = savedPlacesState.revision.coerceAtLeast(0L) + 1L
                                savedPlacesSession.show(nextRevision, favorites, parkingPosition)
                                settingsSession.hide(revision)
                            }
                            NativeSettingsUiAction.OpenJourney -> {
                                if (journeySnapshot != null) {
                                    journeyCatalogVisible = false
                                    journeyVisible = true
                                    settingsSession.hide(revision)
                                }
                            }
                            is NativeSettingsUiAction.EditFavorite -> {
                                val place = favorites.getOrNull(action.index)
                                val nextRevision = savedPlacesState.revision.coerceAtLeast(0L) + 1L
                                if (place != null && savedPlacesSession.show(nextRevision, favorites, parkingPosition)) {
                                    favoriteEditorFromSettings = true
                                    favoriteEditorIndex = action.index
                                    favoriteEditorLabel = place.label
                                    favoriteEditorAddress = place.address
                                    favoriteEditorOriginalAddress = place.address
                                    favoriteEditorError = false
                                    favoriteEditorVisible = true
                                }
                            }
                            is NativeSettingsUiAction.DeleteFavorite -> {
                                val nextRevision = savedPlacesState.revision.coerceAtLeast(0L) + 1L
                                if (savedPlacesSession.show(nextRevision, favorites, parkingPosition)) {
                                    if (savedPlacesSession.delete(nextRevision, action.index)) {
                                        favorites = savedPlacesSession.state.value.favorites
                                        onFavoritesChanged(favorites)
                                        nostrHost?.favoritesChangedLocally(favorites)
                                    }
                                    savedPlacesSession.hide(nextRevision)
                                }
                            }
                            NativeSettingsUiAction.OpenWebSearch -> webPanelVisible = true
                            NativeSettingsUiAction.DownloadVoiceModel -> voiceGateway?.downloadAssets()
                            NativeSettingsUiAction.DownloadSpeechModel -> speechGateway?.downloadModel()
                            NativeSettingsUiAction.CancelSpeechDownload -> speechGateway?.cancelDownload()
                            NativeSettingsUiAction.DeleteSpeechModel -> speechGateway?.deleteModel()
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                    webSearchActive = NativeWebSearchEditor.isActive(webSettings),
                )
                AnimatedVisibility(
                    visible = journeyVisible,
                    modifier = Modifier.align(Alignment.Center),
                    enter = fadeIn(tween(280)) + slideInHorizontally(tween(460)) { it / 4 } +
                        scaleIn(tween(460), initialScale = .98f),
                    exit = fadeOut(tween(190)) + slideOutHorizontally(tween(320)) { it / 7 } +
                        scaleOut(tween(300), targetScale = .99f),
                ) {
                    journeySnapshot?.let { snapshot ->
                        NativeJourneyPanel(
                            snapshot = snapshot,
                            languageCode = settingsState.values.languageCode ?: Locale.getDefault().language,
                            imperial = settingsState.values.imperialUnits,
                            showCatalog = journeyCatalogVisible,
                            onShowCatalog = { journeyCatalogVisible = true },
                            onHideCatalog = { journeyCatalogVisible = false },
                            onClear = onJourneyClear,
                            syncSnapshot = journeySyncSnapshot,
                            syncEnabled = settingsState.values.journeySyncEnabled,
                            onSync = onJourneySync,
                            publicBadgesConfigured = nostr?.badges != null && nostr.badgeIssuerPubkey != null,
                            publicBadgeStates = publicBadgeStates,
                            onShowPublicBadge = showPublicBadge@{ achievement ->
                                val bridge = nostr ?: return@showPublicBadge
                                val issuer = bridge.badgeIssuerPubkey ?: return@showPublicBadge
                                val service = bridge.badges ?: return@showPublicBadge
                                val recipient = bridge.signer.pubkeyHex
                                if (recipient == null) {
                                    publicBadgeStates = publicBadgeStates + (
                                        achievement.id to JourneyPublicBadgeState(JourneyPublicBadgePhase.ERROR)
                                    )
                                    Toast.makeText(
                                        context,
                                        R.string.native_journey_public_badge_signer,
                                        Toast.LENGTH_LONG,
                                    ).show()
                                    return@showPublicBadge
                                }
                                val current = publicBadgeStates[achievement.id]?.phase
                                if (current == JourneyPublicBadgePhase.CHECKING ||
                                    current == JourneyPublicBadgePhase.PUBLISHING ||
                                    current == JourneyPublicBadgePhase.PUBLISHED
                                ) {
                                    return@showPublicBadge
                                }
                                publicBadgeStates = publicBadgeStates + (
                                    achievement.id to JourneyPublicBadgeState(JourneyPublicBadgePhase.CHECKING)
                                )
                                journeyScope.launch {
                                    val award = runCatching {
                                        service.findAward(
                                            Nip58BadgeReference(issuer, achievement.nip58Identifier),
                                            recipient,
                                        )
                                    }.getOrNull()
                                    if (award == null) {
                                        publicBadgeStates = publicBadgeStates + (
                                            achievement.id to JourneyPublicBadgeState(JourneyPublicBadgePhase.NOT_ISSUED)
                                        )
                                        return@launch
                                    }
                                    publicBadgeStates = publicBadgeStates + (
                                        achievement.id to JourneyPublicBadgeState(JourneyPublicBadgePhase.PUBLISHING)
                                    )
                                    val published = runCatching { service.addToProfile(award) }.getOrDefault(false)
                                    publicBadgeStates = publicBadgeStates + (
                                        achievement.id to JourneyPublicBadgeState(
                                            if (published) JourneyPublicBadgePhase.PUBLISHED
                                            else JourneyPublicBadgePhase.ERROR,
                                        )
                                    )
                                }
                            },
                            onClose = {
                                journeyCatalogVisible = false
                                journeyVisible = false
                            },
                        )
                    }
                }
                fun startOfflineDownloads(artifacts: List<OfflinePackageArtifact>, allowMobileDataOnce: Boolean) {
                    val gateway = offlinePackagesGateway ?: return
                    val queue = artifacts.distinctBy { it.id }
                    if (queue.isEmpty()) return
                    offlineDownloadJob?.cancel()
                    offlineDownloadJob = journeyScope.launch {
                        for (artifact in queue) {
                            if (!offlinePackagesVisible) return@launch
                            offlinePackagesState = offlinePackagesState.copy(
                                busyPackageId = artifact.id,
                                progress = 0.0,
                                progressReceivedBytes = 0L,
                                progressTotalBytes = artifact.sizeBytes,
                                activeArtifactLabel = artifact.label?.takeIf(String::isNotBlank) ?: artifact.id,
                                messageResource = null,
                                mobileConfirmation = null,
                            )
                            val lastProgressUpdate = AtomicLong(0L)
                            val result = runCatching {
                                gateway.install(artifact, allowMobileDataOnce) { received, total ->
                                    val now = SystemClock.elapsedRealtime()
                                    if (received >= total || now - lastProgressUpdate.get() >= 100L) {
                                        lastProgressUpdate.set(now)
                                        journeyScope.launch {
                                            if (offlinePackagesState.busyPackageId == artifact.id) {
                                                offlinePackagesState = offlinePackagesState.copy(
                                                    progress = if (total == 0L) 0.0 else received.toDouble() / total,
                                                    progressReceivedBytes = received,
                                                    progressTotalBytes = total,
                                                )
                                            }
                                        }
                                    }
                                }
                            }.getOrNull()
                            if (!offlinePackagesVisible) return@launch
                            val rejected = (result as? OfflineInstallOutcome.Rejected)?.reason
                            offlinePackagesState = offlinePackagesState.copy(
                                installed = gateway.installed(),
                                availableBytes = gateway.availableBytes(),
                                busyPackageId = null,
                                progress = 0.0,
                                progressReceivedBytes = 0L,
                                progressTotalBytes = 0L,
                                activeArtifactLabel = null,
                                mobileConfirmation = if (rejected == OfflineDownloadRejection.MobileDataConfirmationRequired) artifact else null,
                                messageResource = when {
                                    result is OfflineInstallOutcome.Installed -> R.string.native_offline_installed
                                    rejected == OfflineDownloadRejection.MobileDataConfirmationRequired -> null
                                    rejected == OfflineDownloadRejection.ArtifactInvalid || rejected == OfflineDownloadRejection.IntegrityFailure -> R.string.native_offline_dataset_invalid
                                    else -> R.string.native_offline_download_failed
                                },
                            )
                            if (rejected == OfflineDownloadRejection.MobileDataConfirmationRequired || result !is OfflineInstallOutcome.Installed) {
                                return@launch
                            }
                        }
                        offlineDownloadJob = null
                    }
                }
                RoadstrScreenReveal(offlinePackagesVisible) {
                    BackHandler(enabled = offlinePackagesVisible) { offlinePackagesVisible = false }
                    NativeOfflinePackagesPanel(
                        snapshot = offlinePackagesState,
                        onManifestUrlChanged = { value ->
                            offlinePackagesState = offlinePackagesState.copy(
                                manifestUrl = value.take(2_048),
                                messageResource = null,
                            )
                        },
                        onLoadCatalog = {
                            val gateway = offlinePackagesGateway
                            val manifestUrl = offlinePackagesState.manifestUrl.trim()
                            val validManifestUrl = runCatching {
                                OfflinePackageManifestProtocol.validateUrl(manifestUrl)
                            }.isSuccess
                            if (!validManifestUrl) {
                                offlinePackagesState = offlinePackagesState.copy(
                                    messageResource = R.string.native_offline_manifest_invalid,
                                )
                            } else if (gateway == null) {
                                offlinePackagesState = offlinePackagesState.copy(
                                    messageResource = R.string.native_offline_catalog_unavailable,
                                )
                            } else {
                                offlinePackagesState = offlinePackagesState.copy(
                                    busyPackageId = "manifest",
                                    messageResource = null,
                                )
                                journeyScope.launch {
                                    val result = runCatching {
                                        gateway.loadManifest(manifestUrl)
                                    }
                                    offlinePackagesState = offlinePackagesState.copy(
                                        manifest = result.getOrNull(),
                                        busyPackageId = null,
                                        messageResource = if (result.isFailure) {
                                            R.string.native_offline_download_failed
                                        } else {
                                            null
                                        },
                                    )
                                }
                            }
                        },
                        onProviderSelected = { provider ->
                            offlinePackagesState = offlinePackagesState.copy(
                                provider = provider,
                                providerLoadedFromCache = false,
                                manifest = null,
                                catalogRoot = OfflineGeographicCatalog.world(),
                                messageResource = null,
                            )
                            offlineProviderRefreshKey++
                        },
                        onDownload = { artifact, allowMobile -> startOfflineDownloads(listOf(artifact), allowMobile) },
                        onDownloadSelected = { artifacts -> startOfflineDownloads(artifacts, false) },
                        onCancelDownload = {
                            offlineDownloadJob?.cancel()
                            offlineDownloadJob = null
                            offlinePackagesState = offlinePackagesState.copy(
                                busyPackageId = null,
                                progress = 0.0,
                                progressReceivedBytes = 0L,
                                progressTotalBytes = 0L,
                                activeArtifactLabel = null,
                            )
                        },
                        onDelete = { id ->
                            offlinePackagesGateway?.delete(id)
                            offlinePackagesState = offlinePackagesState.copy(
                                installed = offlinePackagesGateway?.installed().orEmpty(),
                                availableBytes = offlinePackagesGateway?.availableBytes() ?: 0L,
                            )
                        },
                        onClose = { offlinePackagesVisible = false },
                        modifier = Modifier.align(Alignment.TopCenter),
                    )
                }
                RoadstrScreenReveal(webBrowser?.inApp == true && browserState.open) {
                    webBrowser?.let { browser ->
                        NativeWebBrowserScreen(
                            state = browserState,
                            onBack = browser::goBack,
                            onForward = browser::goForward,
                            onReload = browser::reload,
                            onClose = browser::close,
                            onOpenExternal = onOpenExternal,
                            onNavigateHere = browser::navigateToPagePlace,
                            onConfirmAction = browser::confirmAction,
                            onDismissAction = browser::dismissAction,
                            modifier = Modifier.align(Alignment.BottomCenter),
                            content = { pageModifier -> browser.Content(pageModifier) },
                        )
                    }
                }
                RoadstrScreenReveal(webPanelVisible) {
                    NativeWebSearchPanel(
                        settings = webSettings,
                        status = webStatus,
                        onClose = { webPanelVisible = false },
                        onModeChanged = { updateWebSettings(NativeWebSearchEditor.setMode(webSettings, it)) },
                        onEndpointSubmitted = { text ->
                            val edit = NativeWebSearchEditor.setEndpoint(webSettings, text)
                            if (edit.settings != webSettings) updateWebSettings(edit.settings)
                            edit.rejection
                        },
                        onOwnInstanceChanged = { updateWebSettings(NativeWebSearchEditor.setOwnInstance(webSettings, it)) },
                        onStrictChanged = { updateWebSettings(webSettings.copy(strictSources = it)) },
                        onSafeSearchChanged = { updateWebSettings(webSettings.copy(safeSearch = it)) },
                        onTest = {
                            val edits = webEditCount
                            webStatus = NativeWebSearchStatus.Testing
                            journeyScope.launch {
                                val result = runWebConnectionTest {
                                    journeyGateway?.testWebSearch() ?: ConnectionTest.NotConfigured
                                }
                                if (edits == webEditCount) webStatus = result
                            }
                        },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
                if (transitUiState.status == app.roadstr.feature.transit.NativeTransitUiStatus.Hidden) {
                    NativeRoutePlanningPanel(
                    snapshot = routePlanningState,
                    onOriginChanged = { value ->
                        routePlanningSession.updateOrigin(routePlanningState.revision, value)
                    },
                    onUseMyLocation = { myLocationRequest = routePlanningState.revision },
                    onStopChanged = { index, value ->
                        routePlanningSession.updateStop(routePlanningState.revision, index, value)
                    },
                    onAddStop = {
                        routePlanningSession.addStop(routePlanningState.revision)
                    },
                    onRemoveStop = { index ->
                        routePlanningSession.removeStop(routePlanningState.revision, index)
                    },
                    onMoveStop = { fromIndex, toIndex ->
                        routePlanningSession.reorderStop(
                            routePlanningState.revision,
                            fromIndex,
                            toIndex,
                        )
                    },
                    onModeChanged = { mode ->
                        val recalculate = routePlanningState.status == NativeRoutePlanningStatus.Alternatives
                        if (routePlanningSession.selectMode(routePlanningState.revision, mode) && recalculate) {
                            journeyCoordinator?.calculateRoute(
                                snapshot = routePlanningSession.state.value,
                                gpsPoint = gpsSearchPoint,
                                myLocationLabel = myLocationLabel,
                                avoidUnpavedRoads = settingsState.values.avoidUnpavedRoads,
                            )
                        }
                    },
                    onCalculate = {
                        journeyCoordinator?.calculateRoute(
                            snapshot = routePlanningState,
                            gpsPoint = gpsSearchPoint,
                            myLocationLabel = myLocationLabel,
                            avoidUnpavedRoads = settingsState.values.avoidUnpavedRoads,
                        )
                    },
                    onSelectAlternative = { index ->
                        routePlanningSession.selectAlternative(routePlanningState.revision, index)
                    },
                    onAvoidanceChanged = { enabled ->
                        if (routePlanningSession.setAvoidanceState(
                            routePlanningState.revision,
                            enabled,
                            loading = false,
                        )) {
                            journeyCoordinator?.calculateRoute(
                                snapshot = routePlanningSession.state.value,
                                gpsPoint = gpsSearchPoint,
                                myLocationLabel = myLocationLabel,
                                avoidUnpavedRoads = settingsState.values.avoidUnpavedRoads,
                            )
                        }
                    },
                    onSave = {
                        savedRouteName = editingSavedRoute?.name
                            ?: routePlanningState.destinationLabel.orEmpty()
                        saveRouteDialogVisible = true
                    },
                    onConfirm = {
                        // Commit and start in the same tap. The Preview state is
                        // retained internally for the atomic hand-off only; it
                        // is never presented as a second confirmation window.
                        if (routePlanningSession.confirmSelection(routePlanningState.revision)) {
                            startSelectedRoute()
                        }
                    },
                    onStart = startSelectedRoute,
                    onCancel = {
                        journeyCoordinator?.cancelRoute()
                    },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .onSizeChanged { routePanelHeightPixels = it.height },
                    )
                }
                if (transitNavigationState.stage == NativeTransitNavigationStage.Ended) {
                    NativeTransitItinerariesPanel(
                        snapshot = transitUiState,
                        transportMode = transitMode,
                        onSelect = { index ->
                            transitJourneySession.select(transitUiState.revision, index)
                        },
                        onCancel = {
                            if (transitUiState.revision >= 0) {
                                transitJourneySession.clear(transitUiState.revision)
                            }
                        },
                        onRetry = {
                            journeyCoordinator?.calculateRoute(
                                snapshot = routePlanningSession.state.value,
                                gpsPoint = gpsSearchPoint,
                                myLocationLabel = myLocationLabel,
                                avoidUnpavedRoads = settingsState.values.avoidUnpavedRoads,
                            )
                        },
                        onModeChanged = { selected ->
                            transitMode = selected
                            if (selected != NativeTransitTransportMode.Transit) {
                                transitJourneySession.clear(transitUiState.revision)
                                val routeMode = when (selected) {
                                    NativeTransitTransportMode.Driving -> app.roadstr.feature.route.NativeRouteTransportMode.Driving
                                    NativeTransitTransportMode.Cycling -> app.roadstr.feature.route.NativeRouteTransportMode.Cycling
                                    NativeTransitTransportMode.Walking -> app.roadstr.feature.route.NativeRouteTransportMode.Walking
                                    NativeTransitTransportMode.Transit -> app.roadstr.feature.route.NativeRouteTransportMode.Transit
                                }
                                if (routePlanningSession.selectMode(routePlanningState.revision, routeMode)) {
                                    journeyCoordinator?.calculateRoute(
                                        snapshot = routePlanningSession.state.value,
                                        gpsPoint = gpsSearchPoint,
                                        myLocationLabel = myLocationLabel,
                                        avoidUnpavedRoads = settingsState.values.avoidUnpavedRoads,
                                    )
                                }
                            }
                        },
                        onOpenAttribution = onOpenExternal,
                        onSave = {
                            val revision = transitUiState.revision
                            val plan = transitJourneySession.currentPlan(revision)
                            val itinerary = transitJourneySession.selectedItinerary(revision)
                            if (plan != null && itinerary != null) {
                                val destinationLabel = transitUiState.destinationLabel
                                    ?: transitDestinationFallback
                                val saved = runCatching {
                                    NativeSavedTransitProtocol.create(
                                        name = destinationLabel,
                                        originLabel = myLocationLabel,
                                        destinationLabel = destinationLabel,
                                        plan = plan,
                                        itinerary = itinerary,
                                        timezone = java.time.ZoneId.systemDefault(),
                                        now = java.time.Instant.now(),
                                    )
                                }.getOrNull()
                                if (saved != null) {
                                    updateSavedTransit(
                                        NativeSavedTransitProtocol.upsert(savedTransitJourneys, saved),
                                    )
                                }
                            }
                        },
                        onStart = {
                            val revision = transitUiState.revision
                            val itinerary = transitJourneySession.selectedItinerary(revision)
                            if (itinerary != null && !activeNavigationState.active &&
                                transitNavigationSession.start(revision, itinerary)
                            ) {
                                transitStopBoardJob?.cancel()
                                if (transitStopBoardState.status != NativeTransitStopBoardStatus.Hidden) {
                                    transitStopBoardSession.hide(transitStopBoardState.revision)
                                }
                                voiceGateway?.setMuted(!settingsState.values.voiceEnabled)
                                cameraSession.configure(
                                    headingUp = true,
                                    navigating = true,
                                    zoom = NativeMapCameraSession.DEFAULT_ZOOM,
                                    pitchDegrees = NativeMapCameraSession.NAVIGATION_PITCH,
                                    screenHeightPixels = screenHeightPixels,
                                )
                            }
                        },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
                NativeTransitItinerariesPanel(
                    snapshot = transitAlternativeState,
                    transportMode = NativeTransitTransportMode.Transit,
                    onSelect = { index ->
                        transitAlternativeSession.select(transitAlternativeState.revision, index)
                    },
                    onCancel = {
                        transitUpdateJob?.cancel()
                        if (transitAlternativeState.revision >= 0) {
                            transitAlternativeSession.clear(transitAlternativeState.revision)
                        }
                        transitReplanRevision = -1L
                    },
                    onRetry = { transitNavigationSession.markMissed() },
                    onModeChanged = {},
                    onOpenAttribution = onOpenExternal,
                    onStart = {
                        val revision = transitAlternativeState.revision
                        val replacement = transitAlternativeSession.selectedItinerary(revision)
                        val plan = transitAlternativeSession.currentPlan(revision)
                        val selectedIndex = transitAlternativeState.selectedIndex
                        if (replacement != null && plan != null && selectedIndex != null &&
                            transitNavigationSession.replaceAfterConfirmation(revision, replacement)
                        ) {
                            val label = transitAlternativeState.destinationLabel
                            if (transitJourneySession.begin(revision, label)) {
                                transitJourneySession.submitPlan(revision, plan, label, selectedIndex)
                            }
                            transitAlternativeSession.clear(revision)
                            transitReplanRevision = -1L
                        }
                    },
                    showModeChoices = false,
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
                NativeTransitStopBoardPanel(
                    snapshot = transitStopBoardState,
                    onClose = {
                        transitStopBoardJob?.cancel()
                        transitStopBoardSession.hide(transitStopBoardState.revision)
                    },
                    onRefresh = {
                        transitStopBoardState.stop?.let(loadTransitStopBoard)
                    },
                    onShowLines = {
                        val gateway = journeyGateway
                        val stop = transitStopBoardState.stop
                        if (gateway != null && stop != null) {
                            transitOperationalJob?.cancel()
                            val revision = transitOperationalState.revision.coerceAtLeast(0L) + 1L
                            if (transitOperationalSession.beginLines(revision, stop)) {
                                transitOperationalJob = journeyScope.launch {
                                    transitOperationalSession.submitLines(
                                        revision,
                                        gateway.transitLines(
                                            stop,
                                            settingsState.values.languageCode ?: Locale.getDefault().language,
                                        ),
                                    )
                                }
                            }
                        }
                    },
                    onDepartureSelected = { departure ->
                        val gateway = journeyGateway
                        if (gateway != null) {
                            transitOperationalJob?.cancel()
                            val revision = transitOperationalState.revision.coerceAtLeast(0L) + 1L
                            val title = listOf(departure.line, departure.direction).joinToString(" · ")
                            if (transitOperationalSession.beginTrip(revision, title, departure.tripId)) {
                                transitOperationalJob = journeyScope.launch {
                                    transitOperationalSession.submitTrip(
                                        revision,
                                        gateway.transitTrip(
                                            departure.tripId,
                                            settingsState.values.languageCode ?: Locale.getDefault().language,
                                        ),
                                    )
                                }
                            }
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
                NativeTransitOperationalDetailsPanel(
                    snapshot = transitOperationalState,
                    onClose = {
                        transitOperationalJob?.cancel()
                        transitOperationalSession.hide()
                    },
                    onRetry = {
                        val gateway = journeyGateway ?: return@NativeTransitOperationalDetailsPanel
                        val revision = transitOperationalState.revision.coerceAtLeast(0L) + 1L
                        val stop = transitOperationalState.stop
                        val reference = transitOperationalState.tripReference
                        transitOperationalJob?.cancel()
                        when {
                            stop != null && transitOperationalSession.beginLines(revision, stop) -> {
                                transitOperationalJob = journeyScope.launch {
                                    transitOperationalSession.submitLines(
                                        revision,
                                        gateway.transitLines(stop, settingsState.values.languageCode ?: Locale.getDefault().language),
                                    )
                                }
                            }
                            reference != null && transitOperationalSession.beginTrip(
                                revision,
                                transitOperationalState.title,
                                reference,
                            ) -> {
                                transitOperationalJob = journeyScope.launch {
                                    transitOperationalSession.submitTrip(
                                        revision,
                                        gateway.transitTrip(reference, settingsState.values.languageCode ?: Locale.getDefault().language),
                                    )
                                }
                            }
                        }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
                if (transitAlternativeState.status == app.roadstr.feature.transit.NativeTransitUiStatus.Hidden) {
                    NativeTransitNavigationHud(
                        snapshot = transitNavigationState,
                        onBoarded = transitNavigationSession::confirmBoarded,
                        onAlighted = {
                            if (transitNavigationSession.confirmAlighted()) {
                                transitNavigationSession.requestVerification()
                            }
                        },
                        onWalkCompleted = {
                            if (transitNavigationSession.confirmWalkComplete()) {
                                transitNavigationSession.requestVerification()
                            }
                        },
                        onMissed = transitNavigationSession::markMissed,
                        onVerify = transitNavigationSession::requestVerification,
                        onEnd = { exitNavigationDialogVisible = true },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
                RoadstrScreenReveal(placeState.status != app.roadstr.feature.place.NativePlaceUiStatus.Hidden) {
                NativePlaceDetailsPanel(
                    snapshot = placeState,
                    onCancel = {
                        if (placeState.revision >= 0) {
                            placeSession.hide(placeState.revision)
                        }
                    },
                    onNavigate = {
                        val point = placeState.point
                        if (point != null) {
                            cameraSession.focus(
                                point = NativeMapPoint(point.latitude, point.longitude),
                                nowMillis = SystemClock.elapsedRealtime(),
                            )
                            val accepted = journeyCoordinator?.selectDestinationAndCalculate(
                                label = placeState.title ?: "Dropped pin",
                                point = point,
                                gpsPoint = gpsSearchPoint,
                                myLocationLabel = myLocationLabel,
                                avoidUnpavedRoads = settingsState.values.avoidUnpavedRoads,
                            ) == true
                            if (accepted) placeSession.hide(placeState.revision)
                        }
                    },
                    onOpenWebsite = { uri -> onOpenExternal(uri.toString()) },
                    onOpenArticle = { article ->
                        val revision = wikipediaState.revision.coerceAtLeast(0L) + 1L
                        wikipediaSession.open(revision, article.toString(), placeState.title ?: "Wikipedia")
                    },
                    searchEngineName = settingsState.values.searchEngine.displayName,
                    onSearchWeb = { query ->
                        onOpenExternal(settingsState.values.searchEngine.searchUrl(query))
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
                }
                RoadstrScreenReveal(profileState.status != app.roadstr.feature.profile.NativeProfileStatus.Hidden) {
                NativeProfilePanel(
                    snapshot = profileState,
                    onClose = profileSession::hide,
                    onAmberLogin = { revision -> onAmberLogin(revision) },
                    onBunkerLogin = {
                        bunkerMessage = null
                        bunkerInput = ""
                        bunkerDialogVisible = true
                    },
                    onCopyNpub = {
                        identityState.pubkeyHex?.let { pubkey ->
                            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            clipboard.setPrimaryClip(
                                ClipData.newPlainText("npub", NostrNip19.encodePublicKey(pubkey)),
                            )
                        }
                    },
                    onVisibilityChanged = { revision, profilePublic ->
                        profileSession.updateVisibility(revision, profilePublic)
                        settingsSession.updateBoolean(
                            settingsSession.state.value.revision,
                            NativeSettingsBooleanKey.ProfilePublic,
                            profilePublic,
                        )
                        nostrHost?.visibilityChanged(profilePublic)
                    },
                    onReportSelected = { id ->
                        myReports.firstOrNull { it.id == id }?.let { event ->
                            profileSession.hide(profileState.revision)
                            cameraSession.focus(
                                NativeMapPoint(event.latitude, event.longitude),
                                SystemClock.elapsedRealtime(),
                            )
                            nostrHost?.reports?.showEvent(event)
                        }
                    },
                    onLogout = { _ ->
                        identityGateway?.logout()
                        // A ready profile cannot become "not connected" in place: start a new one, which
                        // finds nobody logged in and shows the choice of login methods.
                        profileSession.begin(profileState.revision.coerceAtLeast(0L) + 1L, ownProfile = true)
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
                }
                RoadstrScreenReveal(historyVisible) {
                    NativeRouteHistoryPanel(
                        entries = routeHistory,
                        onSelect = { entry ->
                            // The same as tapping that place on the map: focus it and
                            // show the place sheet with "navigate here" and the preview.
                            historyVisible = false
                            journeyScope.launch {
                                cameraSession.focus(entry.point, SystemClock.elapsedRealtime())
                            }
                            inspectPlace(entry.point)
                        },
                        onRemove = { entry ->
                            updateRouteHistory(NativeRouteHistoryProtocol.remove(routeHistory, entry))
                        },
                        onClear = { updateRouteHistory(emptyList()) },
                        onOpenSavedRoutes = {
                            historyVisible = false
                            savedRoutesVisible = true
                        },
                        onClose = { historyVisible = false },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
                RoadstrScreenReveal(savedRoutesVisible) {
                    NativeSavedRoutesPanel(
                        routes = savedRoutes,
                        onStart = { saved ->
                            savedRoutesVisible = false
                            editingSavedRoute = null
                            startingSavedRoute = journeyCoordinator?.openSavedRoute(saved) == true
                            if (startingSavedRoute) startSelectedRoute()
                        },
                        onRecalculate = { saved ->
                            savedRoutesVisible = false
                            editingSavedRoute = saved
                            if (journeyCoordinator?.editSavedRoute(saved, gpsSnapshot.fix != null) == true) {
                                journeyCoordinator.calculateRoute(
                                    routePlanningSession.state.value,
                                    gpsSearchPoint,
                                    myLocationLabel,
                                    saved.preferences.avoidUnpavedRoads,
                                )
                            }
                        },
                        onEdit = { saved ->
                            savedRoutesVisible = false
                            editingSavedRoute = saved
                            journeyCoordinator?.editSavedRoute(saved, gpsSnapshot.fix != null)
                        },
                        onRename = { saved ->
                            renameSavedRoute = saved
                            savedRouteName = saved.name
                        },
                        onDelete = { saved ->
                            updateSavedRoutes(NativeSavedRouteProtocol.remove(savedRoutes, saved.id))
                        },
                        onClose = { savedRoutesVisible = false },
                        onOpenTransitJourneys = {
                            savedRoutesVisible = false
                            savedTransitVisible = true
                        },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
                RoadstrScreenReveal(savedTransitVisible) {
                    NativeSavedTransitJourneysPanel(
                        journeys = savedTransitJourneys,
                        selected = selectedSavedTransit,
                        onSelect = { selectedSavedTransit = it },
                        onView = { saved, useUpdated ->
                            val itinerary = saved.updated.takeIf { useUpdated } ?: saved.original
                            val plan = app.roadstr.core.network.TransitParsedPlan(
                                itineraries = listOf(itinerary),
                                provider = saved.provider,
                                searchedAt = saved.lastVerifiedAt ?: saved.savedAt,
                                origin = saved.query.origin,
                                destination = saved.query.destination,
                                requestedDeparture = saved.query.requestedDeparture,
                            )
                            val revision = maxOf(transitUiState.revision, 0L) + 1L
                            if (transitJourneySession.begin(revision, saved.query.destinationLabel)) {
                                transitJourneySession.submitPlan(
                                    revision,
                                    plan,
                                    saved.query.destinationLabel,
                                )
                                transitMode = NativeTransitTransportMode.Transit
                                savedTransitVisible = false
                                selectedSavedTransit = null
                            }
                        },
                        onVerify = { saved ->
                            val gateway = journeyGateway
                            if (gateway != null) {
                                savedTransitVerifyJob?.cancel()
                                savedTransitVerifyJob = journeyScope.launch {
                                    val updated = saved.original.id?.let { reference ->
                                        (gateway.transitRefresh(
                                            reference,
                                            settingsState.values.languageCode ?: Locale.getDefault().language,
                                        ) as? NativeTransitData)?.value
                                    } ?: (gateway.transitReplan(
                                        origin = SearchResponsePoint(
                                            saved.query.origin.latitude,
                                            saved.query.origin.longitude,
                                        ),
                                        destination = SearchResponsePoint(
                                            saved.query.destination.latitude,
                                            saved.query.destination.longitude,
                                        ),
                                        earliestDeparture = saved.query.requestedDeparture,
                                        providerId = saved.provider.id,
                                        languageCode = settingsState.values.languageCode ?: Locale.getDefault().language,
                                    ) as? NativeTransitPlan)?.itineraries?.firstOrNull()
                                    val verified = NativeSavedTransitProtocol.withUpdate(
                                        saved,
                                        updated,
                                        java.time.Instant.now(),
                                    )
                                    if (updateSavedTransit(
                                        NativeSavedTransitProtocol.upsert(savedTransitJourneys, verified),
                                    )) {
                                        selectedSavedTransit = verified
                                    }
                                }
                            }
                        },
                        onDelete = { saved ->
                            val next = savedTransitJourneys.filterNot { it.id == saved.id }
                            if (updateSavedTransit(next) && selectedSavedTransit?.id == saved.id) {
                                selectedSavedTransit = null
                            }
                        },
                        onClose = {
                            savedTransitVerifyJob?.cancel()
                            savedTransitVisible = false
                            selectedSavedTransit = null
                        },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
                RoadstrScreenReveal(parkingPanelVisible) {
                    NativeParkingPanel(
                        parking = parkingPosition,
                        canSaveHere = gpsSnapshot.fix != null,
                        onSaveHere = {
                            gpsSnapshot.fix?.point?.let(saveParking)
                            parkingPanelVisible = false
                        },
                        onNavigate = {
                            parkingPosition?.let(navigateToParking)
                            parkingPanelVisible = false
                        },
                        onRemove = {
                            parkingPosition = null
                            onParkingChanged(null)
                            Toast.makeText(context, R.string.native_parking_removed, Toast.LENGTH_SHORT).show()
                            parkingPanelVisible = false
                        },
                        onClose = { parkingPanelVisible = false },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
                contextMenuPoint?.let { point ->
                    NativeMapContextMenu(
                        point = point,
                        onSaveParking = {
                            saveParking(point)
                            contextMenuPoint = null
                        },
                        onReportEvent = {
                            contextMenuPoint = null
                            nostrHost?.openReport(point)
                        },
                        onWhatsHere = {
                            contextMenuPoint = null
                            inspectPlace(point)
                        },
                        onExplore = {
                            contextMenuPoint = null
                            journeyCoordinator?.exploreArea(
                                SearchResponsePoint(point.latitude, point.longitude),
                            )
                        },
                        onClose = { contextMenuPoint = null },
                        modifier = Modifier.align(Alignment.BottomCenter),
                    )
                }
                RoadstrScreenReveal(
                    !favoriteEditorFromSettings && savedPlacesState.status != NativeSavedPlacesStatus.Hidden,
                ) {
                NativeSavedPlacesPanel(
                    snapshot = if (favoriteEditorFromSettings) {
                        app.roadstr.feature.saved.NativeSavedPlacesSnapshot.hidden()
                    } else {
                        savedPlacesState
                    },
                    onAdd = {
                        favoriteEditorIndex = null
                        favoriteEditorLabel = ""
                        favoriteEditorAddress = ""
                        favoriteEditorOriginalAddress = ""
                        favoriteEditorError = false
                        favoriteEditorVisible = true
                    },
                    onEdit = { index, place ->
                        favoriteEditorIndex = index
                        favoriteEditorLabel = place.label
                        favoriteEditorAddress = place.address
                        favoriteEditorOriginalAddress = place.address
                        favoriteEditorError = false
                        favoriteEditorVisible = true
                    },
                    onDelete = { index, _ ->
                        if (savedPlacesSession.delete(savedPlacesState.revision, index)) {
                            favorites = savedPlacesSession.state.value.favorites
                            onFavoritesChanged(favorites)
                            nostrHost?.favoritesChangedLocally(favorites)
                        }
                    },
                    onExport = { nostrHost?.exportFavorites() },
                    onImport = { nostrHost?.requestImport() },
                    onNavigateParking = navigateToParking,
                    onRemoveParking = {
                        parkingPosition = null
                        onParkingChanged(null)
                        savedPlacesSession.clearParking(savedPlacesState.revision)
                    },
                    onClose = { savedPlacesSession.hide(savedPlacesState.revision) },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
                }
                RoadstrScreenReveal(
                    activityInboxState.status != app.roadstr.feature.activity.NativeActivityInboxStatus.Hidden,
                ) {
                NativeActivityInboxPanel(
                    snapshot = activityInboxState,
                    onClose = activityInboxSession::hide,
                    onViewed = { revision ->
                        activityInboxSession.markAllRead(revision)?.let { write -> nostrHost?.inboxChanged(write) }
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
                }
                RoadstrScreenReveal(
                    wikipediaState.status != app.roadstr.feature.wikipedia.NativeWikipediaStatus.Hidden,
                ) {
                NativeWikipediaReader(
                    snapshot = wikipediaState,
                    onClose = {
                        if (wikipediaState.revision >= 0) {
                            wikipediaSession.hide(wikipediaState.revision)
                        }
                    },
                    onOpenExternal = { uri -> onOpenExternal(uri.toString()) },
                    onProgress = { revision, progress ->
                        wikipediaSession.progress(revision, progress)
                    },
                    onPageStarted = { revision, url ->
                        wikipediaSession.pageStarted(revision, url)
                    },
                    onPageFinished = { revision, url, canGoBack ->
                        wikipediaSession.pageFinished(
                            revision,
                            url,
                            canGoBack,
                        )
                    },
                    onFailed = { revision ->
                        wikipediaSession.fail(revision)
                    },
                    onRetry = { revision ->
                        wikipediaSession.retry(revision)
                    },
                )
                }
                NativeNavigationHud(
                    snapshot = if (
                        searchState.status == NativeSearchUiStatus.Hidden &&
                        placeState.status == app.roadstr.feature.place.NativePlaceUiStatus.Hidden &&
                        settingsState.status == NativeSettingsStatus.Hidden &&
                        routePlanningState.status == NativeRoutePlanningStatus.Hidden &&
                        wikipediaState.status == app.roadstr.feature.wikipedia.NativeWikipediaStatus.Hidden &&
                        // The offline-maps screen is a full-screen panel drawn under the HUD;
                        // navigation instructions on top of it hide the download list.
                        !offlinePackagesVisible
                    ) {
                        navigationHudState
                    } else {
                        app.roadstr.feature.navigation.NativeNavigationHudSnapshot.hidden(
                            navigationHudState.revision,
                        )
                    },
                    onStop = { exitNavigationDialogVisible = true },
                    onToggleVoice = {
                        if (activeNavigationSession.toggleVoice(activeNavigationState.revision)) {
                            voiceGateway?.setMuted(activeNavigationSession.state.value.voiceMuted)
                        }
                    },
                    onOpenSettings = showSettings,
                    onBottomPanelHeight = { navPanelHeightPixels = it },
                )
                NativeRoadEventPanels(
                    snapshot = roadEventState,
                    onClose = roadEventSession::hide,
                    onAcceptPrivacy = { revision ->
                        nostrHost?.reports?.acceptPrivacy(revision)
                            ?: roadEventSession.acceptPrivacy(revision)
                    },
                    onSelectCategory = roadEventSession::selectCategory,
                    onCommentChanged = roadEventSession::updateComment,
                    onSpeedChanged = roadEventSession::updateSpeed,
                    onSubmit = { revision -> nostrHost?.reports?.submit(revision) },
                    onOpenReporter = {
                        roadEventState.detail?.reporterNpub?.let { npub -> onOpenExternal("nostr:$npub") }
                    },
                    onVote = { _, stillThere ->
                        roadEventState.detail?.id?.let { id -> nostrHost?.reports?.vote(id, stillThere) }
                    },
                    onEditSpeedLimit = { _, requestId ->
                        val event = nostrHost?.reports?.currentEvent
                        if (event != null && event.id == roadEventState.detail?.id) {
                            if (requestId != null) {
                                nostrHost.reports.acceptEditRequest(event, requestId)
                            } else {
                                nostrHost.promptSpeedLimit(event, settingsState.values.imperialUnits)
                            }
                        }
                    },
                    onZap = {
                        val event = nostrHost?.reports?.currentEvent
                        if (event != null && event.id == roadEventState.detail?.id) nostrHost.zap.open(event)
                    },
                    modifier = Modifier.align(Alignment.BottomCenter),
                )
                NativeNavigationArrivalBanner(
                    visible = activeNavigationState.arrived,
                    onDismiss = {
                        activeNavigationSession.dismissArrival(activeNavigationState.revision)
                    },
                )
                NativeZtlWarningBanner(
                    visible = ztlWarningKey != null && dismissedZtlWarning != ztlWarningKey &&
                        !activeNavigationState.arrived,
                    inside = insideZtl,
                    name = ztlName,
                    acronym = ztlAcronym,
                    navigating = activeNavigationState.active,
                    onDismiss = { dismissedZtlWarning = ztlWarningKey },
                )
                if (saveRouteDialogVisible || renameSavedRoute != null) {
                    val renaming = renameSavedRoute
                    AlertDialog(
                        onDismissRequest = {
                            saveRouteDialogVisible = false
                            renameSavedRoute = null
                        },
                        title = {
                            androidx.compose.material3.Text(
                                stringResource(
                                    if (renaming == null) {
                                        R.string.native_saved_routes_save
                                    } else {
                                        R.string.native_saved_routes_rename
                                    },
                                ),
                            )
                        },
                        text = {
                            OutlinedTextField(
                                value = savedRouteName,
                                onValueChange = {
                                    savedRouteName = it.take(NativeSavedRouteProtocol.MAX_NAME_CHARS)
                                },
                                label = {
                                    androidx.compose.material3.Text(
                                        stringResource(R.string.native_saved_routes_name),
                                    )
                                },
                                singleLine = true,
                            )
                        },
                        confirmButton = {
                            Button(
                                enabled = savedRouteName.isNotBlank(),
                                onClick = {
                                    val now = System.currentTimeMillis()
                                    val updated = if (renaming != null) {
                                        runCatching {
                                            NativeSavedRouteProtocol.rename(renaming, savedRouteName, now)
                                        }.getOrNull()
                                    } else {
                                        journeyCoordinator?.buildSavedRoute(
                                            name = savedRouteName,
                                            providerId = journeyGateway?.routingProviderId()
                                                ?: settingsState.values.routingProvider.storageValue,
                                            engineId = journeyGateway?.routingEngineId()
                                                ?: settingsState.values.routingProvider.storageValue,
                                            avoidUnpavedRoads = settingsState.values.avoidUnpavedRoads,
                                            nowEpochMillis = now,
                                            existing = editingSavedRoute,
                                        )
                                    }
                                    if (updated != null) {
                                        val next = NativeSavedRouteProtocol.upsert(savedRoutes, updated)
                                        if (updateSavedRoutes(next)) {
                                            saveRouteDialogVisible = false
                                            renameSavedRoute = null
                                            editingSavedRoute = null
                                        }
                                    }
                                },
                            ) {
                                androidx.compose.material3.Text(
                                    stringResource(R.string.native_saved_routes_save),
                                )
                            }
                        },
                        dismissButton = {
                            TextButton(
                                onClick = {
                                    saveRouteDialogVisible = false
                                    renameSavedRoute = null
                                },
                            ) {
                                androidx.compose.material3.Text(stringResource(R.string.native_nostr_cancel))
                            }
                        },
                    )
                }
                NativeMyLocationFlow(
                    requestKey = myLocationRequest,
                    gpsSnapshot = gpsSnapshot,
                    onRecheck = onGpsRecheck,
                    onResolve = onGpsAction,
                    onFixed = { revision, point ->
                        myLocationRequest = null
                        routePlanningSession.syncGps(true, myLocationLabel)
                        routePlanningSession.useMyLocation(revision, myLocationLabel)
                        // Show where that is, above the sheet that asked for it.
                        cameraSession.focus(
                            point = point,
                            nowMillis = SystemClock.elapsedRealtime(),
                            bottomPaddingPixels = routeFitBottomInsetPixels.toDouble(),
                        )
                    },
                    onCancel = { myLocationRequest = null },
                )
                if (exitNavigationDialogVisible) {
                    AlertDialog(
                        onDismissRequest = { exitNavigationDialogVisible = false },
                        title = { androidx.compose.material3.Text(stringResource(R.string.native_nav_exit)) },
                        text = { androidx.compose.material3.Text(stringResource(R.string.native_nav_exit_body)) },
                        confirmButton = {
                            Button(onClick = stopNavigation) {
                                androidx.compose.material3.Text(stringResource(R.string.native_nav_exit_confirm))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { exitNavigationDialogVisible = false }) {
                                androidx.compose.material3.Text(stringResource(R.string.native_nav_continue))
                            }
                        },
                    )
                }
                if (favoriteEditorVisible) {
                    AlertDialog(
                        onDismissRequest = {
                            if (!favoriteEditorBusy) favoriteEditorVisible = false
                        },
                        title = {
                            androidx.compose.material3.Text(
                                if (favoriteEditorIndex == null) {
                                    stringResource(R.string.native_saved_add)
                                } else {
                                    favoriteEditorLabel
                                },
                            )
                        },
                        text = {
                            androidx.compose.foundation.layout.Column {
                                OutlinedTextField(
                                    value = favoriteEditorLabel,
                                    onValueChange = {
                                        favoriteEditorLabel = it.take(200)
                                        favoriteEditorError = false
                                    },
                                    label = { androidx.compose.material3.Text(stringResource(R.string.native_saved_label)) },
                                    singleLine = true,
                                    enabled = !favoriteEditorBusy,
                                )
                                OutlinedTextField(
                                    value = favoriteEditorAddress,
                                    onValueChange = {
                                        favoriteEditorAddress = it.take(500)
                                        favoriteEditorError = false
                                    },
                                    modifier = Modifier.padding(top = 10.dp),
                                    label = { androidx.compose.material3.Text(stringResource(R.string.native_place_address)) },
                                    singleLine = true,
                                    enabled = !favoriteEditorBusy,
                                )
                                if (favoriteEditorError) {
                                    androidx.compose.material3.Text(
                                        stringResource(R.string.native_saved_geocoding_error),
                                        modifier = Modifier.padding(top = 8.dp),
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            Button(
                                enabled = !favoriteEditorBusy &&
                                    favoriteEditorLabel.isNotBlank() &&
                                    favoriteEditorAddress.isNotBlank(),
                                onClick = {
                                    favoriteEditorBusy = true
                                    favoriteEditorError = false
                                    journeyScope.launch {
                                        val index = favoriteEditorIndex
                                        val existing = index?.let { favorites.getOrNull(it) }
                                        val point = if (
                                            existing != null &&
                                            favoriteEditorAddress.trim() == favoriteEditorOriginalAddress.trim()
                                        ) {
                                            SearchResponsePoint(
                                                existing.point.latitude,
                                                existing.point.longitude,
                                            )
                                        } else {
                                            runCatching {
                                                journeyGateway?.search(
                                                    query = favoriteEditorAddress.trim(),
                                                    near = gpsSearchPoint,
                                                    languageCode = voiceLanguage,
                                                    onPartial = {},
                                                )?.firstOrNull()?.position
                                            }.getOrNull()
                                        }
                                        if (point == null) {
                                            favoriteEditorBusy = false
                                            favoriteEditorError = true
                                        } else {
                                            val place = NativeSavedPlace(
                                                label = favoriteEditorLabel.trim(),
                                                address = favoriteEditorAddress.trim(),
                                                point = NativeMapPoint(point.latitude, point.longitude),
                                            )
                                            if (savedPlacesSession.upsert(savedPlacesState.revision, place, index)) {
                                                favorites = savedPlacesSession.state.value.favorites
                                                onFavoritesChanged(favorites)
                                                nostrHost?.favoritesChangedLocally(favorites)
                                                favoriteEditorVisible = false
                                            } else {
                                                favoriteEditorError = true
                                            }
                                            favoriteEditorBusy = false
                                        }
                                    }
                                },
                            ) {
                                androidx.compose.material3.Text(stringResource(R.string.native_settings_nwc_save))
                            }
                        },
                        dismissButton = {
                            TextButton(
                                enabled = !favoriteEditorBusy,
                                onClick = { favoriteEditorVisible = false },
                            ) {
                                androidx.compose.material3.Text(stringResource(R.string.native_route_cancel))
                            }
                        },
                    )
                }
                NativeOnboardingFlow(
                    snapshot = onboardingState,
                    performanceProfile = performanceProfile,
                    onPerformanceProfileChanged = { value ->
                        settingsSession.adoptPerformanceProfile(value)?.let(onSettingsChanged)
                    },
                    onPageSelected = { revision, page ->
                        onboardingSession.selectPage(revision, page)
                    },
                    onAmberLogin = { onAmberLogin(onboardingState.revision) },
                    onBunkerLogin = {
                        bunkerMessage = null
                        bunkerInput = ""
                        bunkerDialogVisible = true
                    },
                    onProfileVisibilityChanged = { revision, value ->
                        // Saved and announced like the same switch in Settings; before, the
                        // onboarding choice only lived in the onboarding snapshot and was lost.
                        if (onboardingSession.updateProfileVisibility(revision, value)) {
                            settingsSession.adoptProfilePublic(value)?.let(onSettingsChanged)
                            nostrHost?.visibilityChanged(value)
                        }
                    },
                    onRequestLocation = onGpsAction,
                    onDownloadVoice = { voiceGateway?.downloadAssets() },
                    onOpenDisclosure = { revision ->
                        onboardingSession.openDisclosure(revision)
                    },
                    onAcceptDisclosure = { revision ->
                        if (onboardingSession.acceptDisclosure(revision) != null) {
                            onOnboardingCompleted()
                        }
                    },
                )
                NativeShellNostrDialogs(nostrHost)
                NativeShellMeshDialogs(meshHost)
                routingKeyPrompt?.let { prompt ->
                    NativeShellPromptDialog(
                        prompt = prompt,
                        onConfirm = { value ->
                            routingKeyPrompt = null
                            prompt.onResult(value)
                        },
                        onDismiss = { routingKeyPrompt = null },
                    )
                }
                if (bunkerDialogVisible) {
                    val dismissBunkerDialog = {
                        if (!bunkerBusy) {
                            bunkerInput = ""
                            bunkerMessage = null
                            bunkerDialogVisible = false
                        }
                    }
                    AlertDialog(
                        onDismissRequest = dismissBunkerDialog,
                        title = { androidx.compose.material3.Text(stringResource(R.string.native_bunker_dialog_title)) },
                        text = {
                            androidx.compose.foundation.layout.Column {
                                OutlinedTextField(
                                    value = bunkerInput,
                                    onValueChange = { bunkerInput = it.take(2_048); bunkerMessage = null },
                                    label = { androidx.compose.material3.Text(stringResource(R.string.native_bunker_hint)) },
                                    singleLine = true,
                                    enabled = !bunkerBusy,
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        autoCorrectEnabled = false,
                                        keyboardType = KeyboardType.Uri,
                                    ),
                                )
                                androidx.compose.material3.OutlinedButton(
                                    onClick = {
                                        bunkerBusy = true
                                        bunkerMessage = null
                                        journeyScope.launch {
                                            val result = identityGateway?.loginNostrConnect(onOpenExternal)
                                                ?: NativeBunkerLoginResult.InvalidLink
                                            bunkerBusy = false
                                            when (result) {
                                                NativeBunkerLoginResult.Connected -> {
                                                    bunkerDialogVisible = false
                                                    bunkerInput = ""
                                                }
                                                NativeBunkerLoginResult.InvalidLink,
                                                NativeBunkerLoginResult.Refused,
                                                NativeBunkerLoginResult.NoAnswer,
                                                -> bunkerMessage = R.string.native_bunker_failed
                                            }
                                        }
                                    },
                                    modifier = Modifier.padding(top = 8.dp),
                                    enabled = !bunkerBusy && identityGateway != null,
                                ) {
                                    androidx.compose.material3.Text(
                                        stringResource(R.string.native_nostrconnect_open),
                                    )
                                }
                                if (bunkerBusy) {
                                    androidx.compose.material3.Text(
                                        stringResource(R.string.native_bunker_waiting),
                                        modifier = Modifier.padding(top = 8.dp),
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                                bunkerMessage?.let { message ->
                                    androidx.compose.material3.Text(
                                        stringResource(message),
                                        modifier = Modifier.padding(top = 8.dp),
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    bunkerBusy = true
                                    bunkerMessage = null
                                    journeyScope.launch {
                                        val result = identityGateway?.loginBunker(bunkerInput)
                                            ?: NativeBunkerLoginResult.InvalidLink
                                        bunkerBusy = false
                                        when (result) {
                                            NativeBunkerLoginResult.Connected -> {
                                                bunkerDialogVisible = false
                                                bunkerInput = ""
                                            }
                                            NativeBunkerLoginResult.InvalidLink ->
                                                bunkerMessage = R.string.native_bunker_invalid
                                            NativeBunkerLoginResult.Refused,
                                            NativeBunkerLoginResult.NoAnswer,
                                            -> bunkerMessage = R.string.native_bunker_failed
                                        }
                                    }
                                },
                                enabled = bunkerInput.isNotBlank() && !bunkerBusy && identityGateway != null,
                            ) { androidx.compose.material3.Text(stringResource(R.string.native_bunker_connect)) }
                        },
                        dismissButton = {
                            TextButton(onClick = dismissBunkerDialog, enabled = !bunkerBusy) {
                                androidx.compose.material3.Text(stringResource(R.string.native_route_cancel))
                            }
                        },
                    )
                }
                val linkedPlace = (externalRequest as? NativeExternalDestinationRequest)?.takeIf { it.confirm }
                if (linkedPlace != null && shellReady) {
                    val place = linkedPlace.destination
                    val coordinates =
                        String.format(java.util.Locale.ROOT, "%.5f, %.5f", place.latitude, place.longitude)
                    AlertDialog(
                        onDismissRequest = { onExternalRequestConsumed(linkedPlace.revision) },
                        title = {
                            androidx.compose.material3.Text(stringResource(R.string.native_browser_confirm_geo))
                        },
                        text = {
                            // The label is the other app's word; the coordinates are where it really is.
                            androidx.compose.material3.Text(
                                if (place.label == coordinates) coordinates else "${place.label}\n$coordinates",
                            )
                        },
                        confirmButton = {
                            Button(onClick = { takeExternalDestination(linkedPlace) }) {
                                androidx.compose.material3.Text(stringResource(R.string.native_browser_confirm_yes))
                            }
                        },
                        dismissButton = {
                            TextButton(onClick = { onExternalRequestConsumed(linkedPlace.revision) }) {
                                androidx.compose.material3.Text(stringResource(R.string.native_browser_confirm_no))
                            }
                        },
                    )
                }
                if (loginNoticeVisible) {
                    AlertDialog(
                        onDismissRequest = { loginNoticeVisible = false },
                        title = { androidx.compose.material3.Text(stringResource(R.string.native_login_changed_title)) },
                        text = { androidx.compose.material3.Text(stringResource(R.string.native_login_changed_body)) },
                        confirmButton = {
                            TextButton(onClick = { loginNoticeVisible = false }) {
                                androidx.compose.material3.Text(stringResource(android.R.string.ok))
                            }
                        },
                    )
                }
                if (nwcDialogVisible) {
                    AlertDialog(
                        onDismissRequest = {
                            nwcInput = ""
                            nwcError = false
                            nwcDialogVisible = false
                        },
                        title = { androidx.compose.material3.Text(stringResource(R.string.native_settings_nwc)) },
                        text = {
                            androidx.compose.foundation.layout.Column {
                                OutlinedTextField(
                                    value = nwcInput,
                                    onValueChange = { nwcInput = it.take(4_096); nwcError = false },
                                    label = { androidx.compose.material3.Text("nostr+walletconnect://…") },
                                    singleLine = true,
                                    visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(),
                                    keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                        autoCorrectEnabled = false,
                                        keyboardType = KeyboardType.Password,
                                    ),
                                )
                                if (nwcError) {
                                    androidx.compose.material3.Text(
                                        stringResource(R.string.native_settings_nwc_invalid),
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodySmall,
                                    )
                                }
                            }
                        },
                        confirmButton = {
                            Button(
                                onClick = {
                                    val accepted = onNwcChanged(nwcInput.trim())
                                    if (accepted) {
                                        settingsSession.refresh(
                                            settingsState.revision,
                                            settingsSession.state.value.values.copy(nwcConfigured = true),
                                        )
                                        nwcInput = ""
                                        nwcDialogVisible = false
                                    } else {
                                        nwcError = true
                                    }
                                },
                                enabled = nwcInput.isNotBlank(),
                            ) { androidx.compose.material3.Text(stringResource(R.string.native_settings_nwc_save)) }
                        },
                        dismissButton = {
                            if (settingsState.values.nwcConfigured) {
                                TextButton(onClick = {
                                    if (onNwcChanged("")) {
                                        settingsSession.refresh(
                                            settingsState.revision,
                                            settingsSession.state.value.values.copy(nwcConfigured = false),
                                        )
                                        nwcDialogVisible = false
                                    }
                                }) {
                                    androidx.compose.material3.Text(stringResource(R.string.native_settings_nwc_remove))
                                }
                            }
                        },
                    )
                }
            }
        }
    }
    }
}

/** The Activity behind [this], unwrapping ContextWrappers such as a themed or localized context. */
private tailrec fun android.content.Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is android.content.ContextWrapper -> baseContext.findActivity()
    else -> null
}
