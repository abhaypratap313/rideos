package `in`.rideos.dashboard
import org.junit.Assert.*
import org.junit.Test
class RideClockTest {
    @Test fun excludesPausedTimeAcrossMultipleStops(){
        val c=RideClock();c.start(1000);c.pause(5000)
        assertEquals(4000,c.elapsed(9000));c.resume(11000)
        assertEquals(5000,c.elapsed(12000));c.pause(13000);c.resume(17000)
        assertEquals(7000,c.elapsed(18000))
    }
    @Test fun duplicateActionsDoNotChangeElapsedTime(){
        val c=RideClock();c.start(0);c.pause(1000);c.pause(2000);c.resume(4000);c.resume(5000)
        assertEquals(3000,c.elapsed(6000));c.start(7000);assertFalse(c.paused);assertEquals(0,c.elapsed(7000))
    }
}
