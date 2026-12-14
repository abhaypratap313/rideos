package `in`.rideos.dashboard

import android.animation.ValueAnimator
import android.graphics.*
import android.text.TextPaint
import android.view.View
import java.text.SimpleDateFormat
import java.util.*
import kotlin.math.*

/** Local clock with cached perimeter marks and brief, interruptible digit fades. */
class ClockFace(private val view:View){
    private val paint=TextPaint(Paint.ANTI_ALIAS_FLAG)
    private val tickLines=FloatArray(60*4)
    private val rect=RectF()
    private val numbers=Typeface.create("sans-serif-condensed",Typeface.BOLD)
    private val labels=Typeface.create("sans-serif-medium",Typeface.NORMAL)
    private var shapeKey=""
    private var timeKey=""
    private var secondKey=Long.MIN_VALUE
    private var second=0
    private var priorSecond=0
    private var secondMix=1f
    private var tickFade:ValueAnimator?=null
    private var text=""
    private var prior=""
    private var date=""
    private var zone=""
    private var mix=1f
    private var style="dial"
    private var fade:ValueAnimator?=null
    private var hourColor:Int?=null
    private var minuteColor:Int?=null
    fun setColors(hour:Int?,minute:Int?):Boolean{if(hourColor==hour && minuteColor==minute)return false;hourColor=hour;minuteColor=minute;return true}
    val description get()="$text, $zone, $date. ${if(style=="split")"Split" else "Dial"} clock. Tap for clock styles"
    fun update(split:Boolean):Boolean {
        val now=System.currentTimeMillis();val tz=TimeZone.getDefault();val locale=Locale.getDefault()
        val currentSecond=now/1000
        val secondChanged=currentSecond!=secondKey
        if(secondChanged){
            val consecutive=currentSecond==secondKey+1
            secondKey=currentSecond
            tickFade?.cancel();priorSecond=second;secondMix=1f
            second=Calendar.getInstance(tz,locale).apply{timeInMillis=now}.get(Calendar.SECOND)
            if(consecutive && !split && view.isShown && ValueAnimator.areAnimatorsEnabled()){
                secondMix=0f;tickFade=ValueAnimator.ofFloat(0f,1f).apply{duration=180;addUpdateListener{secondMix=it.animatedValue as Float;view.invalidate()};start()}
            }
        }
        val key="${now/60000}:${tz.id}:$locale:$split"
        if(key==timeKey)return secondChanged && !split
        timeKey=key;style=if(split)"split" else "dial"
        val next=SimpleDateFormat("HH:mm",locale).apply{timeZone=tz}.format(Date(now))
        date=SimpleDateFormat("EEE d MMM",locale).apply{timeZone=tz}.format(Date(now)).uppercase(locale)
        zone="Local time"
        fade?.cancel();prior=text;text=next;mix=1f
        if(prior.isNotEmpty() && prior!=text && view.isShown && ValueAnimator.areAnimatorsEnabled()){
            mix=0f;fade=ValueAnimator.ofFloat(0f,1f).apply{duration=200;addUpdateListener{mix=it.animatedValue as Float;view.invalidate()};start()}
        }
        return true
    }
    fun stop(){fade?.cancel();fade=null;mix=1f;tickFade?.cancel();tickFade=null;secondMix=1f;secondKey=Long.MIN_VALUE}
    fun draw(c:Canvas,width:Float,height:Float,day:Boolean,editing:Boolean,small:Boolean){
        val d=view.resources.displayMetrics.density;val sp=view.resources.displayMetrics.scaledDensity
        val top=if(editing)28*d else 8*d;val bottom=height-10*d;val centerY=(top+bottom)/2
        val ink=if(day)Color.rgb(15,20,24)else Color.rgb(247,249,250)
        val muted=if(day)Color.rgb(71,82,89)else Color.rgb(181,192,200)
        if(style=="dial" && !small){
            val key="$width:$height:$top"
            if(shapeKey!=key){shapeKey=key;for(i in 0 until 60){val a=i*Math.PI/30;val x=sin(a).toFloat();val y=-cos(a).toFloat();val den=(abs(x).pow(5)+abs(y).pow(5)).pow(.2f);val outer=1f/den;val len=5*d;val rx=width/2-14*d;val ry=(bottom-top)/2-8*d;val ox=width/2+x*outer*rx;val oy=centerY+y*outer*ry;val n=i*4;tickLines[n]=ox-x*len;tickLines[n+1]=oy-y*len;tickLines[n+2]=ox;tickLines[n+3]=oy}}
            // Rounded monochrome marks: brightest at the current second, fading behind.
            paint.color=ink;paint.strokeWidth=2*d;paint.strokeCap=Paint.Cap.ROUND
            for(i in 0 until 60){
                val oldAge=(priorSecond-i+60)%60;val age=(second-i+60)%60
                val oldAlpha=36+219*(60-oldAge)/60f;val alpha=36+219*(60-age)/60f
                paint.alpha=(oldAlpha+(alpha-oldAlpha)*secondMix).toInt()
                val n=i*4;c.drawLine(tickLines[n],tickLines[n+1],tickLines[n+2],tickLines[n+3],paint)
            }
            paint.alpha=255;paint.strokeCap=Paint.Cap.BUTT
        }
        fun label(value:String,y:Float){paint.typeface=labels;paint.textSize=minOf(10*sp,width/12);paint.color=muted;paint.alpha=255;c.drawText(value,(width-paint.measureText(value))/2,y,paint)}
        val size=minOf(if(small)38*sp else 88*sp,(bottom-top)*.39f,width*.34f)
        if(!small){label(zone,centerY-size*.86f);label(date,centerY+size*.98f)}
        fun digits(value:String,alpha:Int){
            val hourInk=hourColor?:ink;val minuteInk=minuteColor?:ink
            fun color(value:Int){paint.color=value;paint.alpha=alpha}
            paint.typeface=numbers;paint.textSize=size;paint.color=ink;paint.alpha=alpha
            val baseline=centerY-(paint.ascent()+paint.descent())/2
            if(style=="split" && !small){
                val gap=7*d;val blockW=(width-48*d-gap)/2;val blockH=size*1.25f;val start=(width-2*blockW-gap)/2
                val parts=value.split(':');for(i in 0..1){val x=start+i*(blockW+gap);color(if(day)Color.rgb(237,241,244)else Color.rgb(31,40,48));rect.set(x,centerY-blockH/2,x+blockW,centerY+blockH/2);c.drawRoundRect(rect,10*d,10*d,paint);color(if(i==0)hourInk else minuteInk);val part=parts.getOrElse(i){"00"};val measured=paint.measureText(part);val saved=paint.textSize;if(measured>blockW-6*d)paint.textSize*=(blockW-6*d)/measured;c.drawText(part,x+(blockW-paint.measureText(part))/2,baseline,paint);paint.textSize=saved;color(if(day)Color.WHITE else Color.rgb(7,10,13));paint.strokeWidth=d;c.drawLine(x,centerY,x+blockW,centerY,paint)}
            }else{
                val measured=paint.measureText(value);if(measured>width-30*d)paint.textSize*=(width-30*d)/measured
                var x=(width-paint.measureText(value))/2;val parts=value.split(':')
                val hour=parts.getOrElse(0){"00"};val minute=parts.getOrElse(1){"00"}
                color(hourInk);c.drawText(hour,x,baseline,paint);x+=paint.measureText(hour)
                color(if(hourInk==minuteInk)hourInk else ink);c.drawText(":",x,baseline,paint);x+=paint.measureText(":")
                color(minuteInk);c.drawText(minute,x,baseline,paint)
            }
        }
        if(mix<1f)digits(prior,((1-mix)*255).toInt());digits(text,(mix*255).toInt());paint.alpha=255
    }
}
