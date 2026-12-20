package me.hufman.androidautoidrive.road

import me.hufman.androidautoidrive.drive.RoutePoint
import org.junit.Assert.*
import kotlinx.coroutines.*
import org.junit.Test
import java.io.ByteArrayOutputStream
import java.util.zip.GZIPOutputStream

class TrafficRoutingTest {
    private val now = 1735689600000L
    private fun point(lon: Double) = RoutePoint(52.1, lon)
    private val start = point(5.0)
    private val end = point(5.02)
    private val direct = RoadTrip(listOf(RoadLeg(listOf(start, end), 1366.0, 180.0, "arrive", "", "")))
    private val detour = RoadTrip(listOf(RoadLeg(listOf(start, RoutePoint(52.107, 5.01), end), 2100.0, 300.0, "arrive", "", "")))
    private val trips = listOf(direct, detour)
    private val coords = "52.1 5.005 52.1 5.015"
    private fun feed(line: String = coords, seconds: String = "600", probability: String = "certain",
                     id: String = "one", direction: String = "aligned", period: String = ""): RoadTraffic.Snapshot {
        val xml = """<d xmlns:sit="s" xmlns:com="c" xmlns:loc="l" xmlns:xsi="http://www.w3.org/2001/XMLSchema-instance">
        <com:publicationTime>2025-01-01T00:00:00Z</com:publicationTime>
        <sit:situationRecord id="$id" xsi:type="sit:AbnormalTraffic">
        <sit:probabilityOfOccurrence>$probability</sit:probabilityOfOccurrence>
        <sit:validity><com:validityStatus>active</com:validityStatus><com:validityTimeSpecification>
        <com:overallStartTime>2024-12-31T23:59:00Z</com:overallStartTime>$period</com:validityTimeSpecification></sit:validity>
        <sit:impact><sit:delays><sit:delayTimeValue>$seconds</sit:delayTimeValue></sit:delays></sit:impact>
        <sit:locationReference><loc:gmlLineString srsName="WGS 84"><loc:posList>$line</loc:posList></loc:gmlLineString>
        <loc:alertCDirection><loc:alertCAffectedDirection>$direction</loc:alertCAffectedDirection></loc:alertCDirection>
        </sit:locationReference><sit:abnormalTrafficType>queuingTraffic</sit:abnormalTrafficType></sit:situationRecord></d>"""
        val bytes = ByteArrayOutputStream()
        GZIPOutputStream(bytes).use { it.write(xml.toByteArray()) }
        return RoadTraffic.parse(bytes.toByteArray().inputStream())
    }

    @Test fun unavailableOrLateFeedNeverBlocksOrReordersNavigation() = runBlocking {
        val pending = CompletableDeferred<RoadTraffic.Snapshot?>()
        for (request in listOf(pending, CompletableDeferred<RoadTraffic.Snapshot?>(null))) {
            val result = RoadTraffic.choose(trips, request, waitMs = 10) { now }
            assertEquals(trips, result.map { it.trip })
            assertEquals(180.0, result.first().totalSeconds(now), 0.0)
        }
        assertTrue(pending.isActive)
        pending.complete(feed())
        val chosen = RoadTraffic.choose(trips, pending) { now }
        assertSame(detour, chosen.first().trip)
        assertEquals(180.0, chosen.last().secondsLeft(40.0, 180.0, now), 0.01)
        assertEquals(780.0, chosen.last().secondsLeft(1366.0, 180.0, now), 10.0)
    }

    @Test fun liveDelayReordersAlternativesAndAdjustsOnlyTheAffectedEta() {
        val ranked = feed().plans(trips, now)
        assertSame(detour, ranked.first().trip)
        assertEquals(300.0, ranked.first().totalSeconds(now), 0.01)
        assertEquals(780.0, ranked.last().totalSeconds(now), 10.0)
        assertEquals(0.0, ranked.last().extraSeconds(40.0, now), 0.0)
        assertEquals(180.0, ranked.last().totalSeconds(now + 600001L), 0.0)
    }

    @Test fun ongoingPeriodWithoutEndInLiveNdwFeedIsBoundedByPublicationFreshness() {
        fun ongoing(startTime: String) = feed(period = "<com:validPeriod><com:startOfPeriod>$startTime</com:startOfPeriod></com:validPeriod>")
        val open = ongoing("2024-12-31T23:59:00Z")
        assertSame(detour, open.plans(trips, now).first().trip)
        assertSame(direct, open.plans(trips, now + 601000L).first().trip)
        val future = ongoing("2025-01-01T00:02:00Z").plans(trips, now).first()
        assertSame(direct, future.trip)
        assertEquals(780.0, future.totalSeconds(now + 120000L), 10.0)
    }

    @Test fun unrelatedOrUnreliableReportsDoNotChangeRouteOrTime() {
        for (s in listOf(feed("52.1 5.015 52.1 5.005"), feed("52.1007 5.005 52.1007 5.015"),
            feed(probability = "probable"), feed(id = "RISK_OF_CONGESTION"), feed(seconds = "0"),
            feed(seconds = "NaN"), feed(direction = "opposite"), feed(seconds = "86400"))) {
            val ranked = s.plans(trips, now)
            assertSame(direct, ranked.first().trip)
            assertEquals(180.0, ranked.first().totalSeconds(now), 0.01)
        }
        assertSame(direct, feed().plans(trips, now + 600001L).first().trip)
    }
}
