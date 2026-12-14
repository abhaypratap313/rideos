package `in`.rideos.dashboard

import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RideTraceTest {
    @get:Rule val temp=TemporaryFolder()
    @Test fun preservesPauseGapsAndRejectsInvalidCoordinates(){
        val f=temp.newFile();f.writeText("<gpx><trk><trkseg><trkpt lat='19' lon='72'/><trkpt lat='NaN' lon='72'/></trkseg><trkseg><trkpt lat='20' lon='73'/></trkseg></trk></gpx>")
        val p=RideTrace.read(f);assertEquals(2,p.size);assertNotEquals(p[0].segment,p[1].segment)
    }
    @Test fun stationaryPointIsCentered(){val p=RideTrace.project(listOf(TracePoint(19.0,72.0,1)),800f,400f).single();assertEquals(400f,p.x,.01f);assertEquals(200f,p.y,.01f)}
    @Test fun northIsUpAndAspectIsPreserved(){val p=RideTrace.project(listOf(TracePoint(0.0,0.0,1),TracePoint(1.0,1.0,1)),600f,300f);assertTrue(p[1].y<p[0].y);assertTrue(p[1].x>p[0].x);assertTrue(p.all{it.x in 0f..600f&&it.y in 0f..300f})}
    @Test fun datelineUsesShortDistance(){val p=RideTrace.project(listOf(TracePoint(0.0,179.9,1),TracePoint(1.0,-179.9,1)),600f,300f);assertTrue(kotlin.math.abs(p[1].x-p[0].x)<100f)}
    @Test fun largeTracksAreBoundedAndKeepEndpoints(){val f=temp.newFile();f.bufferedWriter().use{w->w.write("<gpx><trk><trkseg>");repeat(24000){w.write("<trkpt lat='${it/10000.0}' lon='72'/>")};w.write("</trkseg></trk></gpx>")};val p=RideTrace.read(f);assertTrue(p.size<=6000);assertEquals(0.0,p.first().latitude,0.0);assertEquals(2.3999,p.last().latitude,0.0)}
}
