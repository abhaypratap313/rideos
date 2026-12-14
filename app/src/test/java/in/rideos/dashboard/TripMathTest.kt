package `in`.rideos.dashboard

import org.junit.Assert.*
import org.junit.Test

class TripMathTest {
    @Test fun rejectsStaleCoarseAndTeleportFixes() {
        assertFalse(TripMath.accept(80f,0,2.0,10f))
        assertFalse(TripMath.accept(5f,11000,2.0,10f))
        assertFalse(TripMath.accept(5f,0,2.0,1000f))
        assertFalse(TripMath.accept(5f,0,60.0,20f))
        assertTrue(TripMath.accept(5f,0,2.0,25f))
    }
    @Test fun speedRejectsInvalidAndUncertainMeasurements() {
        assertNull(TripMath.speedKmh(Float.NaN,1f))
        assertNull(TripMath.speedKmh(10f,5f))
        assertEquals(36f,TripMath.speedKmh(10f,1f)!!,0.001f)
    }
    @Test fun averageUsesMovingTimeAndHandlesNoFix() {
        assertEquals(0.0,TripMath.averageKmh(0.0,0),0.0)
        assertEquals(36.0,TripMath.averageKmh(10000.0,1000000),0.001)
    }
}
