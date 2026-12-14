package `in`.rideos.dashboard
import org.junit.Assert.*
import org.junit.Test

class SpeedDialMathTest{
    @Test fun scaleMatchesEndpointsAndMidpoint(){
        assertEquals(-135f,SpeedDialMath.angle(0f),.001f)
        assertEquals(0f,SpeedDialMath.angle(70f),.001f)
        assertEquals(135f,SpeedDialMath.angle(140f),.001f)
    }
    @Test fun overRangeSpeedRemainsAvailableButNeedleStopsAtLastTick(){
        assertEquals(180f,SpeedDialMath.valid(180f)!!,0f)
        assertEquals(135f,SpeedDialMath.angle(180f),0f)
    }
    @Test fun invalidSpeedIsUnknownInsteadOfStationary(){
        for(value in listOf(null,-1f,Float.NaN,Float.POSITIVE_INFINITY,Float.NEGATIVE_INFINITY))assertNull(SpeedDialMath.valid(value))
        assertEquals(0f,SpeedDialMath.valid(0f)!!,0f)
    }
}
