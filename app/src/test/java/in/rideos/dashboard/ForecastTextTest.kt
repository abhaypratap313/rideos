package `in`.rideos.dashboard

import org.junit.Assert.assertEquals
import org.junit.Test

class ForecastTextTest {
    private val now=1_800_000_000_000L
    @Test fun oldForecastIsNeverCalledCurrent(){
        assertEquals("2 d old · refresh recommended",ForecastText.age(now-2*86400000L,now))
        assertEquals("2 h old",ForecastText.age(now-2*3600000L,now))
    }
    @Test fun clockProblemsAreExplicit(){
        assertEquals("check device clock",ForecastText.age(now+3600000L,now))
        assertEquals("age unknown",ForecastText.age(0,now))
    }
    @Test fun freshAndMinuteBoundary(){
        assertEquals("just now",ForecastText.age(now-59999,now))
        assertEquals("1 min old",ForecastText.age(now-60000,now))
    }
}
