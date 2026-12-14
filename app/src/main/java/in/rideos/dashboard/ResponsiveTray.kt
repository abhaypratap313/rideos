package `in`.rideos.dashboard

import android.content.Context
import android.util.AttributeSet
import android.view.View
import android.widget.LinearLayout

/** Seven Home controls wrap in portrait; the instrument corner controls keep one row. */
class ResponsiveTray @JvmOverloads constructor(c:Context,attrs:AttributeSet?=null):LinearLayout(c,attrs){
    private fun wrapped()=resources.configuration.orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT && (0 until childCount).count{getChildAt(it).visibility!=View.GONE}>4
    override fun onMeasure(w:Int,h:Int){
        if(!wrapped()){super.onMeasure(w,h);return}
        val width=MeasureSpec.getSize(w);val gap=(8*resources.displayMetrics.density).toInt()
        val rowHeight=(52*resources.displayMetrics.density).toInt()
        val children=(0 until childCount).map{getChildAt(it)}.filter{it.visibility!=View.GONE}
        children.chunked(4).forEach{row->row.forEach{it.measure(MeasureSpec.makeMeasureSpec((width-gap*(row.size-1))/row.size,MeasureSpec.EXACTLY),MeasureSpec.makeMeasureSpec(rowHeight,MeasureSpec.EXACTLY))}}
        setMeasuredDimension(width,rowHeight*2+gap)
    }
    override fun onLayout(changed:Boolean,l:Int,t:Int,r:Int,b:Int){
        if(!wrapped()){super.onLayout(changed,l,t,r,b);return}
        val gap=(8*resources.displayMetrics.density).toInt();var y=0
        (0 until childCount).map{getChildAt(it)}.filter{it.visibility!=View.GONE}.chunked(4).forEach{row->
            var x=0;row.forEach{it.layout(x,y,x+it.measuredWidth,y+it.measuredHeight);x+=it.measuredWidth+gap}
            y+=row.first().measuredHeight+gap
        }
    }
}
