package `in`.rideos.dashboard
import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.os.SystemClock
import android.util.AttributeSet
import android.view.Choreographer
import java.util.Locale
/** Fixed touch target, centre-anchored dot/pill; no layout work during animation. */
class TopSpeedView @JvmOverloads constructor(c:Context,attrs:AttributeSet?=null):RideButton(c,attrs){
    private val pen=Paint(Paint.ANTI_ALIAS_FLAG)
    private val bounds=RectF()
    private val face=Typeface.create("sans-serif-medium",Typeface.NORMAL)
    private val state=SpeedIslandState()
    private val spring=CriticalSpring(0f,0f,20f)
    private var palette=RidePalette.forDay(false)
    private var number="—"
    private var pending=false
    private var lastFrame=0L
    private val frame=object:Choreographer.FrameCallback{
        override fun doFrame(now:Long){
            pending=false
            if(!isShown || !ValueAnimator.areAnimatorsEnabled()){stopMotion();return}
            val active=spring.advance(if(lastFrame==0L)1f/60 else (now-lastFrame)/1_000_000_000f)
            lastFrame=now;invalidate()
            if(active)schedule()else lastFrame=0L
        }
    }
    init{setPadding(0,0,0,0);minWidth=0;minimumWidth=0;minHeight=0;minimumHeight=0;background=null}
    fun setPalette(colors:RidePalette){palette=colors;background=null;invalidate()}
    fun update(speed:Float?,now:Long=SystemClock.elapsedRealtime()){
        val valid=SpeedDialMath.valid(speed)
        val next=valid?.let{String.format(Locale.US,"%.0f",it)}?:"—"
        if(next!=number){number=next;invalidate()}
        val target=if(state.update(valid,now))1f else 0f
        if(target!=spring.target){
            spring.target=target
            if(isShown && ValueAnimator.areAnimatorsEnabled())schedule()else stopMotion()
        }
        val description=when{
            valid==null->"GPS speed unavailable. Open speedometer"
            !state.expanded->"Speed $next kilometres per hour. Compact speed display. Open speedometer"
            else->"Speed $next kilometres per hour. Open speedometer"
        }
        if(contentDescription!=description)contentDescription=description
    }
    private fun schedule(){if(!pending){pending=true;Choreographer.getInstance().postFrameCallback(frame)}}
    fun stopMotion(){
        Choreographer.getInstance().removeFrameCallback(frame);pending=false;lastFrame=0L
        spring.snap(spring.target);state.resetTiming();invalidate()
    }
    override fun onDetachedFromWindow(){stopMotion();super.onDetachedFromWindow()}
    override fun onDraw(c:Canvas){
        val d=resources.displayMetrics.density;val sp=resources.displayMetrics.scaledDensity
        val progress=spring.value.coerceIn(0f,1f)
        val dot=10*d;val w=dot+(width-8*d-dot)*progress;val h=dot+(height-8*d-dot)*progress
        bounds.set((width-w)/2,(height-h)/2,(width+w)/2,(height+h)/2)
        val end=if(isPressed)palette.pressed else palette.surface
        fun blend(a:Int,b:Int)= (a+(b-a)*progress).toInt()
        pen.color=Color.rgb(blend(Color.red(palette.muted),Color.red(end)),blend(Color.green(palette.muted),Color.green(end)),blend(Color.blue(palette.muted),Color.blue(end)))
        pen.style=Paint.Style.FILL;pen.alpha=255;c.drawRoundRect(bounds,h/2,h/2,pen)
        if(isFocused){pen.style=Paint.Style.STROKE;pen.strokeWidth=2*d;pen.color=palette.accent;c.drawRoundRect(bounds,h/2,h/2,pen);pen.style=Paint.Style.FILL}
        val opacity=((progress-.45f)/.55f).coerceIn(0f,1f)
        if(opacity<=0f)return
        val saved=c.save();c.clipRect(bounds)
        val reveal=.92f+.08f*opacity;c.scale(reveal,reveal,width/2f,height/2f)
        pen.color=palette.ink;pen.alpha=(opacity*255).toInt();pen.typeface=face;pen.textSize=minOf(29*sp,height*.65f)
        val numberWidth=pen.measureText(number);val numberSize=pen.textSize
        pen.textSize=11*sp;val unitsWidth=pen.measureText("km/h")
        val scale=minOf(1f,(width-24*d)/(numberWidth+unitsWidth+7*d))
        val x=(width-(numberWidth+unitsWidth+7*d)*scale)/2
        pen.textSize=numberSize*scale;c.drawText(number,x,height/2f-(pen.ascent()+pen.descent())/2,pen)
        pen.textSize=11*sp*scale;pen.typeface=Typeface.DEFAULT;c.drawText("km/h",x+(numberWidth+7*d)*scale,height/2f-(pen.ascent()+pen.descent())/2,pen)
        c.restoreToCount(saved);pen.alpha=255
    }
}
