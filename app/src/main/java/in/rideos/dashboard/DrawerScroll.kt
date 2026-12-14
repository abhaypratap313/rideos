package `in`.rideos.dashboard

import android.content.Context
import android.widget.ScrollView

class DrawerScroll(context:Context):ScrollView(context){
    var viewportChanged:(Int)->Unit={}
    init {isFillViewport=true;isVerticalScrollBarEnabled=true;clipToPadding=true}
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){super.onSizeChanged(w,h,oldw,oldh);viewportChanged(h)}
}
