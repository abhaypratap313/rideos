package `in`.rideos.dashboard

import org.junit.Assert.*
import org.junit.Test

class InstrumentGeometryTest{
    @Test fun oppoIdleDialIsCentredLargerAndClearsFloatingControls(){
        val g=InstrumentGeometry.calculate(1520f,720f,2f,false)
        assertEquals(604.8f,g.diameter,.01f)
        assertEquals(760f,g.idleCentreX,0f);assertEquals(360f,g.centreY,0f)
        assertTrue(g.idleCentreX+g.diameter/2<1520-154*2)
        assertTrue(g.centreY-g.diameter/2>=20)
        assertTrue(g.centreY+g.diameter/2<=700)
    }
    @Test fun recordingStatsDoNotOverlapDialOrControls(){
        for(w in listOf(1376f,1520f)){
            val g=InstrumentGeometry.calculate(w,720f,2f,false)
            assertTrue(g.activeCentreX<g.idleCentreX)
            assertTrue(g.activeCentreX+g.diameter/2<g.statsLeft)
            assertTrue(g.statsLeft+g.statsWidth<=w-20)
            assertTrue(g.statsTop+g.statsHeight<720-62*2)
        }
    }
    @Test fun startBesideThemeClearsIdleCircleAndStatsFitThreeControls(){
        for(w in listOf(1376f,1520f)){
            val g=InstrumentGeometry.calculate(w,720f,2f,false)
            val radius=g.diameter/2
            val controlsTop=720-62*2f
            val dy=controlsTop-g.centreY
            val edge=g.idleCentreX+kotlin.math.sqrt(maxOf(0f,radius*radius-dy*dy))
            val startLeft=w-(10+64*3+8*2)*2
            assertTrue(edge+16<startLeft)
            assertTrue(g.statsWidth>=(56+8)*3*2)
        }
    }
    @Test fun warningGetsUnobstructedFooterSpace(){
        val g=InstrumentGeometry.calculate(1520f,720f,2f,true)
        assertTrue(g.centreY+g.diameter/2<=720-80*2-20)
        assertTrue(g.statsTop+g.statsHeight<=720-86*2)
    }
    @Test fun geometryScalesWithDensity(){
        val one=InstrumentGeometry.calculate(760f,360f,1f,false)
        val two=InstrumentGeometry.calculate(1520f,720f,2f,false)
        assertEquals(one.diameter*2,two.diameter,.01f)
        assertEquals(one.statsLeft*2,two.statsLeft,.01f)
    }
    @Test fun statisticsOnlyAppearAfterTheDialClearsTheirArea(){
        val g=InstrumentGeometry.calculate(1520f,720f,2f,false)
        assertEquals(0f,g.statsOpacity(0f,16f),0f)
        assertEquals(1f,g.statsOpacity(1f,16f),.001f)
        for(i in 0..100){
            val p=i/100f
            if(g.statsOpacity(p,16f)>0){
                val centre=g.idleCentreX+(g.activeCentreX-g.idleCentreX)*p
                assertTrue(centre+g.diameter/2+16<=g.statsLeft)
            }
        }
    }
}
