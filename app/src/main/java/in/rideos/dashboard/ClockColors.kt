package `in`.rideos.dashboard

import kotlin.math.pow

object ClockColors {
    fun key(day:Boolean,hour:Boolean)="clock${if(hour)"Hour" else "Minute"}${if(day)"Day" else "Night"}"
    fun parse(value:String):Int? {
        val text=value.trim().removePrefix("#")
        if(!text.matches(Regex("[0-9a-fA-F]{6}")))return null
        return (0xff000000L or text.toLong(16)).toInt()
    }
    fun hex(color:Int)="#%06X".format(java.util.Locale.US,color and 0xffffff)
    fun contrast(a:Int,b:Int):Double {
        fun luminance(c:Int):Double {
            fun channel(shift:Int):Double{val n=((c ushr shift) and 255)/255.0;return if(n<=.04045)n/12.92 else ((n+.055)/1.055).pow(2.4)}
            return .2126*channel(16)+.7152*channel(8)+.0722*channel(0)
        }
        val x=luminance(a);val y=luminance(b);return (maxOf(x,y)+.05)/(minOf(x,y)+.05)
    }
}
