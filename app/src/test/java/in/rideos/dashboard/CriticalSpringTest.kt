package `in`.rideos.dashboard
import org.junit.Assert.*
import org.junit.Test

class CriticalSpringTest {
    @Test fun settlesWithoutOvershooting(){
        val s=CriticalSpring(100f,0f)
        var previous=s.value
        repeat(150){s.advance(1f/60);assertTrue(s.value>=0);assertTrue(s.value<=previous);previous=s.value}
        assertEquals(0f,s.value,0f)
    }
    @Test fun retargetKeepsPositionAndVelocity(){
        val s=CriticalSpring(0f,100f);repeat(5){s.advance(1f/60)}
        val x=s.value;val v=s.velocity;s.target=-40f
        assertEquals(x,s.value,0f);assertEquals(v,s.velocity,0f)
        repeat(200){s.advance(1f/60)};assertEquals(-40f,s.value,0f)
    }
    @Test fun equalElapsedTimeHasSameTrajectory(){
        val a=CriticalSpring(80f,0f);val b=CriticalSpring(80f,0f)
        repeat(12){a.advance(1f/60)};repeat(24){b.advance(1f/120)}
        assertEquals(a.value,b.value,.001f);assertEquals(a.velocity,b.velocity,.01f)
    }
}
