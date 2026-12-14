package `in`.rideos.dashboard

import android.content.Intent

data class DrawerApp(val packageName:String,val label:String){val id get()="app:$packageName"}
class AppCatalog(private val a:MainActivity){
    var apps:List<DrawerApp> = emptyList();private set
    private var loading=false
    fun refresh(done:()->Unit){
        if(loading)return;loading=true
        Thread {
            val result=try {
                a.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)
                    .map{DrawerApp(it.activityInfo.packageName,it.loadLabel(a.packageManager).toString())}
                    .filter{it.packageName !in setOf(a.packageName,"com.shihab.diplay")}.distinctBy{it.packageName}.sortedBy{it.label.lowercase()}
            }catch(_:Exception){emptyList()}
            a.runOnUiThread{loading=false;if(!a.isDestroyed){apps=result;done()}}
        }.start()
    }
    fun label(id:String)=if(id=="app:com.android.vending")"Play Store" else apps.firstOrNull{it.id==id}?.label?:id.removePrefix("app:").substringAfterLast('.')
}
