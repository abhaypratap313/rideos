package `in`.rideos.dashboard
import org.junit.Assert.*
import org.junit.Test

class SpeedIslandStateTest {
    private fun moving()=SpeedIslandState().apply{update(10f,0);update(10f,1000)}
    @Test fun idleAndUnknownStayCompact(){
        val state=SpeedIslandState()
        listOf(null,0f,1f,3.9f,Float.NaN,-1f).forEachIndexed{i,speed->assertFalse(state.update(speed,i*1000L))}
    }
    @Test fun needsSustainedMovement(){
        val state=SpeedIslandState()
        assertFalse(state.update(4f,0));assertFalse(state.update(4f,999));assertTrue(state.update(4f,1000))
    }
    @Test fun oneSpeedSpikeDoesNotOpen(){
        val state=SpeedIslandState()
        assertFalse(state.update(12f,0));assertFalse(state.update(0f,1000));assertFalse(state.update(12f,2000))
    }
    @Test fun waitsFiveSecondsBeforeCollapsing(){
        val state=moving()
        for(t in 2000L..6000L step 1000)assertTrue(state.update(0f,t))
        assertTrue(state.update(0f,6999));assertFalse(state.update(0f,7000))
    }
    @Test fun crawlingOrRestartingKeepsPillOpen(){
        val state=moving()
        for(t in 2000L..9000L step 1000)assertTrue(state.update(3f,t))
        assertTrue(state.update(0f,10000));assertTrue(state.update(8f,11000))
        for(t in 12000L..16000L step 1000)assertTrue(state.update(0f,t))
        assertFalse(state.update(0f,17000))
    }
    @Test fun gpsLossIsNotAStop(){
        val state=moving()
        for(t in 2000L..12000L step 1000)assertTrue(state.update(null,t))
        assertTrue(state.update(0f,13000))
    }
    @Test fun staleGapDoesNotCountAsContinuousMovementOrStop(){
        val state=SpeedIslandState()
        assertFalse(state.update(20f,0));assertFalse(state.update(20f,10000));assertTrue(state.update(20f,11000))
        assertTrue(state.update(0f,12000));assertTrue(state.update(0f,30000))
    }
    @Test fun lifecyclePauseResetsTimingButKeepsPresentationState(){
        val state=moving();state.update(0f,2000);state.resetTiming()
        assertTrue(state.update(0f,30000));assertTrue(state.update(0f,31000))
    }
}
