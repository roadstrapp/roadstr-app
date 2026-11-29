package app.roadstr.feature.offline

import app.roadstr.service.offline.OfflineCoverageArea
import app.roadstr.service.offline.OfflineCoveragePoint
import app.roadstr.service.offline.OfflineDatasetType
import app.roadstr.service.offline.OfflinePackageArtifact
import app.roadstr.service.offline.OfflinePackageBuild
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineGeographicCatalogTest {
    @Test
    fun `world starts with five navigable continents`() {
        val root = OfflineGeographicCatalog.world()

        assertEquals(listOf("europe", "asia", "africa", "america", "oceania"), root.children.map { it.id })
        assertTrue(OfflineGeographicCatalog.search(root, "Rimini").single().path.map { it.id }.contains("it-emilia-romagna"))
    }

    @Test
    fun `search preserves full path for duplicate names`() {
        val root = OfflineGeographicCatalog.world()

        val results = OfflineGeographicCatalog.search(root, "Southern")

        assertTrue(results.any { it.path.joinToString("/") { node -> node.id } == "world/europe/europe-west/de/de-south" })
        assertTrue(results.any { it.path.joinToString("/") { node -> node.id } == "world/europe/europe-south/it/it-south" })
    }

    @Test
    fun `composed parent plan deduplicates overlapping child packages`() {
        val root = OfflineGeographicCatalog.world()
        val packageForEmilia = artifact("emilia-package", "it-emilia-romagna", 100L)
        val packageForNorth = artifact("northern-package", "it-north", 100L)
        val packageForCentral = artifact("central-package", "it-central", 100L)
        val packageForSouth = artifact("south-package", "it-south", 100L)

        val plan = OfflineGeographicCatalog.plan(
            OfflineGeographicCatalog.find(root, "it")!!,
            listOf(packageForEmilia, packageForNorth, packageForCentral, packageForSouth),
            emptyList(),
        )

        assertEquals(3, plan.artifacts.size)
        assertEquals(OfflineCatalogAvailability.Available, plan.availability)
        val selection = OfflineGeographicCatalog.selection(
            root,
            setOf("it", "it-north"),
            listOf(packageForEmilia, packageForNorth, packageForCentral, packageForSouth),
            emptyList(),
        )
        assertEquals(3, selection.artifacts.size)
        assertEquals(300L, selection.downloadBytes)
    }

    @Test
    fun `external manifest artifacts are grouped geographically and searchable`() {
        val europe = artifact("europe-map", "external-europe", 100L).copy(
            label = "Italy",
            area = polygon(45.0, 10.0),
        )
        val asia = artifact("asia-map", "external-asia", 100L).copy(
            label = "Japan",
            area = polygon(35.0, 139.0),
        )

        val groups = OfflineGeographicCatalog.groupManifestArtifacts(listOf(asia, europe))

        assertEquals(listOf("Europe", "Asia"), groups.map { it.title })
        assertEquals(listOf("europe-map"), groups.first().artifacts.map { it.id })
        assertEquals(
            listOf("asia-map"),
            OfflineGeographicCatalog.groupManifestArtifacts(listOf(asia, europe), "Japan")
                .single().artifacts.map { it.id },
        )
    }

    @Test
    fun `a country the provider files under another parent appears once`() {
        // Geofabrik puts Mexico under north-america; the curated tree has it under central America.
        val seed = OfflineGeographicCatalog.world()
        val mexico = OfflineGeographicCatalog.find(seed, "mx")
        assertTrue(mexico != null)
        val provider = OfflineCatalogNode(
            id = "world",
            name = "World",
            kind = OfflineCatalogNode.Kind.Root,
            children = listOf(
                OfflineCatalogNode(
                    id = "america",
                    name = "America",
                    kind = OfflineCatalogNode.Kind.Continent,
                    children = listOf(
                        OfflineCatalogNode(
                            id = "north-america",
                            name = "North America",
                            kind = OfflineCatalogNode.Kind.Macroregion,
                            children = listOf(mexico!!.copy(children = emptyList())),
                        ),
                    ),
                ),
            ),
        )
        val merged = OfflineGeographicCatalog.mergeProviderWorld(provider)
        fun count(node: OfflineCatalogNode, id: String): Int =
            (if (node.id == id) 1 else 0) + node.children.sumOf { count(it, id) }
        assertEquals(1, count(merged, "mx"))
    }

    @Test
    fun `a selection never includes packages that are already installed`() {
        val root = OfflineGeographicCatalog.world()
        val installedPackage = artifact("northern-package", "it-north", 100L)
        val missing = artifact("central-package", "it-central", 100L)
        val selection = OfflineGeographicCatalog.selection(
            root,
            setOf("it"),
            listOf(installedPackage, missing),
            listOf(app.roadstr.service.offline.InstalledOfflinePackage(installedPackage, "/x", 0L)),
        )
        assertEquals(listOf("central-package"), selection.artifacts.map { it.id })
        assertEquals(100L, selection.downloadBytes)
    }

    private fun polygon(latitude: Double, longitude: Double): OfflineCoverageArea = OfflineCoverageArea.Polygon(
        listOf(listOf(
            OfflineCoveragePoint(latitude, longitude),
            OfflineCoveragePoint(latitude, longitude + 1.0),
            OfflineCoveragePoint(latitude + 1.0, longitude + 1.0),
            OfflineCoveragePoint(latitude + 1.0, longitude),
            OfflineCoveragePoint(latitude, longitude),
        )),
    )

    private fun artifact(id: String, areaId: String, size: Long) = OfflinePackageArtifact(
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
        levels = setOf(0, 6, 14),
        sizeBytes = size,
        installedSizeBytes = size,
        sha256 = "a".repeat(64),
        url = "https://example.com/$id.pmtiles",
        license = "ODbL-1.0",
        attribution = "OpenStreetMap contributors",
        build = OfflinePackageBuild("test", "1", "test", "test"),
        catalogAreaId = areaId,
    )
}
