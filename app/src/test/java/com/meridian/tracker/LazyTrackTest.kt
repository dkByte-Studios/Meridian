package com.meridian.tracker

import com.meridian.tracker.data.LazyTrack
import com.meridian.tracker.data.readAll
import com.meridian.tracker.data.thinned
import com.meridian.tracker.tracking.TrackPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class LazyTrackTest {

    private fun pts(n: Int) = List(n) { TrackPoint(it.toDouble(), 0.0, null, it * 1000L, 0) }

    @Test
    fun sizeIsKnownWithoutLoading() {
        var loads = 0
        val t = LazyTrack(3) { loads++; pts(3) }
        assertEquals(3, t.size)
        assertEquals(0, loads)
    }

    @Test
    fun loadsOnceAndServesPoints() {
        var loads = 0
        val t = LazyTrack(3) { loads++; pts(3) }
        assertEquals(1.0, t[1].lat, 0.0)
        assertEquals(3, t.map { it.lat }.size)
        assertEquals(1, loads)
    }

    @Test
    fun unreadableFileLooksEmptyInsteadOfCrashing() {
        val t = LazyTrack(5) { throw java.io.IOException("gone") }
        // Walking the route is what triggers the read; afterwards the route simply looks empty.
        assertEquals(emptyList<TrackPoint>(), t.toList())
        assertTrue(t.isEmpty())
        assertEquals(0, t.size)
    }

    @Test
    fun equalityDoesNotReadTheFile() {
        var loads = 0
        val t = LazyTrack(2) { loads++; pts(2) }
        assertTrue(t == t)
        assertFalse(t == LazyTrack(2) { pts(2) })
        assertEquals(0, loads)
    }

    @Test
    fun savingRefusesARouteThatCannotBeRead() {
        val broken = LazyTrack(5) { throw java.io.IOException("gone") }
        assertTrue(broken.toList().isEmpty())
        assertThrows(java.io.IOException::class.java) { broken.readAll() }
        // Fewer points than the file held is just as bad as none.
        assertThrows(java.io.IOException::class.java) { LazyTrack(5) { pts(4) }.readAll() }
    }

    @Test
    fun aRouteThatFailedOnceCanBeReadLater() {
        var broken = true
        val t = LazyTrack(3) { if (broken) throw java.io.IOException("busy") else pts(3) }
        assertTrue(t.toList().isEmpty())
        broken = false
        assertEquals(3, t.readAll().size)
        assertEquals(3, t.size)
    }

    @Test
    fun thinningKeepsTheLastPointAndSurvivesABrokenRoute() {
        val thin = LazyTrack(1001) { pts(1001) }.thinned(100)
        assertTrue(thin.size in 100..102)
        assertEquals(1000.0, thin.last().lat, 0.0)
        assertEquals(3, pts(3).thinned(100).size)
        assertTrue(LazyTrack(1) { throw java.io.IOException("gone") }.thinned(100).isEmpty())
    }
}
