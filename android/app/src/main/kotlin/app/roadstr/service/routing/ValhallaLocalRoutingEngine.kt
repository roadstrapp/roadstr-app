package app.roadstr.service.routing

import android.content.Context
import app.roadstr.core.network.RoutingRequestPoint
import app.roadstr.core.network.RoutingRequestProtocol
import app.roadstr.core.network.RoutingResponseException
import app.roadstr.core.network.RoutingResponseProtocol
import app.roadstr.core.network.RoutingRouteAvoidance
import app.roadstr.core.protocol.nostr.BoundedJsonParser
import app.roadstr.feature.route.NativeRouteTransportMode
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import com.valhalla.config.ValhallaConfigBuilder
import com.valhalla.valhalla.Valhalla
import com.valhalla.valhalla.ValhallaException
import com.valhalla.valhalla.config.ValhallaConfigManager
import com.valhalla.valhalla.files.ValhallaFile
import java.io.Closeable
import java.io.File
import java.io.IOException
import java.util.Locale
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext

interface LocalValhallaSession : Closeable {
    fun routeRaw(requestJson: String): String
}

fun interface LocalValhallaSessionFactory {
    fun open(dataset: LocalRoutingDataset): LocalValhallaSession
}

class AndroidLocalValhallaSessionFactory(
    context: Context,
    private val configDirectory: File = File(context.filesDir, "offline-routing/config"),
) : LocalValhallaSessionFactory {
    private val appContext = context.applicationContext

    override fun open(dataset: LocalRoutingDataset): LocalValhallaSession {
        require(DATASET_ID.matches(dataset.id)) { "Invalid local routing dataset id" }
        require(dataset.version > 0) { "Invalid local routing dataset version" }
        val extract = File(dataset.tileExtractPath)
        if (!extract.isFile || extract.length() == 0L) throw IOException("Local routing dataset is missing")
        if (!configDirectory.exists() && !configDirectory.mkdirs()) {
            throw IOException("Local routing configuration directory is unavailable")
        }
        val moshi = Moshi.Builder().add(KotlinJsonAdapterFactory()).build()
        val configFile = ValhallaFile(
            appContext,
            "${dataset.id}-${dataset.version}.json",
            configDirectory,
        )
        val manager = ValhallaConfigManager(appContext, configFile, moshi)
        val config = ValhallaConfigBuilder().withTileExtract(extract.absolutePath).build()
        val valhalla = Valhalla(appContext, config, manager, moshi)
        return object : LocalValhallaSession {
            override fun routeRaw(requestJson: String): String = valhalla.routeRaw(requestJson)
            override fun close() = valhalla.close()
        }
    }

    private companion object {
        val DATASET_ID = Regex("[a-z0-9][a-z0-9._-]{0,95}")
    }
}

