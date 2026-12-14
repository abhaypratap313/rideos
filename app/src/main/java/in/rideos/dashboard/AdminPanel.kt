package `in`.rideos.dashboard

import android.app.Dialog
import android.content.Intent
import android.provider.Settings
import android.widget.*

class AdminPanel(private val a:MainActivity) {
    private var dialog:Dialog?=null
    private var body:LinearLayout?=null
    fun show(){
        val (d,b)=a.ui.panel("Administration")
        dialog=d;body=b;draw()
    }
    private fun section(name:String){body?.addView(a.ui.label(name,20f))}
    private fun toggle(label:String,key:String,default:Boolean){
        body?.addView(Switch(a).apply{
            text=label;textSize=17f;setTextColor(a.ui.p.ink);minHeight=a.ui.dp(54)
            isChecked=a.prefs.getBoolean(key,default);setPadding(a.ui.dp(12),0,a.ui.dp(12),0)
            setOnCheckedChangeListener{_,checked->a.prefs.edit().putBoolean(key,checked).apply();a.refreshAppearance()}
        },LinearLayout.LayoutParams(-1,-2))
    }
    private fun action(label:String,run:()->Unit){
        body?.addView(a.ui.button(label,action=run).apply{gravity=android.view.Gravity.START or android.view.Gravity.CENTER_VERTICAL},
            LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=a.ui.dp(8)})
    }
    private fun choose(title:String,labels:Array<String>,selected:Int,save:(Int)->Unit){
        a.ui.dialogBuilder().setTitle(title).setSingleChoiceItems(labels,selected){d,index->
            save(index);a.refreshAppearance();d.dismiss();draw()
        }.setNegativeButton("Cancel",null).show()
    }
    private fun draw(){
        val b=body?:return;b.removeAllViews()
        val p=a.prefs
        section("Display")
        val themes=arrayOf("Automatic · 06:00–18:00","Day","Night")
        val themeKeys=arrayOf("auto","day","night")
        val selectedTheme=themeKeys.indexOf(p.getString("theme","auto")).coerceAtLeast(0)
        action("Theme  ·  ${themes[selectedTheme]}"){
            choose("Theme",themes,selectedTheme){n->
                p.edit().putString("theme",themeKeys[n]).apply();a.refreshAppearance()
                dialog?.dismiss();show()
            }
        }
        val brightness=intArrayOf(-1,25,50,75,100)
        val brightnessNames=arrayOf("Follow Android","25%","50%","75%","100%")
        val chosen=brightness.indexOf(p.getInt("brightness",-1)).coerceAtLeast(0)
        action("Brightness  ·  ${brightnessNames[chosen]}"){choose("Brightness",brightnessNames,chosen){p.edit().putInt("brightness",brightness[it]).apply()}}
        toggle("Keep dashboard awake","keepAwake",true)
        section("Charging and trips")
        toggle("Charging automation","automation",false)
        toggle("Record when power connects","autoTrip",false)
        toggle("Wake animation","wakeAnimation",true)
        action("How ignition wake and standby work"){a.message("Ignition wake and standby","Power disconnected + a GPS speed at or below 1 km/h from the last 3 seconds: fade to a black screen immediately, without locking. Movement or missing GPS keeps navigation visible. Reconnecting restores brightness and plays the two-second introduction. Hold the black screen to return manually. Black standby keeps the display powered at minimum brightness, so it uses more battery than screen-off sleep. A fully powered-off phone cannot be woken by this app.")}
        section("Navigation")
        val apps=listOf("com.google.android.apps.maps" to "Google Maps","net.osmand.plus" to "OsmAnd","app.organicmaps" to "Organic Maps")
            .filter{a.packageManager.getLaunchIntentForPackage(it.first)!=null}
        val selected=apps.indexOfFirst{it.first==p.getString("nav","com.google.android.apps.maps")}
        action("Navigate with  ·  ${apps.getOrNull(selected)?.second?:"Choose app"}"){
            if(apps.isEmpty())a.message("No navigation app","Install OsmAnd using the setup tools.")
            else choose("Navigate with",apps.map{it.second}.toTypedArray(),selected){p.edit().putString("nav",apps[it].first).apply()}
        }
        section("Connections and recovery")
        action("Wi-Fi / hotspot"){a.openIntent(Intent(Settings.ACTION_WIFI_SETTINGS))}
        action("Bluetooth / headset"){a.openIntent(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))}
        action("GPS / location"){a.openIntent(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))}
        action("Battery optimisation"){a.openIntent(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))}
        action("Android Home / recovery"){a.openIntent(Intent(Settings.ACTION_HOME_SETTINGS))}
        action("System settings"){a.openIntent(Intent(Settings.ACTION_SETTINGS))}
        action("About RideOS"){a.message("RideOS · Expedition","Native Android dashboard. No ads or analytics. OsmAnd provides offline navigation; CarPlay uses your iPhone. GPS measurements are approximate.\n\nThe admin PIN protects RideOS settings only. System controls and emergency access remain available. Touch lock covers RideOS only. Automatic themes follow local time. Weather refresh shares GPS coordinates with Open-Meteo.")}
        b.addView(a.ui.label("CarPlay audio stays on the iPhone or its connected headset.",14f,true))
    }
}
