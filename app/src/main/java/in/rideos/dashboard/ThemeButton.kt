package `in`.rideos.dashboard

import android.animation.ValueAnimator
import android.content.Context
import android.graphics.Canvas
import android.util.AttributeSet
import android.view.animation.PathInterpolator

/** Icon-only appearance control. Retarget from the current blend on quick taps. */
class ThemeButton @JvmOverloads constructor(context:Context,attrs:AttributeSet?=null):RideButton(context,attrs) {
    private val icons by lazy {intArrayOf(R.drawable.ic_lucide_contrast,R.drawable.ic_lucide_sun,R.drawable.ic_lucide_moon).map {context.getDrawable(it)!!.mutate()}}
    private val weights=FloatArray(3)
    private var selected=-1
    private var ink=0
    private var transition:ValueAnimator?=null

    fun showTheme(mode:String,color:Int) {
        val next=when(mode){"day"->1;"night"->2;else->0}
        if(color!=ink){ink=color;icons.forEach{it.setTint(color)};invalidate()}
        if(next==selected)return
        val animate=selected>=0 && isShown && isInTouchMode && ValueAnimator.areAnimatorsEnabled()
        transition?.cancel()
        selected=next
        if(!animate){finishBlend();return}
        val from=weights.copyOf()
        transition=ValueAnimator.ofFloat(0f,1f).apply {
            duration=220
            interpolator=PathInterpolator(0.23f,1f,0.32f,1f)
            addUpdateListener {
                val fraction=it.animatedValue as Float
                for(i in weights.indices)weights[i]=from[i]+((if(i==selected)1f else 0f)-from[i])*fraction
                invalidate()
            }
            start()
        }
    }
    private fun finishBlend(){for(i in weights.indices)weights[i]=if(i==selected)1f else 0f;invalidate()}
    override fun onDraw(canvas:Canvas) {
        super.onDraw(canvas)
        val size=Symbols.TRAY_SIZE_DP*resources.displayMetrics.density
        for(i in weights.indices) {
            val weight=weights[i]
            if(weight<=0f)continue
            val save=canvas.save()
            canvas.translate(width/2f,height/2f)
            val scale=0.9f+0.1f*weight
            canvas.scale(scale,scale)
            canvas.rotate((1f-weight)*12f)
            icons[i].apply {alpha=(weight*255).toInt();setBounds((-size/2).toInt(),(-size/2).toInt(),(size/2).toInt(),(size/2).toInt());draw(canvas)}
            canvas.restoreToCount(save)
        }
    }
    override fun onDetachedFromWindow(){transition?.cancel();transition=null;finishBlend();super.onDetachedFromWindow()}
}
