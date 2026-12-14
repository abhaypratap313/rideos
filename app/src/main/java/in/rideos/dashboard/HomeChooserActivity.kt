package `in`.rideos.dashboard

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle

/** Explicit launcher chooser; never changes Android's default Home assignment. */
class HomeChooserActivity:Activity(){
    private var dialog:AlertDialog?=null
    override fun onCreate(state:Bundle?){
        super.onCreate(state)
        val homes=HomeSwitcher.homes(this)
        val labels=listOf("RideOS")+homes.map{it.label}
        dialog=AlertDialog.Builder(this).setTitle("Switch home")
            .setItems(labels.toTypedArray()){_,which->
                if(which==0)HomeSwitcher.ride(this)else HomeSwitcher.external(this,homes[which-1].component.flattenToString())
                finish()
            }
            .setNegativeButton("Close"){_,_->finish()}
            .setNeutralButton("Hide button"){_,_->HomeSwitcher.disable(this);HomeSwitcher.ride(this);finish()}
            .create().also{it.setOnDismissListener{finish()};it.show()}
    }
    override fun onDestroy(){dialog?.setOnDismissListener(null);dialog?.dismiss();super.onDestroy()}
}
