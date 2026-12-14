package `in`.rideos.dashboard

import android.animation.ValueAnimator
import android.app.AlertDialog
import android.app.Dialog
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.StateListDrawable
import android.util.AttributeSet
import android.view.*
import android.view.animation.PathInterpolator
import android.widget.*

open class RideButton @JvmOverloads constructor(context:Context, attrs:AttributeSet?=null):Button(context,attrs) {
    private val pressSpring=CriticalSpring(1f,1f,32f)
    private val xSpring=CriticalSpring()
    private val ySpring=CriticalSpring()
    private var framePending=false
    private var lastFrame=0L
    private val frame=object:Choreographer.FrameCallback {
        override fun doFrame(now:Long){
            framePending=false
            val dt=if(lastFrame==0L)1f/60 else (now-lastFrame)/1_000_000_000f
            lastFrame=now
            val p=pressSpring.advance(dt);val x=xSpring.advance(dt);val y=ySpring.advance(dt)
            scaleX=pressSpring.value;scaleY=pressSpring.value
            translationX=xSpring.value;translationY=ySpring.value
            if(p||x||y)schedule()else lastFrame=0L
        }
    }
    private fun schedule(){if(!framePending){framePending=true;Choreographer.getInstance().postFrameCallback(frame)}}
    fun settlePosition(dx:Float,dy:Float,motion:Boolean){
        if(motion && isAttachedToWindow && ValueAnimator.areAnimatorsEnabled()){
            xSpring.value=dx;ySpring.value=dy;xSpring.target=0f;ySpring.target=0f
            translationX=dx;translationY=dy;schedule()
        }else{xSpring.snap(0f);ySpring.snap(0f);translationX=0f;translationY=0f}
    }
    override fun setPressed(pressed:Boolean) {
        super.setPressed(pressed)
        // Android may call this virtual method before Kotlin fields are initialized.
        if(!isAttachedToWindow)return
        if(isInTouchMode && ValueAnimator.areAnimatorsEnabled()){
            pressSpring.target=if(pressed).975f else 1f;schedule()
        }else{pressSpring.snap(1f);scaleX=1f;scaleY=1f}
    }
    override fun onDetachedFromWindow(){Choreographer.getInstance().removeFrameCallback(frame);framePending=false;lastFrame=0L;pressSpring.snap(1f);xSpring.snap(0f);ySpring.snap(0f);scaleX=1f;scaleY=1f;translationX=0f;translationY=0f;super.onDetachedFromWindow()}
}

data class RidePalette(val root:Int,val surface:Int,val ink:Int,val muted:Int,val border:Int,val pressed:Int,val accent:Int,
    val raised:Int,val accentSurface:Int,val success:Int,val successSurface:Int) {
    companion object {
        private val day=RidePalette(c("#F0F2F4"),c("#FFFFFF"),c("#172127"),c("#526169"),c("#DCE2E5"),c("#DEE8EC"),c("#126889"),
            c("#E6EBEE"),c("#E5F1F6"),c("#17694F"),c("#DDEFE7"))
        private val night=RidePalette(c("#090D10"),c("#192126"),c("#F4F7F8"),c("#B1BEC5"),c("#2C383F"),c("#30414B"),c("#9BD9F0"),
            c("#253138"),c("#1A323E"),c("#A0E2C1"),c("#19392D"))
        fun forDay(day:Boolean)=if(day) this.day else night
        private fun c(value:String)=Color.parseColor(value)
    }
}

