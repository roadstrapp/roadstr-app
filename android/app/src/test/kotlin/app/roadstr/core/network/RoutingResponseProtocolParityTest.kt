package app.roadstr.core.network

import java.util.Base64
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class RoutingResponseProtocolParityTest {
    private val rows: List<List<String>> by lazy {
        val resource = requireNotNull(
            javaClass.getResourceAsStream("/parity/routing_responses_v1.tsv"),
        )
        resource.bufferedReader().use { reader ->
            reader.readLines()
                .filter { line -> line.isNotEmpty() && !line.startsWith('#') }
                .map { line -> line.split('\t') }
        }
    }

    @Test
    fun `native routing response normalization reproduces every Dart case`() {
        assertEquals(59, rows.size)
        for (fields in rows) {
            // The Dart client read only the first OSRM leg; Kotlin reads every leg (see the
            // multi-leg test below), so this fixture, whose second leg holds one stray step,
            // no longer matches the Dart output by design.
            if ("${fields[0]}/${fields[1]}" in knownDivergences) continue
            val actual = evaluate(fields)
            assertEquals("${fields[0]}/${fields[1]}", decode(fields[6]), actual)
        }
    }

    private val knownDivergences = setOf(
        "osrm/complex-maneuvers",
        // Valhalla 27 (leaving a roundabout) is "continue", not a second "roundabout", and 37/38
        // are merges; the Dart table announced every roundabout twice.
        "valhalla/all-maneuvers",
        // Dart concatenated Japanese ("を") and Chinese ("在") road names after the verb instead of
        // placing the road before the action ("<road>を右折", "在<road>左转").
        "osrm/language-ja",
        "osrm/language-zh",
    )

    @Test
    fun `an OSRM route with a via stop keeps the instructions after the stop`() {
        fun step(type: String, modifier: String?, lon: Double, name: String) =
            """{"maneuver":{"type":"$type"${modifier?.let { ",\"modifier\":\"$it\"" } ?: ""},"location":[$lon,45.0]},""" +
                """"distance":100.0,"duration":10.0,"name":"$name"}"""
        val body = """{"code":"Ok","routes":[{"distance":400.0,"duration":40.0,
            "geometry":{"type":"LineString","coordinates":[[9.0,45.0],[9.001,45.0],[9.002,45.0],[9.003,45.0]]},
            "legs":[
              {"steps":[${step("depart", null, 9.0, "A")},${step("turn", "right", 9.001, "B")},${step("arrive", null, 9.0015, "B")}]},
              {"steps":[${step("depart", null, 9.0015, "B")},${step("turn", "left", 9.002, "C")},${step("arrive", null, 9.003, "C")}]}
            ]}]}"""
        val route = RoutingResponseProtocol.parseOsrmRoutes(body, "en").single()
        val directions = route.steps.map { it.direction }
        assertEquals(1, directions.count { it == "arrive" })
        assertEquals("arrive", directions.last())
        assertTrue(directions.count { it == "turn" } >= 2)
    }

    @Test
    fun `phrases avoid double prepositions, duplicated exit refs, and respect JA ZH and subtag order`() {
        fun osrmSingle(type: String, modifier: String?, name: String, ref: String, exits: String?, lang: String): String {
            val exitsJson = if (exits != null) "\"exits\":\"$exits\"," else ""
            val body = """{"code":"Ok","routes":[{"distance":200.0,"duration":20.0,
                "geometry":{"type":"LineString","coordinates":[[9.0,45.0],[9.001,45.0]]},
                "legs":[{"steps":[
                  {${exitsJson}"maneuver":{"type":"$type"${modifier?.let { ",\"modifier\":\"$it\"" } ?: ""},"location":[9.0,45.0]},"distance":200.0,"duration":20.0,"name":"$name","ref":"$ref"}
                ]}]}]}"""
            return RoutingResponseProtocol.parseOsrmRoutes(body, lang).single().steps.single().instruction
        }

        assertEquals("Merge on I-95", osrmSingle("merge", null, "I-95", "", null, "en"))
        assertEquals("Take exit A4", osrmSingle("off ramp", null, "", "A4", null, "en"))
        assertEquals("Via Romaを右折", osrmSingle("turn", "right", "Via Roma", "", null, "ja"))
        assertEquals("在Via Roma左转", osrmSingle("turn", "left", "Via Roma", "", null, "zh"))
        assertEquals("Vire à direita na Via Roma", osrmSingle("turn", "right", "Via Roma", "", null, "pt-br"))
        assertTrue(osrmSingle("on ramp", null, "", "", null, "ru").contains("въезд"))
        assertEquals("Prendi l'uscita", osrmSingle("off ramp", null, "", "", null, "it"))
        assertEquals("Vojdite na nájazd", osrmSingle("on ramp", null, "", "", null, "sk"))
    }

    @Test
    fun `response boundaries and route cleanup remain explicit`() {
        assertEquals(20, RoutingResponseProtocol.MAX_ROUNDABOUT_ARMS)
        assertEquals(250_000, RoutingResponseProtocol.MAX_ROUTE_POINTS)
        assertEquals(60_000, RoutingResponseProtocol.MAX_ROUTE_STEPS)

        val location = RoutingResponsePoint(45.0, 9.0)
        val cleaned = RoutingResponseProtocol.validate(
            RoutingParsedRoute(
                polyline = listOf(location, RoutingResponsePoint(45.1, 9.1)),
                steps = listOf(
                    RoutingResponseStep(
                        instruction = "Continue",
                        direction = "continue",
                        distanceM = 100.0,
                        location = location,
                        roadName = "Old name",
                        roadRef = "A1",
                    ),
                    RoutingResponseStep(
                        instruction = "New name",
                        direction = "new name",
                        modifier = "straight",
                        distanceM = 50.0,
                        location = location,
                    ),
                    RoutingResponseStep(
                        instruction = "Roundabout",
                        direction = "roundabout",
                        distanceM = 100.0,
                        location = location,
                        exitNumber = 21,
                        roundaboutArmCount = 2,
                        exitLabel = "X".repeat(33),
                        roadName = "Kept after invalid decorations",
                        roadRef = "SS1",
                    ),
                ),
                totalDistanceM = 250.0,
                totalDurationS = 30.0,
            ),
        )
        assertEquals(2, cleaned.steps.size)
        assertEquals(150.0, cleaned.steps.first().distanceM, 0.0)
        assertEquals("Old name", cleaned.steps.first().roadName)
        assertEquals("A1", cleaned.steps.first().roadRef)
        assertNull(cleaned.steps.last().exitNumber)
        assertNull(cleaned.steps.last().roundaboutArmCount)
        assertNull(cleaned.steps.last().exitLabel)
        // Removing bad exit decorations used to erase the road name and ref too.
        assertEquals("Kept after invalid decorations", cleaned.steps.last().roadName)
        assertEquals("SS1", cleaned.steps.last().roadRef)

        assertThrows(RoutingResponseException::class.java) {
            RoutingResponseProtocol.validate(
                cleaned.copy(
                    speedLimits = listOf(
                        RoutingSpeedLimitEntry(50.0, 30),
                        RoutingSpeedLimitEntry(40.0, 50),
                    ),
                ),
            )
        }
    }

    @Test
    fun `graphhopper max_speed cumulative offsets above path distance are scaled instead of rejected`() {
        val body = """
            {
              "paths": [
                {
                  "distance": 100.0,
                  "time": 10000,
                  "points": {
                    "type": "LineString",
                    "coordinates": [[9.0, 45.0], [9.002, 45.0]]
                  },
                  "instructions": [
                    {"text": "Continue", "distance": 100.0, "sign": 0, "interval": [0, 1]}
                  ],
                  "details": {
                    "max_speed": [
                      [0, 1, 50],
                      [1, 1, 80]
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val route = RoutingResponseProtocol.parseGraphHopper(
            body,
            RoutingResponsePoint(45.0, 9.0),
        )

        assertEquals(2, route.speedLimits.size)
        assertEquals(0.0, route.speedLimits[0].distFromStartM, 0.0)
        assertTrue(route.speedLimits[1].distFromStartM <= route.totalDistanceM)
    }

    private fun evaluate(fields: List<String>): String {
        val operation = fields[0]
        val language = fields[2]
        val fallback = RoutingResponsePoint(fields[3].toDouble(), fields[4].toDouble())
        val input = decode(fields[5])
        return try {
            when (operation) {
                "osrm" -> RoutingResponseProtocol.parseOsrmRoutes(input, language)
                    .joinToString("\n--route--\n", transform = ::canonical)

                "ors" -> canonical(RoutingResponseProtocol.parseOpenRouteService(input, fallback))
                "graphhopper" -> canonical(RoutingResponseProtocol.parseGraphHopper(input, fallback))
                "valhalla" -> canonical(RoutingResponseProtocol.parseValhalla(input))
                "retime" -> canonicalRetime(RoutingResponseProtocol.parseOsrmRetimeLegs(input))
                "exit" -> "exit=${RoutingResponseProtocol.parseExitNumber(input) ?: "-"}"
                "polyline" -> RoutingResponseProtocol.decodeValhallaPolyline(input)
                    .joinToString(";", transform = ::point)

                else -> error("Unknown routing fixture operation: $operation")
            }
        } catch (error: RoutingResponseException) {
            "error=${error.responseMessage}"
        } catch (error: Exception) {
            "error=$error"
        }
    }

    private fun canonical(response: ValhallaParsedResponse): String = listOf(
        canonical(response.route),
        "summary=${response.summary["has_highway"] ?: "-"},${response.summary["has_toll"] ?: "-"}",
    ).joinToString("\n")

    private fun canonicalRetime(legs: List<OsrmRetimeLeg>?): String = legs
        ?.joinToString(";") { leg ->
            "${leg.distanceM?.let(::fixed3) ?: "-"},${leg.durationS?.let(::fixed3) ?: "-"}"
        }
        ?: "null"

    private fun canonical(route: RoutingParsedRoute): String = listOf(
        "distance=${fixed3(route.totalDistanceM)}",
        "duration=${fixed3(route.totalDurationS)}",
        "avoidance=${route.avoidance.fixtureName}",
        "from_avoidance=${route.fromAvoidanceRouter}",
        "points=${route.polyline.joinToString(";", transform = ::point)}",
        "steps=${route.steps.joinToString(";", transform = ::step)}",
        "speeds=${route.speedLimits.joinToString(";") { entry ->
            "${fixed3(entry.distFromStartM)},${entry.speedKmh ?: "-"}"
        }}",
    ).joinToString("\n")

    private fun step(step: RoutingResponseStep): String = listOf(
        encode(step.instruction),
        encode(step.direction),
        encode(step.modifier),
        fixed3(step.distanceM),
        point(step.location),
        step.exitNumber ?: "-",
        step.roundaboutArmCount ?: "-",
        step.exitLabel?.let(::encode) ?: "-",
        encode(step.roadName),
        encode(step.roadRef),
    ).joinToString(",")

    private val RoutingRouteAvoidance.fixtureName: String
        get() = when (this) {
            RoutingRouteAvoidance.None -> "none"
            RoutingRouteAvoidance.HighwayAndTollFree -> "highwayAndTollFree"
            RoutingRouteAvoidance.MinimizedHighwaysAndTolls -> "minimizedHighwaysAndTolls"
            RoutingRouteAvoidance.OffRoadAvoided -> "offRoadAvoided"
        }

    private fun point(value: RoutingResponsePoint): String =
        "${fixed6(value.latitude)},${fixed6(value.longitude)}"

    private fun fixed3(value: Double): String = String.format(Locale.ROOT, "%.3f", value)

    private fun fixed6(value: Double): String = String.format(Locale.ROOT, "%.6f", value)

    private fun decode(encoded: String): String {
        val padded = encoded + "=".repeat((4 - encoded.length % 4) % 4)
        return Base64.getUrlDecoder().decode(padded).toString(Charsets.UTF_8)
    }

    private fun encode(value: String): String =
        Base64.getUrlEncoder().withoutPadding().encodeToString(value.toByteArray(Charsets.UTF_8))
}
