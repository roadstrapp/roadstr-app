package app.roadstr.service.routing

import app.roadstr.core.network.RoutingRequestPoint
import app.roadstr.core.network.RoutingRouteAvoidance
import com.valhalla.valhalla.ErrorResponse
import com.valhalla.valhalla.ValhallaException
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ValhallaLocalRoutingEngineTest {
    @Test
    fun `raw response is normalized through shared protocol and session is reused`() = runBlocking {
        val factory = FakeFactory(SUCCESS)
        val engine = ValhallaLocalRoutingEngine(factory)
        val request = request()

        val first = engine.route(request)
        val second = engine.route(request)

        assertEquals(1, factory.opens)
        assertSame(factory.session, factory.lastOpened)
        assertEquals(1_000.0, (first as RoutingEngineOutcome.Success).routes.single().totalDistanceM, 0.0)
        assertEquals(1_000.0, (second as RoutingEngineOutcome.Success).routes.single().totalDistanceM, 0.0)
        engine.close()
        assertEquals(1, factory.session.closes)
    }

    @Test
    fun `dataset version replacement closes old session`() = runBlocking {
        val factory = FakeFactory(SUCCESS)
        val engine = ValhallaLocalRoutingEngine(factory)
        engine.route(request(version = 1))
        val first = factory.lastOpened

        engine.route(request(version = 2))

        assertEquals(2, factory.opens)
        assertEquals(1, first?.closes)
    }

    @Test
    fun `error 171 is area not downloaded`() = runBlocking {
        val engine = ValhallaLocalRoutingEngine(FakeFactory("""{"error_code":171,"error":"missing"}"""))

        assertEquals(
            RoutingEngineOutcome.Unavailable(RoutingEngineUnavailableReason.AreaNotDownloaded),
            engine.route(request()),
        )
    }

    @Test
    fun `bad response and broken dataset are distinct`() = runBlocking {
        val malformed = ValhallaLocalRoutingEngine(FakeFactory("{}"))
        val broken = ValhallaLocalRoutingEngine(LocalValhallaSessionFactory { throw IOException("bad") })

        assertEquals(
            RoutingEngineOutcome.Failed(RoutingEngineFailureKind.InvalidResponse),
            malformed.route(request()),
        )
        assertEquals(
            RoutingEngineOutcome.Unavailable(RoutingEngineUnavailableReason.DatasetInvalid),
            broken.route(request()),
        )
    }

    @Test
    fun `request contains via points language and avoidance without coordinates in errors`() = runBlocking {
        val factory = FakeFactory(SUCCESS)
        val engine = ValhallaLocalRoutingEngine(factory)

        engine.route(
            request().copy(
                via = listOf(RoutingRequestPoint(10.5, 20.5)),
                languageCode = "it",
                avoidance = app.roadstr.core.network.RoutingRouteAvoidance.HighwayAndTollFree,
            ),
        )

        val raw = factory.session.requests.single()
        assert(raw.contains("\"lat\":10.5"))
        assert(raw.contains("\"language\":\"it-IT\""))
        assert(raw.contains("\"exclude_highways\":true"))
    }

    @Test
    fun `origin heading goes on the first location only, and only when given`() = runBlocking {
        val factory = FakeFactory(SUCCESS)
        val engine = ValhallaLocalRoutingEngine(factory)

        engine.route(request())
        engine.route(request().copy(originHeadingDegrees = 359.6, originHeadingToleranceDegrees = 90))

        val (plain, directed) = factory.session.requests
        assert(!plain.contains("heading"))
        assert(directed.contains("{\"lat\":1.0,\"lon\":2.0,\"heading\":0,\"heading_tolerance\":90}")) { directed }
        assert(directed.contains("{\"lat\":3.0,\"lon\":4.0}")) { directed }
    }

    @Test
    fun `failed reopen removes closed old session instead of leaking it`() = runBlocking {
        var failSecondOpen = true
        val opened = mutableListOf<FakeSession>()
        val factory = LocalValhallaSessionFactory { dataset ->
            if (dataset.version == 2 && failSecondOpen) throw IOException("corrupt v2")
            FakeSession(SUCCESS).also { opened += it }
        }
        val engine = ValhallaLocalRoutingEngine(factory)

        assertTrue(engine.route(request(version = 1)) is RoutingEngineOutcome.Success)
        val failedReopen = engine.route(request(version = 2))
        assertTrue(failedReopen is RoutingEngineOutcome.Unavailable)
        assertEquals(1, opened.single().closes)

        failSecondOpen = false
        val recovered = engine.route(request(version = 2))
        assertTrue(recovered is RoutingEngineOutcome.Success)
        assertEquals(2, opened.size)
        assertNotSame(opened.first(), opened.last())
    }

    @Test
    fun `valhalla Internal 171 maps to AreaNotDownloaded and heading mismatch retries without heading`() = runBlocking {
        val noHeading = ValhallaLocalRoutingEngine(
            LocalValhallaSessionFactory {
                object : LocalValhallaSession {
                    override fun routeRaw(requestJson: String): String {
                        throw ValhallaException.Internal(ErrorResponse(171, "No suitable edges near location"))
                    }
                    override fun close() = Unit
                }
            },
        )
        assertEquals(
            RoutingEngineOutcome.Unavailable(RoutingEngineUnavailableReason.AreaNotDownloaded),
            noHeading.route(request()),
        )

        val requests = mutableListOf<String>()
        val headingRetry = ValhallaLocalRoutingEngine(
            LocalValhallaSessionFactory {
                object : LocalValhallaSession {
                    override fun routeRaw(requestJson: String): String {
                        requests += requestJson
                        if (requestJson.contains("\"heading\"")) {
                            throw ValhallaException.Internal(ErrorResponse(171, "No suitable edges near location"))
                        }
                        return SUCCESS
                    }
                    override fun close() = Unit
                }
            },
        )
        val outcome = headingRetry.route(request().copy(originHeadingDegrees = 180.0))
        assertTrue(outcome is RoutingEngineOutcome.Success)
        assertEquals(2, requests.size)
        assertFalse(requests.last().contains("\"heading\""))
    }

    @Test
    fun `offline avoidance sets route metadata and falls back from hard exclusion to soft`() = runBlocking {
        val requests = mutableListOf<String>()
        val engine = ValhallaLocalRoutingEngine(
            LocalValhallaSessionFactory {
                object : LocalValhallaSession {
                    override fun routeRaw(requestJson: String): String {
                        requests += requestJson
                        return if (requestJson.contains("\"exclude_highways\":true")) {
                            """{"error_code":442,"error":"No path could be found"}"""
                        } else {
                            SUCCESS_WITH_HIGHWAY
                        }
                    }
                    override fun close() = Unit
                }
            },
        )

        val avoided = engine.route(
            request().copy(avoidance = RoutingRouteAvoidance.HighwayAndTollFree),
        ) as RoutingEngineOutcome.Success
        val avoidedRoute = avoided.routes.single()
        assertEquals(2, requests.size)
        assertEquals(RoutingRouteAvoidance.MinimizedHighwaysAndTolls, avoidedRoute.avoidance)
        assertTrue(avoidedRoute.fromAvoidanceRouter)

        val plain = engine.route(request()) as RoutingEngineOutcome.Success
        assertEquals(RoutingRouteAvoidance.None, plain.routes.single().avoidance)
        assertFalse(plain.routes.single().fromAvoidanceRouter)
    }

    @Test
    fun `dataset validation errors return DatasetInvalid and routeRaw runs concurrently outside lock`() = runBlocking {
        val invalidDataset = ValhallaLocalRoutingEngine(
            LocalValhallaSessionFactory { throw IllegalArgumentException("Invalid local routing dataset id") },
        )
        assertEquals(
            RoutingEngineOutcome.Unavailable(RoutingEngineUnavailableReason.DatasetInvalid),
            invalidDataset.route(request()),
        )

        val firstEntered = CompletableDeferred<Unit>()
        val releaseFirst = CompletableDeferred<Unit>()
        val concurrentEngine = ValhallaLocalRoutingEngine(
            LocalValhallaSessionFactory { dataset ->
                object : LocalValhallaSession {
                    override fun routeRaw(requestJson: String): String {
                        if (dataset.id == "region-a") {
                            firstEntered.complete(Unit)
                            runBlocking { releaseFirst.await() }
                        }
                        return SUCCESS
                    }
                    override fun close() = Unit
                }
            },
        )
        val firstJob = async(Dispatchers.Default) {
            concurrentEngine.route(
                request().copy(
                    localDataset = LocalRoutingDataset("region-a", 1, "/private/a.tar", "b1"),
                ),
            )
        }
        firstEntered.await()
        val second = concurrentEngine.route(
            request().copy(
                localDataset = LocalRoutingDataset("region-b", 1, "/private/b.tar", "b2"),
            ),
        )
        assertTrue(second is RoutingEngineOutcome.Success)
        releaseFirst.complete(Unit)
        assertTrue(firstJob.await() is RoutingEngineOutcome.Success)
    }

    @Test
    fun `open sessions are capped with LRU eviction`() = runBlocking {
        val sessions = linkedMapOf<String, FakeSession>()
        val engine = ValhallaLocalRoutingEngine(
            LocalValhallaSessionFactory { dataset ->
                FakeSession(SUCCESS).also { sessions[dataset.id] = it }
            },
        )

        repeat(6) { index ->
            engine.route(
                request().copy(
                    localDataset = LocalRoutingDataset("region-$index", 1, "/private/$index.tar", "b"),
                ),
            )
        }

        assertEquals(1, sessions.getValue("region-0").closes)
        assertEquals(1, sessions.getValue("region-1").closes)
        assertEquals(0, sessions.getValue("region-5").closes)
    }

    private fun request(version: Int = 1) = RoutingEngineRequest(
        origin = RoutingRequestPoint(1.0, 2.0),
        destination = RoutingRequestPoint(3.0, 4.0),
        localDataset = LocalRoutingDataset("region-example", version, "/private/tiles.tar", "build-1"),
    )

    private class FakeFactory(private val response: String) : LocalValhallaSessionFactory {
        var opens = 0
        var lastOpened: FakeSession? = null
        val session: FakeSession get() = requireNotNull(lastOpened)

        override fun open(dataset: LocalRoutingDataset): LocalValhallaSession {
            opens++
            return FakeSession(response).also { lastOpened = it }
        }
    }

    private class FakeSession(private val response: String) : LocalValhallaSession {
        val requests = mutableListOf<String>()
        var closes = 0
        override fun routeRaw(requestJson: String): String {
            requests += requestJson
            return response
        }
        override fun close() { closes++ }
    }

    private companion object {
        const val SUCCESS = """{"trip":{"status":0,"summary":{"length":1.0,"time":60},"legs":[{"shape":"????","maneuvers":[{"type":1,"instruction":"Depart","length":1.0,"begin_shape_index":0}]}]}}"""
        const val SUCCESS_WITH_HIGHWAY = """{"trip":{"status":0,"summary":{"length":1.0,"time":60,"has_highway":true},"legs":[{"shape":"????","maneuvers":[{"type":1,"instruction":"Depart","length":1.0,"begin_shape_index":0}]}]}}"""
    }
}
