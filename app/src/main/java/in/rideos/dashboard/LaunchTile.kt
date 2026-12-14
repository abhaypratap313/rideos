package `in`.rideos.dashboard

import android.content.Context
import android.graphics.*
import android.graphics.drawable.Drawable
import android.text.TextPaint
import android.text.TextUtils
import android.util.AttributeSet

/** Native launcher tile: cached artwork, bundled vector symbols and no layout work during presses. */
class LaunchTile @JvmOverloads constructor(c:Context,attrs:AttributeSet?=null):RideButton(c,attrs) {
    var symbol="map"
    var compact=false
    var iconOnly=false
    var prominent=false
    var artwork:Drawable?=null
    var subtitle=""
        set(value){if(field!=value){field=value;invalidate()}}
    private val paint=TextPaint(Paint.ANTI_ALIAS_FLAG)
    fun configure(icon:String,small:Boolean=false,only:Boolean=false,large:Boolean=false) {
        symbol=icon;compact=small;iconOnly=only;prominent=large
        contentDescription=text;isAllCaps=false;minWidth=0;minimumWidth=0;minHeight=0;minimumHeight=0
        setPadding(0,0,0,0);invalidate()
    }
    override fun onDraw(c:Canvas) {
        val d=resources.displayMetrics.density
        val size=if(compact||iconOnly)Symbols.TRAY_SIZE_DP*d else 30*d
        val x=if(compact||iconOnly)(width-size)/2 else 16*d
        val total=if(iconOnly)size else if(compact)size+21*d else size+36*d+(if(subtitle.isEmpty())0 else 16)*d
        val y=(height-total)/2
        c.save();c.translate(x,y)
        val art=artwork
        if(art!=null){art.setBounds(0,0,size.toInt(),size.toInt());art.draw(c)}
        else {c.scale(size/24,size/24);Symbols.draw(context,c,symbol,currentTextColor)}
        c.restore()
        if(iconOnly)return
        paint.color=currentTextColor;paint.textSize=(if(compact)12f else if(prominent)23f else 17f)*resources.displayMetrics.scaledDensity
        paint.typeface=if(compact)Typeface.DEFAULT else Typeface.create("sans-serif-medium",Typeface.NORMAL)
        val label=TextUtils.ellipsize(text,paint,width-(if(compact)8 else 28)*d,TextUtils.TruncateAt.END).toString()
        c.drawText(label,if(compact)(width-paint.measureText(label))/2 else x,y+size+(if(compact)17 else 29)*d,paint)
        if(subtitle.isNotEmpty()&&!compact) {
            paint.textSize=11*resources.displayMetrics.scaledDensity;paint.typeface=Typeface.DEFAULT;paint.alpha=190
            c.drawText(TextUtils.ellipsize(subtitle,paint,width-28*d,TextUtils.TruncateAt.END).toString(),x,y+size+46*d,paint)
        }
    }
}

/** Cached native drawables: Lucide utilities plus an original companion shortcut icon. */
object Symbols {
    const val TRAY_SIZE_DP=25f
    private data class Cached(val drawable:Drawable,var tint:Int?=null)
    private val cache=mutableMapOf<String,Cached>()
    private fun resource(symbol:String)=when(symbol){
        "car"->R.drawable.ic_companion_link
        "reset"->R.drawable.ic_lucide_rotate_ccw
        "home"->R.drawable.ic_lucide_house
        "map"->R.drawable.ic_lucide_map
        "speed"->R.drawable.ic_lucide_gauge
        "play"->R.drawable.ic_lucide_play
        "pause"->R.drawable.ic_lucide_pause
        "cancel"->R.drawable.ic_ride_cancel
        "save"->R.drawable.ic_ride_save
        "cloud"->R.drawable.ic_lucide_cloud
        "nearby"->R.drawable.ic_lucide_search
        "trips"->R.drawable.ic_lucide_route
        "lock"->R.drawable.ic_lucide_lock_keyhole
        "focus"->R.drawable.ic_lucide_focus
        "tools"->R.drawable.ic_lucide_sliders_horizontal
        "settings"->R.drawable.ic_lucide_settings
        else->R.drawable.ic_lucide_map
    }
    fun draw(context:Context,canvas:Canvas,symbol:String,color:Int){
        val entry=cache.getOrPut(symbol){Cached(context.applicationContext.getDrawable(resource(symbol))!!.mutate())}
        if(symbol!="car" && entry.tint!=color){entry.drawable.setTint(color);entry.tint=color}
        entry.drawable.setBounds(0,0,24,24)
        entry.drawable.draw(canvas)
    }
}
