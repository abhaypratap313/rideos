package `in`.rideos.dashboard

import android.animation.ValueAnimator
import android.graphics.*
import android.view.View
import java.io.DataInputStream

/** Bundled OSM street artwork, not a current-location map or a navigation engine. */
class MapBackdrop(private val view:View){
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
    private var source:Pair<Path,Path>?=null
    private val minor=Path();private val major=Path();private val clip=Path();private val matrix=Matrix();private val box=RectF()
    private var sizeKey="";private var zoom=1f;private var motion:ValueAnimator?=null
    private var gradient:LinearGradient?=null;private var shadeKey=""
    private var raster:Bitmap?=null
    private var rasterKey=""
    private val bitmapPaint=Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    init{val assets=view.context.applicationContext.assets;Thread{
        val result=try{val a=Path();val b=Path();DataInputStream(assets.open("map-art/streets.bin")).use{input->
            val count=input.readInt();require(count in 1..2000)
            repeat(count){val path=if(input.readBoolean())b else a;val n=input.readInt();require(n in 2..10000);repeat(n){i->val x=input.readFloat();val y=input.readFloat();if(i==0)path.moveTo(x,y)else path.lineTo(x,y)}}
        };a to b}catch(_:Exception){null}
        view.post{source=result;sizeKey="";rasterKey="";view.invalidate()}
    }.start()}
    fun press(pressed:Boolean){
        motion?.cancel()
        val target=if(pressed)1.035f else 1f
        if(!view.isShown || !ValueAnimator.areAnimatorsEnabled()){zoom=target;view.invalidate();return}
        motion=ValueAnimator.ofFloat(zoom,target).apply{duration=180;addUpdateListener{zoom=it.animatedValue as Float;view.invalidate()};start()}
    }
    fun stop(){motion?.cancel();motion=null;zoom=1f}
    fun draw(c:Canvas,w:Float,h:Float,day:Boolean){
        val d=view.resources.displayMetrics.density;val key="$w:$h"
        val bg=if(day)Color.rgb(222,232,227)else Color.rgb(18,30,36)
        if(sizeKey!=key){sizeKey=key;box.set(0f,0f,w,h);clip.reset();clip.addRoundRect(box,20*d,20*d,Path.Direction.CW);matrix.setScale(w,h);source?.let{it.first.transform(matrix,minor);it.second.transform(matrix,major)}}
        val shade="$key:$day"
        if(shadeKey!=shade){shadeKey=shade;gradient=LinearGradient(0f,h*.35f,0f,h, intArrayOf(bg and 0x00ffffff,bg),floatArrayOf(0f,1f),Shader.TileMode.CLAMP)}
        // Street geometry is static. Rasterize only on size/theme/source changes, not every
        // scroll or press frame. Keep one small tile bitmap; no live-map or network work.
        if(rasterKey!=shade || raster==null){
            rasterKey=shade
            val bitmap=Bitmap.createBitmap(w.toInt().coerceAtLeast(1),h.toInt().coerceAtLeast(1),Bitmap.Config.ARGB_8888)
            val cached=Canvas(bitmap);cached.drawColor(bg)
            paint.shader=null;paint.style=Paint.Style.STROKE;paint.strokeCap=Paint.Cap.ROUND;paint.strokeJoin=Paint.Join.ROUND
            paint.strokeWidth=.75f*d;paint.color=if(day)Color.rgb(246,249,247)else Color.rgb(49,66,78);cached.drawPath(minor,paint)
            paint.strokeWidth=1.7f*d;paint.color=if(day)Color.rgb(255,255,255)else Color.rgb(108,126,150);cached.drawPath(major,paint)
            paint.style=Paint.Style.FILL;paint.shader=gradient;cached.drawRect(box,paint);paint.shader=null
            // Let RenderThread release previous display-list references before GC reclaims it.
            raster=bitmap
        }
        val saved=c.save();c.clipPath(clip);c.scale(zoom,zoom,w/2,h/2)
        raster?.let{c.drawBitmap(it,0f,0f,bitmapPaint)}
        c.restoreToCount(saved)
    }
}
