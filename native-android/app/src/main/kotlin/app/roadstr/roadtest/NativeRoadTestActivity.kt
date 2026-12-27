package app.roadstr.roadtest

import android.Manifest
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Bundle
import android.util.Log
import android.provider.Settings
import android.speech.RecognizerIntent
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.roadstr.R
import app.roadstr.core.speech.SpeechOutcome
import app.roadstr.feature.speech.NativeSpeechOverlay
import app.roadstr.core.geo.GeoPoint
import app.roadstr.service.hazards.NativeOverpassClient
import app.roadstr.service.speech.AddressSpeechRefiner
import app.roadstr.service.speech.AndroidSpeechGateway
import app.roadstr.service.speech.AndroidStreetNameKeys
import app.roadstr.service.speech.StreetGazetteer
import app.roadstr.service.speech.StreetNameVault
import app.roadstr.core.intent.NativeExternalDestinationInbox
import app.roadstr.core.discovery.web.WebDiscoverySettings
import app.roadstr.core.discovery.web.WebDiscoverySettingsCodec
import app.roadstr.core.network.RoutingProviderConfigProtocol
import app.roadstr.feature.web.WebBrowserHost
import app.roadstr.core.network.RoutingProviderConfiguration
import app.roadstr.feature.home.NativeRoadstrShell
import app.roadstr.feature.home.NativeShellGpsPhase
import app.roadstr.feature.home.NativeShellMode
import app.roadstr.feature.home.NativeShellNostr
import app.roadstr.feature.search.NativeSearchSpeechTranscript
import app.roadstr.feature.saved.NativeParkingPosition
import app.roadstr.feature.history.NativeRouteHistoryProtocol
import app.roadstr.feature.offline.OfflineMapProviderClient
import app.roadstr.feature.saved.NativeSavedPlacesProtocol
import app.roadstr.feature.savedroute.NativeSavedRouteProtocol
import app.roadstr.feature.savedroute.NativeSavedRoutesStore
import app.roadstr.feature.savedtransit.NativeSavedTransitProtocol
import app.roadstr.feature.savedtransit.NativeSavedTransitStore
import app.roadstr.service.hazards.NativeOsmHazardService
import app.roadstr.service.hazards.NativeOsmSpeedCameraService
import app.roadstr.service.hazards.NativeZtlService
import app.roadstr.service.network.NativeBoundedHttpClient
import app.roadstr.service.nostr.ExecutorNativeScheduler
import app.roadstr.service.nostr.NativeActivityService
import app.roadstr.service.nostr.NativeFavoritesSyncService
import app.roadstr.service.nostr.NativeJourneySyncService
import app.roadstr.service.nostr.NativeNip58Service
import app.roadstr.service.nostr.NativeProfileVisibilityService
import app.roadstr.service.nostr.NativeRelayFetcher
import app.roadstr.service.nostr.NativeRelayPublisher
import app.roadstr.service.nostr.NativeRoadEventService
import app.roadstr.service.nostr.NativeUserReportsService
import app.roadstr.service.nostr.NativeZapService
import app.roadstr.service.nostr.NativeRelayConnectorSelector
import app.roadstr.service.nostr.NativePersistentRelayConnector
import app.roadstr.service.nostr.OkHttpRelayConnector
import app.roadstr.service.offline.BasicOfflineArtifactValidator
import app.roadstr.service.offline.OfflineArtifactValidator
import app.roadstr.service.offline.OfflineDatasetType
import app.roadstr.service.offline.OfflineManifestClient
import app.roadstr.service.offline.OfflinePackageManager
import app.roadstr.service.offline.OkHttpOfflinePackageDownloadTransport
import app.roadstr.service.routing.AndroidLocalValhallaSessionFactory
import app.roadstr.service.routing.LocalRoutingDataset
import app.roadstr.service.routing.OfflineRoutingPreferences
import app.roadstr.service.routing.ValhallaLocalRoutingEngine
import java.io.File
import android.content.pm.PackageManager
import app.roadstr.feature.home.NativeShellMesh
import app.roadstr.service.meshcore.AndroidKeystoreLocalApiIdentity
import app.roadstr.service.meshcore.AndroidMeshCoreBleLink
import app.roadstr.service.meshcore.AndroidMeshCoreScanner
import app.roadstr.service.meshcore.MeshCoreBlePermissions
import app.roadstr.service.meshcore.MeshRuntime
import app.roadstr.service.nostr.NativeNostrWire
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

/**
 * Compose launcher for the Kotlin app. As the road-test APK it stands alone with its own stores; the
 * real app subclasses it with the `live` store names and a startup gate that imports the old profile.
 */
