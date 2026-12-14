package `in`.rideos.dashboard

import android.Manifest
import android.app.*
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothProfile
import android.content.*
import android.content.pm.PackageManager
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.database.ContentObserver
import android.graphics.Color
import android.net.*
import android.os.*
import android.provider.Settings
import android.text.InputType
import android.view.*
import android.widget.*
import org.json.JSONObject
import java.io.File
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*

class MainActivity: Activity() {
    val prefs by lazy {getSharedPreferences("rideos",0)}
    private val handler=Handler(Looper.getMainLooper())
    private lateinit var board:WidgetBoard
    val appCatalog by lazy {AppCatalog(this)}
    private var standby=false
    private var shield: View?=null
    private var exportFile: File?=null
    private var currentTheme=""
    private var rootTransition:android.animation.ValueAnimator?=null
    private val administration by lazy {AdminGate(this)}
    val ui by lazy {RideUi(this)}
    private val weatherPanel by lazy {WeatherPanel(this)}
    private val speedPanel by lazy {SpeedometerPanel(this)}
    private val wakeMotion by lazy {WakeMotion(this)}
    private var pendingWake=false
    private var lastWake=-10000L
    private var sleepFade:android.animation.ValueAnimator?=null
    private val rotationObserver=object:ContentObserver(handler){override fun onChange(selfChange:Boolean){updateOrientationPolicy()}}
    fun updateOrientationPolicy(){
        val auto=Settings.System.getInt(contentResolver,Settings.System.ACCELEROMETER_ROTATION,0)==1
        val target=if(auto && !speedPanel.isShowing)ActivityInfo.SCREEN_ORIENTATION_FULL_SENSOR else ActivityInfo.SCREEN_ORIENTATION_REVERSE_LANDSCAPE
        if(requestedOrientation!=target)requestedOrientation=target
    }
    fun layoutChrome(instruments:Boolean=speedPanel.isShowing,warning:Boolean=false){
        val portrait=resources.configuration.orientation==Configuration.ORIENTATION_PORTRAIT && !instruments
        fun height(id:Int,dp:Int){val v=findViewById<View>(id);val px=ui.dp(dp);if(v.layoutParams.height!=px)v.layoutParams=v.layoutParams.apply{height=px}}
        height(R.id.headerBar,if(instruments)32 else if(portrait)92 else 48)
        height(R.id.brand,if(instruments || portrait)32 else 48)
        height(R.id.statusStrip,if(instruments || portrait)32 else 48)
        height(R.id.fixedTray,if(portrait)112 else 52)
        height(R.id.editorBar,if(portrait)112 else 52)
        height(R.id.bottomBar,if(portrait)130 else if(instruments && !warning)52 else 70)
        val speed=findViewById<View>(R.id.topSpeed)
        val placement=Gravity.CENTER_HORIZONTAL or if(portrait)Gravity.BOTTOM else Gravity.TOP
        val position=speed.layoutParams as FrameLayout.LayoutParams
        if(position.gravity!=placement)speed.layoutParams=position.apply{gravity=placement}
        findViewById<View>(R.id.footer).visibility=if(instruments && !warning)View.GONE else View.VISIBLE
    }
    private val rideCards by lazy {RideCardPanel(this)}
    private val launchTargets=mutableMapOf<String,Intent>()
    private var weatherReadAt=0L
    private var launchingUntil=0L
    private var launchingLabel=""
    private val ticker=object: Runnable {
        override fun run(){if(standby)return;render();handler.postDelayed(this,1000-System.currentTimeMillis()%1000)}
    }
    override fun onCreate(state:Bundle?) {
        super.onCreate(state);setContentView(R.layout.dashboard);immersive()
        board=WidgetBoard(this)
        pendingWake=state==null && !intent.getBooleanExtra("standby",false) && !intent.getBooleanExtra(HomeSwitcher.BLACK_STANDBY,false)
        val drawer=DrawerScroll(this)
        drawer.viewportChanged={board.setViewport(it);board.restoreScroll()}
        drawer.addView(board,FrameLayout.LayoutParams(-1,-2))
        findViewById<FrameLayout>(R.id.widgetHost).addView(drawer,FrameLayout.LayoutParams(-1,-1))
        board.onAction={openWidget(it)}
        board.onEditorChanged={updateEditor()}
        configureHome()
        contentResolver.registerContentObserver(Settings.System.getUriFor(Settings.System.ACCELEROMETER_ROTATION),false,rotationObserver)
        updateOrientationPolicy();layoutChrome()
        button(R.id.diplay){launchApp("com.shihab.diplay")}
        button(R.id.trips){showTrips()}
        button(R.id.settings){adminGate()}
        button(R.id.resetLayout){board.resetCockpit()}
        button(R.id.tools){QuickControls(this).show()}
        button(R.id.touchLock){touchLock()}
        button(R.id.topSpeed){speedPanel.show()}
        button(R.id.themeSwitch){
            val next=when(prefs.getString("theme","auto")){"auto"->"day";"day"->"night";else->"auto"}
            prefs.edit().putString("theme",next).apply();refreshAppearance()
        }
        findViewById<View>(R.id.brand).setOnClickListener {speedPanel.hide()}
        findViewById<View>(R.id.brand).setOnLongClickListener {editHome();true}
        updateEditor()
        service(RideService.SHOW)
        handleIntent(intent)
        if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED)
            requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),10)
    }
    override fun onNewIntent(intent:Intent){super.onNewIntent(intent);setIntent(intent);handleIntent(intent)}
    private fun handleIntent(i:Intent){
        if(i.getBooleanExtra(HomeSwitcher.FORCE_RIDE,false) || i.hasCategory(Intent.CATEGORY_LAUNCHER)){
            HomeSwitcher.clear(this);i.removeExtra(HomeSwitcher.FORCE_RIDE)
        }
        if(i.action==Intent.ACTION_MAIN && i.hasCategory(Intent.CATEGORY_HOME) && HomeSwitcher.resumeExternal(this))return
        if(i.getBooleanExtra("wake",false)){
            i.removeExtra("wake");pendingWake=true;sleepFade?.cancel();sleepFade=null
            if(standby)lastWake=-10000L
            removeShield();standby=false
        }
        if(i.getBooleanExtra("standby",false)){i.removeExtra("standby");pendingWake=false;enterStandby()}
        if(i.getBooleanExtra(HomeSwitcher.BLACK_STANDBY,false)){i.removeExtra(HomeSwitcher.BLACK_STANDBY);pendingWake=false;enterStandby(manual=true)}
    }
    override fun onResume(){super.onResume();if(HomeSwitcher.resumeExternal(this))return;updateOrientationPolicy();RideService.live?.refreshSwitcher();launchingUntil=0;weatherReadAt=0;if(standby)holdBlackStandby()else board.resumeMotion();appCatalog.refresh{board.catalogChanged()};service(if(standby)RideService.HIDE else RideService.SHOW);handler.removeCallbacks(ticker);if(!standby)handler.post(ticker);immersive()}
    override fun onConfigurationChanged(config:Configuration){wakeMotion.finish();super.onConfigurationChanged(config);board.orientationChanged();layoutChrome();render();immersive()}
    override fun onWindowFocusChanged(hasFocus:Boolean){super.onWindowFocusChanged(hasFocus);if(hasFocus){immersive();if(standby)holdBlackStandby();maybeWake()}}
    override fun onPause(){wakeMotion.finish();if(sleepFade?.isRunning==true){sleepFade?.cancel();sleepFade=null;RideService.live?.retryStandby()};board.saveScroll();board.suspendMotion();findViewById<TopSpeedView>(R.id.topSpeed).stopMotion();handler.removeCallbacks(ticker);service(RideService.HIDE);super.onPause()}
    override fun onDestroy(){RideService.live?.suspendSwitcher(false);contentResolver.unregisterContentObserver(rotationObserver);ui.closePanels();handler.removeCallbacksAndMessages(null);super.onDestroy()}
    override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if(requestCode==31){rideCards.onStoragePermission(grantResults.firstOrNull()==PackageManager.PERMISSION_GRANTED);return}
        service(RideService.SHOW)
        if(requestCode==10 && grantResults.firstOrNull()!=PackageManager.PERMISSION_GRANTED) toast("GPS permission is needed for ride instruments")
    }
    @Deprecated("Android 9") override fun onBackPressed(){
        if(shield!=null){removeShield();return}
        if(speedPanel.hide())return
        if(board.editing){board.cancel();return}
        // Home stays at the dashboard. System navigation remains available for recovery.
    }
    private fun immersive(){window.decorView.systemUiVisibility=View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_LAYOUT_STABLE}
    private fun button(id:Int,action:()->Unit){findViewById<View>(id).setOnClickListener{action()}}
    fun toast(message:String){Toast.makeText(this,message,Toast.LENGTH_LONG).show()}
    fun message(title:String,message:String){ui.dialogBuilder().setTitle(title).setMessage(message).setPositiveButton("Close",null).show()}
    fun openIntent(i:Intent):Boolean=try{startActivity(i);true}catch(_:ActivityNotFoundException){toast("No compatible app installed");false}catch(_:SecurityException){toast("Android blocked this action");false}
    fun launchApp(pkg:String,fallback:Boolean=false){
        val i=if(pkg in listOf("com.google.android.apps.maps","net.osmand.plus","com.shihab.diplay"))launchTargets[pkg]?:packageManager.getLaunchIntentForPackage(pkg)?.also{launchTargets[pkg]=it} else packageManager.getLaunchIntentForPackage(pkg)
        if(i!=null) {
            if(SystemClock.elapsedRealtime()<launchingUntil)return
            launchingLabel="Opening ${when(pkg){"com.shihab.diplay"->"CarPlay";"net.osmand.plus"->"OsmAnd+";"com.google.android.apps.maps"->"Google Maps";else->appCatalog.label("app:$pkg")}}…"
            launchingUntil=SystemClock.elapsedRealtime()+800
            if(!openIntent(Intent(i))){launchTargets.remove(pkg);launchingUntil=0;render()}
        }
        else if(fallback && pkg!="net.osmand.plus") launchApp("net.osmand.plus")
        else message("App not installed",when(pkg){
            "net.osmand.plus"->"Install the verified OsmAnd package using the RideOS setup tools."
            "com.shihab.diplay"->"Install DiPlay using the RideOS setup tools. CarPlay needs your paired iPhone; independent offline navigation remains available in Offline maps."
            else->"This app is unavailable. Install it from Play Store, or remove its tile from the drawer."
        })
    }
    fun service(action:String){startForegroundService(Intent(this,RideService::class.java).setAction(action))}
    private fun text(id:Int,value:String){val view=findViewById<TextView>(id);if(view.text.toString()!=value)view.text=value}
    private fun render(){
        if(standby)return
        val s=RideService.live
        val l=s?.location?.takeIf{SystemClock.elapsedRealtimeNanos()-it.elapsedRealtimeNanos<10_000_000_000L}
        board.update();speedPanel.update();readWidgetWeather()
        findViewById<TopSpeedView>(R.id.topSpeed).update(s?.currentSpeed)
        val cm=getSystemService(ConnectivityManager::class.java)
        val capabilities=cm.getNetworkCapabilities(cm.activeNetwork)
        val net=capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)==true
        val transport=when{capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)==true->"wifi";capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)==true->"mobile";else->"internet"}
        val bt=try{
            val a=BluetoothAdapter.getDefaultAdapter()
            if(Build.VERSION.SDK_INT>=31 && checkSelfPermission(Manifest.permission.BLUETOOTH_CONNECT)!=PackageManager.PERMISSION_GRANTED) "BT —"
            else when {a==null->"BT —";!a.isEnabled->"BT OFF";a.getProfileConnectionState(BluetoothProfile.A2DP)==BluetoothAdapter.STATE_CONNECTED || a.getProfileConnectionState(BluetoothProfile.HEADSET)==BluetoothAdapter.STATE_CONNECTED->"BT AUDIO";else->"BT ON"}
        }catch(_:Exception){"BT —"}
        val day=isDayTheme()
        val gpsEnabled=checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)==PackageManager.PERMISSION_GRANTED &&
            getSystemService(android.location.LocationManager::class.java).isProviderEnabled(android.location.LocationManager.GPS_PROVIDER)
        val gpsState=when{!gpsEnabled->"off";l!=null->"ready";else->"waiting"}
        findViewById<StatusIcon>(R.id.status).update("gps",gpsState,"${when(gpsState){"off"->"GPS off or permission unavailable";"ready"->"GPS fix ready";else->"Waiting for GPS fix"}}. ${s?.usedSatellites?:0} satellites in use.",day)
        findViewById<StatusIcon>(R.id.network).update(transport,if(net)"ready" else "error",if(net)when(transport){"wifi"->"Wi-Fi internet connected";"mobile"->"Mobile internet connected. Symbol does not indicate signal strength.";else->"Internet connected"} else "No validated internet connection",day)
        findViewById<StatusIcon>(R.id.bluetooth).update("bluetooth",when(bt){"BT AUDIO"->"ready";"BT ON"->"on";"BT OFF"->"off";else->"unknown"},
            when(bt){"BT AUDIO"->"OPPO Bluetooth audio connected. iPhone audio is separate.";"BT ON"->"Bluetooth on. No OPPO headset audio connection detected. iPhone audio is separate.";"BT OFF"->"Bluetooth off";else->"Bluetooth status unavailable"},day)
        val level=s?.batteryPercent?:-1
        val plugged=s?.plugged==true
        findViewById<StatusIcon>(R.id.power).update("battery",when{level<0->"unknown";level<=15->"error";plugged->"ready";else->"normal"},
            "${if(level<0)"Battery status unavailable" else "Battery $level percent"}${if(plugged)", external power connected" else ""}",day,level,plugged)
        val temp=s?.batteryTemp
        text(R.id.footer,when{
            temp!=null && temp>=42f->"BATTERY ${temp}°C · Warm: reduce screen brightness and charging load"
            s?.error!=null->s.error!!
            SystemClock.elapsedRealtime()<launchingUntil->launchingLabel
            s?.paused==true->"Ride paused"
            s?.recording==true->"Recording · ${duration(s.durationMs)} · ${String.format(Locale.US,"%.1f",s.distance/1000)} km"
            l==null->"Waiting for GPS · move into open sky"
            else->""
        })
        if(!standby){
            if(prefs.getBoolean("keepAwake",true)) window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            else window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        applyTheme()
        maybeWake()
    }
    private fun maybeWake(){
        if(!pendingWake || !hasWindowFocus() || getSystemService(KeyguardManager::class.java).isKeyguardLocked)return
        pendingWake=false
        if(standby || board.editing || !PowerPolicy.canShowWake(RideService.live?.currentSpeed) || !prefs.getBoolean("wakeAnimation",true) || SystemClock.elapsedRealtime()-lastWake<4000)return
        lastWake=SystemClock.elapsedRealtime();speedPanel.hide();ui.closePanels()
        findViewById<View>(R.id.root).post{if(!isFinishing && !standby && hasWindowFocus())wakeMotion.play(board.wakeTiles())}
    }
    fun previewWake(){
        if(board.editing){toast("Finish editing the layout before previewing wake");return}
        if((RideService.live?.currentSpeed?:0f)>5f){toast("Park before previewing the wake animation");return}
        speedPanel.hide();wakeMotion.finish();ui.closePanels()
        findViewById<View>(R.id.root).post{wakeMotion.play(board.wakeTiles())}
    }
    private fun duration(ms:Long):String=String.format(Locale.US,"%02d:%02d:%02d",ms/3600000,(ms/60000)%60,(ms/1000)%60)
    fun isDayTheme():Boolean {
        val mode=prefs.getString("theme","auto")
        return mode=="day" || mode=="auto" && Calendar.getInstance().get(Calendar.HOUR_OF_DAY) in 6..17
    }
    fun refreshAppearance(){currentTheme="";render()}
    private fun applyTheme(){
        val day=isDayTheme()
        val mode=prefs.getString("theme","auto")
        val label=when(mode){"day"->"Day";"night"->"Night";else->"Auto"}
        findViewById<View>(R.id.themeSwitch).contentDescription="Theme: $label. Tap to switch to ${when(mode){"auto"->"Day";"day"->"Night";else->"Automatic"}}."
        val key="$mode:$day:${prefs.getInt("brightness",-1)}:$standby"
        if(key==currentTheme)return
        currentTheme=key
        val palette=ui.p
        findViewById<ThemeButton>(R.id.themeSwitch).showTheme(mode?:"auto",palette.ink)
        val root=findViewById<View>(R.id.root)
        val prior=(root.background as? android.graphics.drawable.ColorDrawable)?.color
        rootTransition?.cancel()
        if(prior!=null && prior!=palette.root && android.animation.ValueAnimator.areAnimatorsEnabled() && root.isShown){
            rootTransition=android.animation.ValueAnimator.ofArgb(prior,palette.root).apply{duration=220;addUpdateListener{root.setBackgroundColor(it.animatedValue as Int)};start()}
        }else root.setBackgroundColor(palette.root)
        findViewById<TextView>(R.id.footer).setTextColor(palette.muted)
        findViewById<TextView>(R.id.brand).setTextColor(palette.ink)
        findViewById<View>(R.id.fixedTray).background=if(speedPanel.isShowing)null else ui.shape(palette.surface)
        for(id in intArrayOf(R.id.resetLayout,R.id.tools,R.id.diplay,R.id.trips,R.id.settings,R.id.touchLock,R.id.themeSwitch,R.id.topSpeed))ui.styleButton(findViewById(id))
        findViewById<LaunchTile>(R.id.diplay).setTextColor(palette.success)
        board.themeChanged();updateEditor()
        val brightness=prefs.getInt("brightness",-1)
        val attrs=window.attributes
        attrs.screenBrightness=if(standby) 0.01f else if(brightness<0) -1f else brightness.coerceIn(5,100)/100f
        window.attributes=attrs
    }
    private fun removeShield(){
        sleepFade?.cancel();sleepFade=null
        RideService.live?.cancelManualStandby()
        shield?.let{findViewById<FrameLayout>(R.id.root).removeView(it)};shield=null
        findViewById<View>(R.id.dashboard).importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_AUTO
        val wasStandby=standby;standby=false
        if(wasStandby){RideService.live?.suspendSwitcher(false);board.resumeMotion();handler.removeCallbacks(ticker);handler.post(ticker)}
        service(RideService.SHOW);currentTheme="";render()
    }
    private fun holdBlackStandby(){
        board.suspendMotion();findViewById<TopSpeedView>(R.id.topSpeed).stopMotion()
        handler.removeCallbacks(ticker);rootTransition?.cancel()
        RideService.live?.suspendSwitcher(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        window.attributes=window.attributes.apply{screenBrightness=0f}
        currentTheme=""
    }
    private fun touchLock(){
        if(shield!=null)return
        val cover=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;gravity=Gravity.CENTER;setBackgroundColor(ui.p.root);isClickable=true;setPadding(ui.dp(20),ui.dp(16),ui.dp(20),ui.dp(16))}
        cover.addView(ui.label("Touch locked",30f).apply{gravity=Gravity.CENTER})
        cover.addView(ui.label("Hold below for 2 seconds · RideOS only",17f,true).apply{gravity=Gravity.CENTER})
        val unlock=HoldUnlockButton(this){removeShield()}.apply{textSize=20f;ui.styleButton(this);setPadding(ui.dp(16),ui.dp(12),ui.dp(16),ui.dp(12))}
        cover.addView(unlock,LinearLayout.LayoutParams(ui.dp(320),ui.dp(72)).apply{topMargin=ui.dp(16)})
        findViewById<View>(R.id.dashboard).importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        shield=cover
        findViewById<FrameLayout>(R.id.root).addView(cover,FrameLayout.LayoutParams(-1,-1))
    }
    private fun enterStandby(manual:Boolean=false){
        val ride=RideService.live?:return
        if(!manual && !ride.canSleepNow()){ride.retryStandby();return}
        wakeMotion.finish();ui.closePanels();removeShield()
        if(manual)ride.armManualStandby()
        val cover=View(this).apply{setBackgroundColor(Color.BLACK);alpha=0f;isClickable=true;contentDescription="RideOS black standby. Hold to return.";setOnLongClickListener{removeShield();true}}
        shield=cover;findViewById<FrameLayout>(R.id.root).addView(cover,FrameLayout.LayoutParams(-1,-1))
        sleepFade=android.animation.ValueAnimator.ofFloat(0f,1f).apply{
            duration=if(android.animation.ValueAnimator.areAnimatorsEnabled())160 else 0
            addUpdateListener{cover.alpha=it.animatedValue as Float}
            addListener(object:android.animation.AnimatorListenerAdapter(){
                private var cancelled=false
                override fun onAnimationCancel(animation:android.animation.Animator){cancelled=true}
                override fun onAnimationEnd(animation:android.animation.Animator){
                    if(cancelled)return
                    sleepFade=null
                    if(manual || ride.completeStandby()){standby=true;holdBlackStandby();findViewById<View>(R.id.dashboard).importantForAccessibility=View.IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS;service(RideService.HIDE)}else removeShield()
                }
            });start()
        }
    }
    private fun showTrips(){
        val s=RideService.live
        val entries=arrayOf(if(s?.recording==true) "Finish and save current ride" else "Start ride recording","Saved rides / export GPX","Import GPX into OsmAnd","Open OsmAnd route library")
        ui.dialogBuilder().setTitle("My trips").setItems(entries){_,which->when(which){
            0->{if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED)requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),10) else service(if(s?.recording==true)RideService.STOP else RideService.START)}
            1->savedTrips()
            2->startActivityForResult(Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*"),21)
            3->launchApp("net.osmand.plus")
        }}.setNegativeButton("Close",null).show()
    }
    private fun savedTrips(){
        val files=File(filesDir,"trips").listFiles{f->f.extension=="json"}?.sortedByDescending{it.name}?:emptyList()
        if(files.isEmpty()){message("Saved rides","No completed rides yet.");return}
        val names=files.map { f -> try{val j=JSONObject(android.util.AtomicFile(f).openRead().bufferedReader().use{it.readText()});val date=SimpleDateFormat("dd MMM HH:mm",Locale.getDefault()).format(Date(j.getLong("start")))+String.format(Locale.US," · %.1f km",j.getDouble("distanceMeters")/1000);val name=RideName.clean(j.optString("name",""));if(name.isEmpty())date else "$name\n$date"}catch(_:Exception){f.name} }
        ui.dialogBuilder().setTitle("Saved rides").setItems(names.toTypedArray()){_,index->
            try{
                val j=JSONObject(android.util.AtomicFile(files[index]).openRead().bufferedReader().use{it.readText()})
                val detail=String.format(Locale.US,"Distance: %.2f km\nDuration: %s\nMoving average: %.1f km/h\nMaximum: %.0f km/h%s",j.getDouble("distanceMeters")/1000,duration(j.getLong("durationMs")),TripMath.averageKmh(j.getDouble("distanceMeters"),j.getLong("movingMs")),j.getDouble("maxKmh"),if(j.optBoolean("interrupted"))"\nInterrupted: recovered up to last saved checkpoint" else "")
                val statsNote=if(j.optInt("statsVersion",1)<2) "\nEarlier test build: distance/average may include GPS position drift." else "\nDistance estimated from GPS speed; outdoor validation required."
                val(d,body)=ui.panel("Saved ride")
                body.addView(ui.label(names[index],22f));body.addView(ui.label(detail,18f));body.addView(ui.label(statsNote.trim(),13f,true))
                val actions=LinearLayout(this)
                actions.addView(ui.button(if(j.optString("name","").isBlank())"Name ride" else "Rename"){d.dismiss();nameSavedRide(files[index])},LinearLayout.LayoutParams(0,-2,1f).apply{rightMargin=ui.dp(8)})
                actions.addView(ui.button("Ride card",true){d.dismiss();rideCards.show(files[index],j)},LinearLayout.LayoutParams(0,-2,1f).apply{rightMargin=ui.dp(8)})
                actions.addView(ui.button("Export GPX"){
                    d.dismiss()
                    exportFile=File(files[index].parentFile,j.getString("file"))
                    startActivityForResult(Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("application/gpx+xml").putExtra(Intent.EXTRA_TITLE,exportFile!!.name),20)
                },LinearLayout.LayoutParams(0,-2,1f).apply{rightMargin=ui.dp(8)})
                actions.addView(ui.button("Delete ride"){d.dismiss();confirmDeleteRide(files[index],names[index])}.apply{setTextColor(if(isDayTheme())Color.rgb(167,40,40)else Color.rgb(255,153,145))},LinearLayout.LayoutParams(0,-2,1f))
                body.addView(actions)
            }catch(_:Exception){
                ui.dialogBuilder().setTitle(names[index]).setMessage("Ride details could not be read. You can remove this saved ride if it is no longer needed.")
                    .setNeutralButton("Delete ride"){_,_->confirmDeleteRide(files[index],names[index])}.setNegativeButton("Close",null).show()
            }
        }.setNegativeButton("Close",null).show()
    }
    private fun nameSavedRide(file:File){
        val current=try{JSONObject(android.util.AtomicFile(file).openRead().bufferedReader().use{it.readText()}).optString("name","")}catch(_:Exception){message("Ride unavailable","This saved ride could not be opened.");return}
        val input=EditText(this).apply{
            setSingleLine(true);hint="e.g. Sunday hills ride";setText(current);setSelection(text.length)
            inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_SENTENCES
            filters=arrayOf(android.text.InputFilter.LengthFilter(60));contentDescription="Ride name, up to 60 characters"
        }
        ui.dialogBuilder().setTitle("Name this ride").setMessage("Leave blank to use the ride date.").setView(input)
            .setPositiveButton("Save"){_,_->
                val atomic=android.util.AtomicFile(file)
                try{
                    val j=JSONObject(atomic.openRead().bufferedReader().use{it.readText()})
                    val name=RideName.clean(input.text.toString());if(name.isEmpty())j.remove("name")else j.put("name",name)
                    val stream=atomic.startWrite()
                    try{stream.write(j.toString().toByteArray(Charsets.UTF_8));atomic.finishWrite(stream)}catch(e:Exception){atomic.failWrite(stream);throw e}
                    toast(if(name.isEmpty())"Using ride date" else "Ride name saved");savedTrips()
                }catch(_:Exception){message("Name not saved","Could not update this ride. Please try again.")}
            }.setNegativeButton("Cancel",null).show()
    }
    private fun confirmDeleteRide(file:File,label:String){
        ui.dialogBuilder().setTitle("Delete saved ride?")
            .setMessage("$label\n\nThis removes the saved ride and its GPX track from RideOS. Exported copies are kept. This cannot be undone.")
            .setPositiveButton("Delete ride"){_,_->
                try{
                    val checkpoint=File(filesDir,"active-trip.json")
                    val active=if(checkpoint.exists())JSONObject(checkpoint.readText()).getString("file")else null
                    SavedRideStore.delete(File(filesDir,"trips"),file,active)
                    if(exportFile?.nameWithoutExtension==file.nameWithoutExtension)exportFile=null
                    toast("Ride deleted");savedTrips()
                }catch(_:Exception){message("Ride not deleted","Could not completely remove this ride. If it is recording or awaiting recovery, finish or recover it first, then try again.")}
            }.setNegativeButton("Keep ride",null).show()
    }
    @Deprecated("Android 9") override fun onActivityResult(request:Int,result:Int,data:Intent?){
        super.onActivityResult(request,result,data)
        if(result!=RESULT_OK)return
        val uri=data?.data?:return
        if(request==20)try{
            val file=exportFile?:throw IllegalStateException()
            val stream=contentResolver.openOutputStream(uri)?:throw IllegalStateException()
            stream.use{out->file.inputStream().use{it.copyTo(out)}};toast("GPX exported")
        }catch(_:Exception){toast("Export failed; original ride retained")}
        if(request==21)openIntent(Intent(Intent.ACTION_VIEW).setDataAndType(uri,"application/gpx+xml").setPackage("net.osmand.plus").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
    }
    private fun showNearby(){
        val names=arrayOf("Petrol pumps","Motorcycle repair","Hospitals","Restaurants")
        val queries=arrayOf("Gas station","motorcycle repair","hospital","restaurant")
        ui.dialogBuilder().setTitle("Search nearby in OsmAnd").setItems(names){_,i->
            val l=RideService.live?.location
            if(l==null || SystemClock.elapsedRealtimeNanos()-l.elapsedRealtimeNanos>60_000_000_000L){toast("Wait for a current GPS fix before searching nearby");return@setItems}
            val center="${l.latitude},${l.longitude}"
            openIntent(Intent(Intent.ACTION_VIEW,Uri.parse("geo:$center?q=${Uri.encode(queries[i])}")).setPackage("net.osmand.plus"))
        }.setNegativeButton("Close",null).show()
    }
    private fun adminGate(){administration.show()}
    fun openWidget(id:String){if(id.startsWith("app:")){launchApp(id.removePrefix("app:"));return};when(id){"maps"->launchApp("com.google.android.apps.maps",true);"osmand"->launchApp("net.osmand.plus");"speed","stats"->speedPanel.show();"clock"->clockOptions();"record"->rideTileAction();"weather"->weatherPanel.show();"nearby"->showNearby();"trips"->showTrips()}}
    fun clockOptions(){
        ui.dialogBuilder().setTitle("Clock style").setSingleChoiceItems(arrayOf("Dial","Split"),if(prefs.getString("clockStyle","dial")=="split")1 else 0){dialog,index->
            prefs.edit().putString("clockStyle",if(index==0)"dial" else "split").apply();board.update();dialog.dismiss()
        }.setNeutralButton("Colours"){_,_->ClockColorPanel(this).show()}.setNegativeButton("Close",null).show()
    }
    private fun rideTileAction(){
        val s=RideService.live
        if(s?.paused!=true){toggleRecording();return}
        ui.dialogBuilder().setTitle("Paused ride").setItems(arrayOf("Resume ride","Finish & save","Cancel ride")){_,index->when(index){0->toggleRecording();1->finishRecording();else->cancelRecording()}}.setNegativeButton("Close",null).show()
    }
    fun cancelRecording(){
        val track=RideService.live?.activeTrackName?:run{toast("No active ride");return}
        ui.dialogBuilder().setTitle("Discard this ride without saving?").setMessage("Only the current recording will be discarded. Saved rides and exported photos stay unchanged.")
            .setNegativeButton("Keep ride",null).setPositiveButton("Discard ride"){_,_->
                startForegroundService(Intent(this,RideService::class.java).setAction(RideService.CANCEL).putExtra("track",track))
                handler.postDelayed({render()},150)
            }.show()
    }
    private fun configureHome(){
        for((id,icon)in listOf(R.id.resetLayout to "reset",R.id.diplay to "car",R.id.settings to "settings",R.id.trips to "trips",R.id.tools to "tools",R.id.touchLock to "lock")){
            findViewById<LaunchTile>(id).configure(icon,only=true)
        }
        for(pkg in listOf("com.google.android.apps.maps","net.osmand.plus","com.shihab.diplay"))packageManager.getLaunchIntentForPackage(pkg)?.let{launchTargets[pkg]=it}
        for(id in intArrayOf(R.id.tools,R.id.trips,R.id.resetLayout,R.id.touchLock,R.id.settings,R.id.diplay))findViewById<View>(id).setOnLongClickListener{toast(it.contentDescription.toString());true}
    }
    fun editHome(){speedPanel.hide();board.beginEdit()}
    private fun updateEditor(){
        val editing=board.editing
        findViewById<View>(R.id.normalBar).visibility=if(editing)View.GONE else View.VISIBLE
        val bar=findViewById<LinearLayout>(R.id.editorBar);bar.visibility=if(editing)View.VISIBLE else View.GONE
        for(id in intArrayOf(R.id.diplay,R.id.settings))findViewById<View>(id).isEnabled=!editing
        text(R.id.brand,if(editing)"Edit home" else "RideOS")
        if(!editing)return
        bar.removeAllViews()
        fun action(label:String,desc:String=label,primary:Boolean=false,run:()->Unit){bar.addView(ui.button(label,primary,run).apply{textSize=13f;minWidth=0;minimumWidth=0;minHeight=0;minimumHeight=0;setPadding(0,0,0,0);contentDescription=desc},LinearLayout.LayoutParams(0,ui.dp(48),1f).apply{rightMargin=ui.dp(5)})}
        action("Add"){board.add()};action("Undo"){board.undo()}
        action("S","Small widget"){board.resize(WidgetSize.SMALL)};action("M","Medium widget"){board.resize(WidgetSize.MEDIUM)};action("L","Large widget"){board.resize(WidgetSize.LARGE)}
        action("Move"){board.moveSelected()}
        action("Cancel"){board.cancel()};action("Done",primary=true){board.done()}
    }
    fun toggleRecording(){
        if(checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED){requestPermissions(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION),10);return}
        val s=RideService.live;service(when{s?.paused==true->RideService.RESUME;s?.recording==true->RideService.PAUSE;else->RideService.START});handler.postDelayed({render()},120)
    }
    fun finishRecording(){
        if(RideService.live?.recording!=true){toast("No active ride");return}
        ui.dialogBuilder().setTitle("Finish this ride?").setMessage("Save this recording to My rides.").setPositiveButton("Finish & save"){_,_->service(RideService.STOP);handler.postDelayed({render()},120)}.setNegativeButton("Keep ride",null).show()
    }
    private fun readWidgetWeather(){
        val now=SystemClock.elapsedRealtime();if(now-weatherReadAt<60000 && weatherReadAt!=0L)return;weatherReadAt=now
        Thread{
            val data=try{JSONObject(android.util.AtomicFile(File(filesDir,"weather.json")).openRead().bufferedReader().use{it.readText()})}catch(_:Exception){null}
            val temp=data?.optJSONObject("current")?.optDouble("temperature_2m")
            val summary=if(temp!=null&&temp.isFinite())String.format(Locale.US,"%.0f°C · saved forecast",temp)else "No saved forecast"
            val detail=data?.let{ForecastText.age(it.optLong("fetchedAt"),System.currentTimeMillis())}?:"Tap to refresh"
            runOnUiThread{if(!isDestroyed){board.weatherSummary=summary;board.weatherDetail=detail;board.update()}}
        }.start()
    }
}
