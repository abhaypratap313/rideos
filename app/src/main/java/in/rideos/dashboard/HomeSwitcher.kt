package `in`.rideos.dashboard

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.widget.Toast

object HomeSwitcher {
    const val FORCE_RIDE="in.rideos.forceRide"
    const val BLACK_STANDBY="in.rideos.blackStandby"
    data class Home(val component:ComponentName,val label:String)
    fun prefs(c:Context)=c.getSharedPreferences("home_switcher",0)
    fun homes(c:Context):List<Home> = c.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME),0)
        .filter{it.activityInfo.exported && it.activityInfo.enabled && it.activityInfo.packageName!=c.packageName && it.activityInfo.packageName!="com.android.settings"}
        .map{Home(ComponentName(it.activityInfo.packageName,it.activityInfo.name),if(it.activityInfo.packageName=="com.oppo.launcher")"Normal phone · OPPO" else it.loadLabel(c.packageManager).toString())}
        .distinctBy{it.component}.sortedWith(compareBy<Home>{if(it.component.packageName=="com.oppo.launcher")0 else 1}.thenBy{it.label})
    private fun boot(c:Context)=Settings.Global.getInt(c.contentResolver,Settings.Global.BOOT_COUNT,-1)
    fun active(c:Context):String?{
        val p=prefs(c);val saved=p.getString("active",null)?:return null
        return HomeSessionPolicy.target(saved,p.getInt("boot",-1),boot(c),homes(c).map{it.component.flattenToString()}.toSet()).also{
            if(it==null)p.edit().remove("active").apply()
        }
    }
    fun clear(c:Context){prefs(c).edit().remove("active").apply();RideService.live?.refreshSwitcher()}
    fun ride(c:Context){
        clear(c)
        c.startActivity(Intent(c,MainActivity::class.java).putExtra(FORCE_RIDE,true).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }
    fun blackStandby(c:Context){
        clear(c)
        c.startActivity(Intent(c,MainActivity::class.java).putExtra(FORCE_RIDE,true).putExtra(BLACK_STANDBY,true)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
    }
    fun external(c:Context,component:String):Boolean{
        val home=homes(c).firstOrNull{it.component.flattenToString()==component}?:return false
        val p=prefs(c)
        p.edit().putString("active",component).putString("last",component).putInt("boot",boot(c)).apply()
        return try{
            c.startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).setComponent(home.component)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
            RideService.live?.refreshSwitcher();true
        }catch(_:RuntimeException){clear(c);Toast.makeText(c,"That home app could not open",Toast.LENGTH_SHORT).show();false}
    }
    fun resumeExternal(c:Context):Boolean=active(c)?.let{external(c,it)}?:false
    fun toggle(c:Context){
        if(active(c)!=null){ride(c);return}
        val choices=homes(c);val last=prefs(c).getString("last",null)
        val next=choices.firstOrNull{it.component.flattenToString()==last}?:choices.firstOrNull()
        if(next!=null)external(c,next.component.flattenToString())else chooser(c)
    }
    fun chooser(c:Context){c.startActivity(Intent(c,HomeChooserActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))}
    fun enable(a:Activity){
        prefs(a).edit().putBoolean("enabled",true).apply()
        if(!Settings.canDrawOverlays(a)){
            try{a.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,android.net.Uri.parse("package:${a.packageName}")))}
            catch(_:RuntimeException){Toast.makeText(a,"Enable RideOS in Android's Display over other apps settings",Toast.LENGTH_LONG).show()}
        }
        a.startForegroundService(Intent(a,RideService::class.java))
        RideService.live?.refreshSwitcher()
    }
    fun disable(c:Context){prefs(c).edit().putBoolean("enabled",false).apply();clear(c);ScreenLock.disable(c);RideService.live?.refreshSwitcher()}
}
