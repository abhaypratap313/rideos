package `in`.rideos.dashboard

import android.app.KeyguardManager
import android.content.*
import android.graphics.*
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.*

/** One small overlay, hosted by the existing foreground service; no accessibility service. */
class FloatingHomeButton(private val service:RideService){
    private val wm=service.getSystemService(WindowManager::class.java)
    private val handler=Handler(Looper.getMainLooper())
    private val p=HomeSwitcher.prefs(service)
    private val density=service.resources.displayMetrics.density
    private fun dp(v:Int)=(v*density+.5f).toInt()
    private var bubble:Bubble?=null
    private var registered=false
    var suspended=false
        set(value){field=value;refresh()}
    private val params=WindowManager.LayoutParams(dp(48),dp(48),WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT).apply{
        gravity=Gravity.TOP or Gravity.LEFT;setTitle("RideOS home switcher")
    }
    private val receiver=object:BroadcastReceiver(){override fun onReceive(c:Context,i:Intent){
        if(i.action==Intent.ACTION_SCREEN_OFF)remove()else{refresh();place()}
    }}
    init{
        service.registerReceiver(receiver,IntentFilter().apply{addAction(Intent.ACTION_SCREEN_OFF);addAction(Intent.ACTION_SCREEN_ON);addAction(Intent.ACTION_USER_PRESENT);addAction(Intent.ACTION_CONFIGURATION_CHANGED)})
        registered=true
    }
    fun refresh(){
        val locked=service.getSystemService(KeyguardManager::class.java).isKeyguardLocked
        if(suspended||!p.getBoolean("enabled",false)||!Settings.canDrawOverlays(service)||locked){remove();return}
        if(bubble==null){
            val view=Bubble();bubble=view;place()
            try{wm.addView(view,params)}catch(_:RuntimeException){bubble=null;return}
        }
        bubble?.apply{contentDescription="Tap for black standby without locking. Hold to switch between RideOS and phone mode. Drag to move.";invalidate()}
    }
    private fun bounds():Point=Point().also{wm.defaultDisplay.getRealSize(it)}
    private fun place(){
        val size=bounds()
        val pos=FloatingPlacement.position(size.x,size.y,dp(48),dp(6),dp(28),dp(28),p.getFloat("x",if(p.getBoolean("right",true))1f else 0f),p.getFloat("y",.48f))
        params.x=pos.first;params.y=pos.second;update()
    }
    private fun update(){bubble?.takeIf{it.isAttachedToWindow}?.let{try{wm.updateViewLayout(it,params)}catch(_:RuntimeException){remove()}}}
    private fun remove(){bubble?.let{it.cancelGesture();try{wm.removeView(it)}catch(_:RuntimeException){}};bubble=null}
    fun close(){remove();handler.removeCallbacksAndMessages(null);if(registered){service.unregisterReceiver(receiver);registered=false}}
    private inner class Bubble:View(service){
        private val paint=Paint(Paint.ANTI_ALIAS_FLAG)
        private var downX=0f;private var downY=0f;private var startX=0;private var startY=0
        private var dragging=false;private var held=false
        private val hold=Runnable{held=true;isPressed=false;performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);performLongClick()}
        init{
            isClickable=true;isLongClickable=true;isFocusable=true
            setOnClickListener{HomeSwitcher.blackStandby(service)}
            setOnLongClickListener{HomeSwitcher.toggle(service);true}
        }
        fun cancelGesture(){handler.removeCallbacks(hold);isPressed=false;dragging=false;held=false}
        override fun onDraw(c:Canvas){
            val cx=width/2f;val cy=height/2f
            paint.style=Paint.Style.FILL;paint.color=if(isPressed)Color.argb(230,75,85,94)else Color.argb(170,48,57,66)
            c.drawCircle(cx,cy,18*density,paint)
            paint.color=Color.argb(if(isPressed)245 else 190,220,229,237)
            c.drawCircle(cx,cy,13*density,paint)
            paint.color=Color.argb(if(isPressed)255 else 210,245,249,252)
            c.drawCircle(cx,cy,9.5f*density,paint)
        }
        override fun setPressed(value:Boolean){super.setPressed(value);invalidate()}
        override fun onTouchEvent(e:MotionEvent):Boolean{
            when(e.actionMasked){
                MotionEvent.ACTION_DOWN->{downX=e.rawX;downY=e.rawY;startX=params.x;startY=params.y;dragging=false;held=false;isPressed=true;handler.postDelayed(hold,ViewConfiguration.getLongPressTimeout().toLong());return true}
                MotionEvent.ACTION_MOVE->{
                    val dx=e.rawX-downX;val dy=e.rawY-downY
                    if(!held && !dragging && kotlin.math.hypot(dx,dy)>ViewConfiguration.get(service).scaledTouchSlop){dragging=true;handler.removeCallbacks(hold);isPressed=false}
                    if(dragging){val b=bounds();params.x=(startX+dx).toInt().coerceIn(0,(b.x-width).coerceAtLeast(0));params.y=(startY+dy).toInt().coerceIn(dp(28).coerceAtMost((b.y-height).coerceAtLeast(0)),(b.y-height-dp(28)).coerceAtLeast(dp(28)));update()}
                    return true
                }
                MotionEvent.ACTION_UP->{
                    handler.removeCallbacks(hold);isPressed=false
                    if(dragging){val b=bounds();val range=(b.y-height-dp(56)).coerceAtLeast(1);val span=(b.x-width-dp(12)).coerceAtLeast(1);p.edit().putFloat("x",((params.x-dp(6)).toFloat()/span).coerceIn(0f,1f)).putFloat("y",((params.y-dp(28)).toFloat()/range).coerceIn(0f,1f)).apply();place()}
                    else if(!held)performClick()
                    dragging=false;return true
                }
                MotionEvent.ACTION_CANCEL->{cancelGesture();place();return true}
            }
            return super.onTouchEvent(e)
        }
        override fun performClick():Boolean=super.performClick()
    }
}