open class NativeRoadTestActivity : ComponentActivity() {
    /** Only read from lazy members and from `onCreate`, never while this class is being constructed. */
    protected open val storeNames: NativeLiveStoreNames = NativeLiveStoreNames()
    // The GPS feed, the voice and the trip's host. Road-test makes them per Activity; the app keeps
    // them for the whole process so a trip does not end with the screen.
    private val runtime: NativeNavigationRuntime by lazy(LazyThreadSafetyMode.NONE) { obtainRuntime() }
    private val locationController: NativeRoadTestLocationController get() = runtime.location
    private val externalDestinationInbox = NativeExternalDestinationInbox()
    private val searchSpeechTranscript = MutableStateFlow<NativeSearchSpeechTranscript?>(null)
    private var searchSpeechRevision = 0L
    private val searchSpeechLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        if (result.resultCode != RESULT_OK) return@registerForActivityResult
        val text = result.data
            ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            ?.firstOrNull()
            ?.trim()
            ?.takeIf(String::isNotEmpty)
            ?: return@registerForActivityResult
        searchSpeechRevision += 1L
        searchSpeechTranscript.value = NativeSearchSpeechTranscript(searchSpeechRevision, text)
    }

    // The offline recogniser. Created on first use, so a phone that never taps the microphone pays
    // nothing for it; closed with the Activity.
    private val speechScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val streetNamesDirectory: File get() = File(noBackupFilesDir, "street-names")
    private val speechLazy = lazy(LazyThreadSafetyMode.NONE) {
        AndroidSpeechGateway(
            applicationContext,
            refiner = AddressSpeechRefiner(
                gazetteer = StreetGazetteer(
                    overpass = NativeOverpassClient(httpClient),
                    cacheDirectory = streetNamesDirectory,
                    vault = StreetNameVault(AndroidStreetNameKeys(storeNames.alias("streetnames"))),
                ),
                position = { locationController.state.value.fix?.point?.let { GeoPoint(it.latitude, it.longitude) } },
                scope = speechScope,
            ),
        )
    }
    private val speechGateway: AndroidSpeechGateway get() = speechLazy.value
    private var pendingSpeechLanguage: String? = null
    private val microphonePermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { granted ->
        val language = pendingSpeechLanguage ?: return@registerForActivityResult
        pendingSpeechLanguage = null
        if (granted) startOfflineListening(language) else launchSystemSpeech()
    }

    internal open fun obtainRuntime(): NativeNavigationRuntime = NativeNavigationRuntime(applicationContext, storeNames)

    /** Called when the Activity goes; the app keeps the runtime while a trip is under way. */
    internal open fun releaseRuntime(runtime: NativeNavigationRuntime) = runtime.release()
    // One transport for every network service: a single connection pool and
    // the same deadline and response-size policy for all of them.
    private val httpClient by lazy(LazyThreadSafetyMode.NONE) { NativeBoundedHttpClient() }
    private val localValhallaFactory by lazy(LazyThreadSafetyMode.NONE) {
        AndroidLocalValhallaSessionFactory(applicationContext)
    }
    private val localRoutingEngine by lazy(LazyThreadSafetyMode.NONE) {
        ValhallaLocalRoutingEngine(localValhallaFactory)
    }
    private val offlineTransport by lazy(LazyThreadSafetyMode.NONE) {
        OkHttpOfflinePackageDownloadTransport()
    }
    private val offlinePackageManager by lazy(LazyThreadSafetyMode.NONE) {
        val basic = BasicOfflineArtifactValidator()
        OfflinePackageManager(
            rootDirectory = File(filesDir, "offline-packages"),
            transport = offlineTransport,
            validator = OfflineArtifactValidator { file, artifact ->
                if (!basic.validate(file, artifact)) return@OfflineArtifactValidator false
                if (artifact.datasetType != OfflineDatasetType.ValhallaRouting) {
                    return@OfflineArtifactValidator true
                }
                runCatching {
                    localValhallaFactory.open(
                        LocalRoutingDataset(
                            id = artifact.id,
                            version = artifact.version,
                            tileExtractPath = file.absolutePath,
                            buildId = artifact.build.compatibilityId,
                        ),
                    ).use { }
                    true
                }.getOrDefault(false)
            },
            closeEngine = localRoutingEngine::closeDataset,
        )
    }
    private val offlinePackagesGateway by lazy(LazyThreadSafetyMode.NONE) {
        val providerClient = OfflineMapProviderClient(
            File(filesDir, "offline-provider-catalogs"),
            offlineTransport,
            // AAPT expands .gz assets and exposes them without the suffix.
            bundledPlaces = { assets.open("offline_catalog/geonames-cities15000.tsv") },
            // Without the list every Geofabrik leaf is offered, as before it existed.
            missingShortbread = {
                runCatching { assets.open("offline_catalog/geofabrik-shortbread-missing.txt") }.getOrNull()
            },
        )
        NativeRoadTestOfflinePackagesGateway(
            applicationContext,
            offlinePackageManager,
            OfflineManifestClient(offlineTransport),
            providerClient,
        )
    }
    private val journeyGateway by lazy(LazyThreadSafetyMode.NONE) {
        NativeRoadTestJourneyGateway(
            context = applicationContext,
            transport = httpClient,
            routingConfiguration = ::routingConfiguration,
            webSettings = ::loadWebSearch,
            offlineSettings = {
                uiPreferences.load().let {
                    OfflineRoutingPreferences(
                        enabled = it.offlineRoutingEnabled,
                        onlineFallbackAllowed = it.offlineOnlineFallbackAllowed,
                    )
                }
            },
            installedPackages = offlinePackageManager::installed,
            networkAvailable = ::networkAvailable,
            localRoutingEngine = localRoutingEngine,
            overpassEndpoint = getString(R.string.roadstr_overpass_endpoint),
            names = storeNames,
        )
    }
    // Where web pages open. The default build hands them to the user's browser; the optional
    // GeckoView build (-Pgeckoview=true) draws them inside the app. Both go through the same policy.
    private val webBrowser: WebBrowserHost by lazy(LazyThreadSafetyMode.NONE) {
        WebBrowserHostFactory.create(this, ::openExternal)
    }
    private val hazardService by lazy(LazyThreadSafetyMode.NONE) {
        NativeOsmHazardService(httpClient, diagnostics = { debugDiagnostic("RoadstrHazards", it) })
    }
    private val speedCameraService by lazy(LazyThreadSafetyMode.NONE) {
        NativeOsmSpeedCameraService(httpClient, diagnostics = { debugDiagnostic("RoadstrCameras", it) })
    }
    private val ztlService by lazy(LazyThreadSafetyMode.NONE) {
        NativeZtlService(httpClient, diagnostics = { debugDiagnostic("RoadstrZtl", it) })
    }
    private val bunkerRelayConnector by lazy(LazyThreadSafetyMode.NONE) {
        NativePersistentRelayConnector(OkHttpRelayConnector())
    }
    private val voiceGateway: NativeRoadTestVoiceGateway get() = runtime.voice
    private val identityGateway by lazy(LazyThreadSafetyMode.NONE) {
        NativeRoadTestIdentityGateway(applicationContext, storeNames, bunkerRelayConnector)
            .also { it.openUrl = ::openApprovalPage }
    }
    private var amberRequestRevision = -1L
    private val amberLauncher = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result ->
        val data = result.data
        val candidates = listOfNotNull(
            data?.getStringExtra("signature"),
            data?.getStringExtra("result"),
            data?.data?.schemeSpecificPart,
        ).map(String::trim).filter(String::isNotEmpty)
        val loggedIn = result.resultCode == RESULT_OK &&
            candidates.any { identityGateway.loginAmberPublicKey(it) }
        if (!loggedIn) {
            Toast.makeText(this, R.string.native_roadtest_amber_failed, Toast.LENGTH_LONG).show()
            return@registerForActivityResult
        }
        data?.getStringExtra("package")?.trim()?.takeIf(SIGNER_PACKAGE::matches)?.let { signerPackage ->
            amberPreferences.edit().putString("package", signerPackage).apply()
        }
    }
    // Signing and encryption round trips with the signer app, one at a time.
    private val amberSignerLauncher: ActivityResultLauncher<Intent> = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult(),
    ) { result -> amberBridge.deliver(result.resultCode == RESULT_OK, result.data) }
    private val amberPreferences by lazy(LazyThreadSafetyMode.NONE) {
        getSharedPreferences(storeNames.prefs("amber"), MODE_PRIVATE)
    }
    private val amberBridge: NativeRoadTestAmberBridge = NativeRoadTestAmberBridge(
        resolver = { contentResolver },
        launch = { intent -> amberSignerLauncher.launch(intent) },
        signerPackage = { amberPreferences.getString("package", null)?.takeIf(SIGNER_PACKAGE::matches) },
        diagnostics = { debugDiagnostic("RoadstrSigner", it) },
    )
    private val favoriteFiles = NativeRoadTestFavoriteFiles(this)
    private val scheduler = ExecutorNativeScheduler()
    private var nostr: NativeShellNostr? = null
    private var mesh: NativeShellMesh? = null
    private val meshScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var meshPermissionCallback: ((Boolean) -> Unit)? = null
    private val onboardingPreferences by lazy(LazyThreadSafetyMode.NONE) {
        getSharedPreferences(storeNames.prefs("onboarding"), MODE_PRIVATE)
    }
    private val parkingPreferences by lazy(LazyThreadSafetyMode.NONE) {
        NativeRoadTestProtectedPreferences(
            context = applicationContext,
            preferencesName = storeNames.prefs("parking"),
            keyAlias = storeNames.alias("parking"),
        )
    }
    // Where the driver went is sensitive: AES-256-GCM under a non-exportable Keystore key.
    private val historyPreferences by lazy(LazyThreadSafetyMode.NONE) {
        NativeRoadTestProtectedPreferences(
            context = applicationContext,
            preferencesName = storeNames.prefs("route_history"),
            keyAlias = storeNames.alias("route-history"),
        )
    }
    private val savedRoutesPreferences by lazy(LazyThreadSafetyMode.NONE) {
        NativeRoadTestProtectedPreferences(
            context = applicationContext,
            preferencesName = storeNames.prefs("saved_routes"),
            keyAlias = storeNames.alias("saved-routes"),
            maxPlaintextBytes = NativeSavedRouteProtocol.MAX_STORED_BYTES,
        )
    }
    private val savedRoutesStore by lazy(LazyThreadSafetyMode.NONE) {
        NativeSavedRoutesStore(
            readEncryptedValue = { savedRoutesPreferences.read("routes") },
            writeEncryptedValue = { savedRoutesPreferences.write("routes", it) },
            removeEncryptedValue = { savedRoutesPreferences.remove("routes") },
        )
    }
    private val savedTransitPreferences by lazy(LazyThreadSafetyMode.NONE) {
        NativeRoadTestProtectedPreferences(
            context = applicationContext,
            preferencesName = storeNames.prefs("saved_transit"),
            keyAlias = storeNames.alias("saved-transit"),
            maxPlaintextBytes = NativeSavedTransitProtocol.MAX_STORED_BYTES * 2,
        )
    }
    private val savedTransitStore by lazy(LazyThreadSafetyMode.NONE) {
        NativeSavedTransitStore(
            readEncryptedValue = { savedTransitPreferences.read("journeys") },
            writeEncryptedValue = { savedTransitPreferences.write("journeys", it) },
            removeEncryptedValue = { savedTransitPreferences.remove("journeys") },
        )
    }
    private val uiPreferences by lazy(LazyThreadSafetyMode.NONE) {
        NativeRoadTestUiPreferences(applicationContext, storeNames)
    }
    private val favoritesStore by lazy(LazyThreadSafetyMode.NONE) {
        NativeRoadTestFavoritesStore(applicationContext, storeNames)
    }
    private val nwcPreferences by lazy(LazyThreadSafetyMode.NONE) {
        NativeRoadTestProtectedPreferences(
            context = applicationContext,
            preferencesName = storeNames.prefs("nwc"),
            keyAlias = storeNames.alias("nwc"),
        )
    }
    private val routingKeyPreferences by lazy(LazyThreadSafetyMode.NONE) {
        NativeRoadTestProtectedPreferences(
            context = applicationContext,
            preferencesName = storeNames.prefs("routing"),
            keyAlias = storeNames.alias("routing"),
        )
    }
    // Which SearXNG instance the user picked says something about their network, and whether
    // they use web search at all is their business: the whole choice is kept as one encrypted value.
    private val webSearchPreferences by lazy(LazyThreadSafetyMode.NONE) {
        NativeRoadTestProtectedPreferences(
            context = applicationContext,
            preferencesName = storeNames.prefs("web_search"),
            keyAlias = storeNames.alias("web-search"),
        )
    }
    // Read once and then kept; the journey gateway asks on every search.
    private var webSearchSettings: WebDiscoverySettings = WebDiscoverySettings()
    private var webSearchLoaded = false

    // The key is decrypted once; routes are requested often and each read is a Keystore call.
    private var routingKeyCache: String? = null
    private var routingKeyLoaded = false
    // Nearby-devices permission for the optional MeshCore radio; asked only when the user pairs one.
    private val bluetoothPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = MeshCoreBlePermissions.required().all { grants[it] == true }
        meshPermissionCallback?.invoke(granted)
        meshPermissionCallback = null
    }
    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        locationController.onPermissionResult(grants.values.any { it })
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // A rotation, or a return from the recents list, starts the Activity with the intent it already
        // had: a place that was dealt with must not come back.
        val fromHistory = (intent?.flags ?: 0) and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        val alreadyHandled = savedInstanceState?.getBoolean(STATE_DESTINATION_PENDING)?.not() ?: fromHistory
        if (!alreadyHandled) acceptExternalDestination(intent)
        enableEdgeToEdge()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            setRecentsScreenshotEnabled(false)
        }
        // Here and not in the recogniser: whoever stopped using voice search has the old files too.
        speechScope.launch { runCatching { StreetGazetteer.deletePlainFiles(streetNamesDirectory) } }
        setContent { StartupGate { RoadstrContent() } }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        acceptExternalDestination(intent)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_DESTINATION_PENDING, externalDestinationInbox.requests.value != null)
    }

    private fun acceptExternalDestination(intent: Intent?) {
        intent ?: return
        if (intent.action == Intent.ACTION_VIEW) {
            val accepted = externalDestinationInbox.offerGeoLink(intent.dataString)
            if (!accepted) Toast.makeText(this, R.string.native_websearch_rej_invalid, Toast.LENGTH_LONG).show()
            debugDiagnostic("RoadstrDestination", "geo link ${if (accepted) "accepted" else "rejected"}")
            return
        }
        val payload = intent.getStringExtra(Intent.EXTRA_TEXT)
        val accepted = externalDestinationInbox.offer(
            action = intent.action,
            mimeType = intent.type,
            payload = payload,
        )
        debugDiagnostic(
            "RoadstrDestination",
            "explicit JSON destination ${if (accepted) "accepted" else "rejected"}; " +
                "payloadBytes=${payload?.toByteArray(Charsets.UTF_8)?.size ?: 0}",
        )
    }

    /**
     * The road-test APK has nothing to wait for. The real app holds the map back here until the old
     * app's profile has been imported, so the first frame shows what the person already had.
     */
    @Composable
    protected open fun StartupGate(content: @Composable () -> Unit) {
        content()
    }

    protected open val shellMode: NativeShellMode = NativeShellMode.RoadTest

    @Composable
    private fun RoadstrContent() {
        // Read once, after the gate has opened: what an import wrote is what the first frame shows.
        val nostrBridge = remember { buildNostr().also { nostr = it } }
        val meshBridge = remember { buildMesh(nostrBridge).also { mesh = it } }
        val initialFavorites = remember { favoritesStore.load() }
        val initialSettings = remember {
            uiPreferences.load().copy(
                nwcConfigured = nwcPreferences.read("uri") != null,
                routingApiKeyConfigured = runCatching { routingKeyPreferences.read("api_key") }.getOrNull() != null,
                appVersion = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }
                    .getOrNull().orEmpty().ifBlank { "—" },
                favoritesCount = initialFavorites.size,
                syncIdentityAvailable = identityGateway.state.value.loggedIn,
            )
        }
        val gpsSnapshot by locationController.state.collectAsStateWithLifecycle()
        val journeySnapshot by runtime.journey.state.collectAsStateWithLifecycle()
        val journeySync = nostrBridge.journeySync
        val journeySyncSnapshot by requireNotNull(journeySync).state.collectAsStateWithLifecycle()
        val contentScope = rememberCoroutineScope()
        val synchronizeJourney: () -> Unit = {
            journeySync.markLocalChangesPending()
            contentScope.launch {
                when (val result = journeySync.synchronize(runtime.journey.state.value.record)) {
                    is app.roadstr.core.journey.JourneySyncResult.Ok ->
                        runtime.journey.reconcileSyncedDevices(result.record, result.completeDeviceIds)
                    else -> Unit
                }
            }
        }
        LaunchedEffect(journeySnapshot.activeSession?.id, journeySnapshot.record.sessions.size) {
            val settings = uiPreferences.load()
            if (settings.journeyEnabled && settings.journeySyncEnabled && journeySnapshot.activeSession == null) {
                synchronizeJourney()
            }
        }
        val externalRequest by externalDestinationInbox.requests.collectAsStateWithLifecycle()
        val speechTranscript by searchSpeechTranscript.collectAsStateWithLifecycle()
        NativeRoadstrShell(
            mode = shellMode,
            gpsSnapshot = gpsSnapshot,
            journeyGateway = journeyGateway,
            voiceGateway = voiceGateway,
            onGpsAction = ::handleGpsAction,
            onGpsRecheck = locationController::recheck,
            onLocationIntervalChanged = locationController::setUpdateIntervalMillis,
            performanceDiagnosticsEnabled = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0,
            onPerformanceDiagnostic = { debugDiagnostic("RoadstrPerformance", it) },
            identityGateway = identityGateway,
            onAmberLogin = { revision -> launchAmber(revision) },
            onOpenExternal = ::openExternal,
            searchSpeechTranscript = speechTranscript,
            onSearchSpeechRequested = ::launchSearchSpeech,
            speechGateway = speechGateway,
            onboardingCompleted = onboardingPreferences.getBoolean("completed", false),
            onOnboardingCompleted = {
                onboardingPreferences.edit().putBoolean("completed", true).apply()
            },
            initialParking = runCatching {
                parkingPreferences.read("parking")?.let(NativeSavedPlacesProtocol::decodeParking)
            }.getOrNull(),
            onParkingChanged = { parking ->
                if (parking == null) {
                    parkingPreferences.remove("parking")
                } else {
                    parkingPreferences.write(
                        "parking",
                        NativeSavedPlacesProtocol.encodeParking(parking),
                    )
                }
            },
            initialRouteHistory = runCatching {
                NativeRouteHistoryProtocol.decode(historyPreferences.read("routes"))
            }.getOrDefault(emptyList()),
            onRouteHistoryChanged = { history ->
                if (history.isEmpty()) {
                    historyPreferences.remove("routes")
                } else {
                    historyPreferences.write("routes", NativeRouteHistoryProtocol.encode(history))
                }
            },
            initialSavedRoutes = runCatching(savedRoutesStore::load).getOrDefault(emptyList()),
            onSavedRoutesChanged = savedRoutesStore::save,
            initialSavedTransitJourneys = runCatching(savedTransitStore::load).getOrDefault(emptyList()),
            onSavedTransitJourneysChanged = savedTransitStore::save,
            initialWebSearch = loadWebSearch(),
            onWebSearchChanged = ::saveWebSearch,
            webBrowser = webBrowser,
            initialFavorites = initialFavorites,
            onFavoritesChanged = favoritesStore::save,
            initialSettings = initialSettings,
            onSettingsChanged = { settings ->
                val wasSyncEnabled = uiPreferences.load().journeySyncEnabled
                uiPreferences.save(settings)
                runtime.setJourneyEnabled(settings.journeyEnabled)
                if (!wasSyncEnabled && settings.journeySyncEnabled) synchronizeJourney()
            },
            journeySnapshot = journeySnapshot,
            journeySyncSnapshot = journeySyncSnapshot,
            onJourneySync = synchronizeJourney,
            onJourneyClear = runtime.journey::clear,
            onJourneyUnlocksSeen = runtime.journey::acknowledgeUnlocks,
            offlinePackagesGateway = offlinePackagesGateway,
            onNwcChanged = ::saveNwc,
            onRoutingKeyChanged = ::saveRoutingKey,
            hazardService = hazardService,
            speedCameraService = speedCameraService,
            ztlService = ztlService,
            nostr = nostrBridge,
            mesh = meshBridge,
            navigationHost = runtime.host,
            transitNavigationHostSession = runtime.transitSession,
            externalRequest = externalRequest,
            onExternalRequestConsumed = {
                val consumed = externalDestinationInbox.consume(it)
                debugDiagnostic("RoadstrDestination", "destination delivered to planner; consumed=$consumed")
            },
        )
        // Drawn after the shell, so it sits on top of it.
        SpeechOverlayHost()
    }

    /** The listening card, drawn over the whole shell while the offline recogniser is working. */
    @Composable
    private fun SpeechOverlayHost() {
        if (!speechLazy.isInitialized()) return
        val snapshot by speechGateway.state.collectAsStateWithLifecycle()
        NativeSpeechOverlay(
            snapshot = snapshot,
            onDone = speechGateway::finishListening,
            onCancel = speechGateway::cancelListening,
        )
    }

    /**
     * The microphone button of the search bar. When the offline model is installed and knows the
     * language, Roadstr listens by itself; in every other case, and whenever the offline path is not
     * usable, it hands over to whichever recogniser the phone provides.
     */
    private fun launchSearchSpeech() {
        val languageTag = resources.configuration.locales[0].toLanguageTag()
        if (!speechGateway.canRecognize(languageTag)) {
            launchSystemSpeech()
            return
        }
        val granted = checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            startOfflineListening(languageTag)
        } else {
            pendingSpeechLanguage = languageTag
            microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun startOfflineListening(languageTag: String) {
        // A spoken instruction in progress would be heard as the search.
        runCatching { voiceGateway.stop() }
        speechGateway.listen(languageTag, ::onOfflineSpeechOutcome)
    }

    private fun onOfflineSpeechOutcome(outcome: SpeechOutcome) {
        when (outcome) {
            is SpeechOutcome.Text -> {
                searchSpeechRevision += 1L
                searchSpeechTranscript.value = NativeSearchSpeechTranscript(searchSpeechRevision, outcome.text)
            }
            SpeechOutcome.NothingHeard ->
                Toast.makeText(this, R.string.native_speech_nothing_heard, Toast.LENGTH_SHORT).show()
            SpeechOutcome.Cancelled -> Unit
            is SpeechOutcome.Unavailable -> launchSystemSpeech()
        }
    }

    /**
     * Keeps Roadstr independent from one engine. Android routes this offline-preferred request to
     * the configured provider, including the MIT Offline Speech to Text RecognitionService.
     */
    private fun launchSystemSpeech() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE, resources.configuration.locales[0].toLanguageTag())
            .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
            .putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        val offlineIntent = Intent(intent).setPackage(OFFLINE_SPEECH_PACKAGE)
        val request = if (packageManager.resolveActivity(offlineIntent, PackageManager.MATCH_DEFAULT_ONLY) != null) {
            offlineIntent
        } else {
            intent
        }
        runCatching { searchSpeechLauncher.launch(request) }
            .onFailure {
                Toast.makeText(this, R.string.native_roadtest_no_app, Toast.LENGTH_LONG).show()
            }
    }

    override fun onStart() {
        super.onStart()
        webBrowser.onHostStart()
        runtime.onActivityStart()
    }

    override fun onStop() {
        webBrowser.onHostStop()
        runtime.onActivityStop()
        super.onStop()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        webBrowser.onTrimMemory(level)
        if (level >= android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW && speechLazy.isInitialized()) speechGateway.trimMemory()
    }

    override fun onDestroy() {
        if (speechLazy.isInitialized()) speechGateway.close()
        speechScope.cancel()
        webBrowser.release()
        mesh?.runtime?.close()
        meshScope.cancel()
        nostr?.roadEvents?.close()
        scheduler.shutdown()
        localRoutingEngine.close()
        bunkerRelayConnector.close()
        releaseRuntime(runtime)
        super.onDestroy()
    }

    /** One transport and one signer for every Nostr feature of the shell. */
    private fun buildNostr(): NativeShellNostr {
        // wss:// through OkHttp; a ws:// relay on the home network through the local connector.
        val connector = NativeRelayConnectorSelector(OkHttpRelayConnector())
        val relays = NativeRoadEventService.DEFAULT_RELAYS
        val publisher = NativeRelayPublisher(connector, relays)
        val signer = NativeRoadTestSigner(
            identity = identityGateway,
            amber = amberBridge,
            bunkerSession = identityGateway::bunkerSession,
            connector = bunkerRelayConnector,
            openUrl = ::openApprovalPage,
        )
        val syncStorage = NativeRoadTestSyncStorage(applicationContext, storeNames)
        val journeySyncStorage = NativeRoadTestJourneySyncStorage(applicationContext, storeNames)
        val profiles = NativeRoadTestNostrProfileService()
        val zaps = NativeZapService(connector, relays = relays) { debugDiagnostic("RoadstrZap", it) }
        val userReports = NativeUserReportsService(connector, relays)
        val activityStore = NativeRoadTestActivityStore(applicationContext, storeNames)
        return NativeShellNostr(
            signer = signer,
            roadEvents = NativeRoadEventService(
                connector = connector,
                publisher = publisher,
                scheduler = scheduler,
                relays = relays,
                pendingStorage = NativeRoadTestPendingReports(applicationContext, storeNames),
            ),
            favoritesSync = NativeFavoritesSyncService(
                signer = signer,
                connector = connector,
                store = syncStorage,
                passphrase = syncStorage::passphrase,
                customRelay = syncStorage::customRelay,
                fetcher = NativeRelayFetcher(connector) { debugDiagnostic("RoadstrSync", it) },
                publisherFactory = { relayUrls ->
                    NativeRelayPublisher(connector, relayUrls) { debugDiagnostic("RoadstrSync", it) }
                },
                diagnostics = { debugDiagnostic("RoadstrSync", it) },
            ),
            journeySync = NativeJourneySyncService(
                signer = signer,
                connector = connector,
                store = journeySyncStorage,
                deviceId = runtime.journeyDeviceId,
                customRelay = syncStorage::customRelay,
                fetcher = NativeRelayFetcher(connector) { debugDiagnostic("RoadstrJourneySync", it) },
                publisherFactory = { relayUrls ->
                    NativeRelayPublisher(connector, relayUrls) { debugDiagnostic("RoadstrJourneySync", it) }
                },
                diagnostics = { debugDiagnostic("RoadstrJourneySync", it) },
            ),
            badges = NativeNip58Service(
                signer = signer,
                fetcher = NativeRelayFetcher(connector) { debugDiagnostic("RoadstrBadges", it) },
                publisher = publisher,
                relays = relays,
            ),
            badgeIssuerPubkey = getString(R.string.roadstr_badge_issuer_pubkey)
                .trim()
                .lowercase()
                .takeIf { it.matches(Regex("^[0-9a-f]{64}$")) },
            visibility = NativeProfileVisibilityService(
                signer = signer,
                publisher = publisher,
                fetcher = NativeRelayFetcher(connector),
                relays = relays,
            ),
            syncSecrets = syncStorage,
            files = favoriteFiles,
            profileLookup = profiles::fetch,
            reportPrivacyAcknowledged = { onboardingPreferences.getBoolean("report_privacy_ack", false) },
            acknowledgeReportPrivacy = {
                onboardingPreferences.edit().putBoolean("report_privacy_ack", true).apply()
            },
            zaps = zaps,
            userReports = userReports,
            activity = NativeActivityService(zaps, userReports, connector, activityStore, relays),
            activityStore = activityStore,
            nwcUri = { runCatching { nwcPreferences.read("uri") }.getOrNull() },
            openWallet = ::openExternal,
        )
    }

    /** The optional MeshCore radio support. Idle, and asking for nothing, until the user pairs a radio. */
    private fun buildMesh(nostr: NativeShellNostr): NativeShellMesh {
        val storage = NativeRoadTestMeshStorage(applicationContext, storeNames)
        val scanner = AndroidMeshCoreScanner(applicationContext)
        val runtime = MeshRuntime(
            link = AndroidMeshCoreBleLink(applicationContext) { storage.device()?.address },
            scheduler = scheduler,
            roads = nostr.roadEvents,
            republishStorage = NativeRoadTestMeshRepublishQueue(applicationContext, storeNames),
            ledgerStorage = NativeRoadTestMeshLedgerStorage(applicationContext, storeNames),
            channelName = storage::channelName,
            nowSeconds = NativeNostrWire::nowSeconds,
            scope = meshScope,
            localApiIdentity = AndroidKeystoreLocalApiIdentity(storeNames.alias("meshlocalapi")),
            cursorStorage = storage,
            clientVersion = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull().orEmpty(),
        )
        return NativeShellMesh(
            runtime = runtime,
            storage = storage,
            supported = packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE),
            permissionGranted = { MeshCoreBlePermissions.granted(this) },
            requestPermission = { callback ->
                meshPermissionCallback = callback
                bluetoothPermissionLauncher.launch(MeshCoreBlePermissions.required())
            },
            startScan = scanner::start,
            stopScan = scanner::stop,
        )
    }

    private fun debugDiagnostic(tag: String, message: String) {
        if (applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0) {
            Log.d(tag, message)
        }
    }

    private fun handleGpsAction() {
        when (locationController.state.value.phase) {
            NativeShellGpsPhase.PermissionRequired,
            NativeShellGpsPhase.PermissionDenied,
            -> locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
            NativeShellGpsPhase.ProviderDisabled -> {
                startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
            NativeShellGpsPhase.Paused,
            NativeShellGpsPhase.Failed,
            NativeShellGpsPhase.Disabled,
            NativeShellGpsPhase.Starting,
            NativeShellGpsPhase.WaitingForFix,
            -> locationController.retry()
            NativeShellGpsPhase.Active,
            -> Unit
        }
    }

    /** A remote signer asked for the person's approval on a web page: only a secure address is opened. */
    private fun openApprovalPage(url: String) {
        if (!url.startsWith("https://")) return
        runCatching { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }

    private fun launchAmber(revision: Long) {
        amberRequestRevision = revision
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("nostrsigner:login"))
            .putExtra("type", "get_public_key")
            .putExtra("uri_data", "login")
            .putExtra("permissions", "[{\"type\":\"sign_event\",\"int\":null}]")
        runCatching { amberLauncher.launch(intent) }
            .onFailure {
                Toast.makeText(this, R.string.native_roadtest_amber_failed, Toast.LENGTH_LONG).show()
            }
    }

    private fun openExternal(rawUri: String) {
        val uri = Uri.parse(rawUri)
        val intent = Intent(Intent.ACTION_VIEW, uri)
        val opened = runCatching {
            startActivity(intent)
            true
        }.getOrDefault(false)
        if (opened) return
        if (uri.scheme.equals("lightning", ignoreCase = true)) {
            val clipboard = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("Roadstr", uri.schemeSpecificPart))
            Toast.makeText(this, R.string.native_roadtest_invoice_copied, Toast.LENGTH_LONG).show()
        } else {
            Toast.makeText(this, R.string.native_roadtest_no_app, Toast.LENGTH_LONG).show()
        }
    }

    /** Provider, GraphHopper server and key as the user configured them. */
    private fun routingConfiguration(): RoutingProviderConfiguration {
        val settings = uiPreferences.load()
        if (!routingKeyLoaded) {
            routingKeyCache = runCatching { routingKeyPreferences.read("api_key") }.getOrNull()
            routingKeyLoaded = true
        }
        return RoutingProviderConfigProtocol.resolve(
            providerKey = settings.routingProvider.storageValue,
            secureApiKey = routingKeyCache,
            legacyApiKey = "",
            graphHopperServer = settings.graphHopperServer,
            deferCredentialReadForOsrm = false,
        )
    }

    private fun networkAvailable(): Boolean {
        val connectivity = getSystemService(ConnectivityManager::class.java)
        val active = connectivity.activeNetwork ?: return false
        val capabilities = connectivity.getNetworkCapabilities(active) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /** The web search settings, decrypted once; unreadable means off with no instance. */
    @Synchronized
    private fun loadWebSearch(): WebDiscoverySettings {
        if (!webSearchLoaded) {
            webSearchSettings = runCatching {
                WebDiscoverySettingsCodec.decode(webSearchPreferences.read(WEB_SEARCH_KEY))
            }.getOrDefault(WebDiscoverySettings())
            webSearchLoaded = true
        }
        return webSearchSettings
    }

    @Synchronized
    private fun saveWebSearch(settings: WebDiscoverySettings) {
        // The choice applies at once; a failed write only means it is not remembered next time.
        webSearchSettings = settings
        webSearchLoaded = true
        if (settings == WebDiscoverySettings()) {
            webSearchPreferences.remove(WEB_SEARCH_KEY)
        } else {
            webSearchPreferences.write(WEB_SEARCH_KEY, WebDiscoverySettingsCodec.encode(settings))
        }
    }

    private fun saveRoutingKey(raw: String): Boolean {
        val value = raw.trim()
        if (value.length > 256 || value.any { it.code < 0x20 || it.code == 0x7f }) return false
        val stored = if (value.isEmpty()) routingKeyPreferences.remove("api_key") else routingKeyPreferences.write("api_key", value)
        if (stored) routingKeyCache = value.ifEmpty { null }.also { routingKeyLoaded = true }
        return stored
    }

    private fun saveNwc(raw: String): Boolean {
        val value = raw.trim()
        if (value.isEmpty()) return nwcPreferences.remove("uri")
        if (value.length > 4_096 || value.any { it.code < 0x20 || it.code == 0x7f }) return false
        val uri = runCatching { Uri.parse(value) }.getOrNull() ?: return false
        if (!uri.scheme.equals("nostr+walletconnect", ignoreCase = true)) return false
        val walletPubkey = uri.host?.lowercase() ?: return false
        if (!walletPubkey.matches(Regex("[0-9a-f]{64}"))) return false
        val secret = uri.getQueryParameter("secret")?.lowercase() ?: return false
        if (!secret.matches(Regex("[0-9a-f]{64}"))) return false
        val relays = uri.getQueryParameters("relay")
        if (relays.isEmpty() || relays.any { relay ->
                val relayUri = runCatching { Uri.parse(relay) }.getOrNull()
                relayUri == null || !relayUri.scheme.equals("wss", true) || relayUri.host.isNullOrBlank()
            }
        ) return false
        return nwcPreferences.write("uri", value)
    }

    private companion object {
        const val WEB_SEARCH_KEY = "settings"
        const val STATE_DESTINATION_PENDING = "external_destination_pending"
        const val OFFLINE_SPEECH_PACKAGE = "app.offlinespeechtotext"

        /** An Android package name, as reported by the signer app. */
        val SIGNER_PACKAGE = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")
    }
}
