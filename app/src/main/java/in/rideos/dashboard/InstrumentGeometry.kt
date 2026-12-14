package `in`.rideos.dashboard

/** Pixel geometry, independent of Android so bounds can be checked at device densities. */
data class InstrumentGeometry(
    val diameter:Float,val idleCentreX:Float,val activeCentreX:Float,val centreY:Float,
    val statsLeft:Float,val statsTop:Float,val statsWidth:Float,val statsHeight:Float
){
    fun statsOpacity(progress:Float,clearance:Float):Float{
        val travel=idleCentreX-activeCentreX
        if(travel<=0f)return progress.coerceIn(0f,1f)
        val clearAt=((idleCentreX+diameter/2+clearance-statsLeft)/travel).coerceIn(0f,.98f)
        return ((progress-clearAt)/(1-clearAt)).coerceIn(0f,1f)
    }
    companion object{
        fun calculate(width:Float,height:Float,density:Float,warning:Boolean):InstrumentGeometry{
            val margin=10*density
            val usableHeight=height-if(warning)80*density else 0f
            // The idle dial's bounds stay left of the two floating lower-right controls.
            val diameter=minOf(height*.84f,usableHeight-2*margin,width-312*density).coerceAtLeast(1f)
            val radius=diameter/2
            val activeX=maxOf(margin+radius,minOf(width*.38f,width-2*margin-180*density-28*density-radius))
            val left=activeX+radius+28*density
            return InstrumentGeometry(diameter,width/2,activeX,usableHeight/2,
                left,42*density,minOf(220*density,width-margin-left).coerceAtLeast(1f),
                (height-42*density-(if(warning)86 else 74)*density).coerceAtLeast(1f))
        }
    }
}
