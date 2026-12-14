package `in`.rideos.dashboard

import android.app.Dialog
import android.os.SystemClock
import android.util.AtomicFile
import android.view.View
import android.widget.*
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.atomic.AtomicBoolean

class WeatherPanel(private val a:MainActivity) {
    companion object {private val fetching=AtomicBoolean(false)}
    private var dialog:Dialog?=null
    private var body:LinearLayout?=null
    private var status=""
    private var lastLoading=false
    private val watch=object:Runnable {
        override fun run(){if(dialog?.isShowing==true){if(lastLoading!=fetching.get())draw();body?.postDelayed(this,500)}}
    }
    private val cache get()=File(a.filesDir,"weather.json")
    fun show(){
        if(dialog?.isShowing==true)return
        status=""
        val (window,content)=a.ui.panel("Weather")
        dialog=window;body=content;draw();content.postDelayed(watch,500)
        window.setOnDismissListener{a.ui.releasePanel(window);content.removeCallbacks(watch);if(dialog===window){dialog=null;body=null}}
    }
    private fun readCache():JSONObject?=try{JSONObject(AtomicFile(cache).openRead().bufferedReader().use{it.readText()})}catch(_:Exception){null}
    private fun draw(){
        val content=body?:return
        if(dialog?.isShowing!=true)return
        val ui=a.ui;content.removeAllViews()
        lastLoading=fetching.get()
        val data=readCache()
        val refresh=ui.button(if(fetching.get())"Updating…" else "Refresh forecast",true){refresh()}.apply{isEnabled=!fetching.get()}
        val row=LinearLayout(a)
        val summary=ui.column()
        if(data!=null){
            val current=data.optJSONObject("current")
            summary.addView(ui.label("${current?.optDouble("temperature_2m")?:Double.NaN}°C",36f))
            summary.addView(ui.label("Wind ${current?.optDouble("wind_speed_10m")?:Double.NaN} km/h",18f))
            val fetched=data.optLong("fetchedAt")
            summary.addView(ui.label("Saved ${SimpleDateFormat("d MMM, HH:mm",Locale.getDefault()).format(Date(fetched))} · ${ForecastText.age(fetched,System.currentTimeMillis())}",14f,true))
        }else summary.addView(ui.label("No saved forecast",25f))
        row.addView(summary,LinearLayout.LayoutParams(0,-2,1f))
        row.addView(refresh,LinearLayout.LayoutParams(ui.dp(196),ui.dp(56)).apply{topMargin=ui.dp(12)})
        content.addView(row)
        if(fetching.get())content.addView(ProgressBar(a,null,android.R.attr.progressBarStyleHorizontal).apply{isIndeterminate=true;contentDescription="Updating forecast"},LinearLayout.LayoutParams(-1,ui.dp(6)))
        if(status.isNotBlank())content.addView(ui.label(status,16f).apply{accessibilityLiveRegion=View.ACCESSIBILITY_LIVE_REGION_POLITE})
        if(data!=null){
            val daily=data.optJSONObject("daily");val dates=daily?.optJSONArray("time");val rain=daily?.optJSONArray("precipitation_probability_max")
            val cards=LinearLayout(a)
            for(i in 0 until (dates?.length()?:0)){
                val date=dates!!.optString(i);val today=SimpleDateFormat("yyyy-MM-dd",Locale.US).format(Date())
                val title=if(date==today)"Today" else try{SimpleDateFormat("EEE, d MMM",Locale.getDefault()).format(SimpleDateFormat("yyyy-MM-dd",Locale.US).parse(date)!!)}catch(_:Exception){date}
                val chance=if(rain==null || rain.isNull(i))"Unavailable" else "${rain.optInt(i)}%"
                val card=ui.column().apply{setPadding(ui.dp(14),ui.dp(8),ui.dp(14),ui.dp(8));background=ui.shape(ui.p.surface,ui.p.border)
                    addView(ui.label(title,17f));addView(ui.label("$chance rain",22f))}
                cards.addView(card,LinearLayout.LayoutParams(0,-2,1f).apply{setMargins(0,ui.dp(12),ui.dp(8),ui.dp(8))})
            }
            content.addView(cards)
            val sunrise=daily?.optJSONArray("sunrise")?.optString(0)?.substringAfter('T')?:"—"
            val sunset=daily?.optJSONArray("sunset")?.optString(0)?.substringAfter('T')?:"—"
            content.addView(ui.label("Sunrise $sunrise  ·  Sunset $sunset",16f,true))
            content.addView(ui.label(String.format(Locale.US,"Forecast location %.3f, %.3f",data.optDouble("rideLatitude"),data.optDouble("rideLongitude")),14f,true))
        }
        content.addView(ui.label("Refresh uses internet and your current GPS location. Saved forecasts may be outdated. Open-Meteo · CC BY 4.0",14f,true))
    }
    private fun refresh(){
        val fix=RideService.live?.location
        if(fix==null || SystemClock.elapsedRealtimeNanos()-fix.elapsedRealtimeNanos>60_000_000_000L){status="Waiting for GPS. Move into open sky, then refresh.";draw();return}
        if(!fetching.compareAndSet(false,true))return
        status="Updating forecast… Your saved forecast stays available.";draw()
        Thread{
            var conn:HttpURLConnection?=null
            val result=try{
                conn=URL("https://api.open-meteo.com/v1/forecast?latitude=${fix.latitude}&longitude=${fix.longitude}&current=temperature_2m,wind_speed_10m&daily=precipitation_probability_max,sunrise,sunset&forecast_days=3&timezone=auto").openConnection() as HttpURLConnection
                conn.connectTimeout=10000;conn.readTimeout=10000
                val json=conn.inputStream.bufferedReader().use{JSONObject(it.readText())}
                require(json.has("current") && json.has("daily"))
                json.put("fetchedAt",System.currentTimeMillis()).put("rideLatitude",fix.latitude).put("rideLongitude",fix.longitude)
                val file=AtomicFile(cache);val out=file.startWrite()
                try{out.write(json.toString().toByteArray(Charsets.UTF_8));file.finishWrite(out)}catch(e:Exception){file.failWrite(out);throw e}
                "Forecast updated just now."
            }catch(_:Exception){"Could not update. Check internet and try again. Your saved forecast is retained."}
            finally{conn?.disconnect();fetching.set(false)}
            a.runOnUiThread{if(!a.isDestroyed && !a.isFinishing){status=result;draw()}}
        }.start()
    }
}
