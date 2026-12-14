package `in`.rideos.dashboard

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.*
import android.view.Choreographer
import android.view.View
import java.util.Locale
import kotlin.math.cos
import kotlin.math.sin

/** Native instruments: cached dial geometry, event-driven needle motion, no idle animation. */
class AnalogueSpeedView(context:Context):View(context){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private val ticks=Path();private val majorTicks=Path();private val needle=Path()
    private val medium=Typeface.create("sans-serif-medium",Typeface.NORMAL)
    private val spring=CriticalSpring(0f,0f,24f)
    private val labelPositions=FloatArray(16)
    private val labels=Array(8){(it*20).toString()}
    private var speed:Float?=null
    private var number="—"
    private var day=false
    private var pending=false
    private var lastFrame=0L
    private val frame=object:Choreographer.FrameCallback{
        override fun doFrame(now:Long){
            pending=false
            if(!isShown || speed==null){stopMotion();return}
            val moving=spring.advance(if(lastFrame==0L)1f/60 else (now-lastFrame)/1_000_000_000f)
            lastFrame=now;invalidate()
            if(moving)schedule()else lastFrame=0L
        }
    }
    init{
        importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_YES
        contentDescription="GPS speed unavailable. Waiting for GPS."
        for(value in 0..140 step 5){
            val radians=Math.toRadians(SpeedDialMath.angle(value.toFloat()).toDouble())
            val x=sin(radians).toFloat();val y=-cos(radians).toFloat()
            val p=if(value%20==0)majorTicks else ticks
            p.moveTo(160+x*137,160+y*137);val r=if(value%20==0)124f else 131f;p.lineTo(160+x*r,160+y*r)
            if(value%20==0){labelPositions[value/20*2]=160+x*107;labelPositions[value/20*2+1]=160+y*107}
        }
        needle.moveTo(157.5f,180f);needle.lineTo(159.1f,69f);needle.quadTo(160f,65f,160.9f,69f);needle.lineTo(162.5f,180f);needle.close()
    }
    fun update(raw:Float?,day:Boolean){
        val next=SpeedDialMath.valid(raw)
        if(speed==next && this.day==day)return
        val hadFix=speed!=null;val changed=speed!=next
        speed=next;this.day=day
        number=next?.let{String.format(Locale.US,"%.0f",it)}?:"—"
        contentDescription=if(next==null)"GPS speed unavailable. Waiting for GPS." else "GPS speed $number kilometres per hour. Analogue scale zero to 140."
        if(next==null){stopMotion();spring.snap(0f)}
        else if(changed){
            if(!hadFix || !isShown || !ValueAnimator.areAnimatorsEnabled()){stopMotion();spring.snap(next.coerceAtMost(SpeedDialMath.MAX))}
            else {spring.target=next.coerceAtMost(SpeedDialMath.MAX);schedule()}
        }
        invalidate()
    }
    private fun schedule(){if(!pending){pending=true;Choreographer.getInstance().postFrameCallback(frame)}}
    private fun stopMotion(){Choreographer.getInstance().removeFrameCallback(frame);pending=false;lastFrame=0L}
    override fun onDetachedFromWindow(){stopMotion();super.onDetachedFromWindow()}
    override fun onDraw(c:Canvas){
        super.onDraw(c)
        val scale=minOf(width,height)/320f
        if(scale<=0)return
        val saved=c.save();c.translate((width-320*scale)/2,(height-320*scale)/2);c.scale(scale,scale)
        val ink=if(day)Color.rgb(20,27,34)else Color.rgb(242,245,248)
        val muted=if(day)Color.rgb(79,91,104)else Color.rgb(169,183,196)
        val orange=if(day)Color.rgb(220,81,0)else Color.rgb(255,146,62)
        paint.style=Paint.Style.FILL;paint.color=if(day)Color.rgb(218,225,231)else Color.rgb(43,54,65);c.drawCircle(160f,160f,155f,paint)
        paint.color=if(day)Color.rgb(252,252,250)else Color.rgb(10,16,22);c.drawCircle(160f,160f,148f,paint)
        paint.color=ink;paint.style=Paint.Style.STROKE;paint.strokeCap=Paint.Cap.ROUND;paint.strokeWidth=1.2f;c.drawPath(ticks,paint)
        paint.strokeWidth=2.6f;c.drawPath(majorTicks,paint)
        paint.style=Paint.Style.FILL;paint.textAlign=Paint.Align.CENTER;paint.typeface=medium
        // Respect font scaling without growing labels into the neighbouring tick marks.
        val font=resources.configuration.fontScale.coerceIn(1f,1.3f)
        paint.textSize=17f*font
        val centre=-(paint.ascent()+paint.descent())/2
        for(i in labels.indices)c.drawText(labels[i],labelPositions[i*2],labelPositions[i*2+1]+centre,paint)
        paint.color=muted;paint.textSize=11.5f*font;c.drawText("RIDEOS",160f,94f,paint)
        if(speed!=null){c.save();c.rotate(SpeedDialMath.angle(spring.value),160f,160f);paint.color=orange;c.drawPath(needle,paint);c.restore()}
        paint.color=ink;c.drawCircle(160f,160f,10f,paint);paint.color=orange;c.drawCircle(160f,160f,4f,paint)
        paint.color=ink;paint.textSize=40f*font;c.drawText(number,160f,228f,paint)
        paint.color=muted;paint.typeface=Typeface.DEFAULT;paint.textSize=14f;c.drawText("km/h",160f,249f,paint)
        if(speed==null){paint.textSize=11.5f;c.drawText("WAITING FOR GPS",160f,283f,paint)}
        c.restoreToCount(saved)
    }
}
