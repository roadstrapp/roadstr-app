package app.roadstr.core.watchmap

import app.roadstr.core.geo.GeoMath
import app.roadstr.core.geo.GeoPoint
import kotlin.math.cos
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchMapCodecTest {
    private val anchor = GeoPoint(45.0, 9.0)

    private fun at(east: Double, north: Double) = GeoPoint(
        45.0 + north / GeoMath.metresPerDegree,
        9.0 + east / (GeoMath.metresPerDegree * cos(Math.toRadians(45.0))),
    )

    private data class Line(val kind: Int, val points: List<Pair<Int, Int>>)

    private fun ByteArray.i16(at: Int) = ((this[at].toInt() and 0xFF) or (this[at + 1].toInt() shl 8)).toShort().toInt()

    /** Reads a scene as the watch does. */
    private fun decode(scene: ByteArray): List<Line> {
        val lines = mutableListOf<Line>()
        var off = WatchMapCodec.HEADER_BYTES
        while (off < scene.size) {
            val kind = scene[off].toInt()
            val count = scene[off + 1].toInt() and 0xFF
            var x = scene.i16(off + 2)
            var y = scene.i16(off + 4)
            off += 6
            val points = mutableListOf(x to y)
            repeat(count - 1) {
                x += scene[off].toInt()
                y += scene[off + 1].toInt()
                off += 2
                points += x to y
            }
            lines += Line(kind, points)
        }
        return lines
    }

    @Test
    fun `the published example has exactly these bytes`() {
        // The same bytes are in the watch's own test (SpellboundOS, nav_map_test.go).
        val scene = WatchMapCodec.scene(
            id = 0x0102,
            anchor = anchor,
            viewMeters = 300,
            route = listOf(at(0.0, -20.0), at(0.0, 100.0), at(80.0, 100.0)),
            roads = listOf(WatchMapLine(WatchMapLineKind.Street, listOf(at(-50.0, 100.0), at(80.0, 100.0)))),
        )
        assertEquals(
            "0102012c0101" + "00030000ecff00785000" + "0203ceff6400" + "41004100",
            scene.joinToString("") { "%02x".format(it) },
        )
        val position = WatchMapCodec.position(0x0102, anchor, at(3.0, -7.0), -90.0, 70_000.0, 61.0, 100.0)
        assertEquals("02010300f9ff0e01701101000200" + "6400", position.joinToString("") { "%02x".format(it) })
        assertEquals(WatchMapCodec.POSITION_BYTES, position.size)
    }

    @Test
    fun `lines are cut at the edge and long segments are split without drifting`() {
        val scene = WatchMapCodec.scene(1, anchor, 1_000, listOf(at(-5_000.0, 10.0), at(5_000.0, 10.0)), emptyList())
        val line = decode(scene).single()
        assertEquals(-1_000 to 10, line.points.first())
        assertEquals(1_000 to 10, line.points.last())
        assertEquals("no roads", 0, scene[5].toInt())
    }

    @Test
    fun `a line that leaves and comes back becomes two`() {
        val out = listOf(at(0.0, 0.0), at(0.0, 900.0), at(50.0, 900.0), at(50.0, 0.0))
        val lines = decode(WatchMapCodec.scene(1, anchor, 300, out, emptyList()))
        assertEquals(2, lines.size)
        assertEquals(0 to 300, lines[0].points.last())
        assertEquals(50 to 300, lines[1].points.first())
    }

    @Test
    fun `the budget keeps the route and the important roads`() {
        val paths = (0 until 2_000).map {
            WatchMapLine(WatchMapLineKind.Path, listOf(at(it % 290.0, -200.0), at(it % 290.0 + 5, -190.0)))
        }
        val major = WatchMapLine(WatchMapLineKind.MajorRoad, listOf(at(-250.0, 250.0), at(250.0, 250.0)))
        val scene = WatchMapCodec.scene(1, anchor, 300, listOf(at(0.0, 0.0), at(0.0, 200.0)), paths + major)
        assertTrue(scene.size <= WatchMapCodec.MAX_SCENE_BYTES)
        val kinds = decode(scene).map(Line::kind)
        assertEquals(listOf(0, 1), kinds.take(2))
        assertTrue(kinds.count { it == 3 } > 500)
    }

    @Test
    fun `a line of many points continues in a second record`() {
        val zigzag = (0..400).map { at(it - 200.0, if (it % 2 == 0) 0.0 else 20.0) }
        val lines = decode(WatchMapCodec.scene(1, anchor, 300, zigzag, emptyList()))
        assertEquals(2, lines.size)
        assertEquals(lines[0].points.last(), lines[1].points.first())
        assertTrue("only points a pixel away are dropped", lines.sumOf { it.points.size } in 390..402)
        assertEquals(200 to 0, lines[1].points.last())
    }

    @Test
    fun `the date line does not stretch the map`() {
        val here = GeoPoint(0.0, 179.9999)
        val scene = WatchMapCodec.scene(1, here, 300, listOf(here, GeoPoint(0.0, -179.9999)), emptyList())
        assertArrayEquals(intArrayOf(22, 0), decode(scene).single().points.last().toList().toIntArray())
    }
}
