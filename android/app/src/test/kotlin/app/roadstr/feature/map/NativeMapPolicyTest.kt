package app.roadstr.feature.map

import app.roadstr.core.map.ViewportWindow
import app.roadstr.service.offline.InstalledOfflinePackage
import app.roadstr.service.offline.OfflineCoverageArea
import app.roadstr.service.offline.OfflineCoveragePoint
import app.roadstr.service.offline.OfflineDatasetType
import app.roadstr.service.offline.OfflineMapFormat
import app.roadstr.service.offline.OfflinePackageArtifact
import app.roadstr.service.offline.OfflinePackageBuild
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeMapPolicyTest {
    @Test
    fun `light style preserves raster source and attribution`() {
        val style = NativeMapStyle.rasterStyle(dark = false)

        assertTrue(style.contains("\"version\": 8"))
        assertTrue(style.contains(NativeMapStyle.DEFAULT_TILE_URL))
        assertTrue(style.contains("\"tileSize\": 256"))
        assertTrue(style.contains(NativeMapStyle.OSM_ATTRIBUTION))
        assertFalse(style.contains("raster-hue-rotate"))
    }

    @Test
    fun `dark style carries the exact raster recoloring policy`() {
        val style = NativeMapStyle.rasterStyle(dark = true)

        assertTrue(style.contains("\"raster-hue-rotate\": 180"))
        assertTrue(style.contains("\"raster-brightness-min\": 1"))
        assertTrue(style.contains("\"raster-brightness-max\": 0"))
        assertTrue(style.contains("\"raster-saturation\": -0.5"))
        assertTrue(style.contains("\"raster-contrast\": 0.1"))
    }

    @Test
    fun `tile policy rejects injection malformed and non-loopback cleartext`() {
        assertEquals(
            NativeTileUrlDecision.Accepted,
            NativeTileUrlPolicy.decision("https://tiles.example/{z}/{x}/{y}.png"),
        )
        assertEquals(
            NativeTileUrlDecision.CleartextRejected,
            NativeTileUrlPolicy.decision("http://tiles.example/{z}/{x}/{y}.png"),
        )
        assertEquals(
            NativeTileUrlDecision.Accepted,
            NativeTileUrlPolicy.decision("http://10.0.2.2:8080/{z}/{x}/{y}.png"),
        )
        assertEquals(
            NativeTileUrlDecision.Invalid,
            NativeTileUrlPolicy.decision("https://tiles.example/{z}/{x}/\"bad\".png"),
        )
        assertEquals(
            NativeTileUrlDecision.Invalid,
            NativeTileUrlPolicy.decision("https://tiles.example/{z}/{x}.png"),
        )
    }

    @Test
    fun `style escapes accepted tile template before JSON insertion`() {
        val style = NativeMapStyle.rasterStyle(
            dark = false,
            tileUrl = "https://tiles.example/{z}/{x}/{y}.png?token=a%20b",
        )

        assertTrue(style.contains("token=a%20b"))
        assertFalse(style.contains("\\\"bad"))
    }

    @Test
    fun `route runs share transition point and preserve classification`() {
        val points = listOf(
            NativeMapPoint(45.0, 9.0),
            NativeMapPoint(45.1, 9.1),
            NativeMapPoint(45.2, 9.2),
            NativeMapPoint(45.3, 9.3),
        )

        val runs = NativeMapOverlayPolicy.splitRouteByRestriction(
            points,
            listOf(false, false, true, true),
        )

        assertEquals(2, runs.size)
        assertEquals(listOf(points[0], points[1]), runs[0].points)
        assertEquals(listOf(points[1], points[2], points[3]), runs[1].points)
        assertFalse(runs[0].restricted)
        assertTrue(runs[1].restricted)
    }

    @Test
    fun `short routes produce no drawable runs and mismatched flags fail closed`() {
        assertTrue(
            NativeMapOverlayPolicy.splitRouteByRestriction(
                listOf(NativeMapPoint(45.0, 9.0)),
                listOf(false),
            ).isEmpty(),
        )
        var failed = false
        try {
            NativeMapOverlayPolicy.splitRouteByRestriction(
                listOf(NativeMapPoint(45.0, 9.0), NativeMapPoint(45.1, 9.1)),
                listOf(false),
            )
        } catch (_: IllegalArgumentException) {
            failed = true
        }
        assertTrue(failed)
    }

    @Test
    fun `marker culling applies zoom and viewport while retaining order`() {
        val window = ViewportWindow.create(
            centerLatitude = 45.0,
            centerLongitude = 9.0,
            zoom = 17.0,
            bearingDegrees = 0.0,
            pitchDegrees = 0.0,
            screenWidthDp = 392.0,
            screenHeightDp = 800.0,
            margin = 1.0,
            extraMeters = 0.0,
        )
        val markers = listOf(
            NativeMapMarker("first", NativeMapPoint(45.0, 9.0)),
            NativeMapMarker("too-far", NativeMapPoint(46.0, 9.0)),
            NativeMapMarker("zoom-gated", NativeMapPoint(45.0, 9.0), minimumZoom = 18.0),
            NativeMapMarker("last", NativeMapPoint(45.0001, 9.0)),
        )

        assertEquals(
            listOf("first", "last"),
            NativeMapOverlayPolicy.visibleMarkers(markers, window, zoom = 17.0).map { it.id },
        )
        assertEquals(
            listOf("first", "too-far", "last"),
            NativeMapOverlayPolicy.visibleMarkers(markers, viewport = null, zoom = 17.0)
                .map { it.id },
        )
    }

    @Test
    fun `flat phone compass uses the direction of the top of the display`() {
        val faceUp = floatArrayOf(0f, 0f, 9.81f)

        assertEquals(0.0, NativeCompassSensor.azimuth(faceUp, floatArrayOf(0f, 30f, 45f))!!, 0.01)
        assertEquals(90.0, NativeCompassSensor.azimuth(faceUp, floatArrayOf(-30f, 0f, 45f))!!, 0.01)
    }

    @Test
    fun `offline style maps each installed PMTiles archive to a local source`() {
        val style = NativeMapStyle.offlineMapStyle(
            dark = false,
            packages = listOf(
                installed("umbria", OfflineMapFormat.ShortbreadVector, "/data/umbria.pmtiles"),
                installed("algarve", OfflineMapFormat.Raster, "/data/algarve.pmtiles"),
            ),
        )

        assertTrue(style.contains("\"url\":\"pmtiles://file:///data/umbria.pmtiles\""))
        assertTrue(style.contains("\"url\":\"pmtiles://file:///data/algarve.pmtiles\""))
        assertTrue(style.contains("\"source-layer\":\"streets\""))
        assertTrue(style.contains("\"filter\":[\"match\",[\"get\",\"kind\"]"))
        assertTrue(style.contains("\"id\":\"offline-raster-1\""))
    }

    @Test
    fun `offline style maps MBTiles through MapLibre local source protocol`() {
        val packageValue = installed("centro", OfflineMapFormat.ShortbreadVector, "/data/centro.mbtiles")
            .let { it.copy(artifact = it.artifact.copy(datasetType = OfflineDatasetType.MbTilesMap)) }

        val style = NativeMapStyle.offlineMapStyle(false, listOf(packageValue))

        assertTrue(style.contains("\"url\":\"mbtiles:///data/centro.mbtiles\""))
    }

    private fun installed(id: String, format: OfflineMapFormat, path: String) = InstalledOfflinePackage(
        artifact = OfflinePackageArtifact(
            id = id,
            version = 1,
            datasetType = OfflineDatasetType.PmTilesMap,
            area = OfflineCoverageArea.Polygon(
                listOf(
                    listOf(
                        OfflineCoveragePoint(0.0, 0.0),
                        OfflineCoveragePoint(0.0, 1.0),
                        OfflineCoveragePoint(1.0, 1.0),
                        OfflineCoveragePoint(1.0, 0.0),
                        OfflineCoveragePoint(0.0, 0.0),
                    ),
                ),
            ),
            levels = setOf(0, 14),
            sizeBytes = 127,
            installedSizeBytes = 127,
            sha256 = "a".repeat(64),
            url = "https://packages.example/$id.pmtiles",
            license = "ODbL-1.0",
            attribution = "OpenStreetMap contributors",
            build = OfflinePackageBuild("versatiles", "test", "test", "shortbread-1"),
            mapFormat = format,
        ),
        filePath = path,
        installedAtEpochMillis = 1L,
    )
}
