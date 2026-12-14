package `in`.rideos.dashboard

import org.junit.Assert.*
import org.junit.Test

class DistanceRegressionTest {
    @Test fun positionJitterCannotInflateSpeedIntegratedDistance(){
        // The physical-device test reported 49 km/h average despite a 14 km/h maximum.
        val speeds=listOf(4f,14f,3f,8f,5f)
        var distance=0.0
        for(i in 1 until speeds.size) distance+=TripMath.movingMeters(speeds[i-1],speeds[i],1.0)
        val average=TripMath.averageKmh(distance,4000)
        assertTrue(average<=speeds.max())
        assertEquals(8.194444,distance,0.00001)
    }
    @Test fun stationaryUnknownAndGapsDoNotAccumulate(){
        assertEquals(0.0,TripMath.movingMeters(0f,0f,1.0),0.0)
        assertEquals(0.0,TripMath.movingMeters(null,10f,1.0),0.0)
        assertEquals(0.0,TripMath.movingMeters(10f,Float.NaN,1.0),0.0)
        assertEquals(0.0,TripMath.movingMeters(10f,10f,31.0),0.0)
    }
}
