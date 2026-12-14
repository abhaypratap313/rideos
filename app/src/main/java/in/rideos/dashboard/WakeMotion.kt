package `in`.rideos.dashboard

import android.animation.*
import android.view.View
import android.view.animation.PathInterpolator
import android.widget.FrameLayout
import android.widget.TextView

/** A short entry composition over the real dashboard; cancelled by touch or lifecycle. */
class WakeMotion(private val a:MainActivity){
    private var overlay:FrameLayout?=null
    private var sequence:AnimatorSet?=null
    private var changed=emptyList<View>()
    private val ease=PathInterpolator(.22f,1f,.36f,1f)
    val running get()=overlay!=null
    fun play(tiles:List<View>){
        finish()
        if(!ValueAnimator.areAnimatorsEnabled())return
        val root=a.findViewById<FrameLayout>(R.id.root)
        if(root.width==0||root.height==0)return
        val brand=a.findViewById<TextView>(R.id.brand)
        val status=a.findViewById<View>(R.id.statusStrip)
        val speed=a.findViewById<View>(R.id.topSpeed)
        val tray=a.findViewById<View>(R.id.fixedTray)
        val footer=a.findViewById<View>(R.id.footer)
        changed=(tiles+listOf(brand,status,speed,tray,footer)).distinct()
        changed.forEach{it.alpha=0f}
        val layer=FrameLayout(a).apply{isClickable=true;contentDescription="RideOS waking. Tap to finish animation";setOnClickListener{finish()}}
        val backdrop=View(a).apply{setBackgroundColor(a.ui.p.root)}
        layer.addView(backdrop,FrameLayout.LayoutParams(-1,-1))
        val label=TextView(a).apply{text=brand.text;typeface=brand.typeface;setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX,brand.textSize);letterSpacing=brand.letterSpacing;gravity=brand.gravity;setTextColor(a.ui.p.ink);includeFontPadding=brand.includeFontPadding}
        val origin=IntArray(2);val dest=IntArray(2);root.getLocationInWindow(origin);brand.getLocationInWindow(dest)
        val left=dest[0]-origin[0];val top=dest[1]-origin[1]
        layer.addView(label,FrameLayout.LayoutParams(brand.width,brand.height).apply{leftMargin=left;topMargin=top})
        root.addView(layer,FrameLayout.LayoutParams(-1,-1));overlay=layer
        RideService.live?.suspendSwitcher(true)
        label.translationX=root.width/2f-left-brand.width/2f;label.translationY=root.height/2f-top-brand.height/2f
        label.scaleX=1.9f;label.scaleY=1.9f;label.alpha=0f
        val all=mutableListOf<Animator>()
        fun anim(v:View,property:String,from:Float,to:Float,delay:Long,duration:Long){
            all.add(ObjectAnimator.ofFloat(v,property,from,to).apply{startDelay=delay;this.duration=duration;interpolator=ease})
        }
        anim(label,"alpha",0f,1f,0,350)
        anim(label,"translationX",label.translationX,0f,650,800)
        anim(label,"translationY",label.translationY,0f,650,800)
        anim(label,"scaleX",1.9f,1f,650,800);anim(label,"scaleY",1.9f,1f,650,800)
        anim(backdrop,"alpha",1f,0f,850,300)
        tiles.take(8).forEachIndexed{i,v->
            v.translationY=a.ui.dp(14).toFloat();v.scaleX=.96f;v.scaleY=.96f
            val delay=900L+i*65L
            anim(v,"alpha",0f,1f,delay,600);anim(v,"translationY",v.translationY,0f,delay,650)
            anim(v,"scaleX",.96f,1f,delay,650);anim(v,"scaleY",.96f,1f,delay,650)
        }
        // Any extra visible tiles join the last group rather than extending the intro.
        tiles.drop(8).forEach{anim(it,"alpha",0f,1f,1350,500)}
        tray.translationY=a.ui.dp(8).toFloat();anim(tray,"translationY",tray.translationY,0f,1300,600);anim(tray,"alpha",0f,1f,1300,500)
        anim(status,"alpha",0f,1f,1250,350);anim(speed,"alpha",0f,1f,1500,350);anim(footer,"alpha",0f,1f,1500,350)
        sequence=AnimatorSet().apply{
            playTogether(all)
            addListener(object:AnimatorListenerAdapter(){override fun onAnimationEnd(animation:Animator){if(sequence===animation)finish()}})
            start()
        }
    }
    fun finish(){
        val wasRunning=overlay!=null
        val old=sequence;sequence=null;old?.cancel()
        changed.forEach{it.alpha=1f;it.translationY=0f;it.scaleX=1f;it.scaleY=1f};changed=emptyList()
        overlay?.let{(it.parent as? FrameLayout)?.removeView(it)};overlay=null
        if(wasRunning)RideService.live?.suspendSwitcher(false)
    }
}
