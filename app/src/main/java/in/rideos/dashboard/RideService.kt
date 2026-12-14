package `in`.rideos.dashboard

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.location.*
import android.os.*
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

class RideService: Service(), LocationListener {
    companion object {
        var live: RideService? = null; private set
        const val START = "in.rideos.START"
        const val STOP = "in.rideos.STOP"
        const val PAUSE = "in.rideos.PAUSE"
        const val RESUME = "in.rideos.RESUME"
        const val CANCEL = "in.rideos.CANCEL"
        const val SHOW = "in.rideos.SHOW"
        const val HIDE = "in.rideos.HIDE"
    }
    private lateinit var gps: LocationManager
    private val handler=Handler(Looper.getMainLooper())
    private val prefs by lazy { getSharedPreferences("rideos",0) }
    private var homeButton:FloatingHomeButton?=null
    fun refreshSwitcher(){homeButton?.refresh()}
    fun suspendSwitcher(value:Boolean){homeButton?.suspended=value}
    var location: Location?=null; private set
    var satellites=0; private set
    var usedSatellites=0; private set
    var batteryPercent: Int?=null; private set
    var batteryTemp: Float?=null; private set
    var plugged=false; private set
    var recording=false; private set
    var distance=0.0; private set
    var maxSpeed=0f; private set
    var movingMs=0L; private set
    var error: String?=null; private set
    private val rideClock=RideClock()
    val paused get()=recording && rideClock.paused
    private var startedWall=0L
    private var previous: Location?=null
    private var tripFile: File?=null
    val activeTrackName get()=if(recording)tripFile?.name else null
    private var visible=false
    private var tracking=false
    private var firstBattery=true
    private var standbyPending=false
    private var standbyInFlight=false
    private var manualStandby=false
    fun armManualStandby(){manualStandby=true;standbyPending=false;standbyInFlight=false;handler.removeCallbacks(standby)}
    fun cancelManualStandby(){manualStandby=false}
    private var lastTrackWrite=0L
    private var lastPersist=0L
    val durationMs get()=if(recording) rideClock.elapsed(SystemClock.elapsedRealtime()) else 0L
    val currentSpeed: Float? get() {
        val l=location ?: return null
        if (SystemClock.elapsedRealtimeNanos()-l.elapsedRealtimeNanos > 10_000_000_000L || !l.hasSpeed() || l.accuracy>30) return null
        return TripMath.speedKmh(l.speed,if(l.hasSpeedAccuracy()) l.speedAccuracyMetersPerSecond else 0f)
    }
    private val satelliteListener=object: GnssStatus.Callback() {
        override fun onSatelliteStatusChanged(status: GnssStatus) {
            satellites=status.satelliteCount
            usedSatellites=(0 until status.satelliteCount).count { status.usedInFix(it) }
        }
    }
    private val standby=object: Runnable {
        override fun run() {
            if(plugged || !prefs.getBoolean("automation",false) || HomeSwitcher.active(this@RideService)!=null) {standbyPending=false;standbyInFlight=false;updateTracking();return}
            if(standbyInFlight)return
            // A loose cable must not blank navigation. Unknown speed always defers automatic standby.
            if(!canSleepNow()) {handler.postDelayed(this,1000);return}
            standbyInFlight=true
            startActivity(Intent(this@RideService,MainActivity::class.java).putExtra("standby",true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
    }
    fun canSleepNow():Boolean=PowerPolicy.canSleep(plugged,prefs.getBoolean("automation",false),HomeSwitcher.active(this)!=null,currentSpeed,
        location?.let{(SystemClock.elapsedRealtimeNanos()-it.elapsedRealtimeNanos)/1_000_000}?:Long.MAX_VALUE)
    fun completeStandby():Boolean {
        standbyInFlight=false
        if(!standbyPending || !canSleepNow()){if(standbyPending){handler.removeCallbacks(standby);handler.post(standby)};return false}
        visible=false
        if(prefs.getBoolean("autoTrip",false))finishTrip()
        standbyPending=false;handler.removeCallbacks(standby);updateTracking();return true
    }
    fun retryStandby(){standbyInFlight=false;if(standbyPending){handler.removeCallbacks(standby);handler.postDelayed(standby,1000)}}
    private val powerReceiver=object: BroadcastReceiver() {
        override fun onReceive(context: Context,intent: Intent) {
            if(intent.action != Intent.ACTION_BATTERY_CHANGED) return
            val wasPlugged=plugged
            val scale=intent.getIntExtra(BatteryManager.EXTRA_SCALE,100)
            val level=intent.getIntExtra(BatteryManager.EXTRA_LEVEL,-1)
            batteryPercent=if(level>=0 && scale>0) level*100/scale else null
            batteryTemp=if(intent.hasExtra(BatteryManager.EXTRA_TEMPERATURE)) intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE,0)/10f else null
            plugged=intent.getIntExtra(BatteryManager.EXTRA_PLUGGED,0)!=0
            val automatic=prefs.getBoolean("automation",false)
            val manual=manualStandby
            if(!firstBattery && plugged!=wasPlugged && (automatic || manual) && HomeSwitcher.active(this@RideService)==null) {
                handler.removeCallbacks(standby)
                if(plugged) {
                    standbyPending=false;standbyInFlight=false;manualStandby=false;updateTracking()
                    if(PowerPolicy.canWakeOnPower(automatic,manual,false,currentSpeed))startActivity(Intent(this@RideService,MainActivity::class.java).putExtra("wake",true)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
                    if(automatic && prefs.getBoolean("autoTrip",false)) beginTrip()
                } else if(!manual) {
                    standbyPending=true;standbyInFlight=false;updateTracking()
                    handler.post(standby)
                }
            }
            firstBattery=false
        }
    }
    override fun onCreate() {
        super.onCreate();live=this
        gps=getSystemService(LocationManager::class.java)
        val nm=getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel("ride","Ride instruments",NotificationManager.IMPORTANCE_LOW))
        val pending=PendingIntent.getActivity(this,0,Intent(this,MainActivity::class.java),PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        startForeground(1,Notification.Builder(this,"ride").setSmallIcon(R.drawable.ic_ride)
            .setContentTitle("RideOS ready").setContentText("Ride instruments and charging monitor")
            .setContentIntent(pending).setOngoing(true).build())
        recoverInterruptedTrip()
        registerReceiver(powerReceiver,IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        homeButton=FloatingHomeButton(this).also{it.refresh()}
    }
    override fun onStartCommand(intent: Intent?,flags: Int,startId: Int): Int {
        when(intent?.action){START->beginTrip();STOP->finishTrip();PAUSE->pauseTrip();RESUME->resumeTrip();CANCEL->cancelTrip(intent.getStringExtra("track"));SHOW->visible=true;HIDE->visible=false}
        updateTracking()
        refreshSwitcher()
        return START_STICKY
    }
    private fun updateTracking() {
        val permitted=checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED
        val need=(visible || recording && !paused || standbyPending) && permitted
        if(need && !tracking) try {
            gps.requestLocationUpdates(LocationManager.GPS_PROVIDER,1000,0f,this)
            gps.registerGnssStatusCallback(satelliteListener,handler);tracking=true
        } catch(e:Exception){error="GPS unavailable: ${e.javaClass.simpleName}"}
        if(!need && tracking){gps.removeUpdates(this);gps.unregisterGnssStatusCallback(satelliteListener);tracking=false;location=null}
    }
    private fun beginTrip() {
        if(recording) return
        if(File(filesDir,"active-trip.json").exists() || File(filesDir,"active-trip.json.bak").exists()){
            recoverInterruptedTrip()
            if(File(filesDir,"active-trip.json").exists() || File(filesDir,"active-trip.json.bak").exists()){error="Previous ride cleanup needs retry; files retained";return}
        }
        if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){error="Allow location before recording";return}
        val dir=File(filesDir,"trips").apply{mkdirs()}
        val now=System.currentTimeMillis()
        val file=File(dir,"ride-$now.gpx")
        try {
            file.writeText("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n<gpx version=\"1.1\" creator=\"RideOS\" xmlns=\"http://www.topografix.com/GPX/1/1\"><trk><name>RideOS ride</name><trkseg>\n")
            tripFile=file;startedWall=now;rideClock.start(SystemClock.elapsedRealtime())
            distance=0.0;maxSpeed=0f;movingMs=0;previous=null;lastTrackWrite=0
            recording=true;error=null;persist();updateTracking()
        } catch(_:Exception){error="Cannot create trip file; check storage"}
    }
    private fun persist() {
        val file=tripFile ?: return
        val obj=JSONObject().put("file",file.name).put("start",startedWall).put("durationMs",durationMs)
            .put("distanceMeters",distance).put("maxKmh",maxSpeed).put("movingMs",movingMs).put("recording",recording).put("paused",paused).put("statsVersion",2)
        writeCheckpoint(obj)
    }
    private fun writeCheckpoint(obj:JSONObject){
        val atomic=android.util.AtomicFile(File(filesDir,"active-trip.json"))
        val out=atomic.startWrite()
        try{out.write(obj.toString().toByteArray(Charsets.UTF_8));atomic.finishWrite(out)}catch(e:Exception){atomic.failWrite(out);throw e}
    }
    private fun recoverInterruptedTrip() {
        val meta=File(filesDir,"active-trip.json")
        if(!meta.exists() && !File(filesDir,"active-trip.json.bak").exists()) return
        try {
            val obj=JSONObject(android.util.AtomicFile(meta).openRead().bufferedReader().use{it.readText()})
            val file=File(File(filesDir,"trips"),obj.getString("file"))
            if(obj.optBoolean("discarded",false)){ActiveRideStore.discard(File(filesDir,"trips"),file,meta);return}
            if(file.exists()){
                // Last line is tiny; do not read a multi-day ride into memory.
                val closed=java.io.RandomAccessFile(file,"r").use { r ->
                    val n=minOf(r.length(),128).toInt();val bytes=ByteArray(n);r.seek(r.length()-n);r.readFully(bytes)
                    String(bytes,Charsets.UTF_8).contains("</gpx>")
                }
                if(!closed) file.appendText("</trkseg></trk></gpx>\n")
                obj.put("recording",false).put("interrupted",true)
                File(file.parentFile,file.nameWithoutExtension+".json").writeText(obj.toString())
            }
            meta.delete()
        }catch(_:Exception){error="Previous trip needs recovery; files retained"}
    }
    private fun finishTrip() {
        if(!recording) return
        try {
            persist()
            tripFile?.appendText("</trkseg></trk></gpx>\n")
            val meta=File(filesDir,"active-trip.json")
            val obj=JSONObject(meta.readText()).put("recording",false).put("paused",false).put("interrupted",false)
            tripFile?.let {File(it.parentFile,it.nameWithoutExtension+".json").writeText(obj.toString())}
            meta.delete();recording=false;previous=null;updateTracking()
        }catch(_:Exception){error="Trip save failed; files retained"}
    }
    private fun pauseTrip() {
        if(!recording || paused)return
        rideClock.pause(SystemClock.elapsedRealtime());previous=null
        try{persist()}catch(_:Exception){error="Paused; checkpoint save failed"}
        updateTracking()
    }
    private fun cancelTrip(expectedTrack:String?){
        val file=tripFile
        if(!recording || file==null || expectedTrack!=file.name){error="Ride changed; cancellation was not applied";return}
        try{
            persist()
            val meta=File(filesDir,"active-trip.json")
            val obj=JSONObject(meta.readText()).put("discarded",true).put("recording",false)
            // Commit intent first: interrupted cleanup must never resurrect a cancelled ride.
            writeCheckpoint(obj)
            recording=false;tripFile=null;previous=null;distance=0.0;maxSpeed=0f;movingMs=0
            updateTracking()
            ActiveRideStore.discard(File(filesDir,"trips"),file,meta)
            error=null
        }catch(_:Exception){error=if(recording)"Could not cancel ride; recording retained" else "Ride cancelled; storage cleanup will retry on restart"}
    }
    private fun resumeTrip() {
        if(!paused)return
        try {
            // Separate GPX segments so the pause gap never becomes a straight connecting track.
            tripFile?.appendText("</trkseg><trkseg>\n")
            rideClock.resume(SystemClock.elapsedRealtime());previous=null;lastTrackWrite=0
            persist();error=null;updateTracking()
        }catch(_:Exception){error="Could not resume recording; files retained"}
    }
    override fun onLocationChanged(l: Location) {
        val age=(SystemClock.elapsedRealtimeNanos()-l.elapsedRealtimeNanos)/1_000_000
        if(age !in 0..10000 || !l.hasAccuracy() || l.accuracy !in 0f..30f) return
        location=l
        if(standbyPending && !standbyInFlight){handler.removeCallbacks(standby);handler.post(standby)}
        if(!recording || paused) return
        val speed=currentSpeed
        if(speed!=null) maxSpeed=maxOf(maxSpeed,speed)
        val prev=previous
        var segmentBreak=false
        if(prev!=null){
            val seconds=(l.elapsedRealtimeNanos-prev.elapsedRealtimeNanos)/1e9
            val meters=prev.distanceTo(l)
            if(TripMath.accept(l.accuracy,age,seconds,meters)){
                val priorSpeed=if(prev.hasSpeed()) TripMath.speedKmh(prev.speed,if(prev.hasSpeedAccuracy())prev.speedAccuracyMetersPerSecond else 0f) else null
                val intervalMs=(seconds*1000).toLong()
                val integrated=TripMath.movingMeters(priorSpeed,speed,intervalMs/1000.0)
                if(integrated>0){distance+=integrated;movingMs+=intervalMs}
            }else segmentBreak=true
        }
        previous=l
        val now=SystemClock.elapsedRealtime()
        if(now-lastTrackWrite>=3000 || segmentBreak) try {
            val utc=SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'",Locale.US).apply{timeZone=TimeZone.getTimeZone("UTC")}.format(Date(l.time))
            val elevation=if(l.hasAltitude()) "<ele>${l.altitude}</ele>" else ""
            val prefix=if(segmentBreak) "</trkseg><trkseg>\n" else ""
            tripFile?.appendText("$prefix<trkpt lat=\"${l.latitude}\" lon=\"${l.longitude}\">$elevation<time>$utc</time></trkpt>\n")
            lastTrackWrite=now
            if(now-lastPersist>10000){persist();lastPersist=now}
        }catch(_:Exception){error="Recording write failed; check storage"}
    }
    override fun onProviderEnabled(provider:String) {error=null}
    override fun onProviderDisabled(provider:String) {location=null;error="GPS is switched off"}
    @Deprecated("Platform callback") override fun onStatusChanged(provider:String?,status:Int,extras:Bundle?) {}
    override fun onBind(intent:Intent?) : IBinder?=null
    override fun onDestroy() {
        homeButton?.close();homeButton=null
        if(recording) try{persist()}catch(_:Exception){}
        handler.removeCallbacksAndMessages(null)
        unregisterReceiver(powerReceiver)
        if(tracking){gps.removeUpdates(this);gps.unregisterGnssStatusCallback(satelliteListener)}
        live=null;super.onDestroy()
    }
}
