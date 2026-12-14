package `in`.rideos.dashboard

import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.os.SystemClock
import android.view.MotionEvent
import android.view.accessibility.AccessibilityNodeInfo

/** A deliberate touch hold, with a normal semantic click for keyboard/accessibility. */
class HoldUnlockButton(context:Context,private val unlock:()->Unit):RideButton(context) {
    private var started=0L
    private var active=false
    private var progress=0f
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{color=0xFFFFB15A.toInt()}
    private val tick=object:Runnable {
        override fun run(){
            if(!active)return
            progress=((SystemClock.uptimeMillis()-started)/2000f).coerceIn(0f,1f)
            invalidate()
            if(progress>=1f){cancelHold();performClick()}else postDelayed(this,16)
        }
    }
    init {text="Hold to unlock";contentDescription="Hold two seconds to unlock. Accessibility users: activate to unlock.";isFocusable=true;isClickable=true}
    override fun onTouchEvent(event:MotionEvent):Boolean {
        when(event.actionMasked){
            MotionEvent.ACTION_DOWN->{active=true;started=SystemClock.uptimeMillis();isPressed=true;post(tick);return true}
            MotionEvent.ACTION_MOVE->{if(event.x !in 0f..width.toFloat() || event.y !in 0f..height.toFloat())cancelHold();return true}
            MotionEvent.ACTION_POINTER_DOWN,MotionEvent.ACTION_CANCEL,MotionEvent.ACTION_UP->{cancelHold();return true}
        }
        return true
    }
    private fun cancelHold(){active=false;removeCallbacks(tick);progress=0f;isPressed=false;invalidate()}
    override fun performClick():Boolean {super.performClick();unlock();return true}
    override fun onDraw(canvas:Canvas){super.onDraw(canvas);if(progress>0f){val bar=6*resources.displayMetrics.density;canvas.drawRect(0f,height-bar,width*progress,height.toFloat(),paint)}}
    override fun onInitializeAccessibilityNodeInfo(info:AccessibilityNodeInfo){super.onInitializeAccessibilityNodeInfo(info);info.addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK)}
    override fun onWindowFocusChanged(hasWindowFocus:Boolean){super.onWindowFocusChanged(hasWindowFocus);if(!hasWindowFocus)cancelHold()}
    override fun onDetachedFromWindow(){cancelHold();super.onDetachedFromWindow()}
}