class RideUi(val a:MainActivity) {
    private val panels=mutableListOf<Dialog>()
    fun releasePanel(d:Dialog){panels.remove(d)}
    fun closePanels(){panels.toList().forEach{it.dismiss()};panels.clear()}
    private var paletteDay:Boolean?=null
    private var palette=RidePalette.forDay(true)
    val p get():RidePalette {val day=a.isDayTheme();if(paletteDay!=day){paletteDay=day;palette=RidePalette.forDay(day)};return palette}
    fun dp(value:Int)=(value*a.resources.displayMetrics.density+0.5f).toInt()
    fun shape(fill:Int,border:Int?=null,radius:Int=20)=GradientDrawable().apply {
        setColor(fill);cornerRadius=dp(radius).toFloat();if(border!=null)setStroke(dp(1),border)
    }
    fun styleButton(b:Button,primary:Boolean=false) {
        val colors=p
        val car=b.id==R.id.diplay
        val dock=b.id in intArrayOf(R.id.trips,R.id.tools,R.id.touchLock,R.id.resetLayout,R.id.themeSwitch,R.id.settings)
        val fill=when{car->colors.successSurface;dock->Color.TRANSPARENT;primary->colors.accentSurface;else->colors.surface}
        val down=colors.pressed
        b.backgroundTintList=null
        b.background=StateListDrawable().apply {
            addState(intArrayOf(-android.R.attr.state_enabled),shape(fill))
            addState(intArrayOf(android.R.attr.state_pressed),shape(down))
            addState(intArrayOf(android.R.attr.state_focused),shape(down,colors.accent))
            addState(intArrayOf(),shape(fill))
        }
        b.setTextColor(ColorStateList(arrayOf(intArrayOf(-android.R.attr.state_enabled),intArrayOf()),intArrayOf(colors.muted,colors.ink)))
        b.isAllCaps=false;b.stateListAnimator=null
        if(b is TopSpeedView)b.setPalette(colors)
    }
    fun label(value:String,size:Float=17f,muted:Boolean=false)=TextView(a).apply {
        text=value;textSize=size;setTextColor(if(muted)p.muted else p.ink);fontFeatureSettings="tnum"
        includeFontPadding=false
        setPadding(0,dp(6),0,dp(6))
    }
    fun section(value:String)=label(value,13f,true).apply{
        typeface=android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL)
        setPadding(0,dp(22),0,dp(8));isAccessibilityHeading=true
    }
    fun button(value:String,primary:Boolean=false,action:()->Unit)=RideButton(a).apply {
        text=value;textSize=17f;minHeight=dp(52);includeFontPadding=false;setPadding(dp(16),dp(10),dp(16),dp(10))
        styleButton(this,primary);setOnClickListener{action()}
    }
    fun column()=LinearLayout(a).apply{orientation=LinearLayout.VERTICAL}
    fun panel(title:String):Pair<Dialog,LinearLayout> {
        val d=object:Dialog(a) {
            override fun onWindowFocusChanged(hasFocus:Boolean) {
                super.onWindowFocusChanged(hasFocus)
                if(hasFocus)window?.decorView?.post {window?.decorView?.systemUiVisibility=panelFlags}
            }
        };d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val root=column().apply{setPadding(dp(20),dp(12),dp(20),dp(12));setBackgroundColor(p.root)}
        val head=LinearLayout(a).apply{gravity=Gravity.CENTER_VERTICAL}
        head.addView(label(title,24f).apply{
            maxLines=1;ellipsize=android.text.TextUtils.TruncateAt.END;gravity=Gravity.CENTER_VERTICAL
            setAutoSizeTextTypeUniformWithConfiguration(18,24,1,android.util.TypedValue.COMPLEX_UNIT_SP)
        },LinearLayout.LayoutParams(0,dp(52),1f))
        head.addView(button("Back"){d.dismiss()},LinearLayout.LayoutParams(dp(104),dp(48)))
        root.addView(head)
        val body=column()
        root.addView(ScrollView(a).apply{isFillViewport=true;addView(body)},LinearLayout.LayoutParams(-1,0,1f))
        d.setContentView(root);d.show();panels.add(d);d.setOnDismissListener{releasePanel(d)}
        d.window?.apply {setLayout(-1,-1);setBackgroundDrawableResource(android.R.color.transparent)
            addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN)
            decorView.systemUiVisibility=panelFlags}
        return d to body
    }
    private val panelFlags=View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE
    fun dialogBuilder():AlertDialog.Builder=object:AlertDialog.Builder(ContextThemeWrapper(a,if(a.isDayTheme())R.style.RideAlertLight else R.style.RideAlertDark)) {
        override fun create():AlertDialog=super.create().also { d->
            d.window?.apply {
                addFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN or WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
                decorView.systemUiVisibility=panelFlags
            }
            d.setOnShowListener {d.window?.apply {
                decorView.systemUiVisibility=panelFlags
                clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
            }}
            d.setOnDismissListener {a.window.decorView.systemUiVisibility=panelFlags}
        }
    }
}
