package `in`.rideos.dashboard

import android.content.Context
import android.graphics.*
import android.util.AttributeSet
import android.view.View

/** Compact original status symbols with monochrome normal states, not Apple system assets. */
class StatusIcon @JvmOverloads constructor(context:Context,attrs:AttributeSet?=null):View(context,attrs){
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG).apply{strokeWidth=1.7f;strokeCap=Paint.Cap.ROUND;strokeJoin=Paint.Join.ROUND}
    private var kind="gps";private var state="unknown";private var level=-1;private var plugged=false;private var day=false
    private fun shape(vararg points:Float)=Path().apply{moveTo(points[0],points[1]);for(i in 2 until points.size step 2)lineTo(points[i],points[i+1])}
    private val arrow=shape(3f,10f,21f,3f,14f,21f,11f,13f,3f,10f)
    private val bluetooth=shape(7f,7f,17f,17f,12f,22f,12f,2f,17f,7f,7f,17f)
    private val bolt=shape(32f,5f,28f,12f,31f,12f,28f,19f,34f,10f,31f,10f,32f,5f)
    init{importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_YES}
    fun update(kind:String,state:String,description:String,day:Boolean,level:Int=-1,plugged:Boolean=false){
        contentDescription=description
        if(this.kind==kind && this.state==state && this.level==level && this.plugged==plugged && this.day==day)return
        this.kind=kind;this.state=state;this.level=level;this.plugged=plugged;this.day=day;invalidate()
    }
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        val d=resources.displayMetrics.density
        val scale=16f*d/24f
        val symbolWidth=if(kind=="battery")34f else 24f
        val saved=c.save();c.translate((width-symbolWidth*scale)/2,(height-24f*scale)/2);c.scale(scale,scale)
        pen.style=Paint.Style.STROKE;pen.strokeWidth=1.8f
        pen.color=when{
            state=="error" && kind=="battery"->if(day)Color.rgb(181,40,31)else Color.rgb(255,122,111)
            state=="waiting"->if(day)Color.rgb(148,81,0)else Color.rgb(239,180,98)
            state=="off" || state=="unknown" || state=="error"->if(day)Color.rgb(104,115,126)else Color.rgb(137,151,164)
            else->if(day)Color.rgb(29,40,50)else Color.rgb(233,240,246)
        }
        when(kind){
            "gps"->{if(state=="ready")pen.style=Paint.Style.FILL;c.drawPath(arrow,pen)}
            "wifi"->{
                c.drawArc(-1f,3f,25f,27f,225f,90f,false,pen);c.drawArc(4f,8f,20f,24f,225f,90f,false,pen)
                c.drawArc(8f,13f,16f,21f,225f,90f,false,pen);pen.style=Paint.Style.FILL;c.drawCircle(12f,21f,1.3f,pen)
            }
            "mobile"->{
                c.drawLine(12f,10f,7f,22f,pen);c.drawLine(12f,10f,17f,22f,pen);c.drawLine(9f,18f,15f,18f,pen)
                c.drawArc(2f,0f,22f,20f,145f,70f,false,pen);c.drawArc(2f,0f,22f,20f,325f,70f,false,pen)
                c.drawArc(6f,4f,18f,16f,145f,70f,false,pen);c.drawArc(6f,4f,18f,16f,325f,70f,false,pen)
                pen.style=Paint.Style.FILL;c.drawCircle(12f,10f,1.5f,pen)
            }
            "internet"->{c.drawCircle(12f,12f,10f,pen);c.drawOval(7f,2f,17f,22f,pen);c.drawLine(2f,12f,22f,12f,pen)}
            "bluetooth"->{c.drawPath(bluetooth,pen);if(state=="ready"){pen.style=Paint.Style.FILL;c.drawCircle(3f,12f,1.4f,pen);c.drawCircle(21f,12f,1.4f,pen)}}
            "battery"->{
                c.drawRoundRect(1f,6f,25f,18f,2.6f,2.6f,pen);c.drawLine(27f,10f,27f,14f,pen)
                if(level>=0){pen.style=Paint.Style.FILL;val right=4f+18f*level.coerceIn(0,100)/100;if(right>4)c.drawRoundRect(4f,9f,right,15f,1f,1f,pen)}
                else c.drawLine(9f,12f,17f,12f,pen)
                if(plugged){pen.style=Paint.Style.FILL;c.drawPath(bolt,pen)}
            }
        }
        if(state=="off" || state=="error" && kind!="battery"){
            pen.style=Paint.Style.STROKE;pen.strokeWidth=2f;c.drawLine(3f,22f,22f,2f,pen)
        }
        if(state=="unknown" && kind!="battery"){pen.style=Paint.Style.FILL;c.drawCircle(22f,22f,1.8f,pen)}
        c.restoreToCount(saved)
    }
}
