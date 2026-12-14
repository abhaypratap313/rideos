package `in`.rideos.dashboard

import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.util.Locale

/** Instruments replace the widget area, keeping the real status strip and fixed tray usable. */
class SpeedometerPanel(private val a:MainActivity){
    private var screen:AdaptiveInstrumentsView?=null
    private var drawer:View?=null
    private var dial:AnalogueSpeedView?=null
    private val fields=mutableMapOf<String,TextView>()
    private val captions=mutableListOf<TextView>()
    private var themedDay:Boolean?=null
    private var compactTray:Boolean?=null
    private var startButton:LaunchTile?=null
    private var pauseButton:LaunchTile?=null
    private val rideButtons=mutableListOf<LaunchTile>()
    val isShowing get()=screen!=null

    fun show(){
        if(isShowing)return
        val host=a.findViewById<FrameLayout>(R.id.widgetHost)
        drawer=host.getChildAt(0).also{it.visibility=View.INVISIBLE}
        dial=AnalogueSpeedView(a)
        val column=a.ui.column().apply{gravity=Gravity.CENTER_VERTICAL}
        val actions=LinearLayout(a).apply{isBaselineAligned=false}
        pauseButton=rideControl("pause","Pause ride"){a.toggleRecording()}
        for(control in listOf(pauseButton!!,rideControl("cancel","Cancel ride"){a.cancelRecording()},rideControl("save","Finish and save ride"){a.finishRecording()})){
            actions.addView(control,LinearLayout.LayoutParams(a.ui.dp(56),a.ui.dp(48)).apply{rightMargin=a.ui.dp(8)})
        }
        column.addView(actions,LinearLayout.LayoutParams(-1,a.ui.dp(48)).apply{bottomMargin=a.ui.dp(8)})
        for((key,label)in listOf("distance" to "Trip distance","duration" to "Ride time","average" to "Average speed")){
            val cell=a.ui.column()
            val caption=a.ui.label(label,12f,true).apply{setPadding(0,0,0,a.ui.dp(3))}
            captions.add(caption);cell.addView(caption)
            val value=a.ui.label("—",24f).apply{setPadding(0,0,0,0);typeface=android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL)}
            fields[key]=value;cell.addView(value)
            column.addView(cell,LinearLayout.LayoutParams(-1,-2).apply{topMargin=if(key=="distance")0 else a.ui.dp(12)})
        }
        // Text can scroll at larger accessibility font sizes while the dial remains fixed.
        val statistics=ScrollView(a).apply{isFillViewport=true;isVerticalScrollBarEnabled=false;addView(column)}
        val stage=AdaptiveInstrumentsView(a,dial!!,statistics)
        screen=stage
        a.updateOrientationPolicy()
        // Behind the transparent dashboard: its real corner controls remain above the dial.
        a.findViewById<FrameLayout>(R.id.root).addView(stage,0,FrameLayout.LayoutParams(-1,-1))
        a.findViewById<View>(R.id.topSpeed).visibility=View.INVISIBLE
        a.findViewById<View>(R.id.brand).contentDescription="RideOS. Tap to return to Home. Hold to edit Home."
        val tray=a.findViewById<LinearLayout>(R.id.fixedTray)
        startButton=rideControl("play","Start ride"){a.toggleRecording()}.also{
            tray.addView(it,tray.indexOfChild(a.findViewById<View>(R.id.themeSwitch)),LinearLayout.LayoutParams(a.ui.dp(64),-1))
        }
        updateChrome(true)
        update()
    }

    fun hide():Boolean{
        val current=screen?:return false
        a.findViewById<FrameLayout>(R.id.root).removeView(current)
        drawer?.visibility=View.VISIBLE;drawer=null;screen=null;dial=null
        startButton?.let{a.findViewById<LinearLayout>(R.id.fixedTray).removeView(it)}
        startButton=null;pauseButton=null;rideButtons.clear()
        fields.clear();captions.clear();themedDay=null
        a.updateOrientationPolicy()
        updateChrome(false)
        a.findViewById<View>(R.id.topSpeed).visibility=View.VISIBLE
        a.findViewById<View>(R.id.brand).contentDescription=null
        return true
    }

    private fun rideControl(icon:String,label:String,action:()->Unit)=LaunchTile(a).apply{
        text=label;configure(icon,only=true);tooltipText=label
        a.ui.styleButton(this)
        setOnClickListener{action()}
        rideButtons.add(this)
    }

    private fun updateChrome(instruments:Boolean){
        val s=RideService.live
        val warning=(s?.batteryTemp?:0f)>=42f || s?.error!=null
        a.layoutChrome(instruments,warning)
        if(compactTray!=instruments){
            compactTray=instruments
            val tray=a.findViewById<LinearLayout>(R.id.fixedTray)
            tray.background=if(instruments)null else a.ui.shape(a.ui.p.surface)
            tray.gravity=Gravity.CENTER_VERTICAL or if(instruments)Gravity.END else Gravity.START
            for(id in intArrayOf(R.id.trips,R.id.tools,R.id.touchLock,R.id.resetLayout,R.id.settings)){
                a.findViewById<View>(id).visibility=if(instruments)View.GONE else View.VISIBLE
            }
            for(id in intArrayOf(R.id.themeSwitch,R.id.diplay)){
                val control=a.findViewById<View>(id)
                control.layoutParams=(control.layoutParams as LinearLayout.LayoutParams).apply{width=if(instruments)a.ui.dp(64)else 0;weight=if(instruments)0f else 1f}
            }
        }
    }

    fun update(){
        if(!isShowing)return
        updateChrome(true)
        val s=RideService.live
        val day=a.isDayTheme()
        if(themedDay!=day){themedDay=day;fields.values.forEach{it.setTextColor(a.ui.p.ink)};captions.forEach{it.setTextColor(a.ui.p.muted)};rideButtons.forEach{a.ui.styleButton(it)}}
        dial?.update(s?.currentSpeed,day)
        val active=s?.recording==true
        startButton?.visibility=if(active)View.GONE else View.VISIBLE
        pauseButton?.let{
            val icon=if(s?.paused==true)"play" else "pause"
            val label=if(s?.paused==true)"Resume ride" else "Pause ride"
            if(it.symbol!=icon){it.text=label;it.configure(icon,only=true);it.tooltipText=label}
        }
        // Outgoing controls cannot act on a subsequent ride during the stats fade.
        rideButtons.filter{it!==startButton}.forEach{it.isEnabled=active}
        screen?.setMode(active,(s?.batteryTemp?:0f)>=42f || s?.error!=null)
        if(!active)return // Preserve the last values only while the stats fade out.
        fun set(key:String,value:String){fields[key]?.let{if(it.text.toString()!=value)it.text=value}}
        set("distance",String.format(Locale.US,"%.1f km",s!!.distance/1000))
        set("duration",String.format(Locale.US,"%02d:%02d:%02d",s.durationMs/3600000,(s.durationMs/60000)%60,(s.durationMs/1000)%60))
        set("average",String.format(Locale.US,"%.0f km/h",TripMath.averageKmh(s.distance,s.movingMs)))
    }
}
