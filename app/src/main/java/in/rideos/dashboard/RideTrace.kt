package `in`.rideos.dashboard

import java.io.File
import java.io.StringReader
import javax.xml.parsers.SAXParserFactory
import org.xml.sax.Attributes
import org.xml.sax.InputSource
import org.xml.sax.helpers.DefaultHandler
import kotlin.math.*

data class TracePoint(val latitude:Double,val longitude:Double,val segment:Int)
data class PlotPoint(val x:Float,val y:Float,val segment:Int)

object RideTrace {
    /** Stream locally recorded GPX; bound memory and never resolve external entities. */
    fun read(file:File):List<TracePoint> {
        val points=mutableListOf<TracePoint>()
        var segment=0;var stride=1;var index=0;var last:TracePoint?=null
        fun append(p:TracePoint){
            if(points.lastOrNull()!=p)points.add(p)
            if(points.size>6000){
                val reduced=points.filterIndexed{i,v->i==0||i==points.lastIndex||i%2==0||points[i-1].segment!=v.segment||points.getOrNull(i+1)?.segment!=v.segment}
                // Many isolated segments still need a strict upper bound.
                points.clear();points.addAll(reduced.takeLast(6000));stride=(stride*2).coerceAtMost(1_000_000)
            }
        }
        val reader=SAXParserFactory.newInstance().apply{isNamespaceAware=true}.newSAXParser().xmlReader
        reader.entityResolver=org.xml.sax.EntityResolver{_,_->InputSource(StringReader(""))}
        reader.contentHandler=object:DefaultHandler(){
            override fun startElement(uri:String?,local:String?,qName:String?,a:Attributes){
                when(local?.takeIf{it.isNotEmpty()}?:qName){
                    "trkseg"->{last?.let{append(it)};last=null;segment++;index=0}
                    "trkpt"->{
                        val lat=a.getValue("lat")?.toDoubleOrNull();val lon=a.getValue("lon")?.toDoubleOrNull()
                        if(lat!=null&&lon!=null&&lat.isFinite()&&lon.isFinite()&&lat in -90.0..90.0&&lon in -180.0..180.0){
                            val p=TracePoint(lat,lon,segment);if(index++%stride==0)append(p);last=p
                        }
                    }
                }
            }
            override fun endElement(uri:String?,local:String?,qName:String?){if((local?.takeIf{it.isNotEmpty()}?:qName)=="trkseg"){last?.let{append(it)};last=null}}
        }
        file.inputStream().buffered().use{reader.parse(InputSource(it))};last?.let{append(it)}
        return points
    }
    /** Local north-up projection, uniform scale and longitude unwrapping across the dateline. */
    fun project(points:List<TracePoint>,width:Float,height:Float):List<PlotPoint>{
        if(points.isEmpty())return emptyList()
        val lat0=points.map{it.latitude}.average();val lon0=points.first().longitude
        val cosLat=cos(Math.toRadians(lat0)).coerceAtLeast(.01)
        val xy=points.map{p->
            var delta=p.longitude-lon0
            while(delta>180)delta-=360;while(delta< -180)delta+=360
            delta*cosLat to -p.latitude
        }
        val minX=xy.minOf{it.first};val maxX=xy.maxOf{it.first};val minY=xy.minOf{it.second};val maxY=xy.maxOf{it.second}
        val spanX=(maxX-minX).coerceAtLeast(.00001);val spanY=(maxY-minY).coerceAtLeast(.00001)
        val scale=min(width/spanX,height/spanY)
        return xy.mapIndexed{i,p->PlotPoint(((p.first-(minX+maxX)/2)*scale+width/2).toFloat(),((p.second-(minY+maxY)/2)*scale+height/2).toFloat(),points[i].segment)}
    }
}
