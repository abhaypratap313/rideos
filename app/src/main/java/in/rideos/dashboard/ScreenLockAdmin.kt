package `in`.rideos.dashboard

import android.app.Activity
import android.app.AlertDialog
import android.app.admin.DeviceAdminReceiver
import android.app.admin.DevicePolicyManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.Toast

/** Android grants only force-lock; no password, wipe, camera or other policies. */
class ScreenLockAdmin:DeviceAdminReceiver()

object ScreenLock {
    fun component(c:Context)=ComponentName(c,ScreenLockAdmin::class.java)
    fun enabled(c:Context)=c.getSystemService(DevicePolicyManager::class.java).isAdminActive(component(c))
    fun lock(c:Context){
        if(!enabled(c)){c.startActivity(Intent(c,ScreenLockSetupActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));return}
        if(!tryLock(c))Toast.makeText(c,"Enable RideOS screen-lock permission",Toast.LENGTH_LONG).show()
    }
    fun tryLock(c:Context):Boolean=try{if(enabled(c)){c.getSystemService(DevicePolicyManager::class.java).lockNow();true}else false}catch(_:SecurityException){false}
    fun disable(c:Context){if(enabled(c))c.getSystemService(DevicePolicyManager::class.java).removeActiveAdmin(component(c))}
}

class ScreenLockSetupActivity:Activity(){
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        RideService.live?.suspendSwitcher(true)
        if(ScreenLock.enabled(this)){finish();return}
        if(state!=null)return
        AlertDialog.Builder(this).setTitle("Allow the ball to lock your phone?")
            .setMessage("Android needs screen-lock administrator permission. RideOS requests only locking the screen. Unlock with your normal phone credentials. Disable the floating switcher in Quick controls to remove this permission.")
            .setPositiveButton("Continue"){_,_->
                startActivityForResult(Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
                    .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN,ScreenLock.component(this))
                    .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION,"Allow a tap on the RideOS floating ball to lock the screen."),77)
            }
            .setNegativeButton("Not now"){_,_->finish()}.setOnCancelListener{finish()}.show()
    }
    @Deprecated("Android 9") override fun onActivityResult(requestCode:Int,resultCode:Int,data:Intent?){super.onActivityResult(requestCode,resultCode,data);finish()}
    override fun onDestroy(){RideService.live?.suspendSwitcher(false);super.onDestroy()}
}
