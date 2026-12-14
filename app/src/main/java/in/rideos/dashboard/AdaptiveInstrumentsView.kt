package `in`.rideos.dashboard

import android.animation.ValueAnimator
import android.content.Context
import android.view.Choreographer
import android.view.View
import android.view.ViewGroup
import kotlin.math.roundToInt

/** Transparent stage beneath the real chrome; no invisible bars reserve dial space. */
class AdaptiveInstrumentsView(context:Context,private val dial:View,private val stats:View):ViewGroup(context){
    private val spring=CriticalSpring(0f,0f,24f)
    private var geometry=InstrumentGeometry.calculate(1f,1f,1f,false)
    private var recording:Boolean?=null
    private var warning=false
    private var pending=false
    private var lastFrame=0L
    private val frame=object:Choreographer.FrameCallback{
        override fun doFrame(time:Long){
            pending=false
            if(windowVisibility!=VISIBLE){spring.snap(spring.target);applyPresentation();lastFrame=0L;return}
            val moving=spring.advance(if(lastFrame==0L)1f/60 else (time-lastFrame)/1_000_000_000f)
            lastFrame=time;applyPresentation()
            if(moving)schedule()else lastFrame=0L
        }
    }
    init{addView(dial);addView(stats);stats.visibility=INVISIBLE}
    fun setMode(active:Boolean,hasWarning:Boolean){
        if(warning!=hasWarning){warning=hasWarning;requestLayout()}
        if(recording==active)return
        val animate=recording!=null && isShown && ValueAnimator.areAnimatorsEnabled()
        recording=active;spring.target=if(active)1f else 0f
        stats.importantForAccessibility=if(active)IMPORTANT_FOR_ACCESSIBILITY_AUTO else IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        if(animate)schedule()else{stop();spring.snap(spring.target);applyPresentation()}
    }
    private fun schedule(){if(!pending){pending=true;Choreographer.getInstance().postFrameCallback(frame)}}
    private fun stop(){Choreographer.getInstance().removeFrameCallback(frame);pending=false;lastFrame=0L}
    private fun applyPresentation(){
        val amount=spring.value.coerceIn(0f,1f)
        dial.translationX=(geometry.activeCentreX-geometry.idleCentreX)*amount
        val opacity=geometry.statsOpacity(amount,8*resources.displayMetrics.density)
        stats.alpha=opacity
        stats.translationX=(1-opacity)*16*resources.displayMetrics.density
        stats.visibility=if(recording==true || opacity>.001f)VISIBLE else INVISIBLE
    }
    override fun onMeasure(widthMeasureSpec:Int,heightMeasureSpec:Int){
        val w=MeasureSpec.getSize(widthMeasureSpec);val h=MeasureSpec.getSize(heightMeasureSpec)
        setMeasuredDimension(w,h)
        geometry=InstrumentGeometry.calculate(w.toFloat(),h.toFloat(),resources.displayMetrics.density,warning)
        fun exact(value:Float)=MeasureSpec.makeMeasureSpec(value.roundToInt().coerceAtLeast(1),MeasureSpec.EXACTLY)
        dial.measure(exact(geometry.diameter),exact(geometry.diameter))
        stats.measure(exact(geometry.statsWidth),exact(geometry.statsHeight))
    }
    override fun onLayout(changed:Boolean,l:Int,t:Int,r:Int,b:Int){
        val g=geometry
        val x=(g.idleCentreX-g.diameter/2).roundToInt();val y=(g.centreY-g.diameter/2).roundToInt()
        dial.layout(x,y,x+dial.measuredWidth,y+dial.measuredHeight)
        val sx=g.statsLeft.roundToInt();val sy=g.statsTop.roundToInt()
        stats.layout(sx,sy,sx+stats.measuredWidth,sy+stats.measuredHeight)
        applyPresentation()
    }
    override fun onDetachedFromWindow(){stop();super.onDetachedFromWindow()}
}
