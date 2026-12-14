package `in`.rideos.dashboard

/** External Home selection is valid only for this boot and an installed launcher. */
object HomeSessionPolicy {
    fun target(component:String?,savedBoot:Int,currentBoot:Int,available:Set<String>):String? =
        component?.takeIf{currentBoot>=0 && savedBoot==currentBoot && it in available}
}

object FloatingPlacement {
    fun position(width:Int,height:Int,size:Int,margin:Int,top:Int,bottom:Int,horizontal:Float,fraction:Float):Pair<Int,Int>{
        val minX=margin.coerceAtMost((width-size).coerceAtLeast(0))
        val maxX=(width-size-margin).coerceAtLeast(minX)
        val fx=if(horizontal.isFinite())horizontal.coerceIn(0f,1f)else 1f
        val x=(minX+(maxX-minX)*fx).toInt()
        val minY=top.coerceAtMost((height-size).coerceAtLeast(0))
        val maxY=(height-size-bottom).coerceAtLeast(minY)
        val f=if(fraction.isFinite())fraction.coerceIn(0f,1f)else .55f
        return x to (minY+(maxY-minY)*f).toInt()
    }
}