class ValhallaLocalRoutingEngine(
    private val sessions: LocalValhallaSessionFactory,
) : RoutingEngine, Closeable {
    override val id: String = "valhalla-local"
    private val sessionLock = Any()
    private val openSessions = linkedMapOf<String, SessionEntry>()
    private var closed = false

    override suspend fun route(request: RoutingEngineRequest): RoutingEngineOutcome {
        if (request.mode != NativeRouteTransportMode.Driving) {
            return RoutingEngineOutcome.Unavailable(RoutingEngineUnavailableReason.ModeUnsupported)
        }
        val dataset = request.localDataset
            ?: return RoutingEngineOutcome.Unavailable(RoutingEngineUnavailableReason.DatasetMissing)
        runCatching { requestJson(request) }.getOrElse {
            return RoutingEngineOutcome.Failed(RoutingEngineFailureKind.InvalidRequest)
        }
        return withContext(Dispatchers.IO) {
            routeWithFallbacks(request, dataset)
        }
    }

    fun closeDataset(datasetId: String) {
        val toClose = synchronized(sessionLock) {
            val removed = openSessions.remove(datasetId) ?: return
            if (removed.inFlight == 0) {
                removed.session
            } else {
                removed.pendingClose = true
                null
            }
        }
        if (toClose != null) closeQuietly(toClose)
    }

    override fun close() {
        val entries = synchronized(sessionLock) {
            closed = true
            openSessions.values.toList().also { openSessions.clear() }.filter { entry ->
                if (entry.inFlight == 0) {
                    true
                } else {
                    entry.pendingClose = true
                    false
                }
            }
        }
        entries.forEach { closeQuietly(it.session) }
    }

    private suspend fun routeWithFallbacks(
        request: RoutingEngineRequest,
        dataset: LocalRoutingDataset,
    ): RoutingEngineOutcome {
        var attempt = executeAttempt(request, dataset)
        if (attempt is AttemptResult.ErrorCode &&
            attempt.code == AREA_NOT_DOWNLOADED_CODE &&
            request.originHeadingDegrees != null
        ) {
            attempt = executeAttempt(request.copy(originHeadingDegrees = null), dataset)
        }
        if (request.avoidance == RoutingRouteAvoidance.HighwayAndTollFree &&
            shouldRetrySoftAvoidance(attempt)
        ) {
            val softRequest = request.copy(avoidance = RoutingRouteAvoidance.MinimizedHighwaysAndTolls)
            attempt = executeAttempt(softRequest, dataset)
            if (attempt is AttemptResult.ErrorCode &&
                attempt.code == AREA_NOT_DOWNLOADED_CODE &&
                softRequest.originHeadingDegrees != null
            ) {
                attempt = executeAttempt(softRequest.copy(originHeadingDegrees = null), dataset)
            }
        }
        return when (attempt) {
            is AttemptResult.Outcome -> attempt.outcome
            is AttemptResult.ErrorCode -> errorOutcome(attempt.code)
            is AttemptResult.Parsed -> RoutingEngineOutcome.Success(
                listOf(applyAvoidanceMetadata(request.avoidance, attempt)),
            )
        }
    }

    private fun shouldRetrySoftAvoidance(attempt: AttemptResult): Boolean = when (attempt) {
        is AttemptResult.ErrorCode -> true
        is AttemptResult.Parsed -> attempt.hasHighway || attempt.hasToll
        is AttemptResult.Outcome -> false
    }

    private suspend fun executeAttempt(
        request: RoutingEngineRequest,
        dataset: LocalRoutingDataset,
    ): AttemptResult {
        coroutineContext.ensureActive()
        val json = runCatching { requestJson(request) }.getOrElse {
            return AttemptResult.Outcome(RoutingEngineOutcome.Failed(RoutingEngineFailureKind.InvalidRequest))
        }
        val entry = try {
            acquireSession(dataset)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: EngineClosedException) {
            return AttemptResult.Outcome(RoutingEngineOutcome.Failed(RoutingEngineFailureKind.EngineFailure))
        } catch (_: Exception) {
            return AttemptResult.Outcome(RoutingEngineOutcome.Unavailable(RoutingEngineUnavailableReason.DatasetInvalid))
        }

        val raw = try {
            entry.session.routeRaw(json)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: IOException) {
            return AttemptResult.Outcome(RoutingEngineOutcome.Unavailable(RoutingEngineUnavailableReason.DatasetInvalid))
        } catch (internal: ValhallaException.Internal) {
            return AttemptResult.ErrorCode(valhallaExceptionCode(internal))
        } catch (_: ValhallaException.InvalidResponse) {
            return AttemptResult.Outcome(RoutingEngineOutcome.Failed(RoutingEngineFailureKind.InvalidResponse))
        } catch (_: Exception) {
            return AttemptResult.Outcome(RoutingEngineOutcome.Failed(RoutingEngineFailureKind.EngineFailure))
        } finally {
            releaseSession(entry)
        }
        coroutineContext.ensureActive()
        val errorCode = responseErrorCode(raw)
        if (errorCode != null) return AttemptResult.ErrorCode(errorCode)
        return try {
            val parsed = RoutingResponseProtocol.parseValhalla(raw)
            AttemptResult.Parsed(
                parsed = parsed,
                hasHighway = parsed.summary["has_highway"] == true,
                hasToll = parsed.summary["has_toll"] == true,
            )
        } catch (_: RoutingResponseException) {
            AttemptResult.Outcome(RoutingEngineOutcome.Failed(RoutingEngineFailureKind.InvalidResponse))
        }
    }

    private fun acquireSession(dataset: LocalRoutingDataset): SessionEntry {
        val toClose = mutableListOf<LocalValhallaSession>()
        try {
            return synchronized(sessionLock) {
                if (closed) throw EngineClosedException()
                val existing = openSessions[dataset.id]
                if (existing?.dataset == dataset) {
                    openSessions.remove(dataset.id)
                    openSessions[dataset.id] = existing
                    existing.inFlight++
                    return@synchronized existing
                }
                if (existing != null) {
                    openSessions.remove(dataset.id)
                    if (existing.inFlight == 0) {
                        toClose += existing.session
                    } else {
                        existing.pendingClose = true
                    }
                }
                while (openSessions.size >= MAX_OPEN_SESSIONS) {
                    val eldest = openSessions.entries.iterator().next()
                    openSessions.remove(eldest.key)
                    if (eldest.value.inFlight == 0) {
                        toClose += eldest.value.session
                    } else {
                        eldest.value.pendingClose = true
                    }
                }
                val opened = sessions.open(dataset)
                SessionEntry(dataset, opened, inFlight = 1).also { entry ->
                    openSessions[dataset.id] = entry
                }
            }
        } finally {
            toClose.forEach(::closeQuietly)
        }
    }

    private fun releaseSession(entry: SessionEntry) {
        val closeNow = synchronized(sessionLock) {
            entry.inFlight--
            if (entry.inFlight == 0 && entry.pendingClose) {
                entry.pendingClose = false
                true
            } else {
                false
            }
        }
        if (closeNow) closeQuietly(entry.session)
    }

    private fun closeQuietly(session: LocalValhallaSession) {
        runCatching { session.close() }
    }

    private fun errorOutcome(errorCode: Int?): RoutingEngineOutcome = when (errorCode) {
        AREA_NOT_DOWNLOADED_CODE -> RoutingEngineOutcome.Unavailable(RoutingEngineUnavailableReason.AreaNotDownloaded)
        null -> RoutingEngineOutcome.Failed(RoutingEngineFailureKind.EngineFailure)
        else -> RoutingEngineOutcome.Failed(RoutingEngineFailureKind.InvalidRequest)
    }

    private fun applyAvoidanceMetadata(
        requested: RoutingRouteAvoidance,
        parsed: AttemptResult.Parsed,
    ): app.roadstr.core.network.RoutingParsedRoute {
        val resolvedAvoidance = when (requested) {
            RoutingRouteAvoidance.None -> RoutingRouteAvoidance.None
            RoutingRouteAvoidance.OffRoadAvoided -> RoutingRouteAvoidance.OffRoadAvoided
            RoutingRouteAvoidance.HighwayAndTollFree,
            RoutingRouteAvoidance.MinimizedHighwaysAndTolls,
            -> if (parsed.hasHighway || parsed.hasToll) {
                RoutingRouteAvoidance.MinimizedHighwaysAndTolls
            } else {
                RoutingRouteAvoidance.HighwayAndTollFree
            }
        }
        return parsed.parsed.route.copy(
            avoidance = resolvedAvoidance,
            fromAvoidanceRouter = requested != RoutingRouteAvoidance.None,
        )
    }

    private fun valhallaExceptionCode(error: ValhallaException.Internal): Int? =
        error.message?.let { message ->
            ERROR_RESPONSE_CODE.find(message)?.groupValues?.getOrNull(1)?.toIntOrNull()
        }

    private fun responseErrorCode(raw: String): Int? {
        val root = runCatching { BoundedJsonParser(raw).parse() as? Map<*, *> }.getOrNull()
            ?: return null
        return (root["error_code"] as? Number)?.toInt()
            ?: (root["code"] as? Number)?.toInt()
    }

    private fun requestJson(request: RoutingEngineRequest): String {
        require(request.via.size <= MAX_VIA) { "Too many intermediate stops" }
        val points = listOf(request.origin) + request.via + request.destination
        points.forEach(::validatePoint)
        return buildString {
            append("{\"locations\":[")
            points.forEachIndexed { index, point ->
                if (index > 0) append(',')
                append("{\"lat\":")
                append(point.latitude)
                append(",\"lon\":")
                append(point.longitude)
                val heading = request.originHeadingDegrees
                if (index == 0 && heading != null && heading.isFinite()) {
                    append(",\"heading\":")
                    append(Math.floorMod(Math.round(heading), 360L))
                    append(",\"heading_tolerance\":")
                    append(request.originHeadingToleranceDegrees.coerceIn(0, 180))
                }
                append('}')
            }
            append("],\"costing\":\"auto\"")
            avoidanceOptions(request.avoidance)?.let { options ->
                append(",\"costing_options\":{\"auto\":{")
                append(options)
                append("}}")
            }
            append(",\"units\":\"kilometers\",\"language\":\"")
            append(RoutingRequestProtocol.valhallaLanguage(request.languageCode))
            append("\"}")
        }
    }

    private fun validatePoint(point: RoutingRequestPoint) {
        require(point.latitude.isFinite() && point.latitude in -90.0..90.0) { "Invalid latitude" }
        require(point.longitude.isFinite() && point.longitude in -180.0..180.0) { "Invalid longitude" }
    }

    private fun avoidanceOptions(avoidance: RoutingRouteAvoidance): String? = when (avoidance) {
        RoutingRouteAvoidance.None -> null
        RoutingRouteAvoidance.HighwayAndTollFree -> "\"exclude_highways\":true,\"exclude_tolls\":true"
        RoutingRouteAvoidance.MinimizedHighwaysAndTolls -> "\"use_highways\":0.1,\"use_tolls\":0.1"
        RoutingRouteAvoidance.OffRoadAvoided -> "\"use_tracks\":0"
    }

    private class SessionEntry(
        val dataset: LocalRoutingDataset,
        val session: LocalValhallaSession,
        var inFlight: Int = 0,
        var pendingClose: Boolean = false,
    )

    private sealed interface AttemptResult {
        data class Outcome(val outcome: RoutingEngineOutcome) : AttemptResult
        data class ErrorCode(val code: Int?) : AttemptResult
        data class Parsed(
            val parsed: app.roadstr.core.network.ValhallaParsedResponse,
            val hasHighway: Boolean,
            val hasToll: Boolean,
        ) : AttemptResult
    }

    private class EngineClosedException : IllegalStateException()

    companion object {
        const val AREA_NOT_DOWNLOADED_CODE = 171
        const val MAX_VIA = 8
        const val MAX_OPEN_SESSIONS = 4
        private val ERROR_RESPONSE_CODE = Regex("""(?:ValhallaError|ErrorResponse)\(code=(-?\d+)\b""")
    }
}
