package `in`.rideos.dashboard

import android.Manifest
import android.app.Dialog
import android.content.ContentValues
import android.content.pm.PackageManager
import android.graphics.*
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import android.view.Gravity
import android.widget.*
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.*

class RideCardPanel(private val a:MainActivity){
    private var dialog:Dialog?=null
    private var image:ImageView?=null
    private var status:TextView?=null
    private var save:RideButton?=null
    private var bitmap:Bitmap?=null
    private var generation=0
    private var saving=false
    private var wide=false
    private var summary:File?=null
    private var details:JSONObject?=null

    fun show(file:File,ride:JSONObject){
        dialog?.dismiss();summary=file;details=ride;wide=false
        val(d,body)=a.ui.panel("Ride card");dialog=d
        val row=LinearLayout(a).apply{gravity=Gravity.CENTER_VERTICAL}
        image=ImageView(a).apply{scaleType=ImageView.ScaleType.FIT_CENTER;contentDescription="Ride card preview with route outline and ride statistics"}
        row.addView(image,LinearLayout.LayoutParams(0,a.ui.dp(235),1.1f).apply{rightMargin=a.ui.dp(18)})
        val actions=a.ui.column();row.addView(actions,LinearLayout.LayoutParams(0,-2,1f))
        actions.addView(a.ui.label("Your ride, ready to save",21f))
        actions.addView(a.ui.label("Recorded route + ride statistics.\nOffline outline, without street-map imagery.",14f,true))
        val formats=LinearLayout(a)
        formats.addView(a.ui.button("Portrait"){if(wide){wide=false;render()}},LinearLayout.LayoutParams(0,-2,1f).apply{rightMargin=a.ui.dp(6)})
        formats.addView(a.ui.button("Wide"){if(!wide){wide=true;render()}},LinearLayout.LayoutParams(0,-2,1f))
        actions.addView(formats)
        save=a.ui.button("Save to Photos",true){saveToPhotos()};actions.addView(save,LinearLayout.LayoutParams(-1,-2).apply{topMargin=a.ui.dp(10)})
        status=a.ui.label("Preparing card…",13f,true);actions.addView(status)
        body.addView(row)
        d.setOnDismissListener{a.ui.releasePanel(d);generation++;image?.setImageDrawable(null);bitmap=null;image=null;status=null;save=null;dialog=null}
        render()
    }
    private fun render(){
        val file=summary?:return;val ride=details?:return
        val token=++generation;val landscape=wide
        bitmap=null;save?.isEnabled=false;status?.text="Preparing ${if(wide)"wide" else "portrait"} card…"
        Thread{
            try{
                val track=File(file.parentFile,file.nameWithoutExtension+".gpx")
                val route=try{if(track.canonicalFile.parentFile==file.parentFile.canonicalFile&&track.isFile)RideTrace.read(track)else emptyList()}catch(_:Exception){emptyList()}
                val result=RideCardRenderer.draw(ride,route,landscape)
                a.runOnUiThread{
                    if(token!=generation||dialog?.isShowing!=true||a.isDestroyed){result.recycle();return@runOnUiThread}
                    bitmap=result;image?.setImageBitmap(result);save?.isEnabled=!saving
                    status?.text=if(landscape)"1600 × 900 · PNG" else "1080 × 1350 · PNG"
                }
            }catch(_:Exception){a.runOnUiThread{if(token==generation)status?.text="Could not prepare this card. Please try again."}}
        }.start()
    }
    fun onStoragePermission(granted:Boolean){if(dialog?.isShowing==true){if(granted)saveToPhotos()else status?.text="Allow photo storage to save the card."}}
    private fun saveToPhotos(){
        val card=bitmap?:return
        if(saving)return
        if(Build.VERSION.SDK_INT<=28&&a.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE)!=PackageManager.PERMISSION_GRANTED){a.requestPermissions(arrayOf(Manifest.permission.WRITE_EXTERNAL_STORAGE),31);return}
        saving=true;save?.isEnabled=false;status?.text="Saving to Photos…"
        Thread{
            try{
                val name="RideOS-${SimpleDateFormat("yyyyMMdd-HHmmss-SSS",Locale.US).format(Date())}.png"
                if(Build.VERSION.SDK_INT>=29){
                    val values=ContentValues().apply{put(MediaStore.Images.Media.DISPLAY_NAME,name);put(MediaStore.Images.Media.MIME_TYPE,"image/png");put(MediaStore.Images.Media.RELATIVE_PATH,"Pictures/RideOS");put(MediaStore.Images.Media.IS_PENDING,1)}
                    val uri=a.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI,values)?:throw IOException("No photo destination")
                    try{
                        a.contentResolver.openOutputStream(uri)?.use{if(!card.compress(Bitmap.CompressFormat.PNG,100,it))throw IOException("PNG write failed")}?:throw IOException("No photo stream")
                        a.contentResolver.update(uri,ContentValues().apply{put(MediaStore.Images.Media.IS_PENDING,0)},null,null)
                    }catch(e:Exception){a.contentResolver.delete(uri,null,null);throw e}
                }else{
                    val folder=File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),"RideOS")
                    if(!folder.isDirectory&&!folder.mkdirs())throw IOException("Photo folder unavailable")
                    val destination=File(folder,name)
                    try{destination.outputStream().use{if(!card.compress(Bitmap.CompressFormat.PNG,100,it))throw IOException("PNG write failed")}}
                    catch(e:Exception){destination.delete();throw e}
                    MediaScannerConnection.scanFile(a,arrayOf(destination.absolutePath),arrayOf("image/png"),null)
                }
                a.runOnUiThread{saving=false;save?.isEnabled=bitmap!=null;status?.text="Saved to Photos · Pictures/RideOS";a.toast("Ride card saved to Photos")}
            }catch(_:Exception){a.runOnUiThread{saving=false;save?.isEnabled=bitmap!=null;status?.text="Could not save the photo. Check storage and try again."}}
        }.start()
    }
}

object RideCardRenderer {
    fun draw(ride:JSONObject,route:List<TracePoint>,wide:Boolean):Bitmap {
        val width=if(wide)1600 else 1080;val height=if(wide)900 else 1350
        val bitmap=Bitmap.createBitmap(width,height,Bitmap.Config.ARGB_8888)
        val c=Canvas(bitmap);val p=Paint(Paint.ANTI_ALIAS_FLAG)
        val ink=Color.rgb(242,247,250);val muted=Color.rgb(158,181,196);val orange=Color.rgb(255,174,86)
        val regular=Typeface.create("sans-serif",Typeface.NORMAL);val medium=Typeface.create("sans-serif-medium",Typeface.NORMAL)
        c.drawColor(Color.rgb(10,23,33))
        fun text(t:String,x:Float,y:Float,size:Float,color:Int=ink,bold:Boolean=false){p.shader=null;p.color=color;p.style=Paint.Style.FILL;p.typeface=if(bold)medium else regular;p.textSize=size;c.drawText(t,x,y,p)}
        text("RIDEOS  /  RIDE RECAP",64f,80f,23f,orange,true)
        val name=RideName.clean(ride.optString("name","")).ifEmpty{"Ride recap"}
        val titleWidth=if(wide)512 else 952
        val titlePaint=TextPaint(Paint.ANTI_ALIAS_FLAG).apply{color=ink;typeface=medium;textSize=60f}
        if(titlePaint.measureText(name)>titleWidth*2)titlePaint.textSize=(60f*titleWidth*2/titlePaint.measureText(name)).coerceAtLeast(32f)
        val title=StaticLayout.Builder.obtain(name,0,name.length,titlePaint,titleWidth).setIncludePad(false).setMaxLines(2).setEllipsize(TextUtils.TruncateAt.END).build()
        c.save();c.translate(64f,110f);title.draw(c);c.restore()
        val dateY=maxOf(205f,110f+title.height+35f)
        val date=if(ride.has("start"))SimpleDateFormat("dd MMM yyyy · HH:mm",Locale.getDefault()).format(Date(ride.optLong("start")))else "Saved ride"
        text(date,66f,dateY,25f,muted)
        val map=if(wide)RectF(640f,64f,1536f,790f)else RectF(64f,maxOf(248f,dateY+35),1016f,872f)
        p.color=Color.rgb(18,39,53);c.drawRoundRect(map,30f,30f,p)
        c.save();c.clipRect(map.left+26,map.top+65,map.right-26,map.bottom-34)
        p.color=Color.rgb(25,48,62);p.strokeWidth=1f
        var gridX=map.left+32;while(gridX<map.right){c.drawLine(gridX,map.top+65,gridX,map.bottom,p);gridX+=64}
        var gridY=map.top+65;while(gridY<map.bottom){c.drawLine(map.left,gridY,map.right,gridY,p);gridY+=64}
        c.restore()
        text("ROUTE OUTLINE",map.left+30,map.top+42,18f,muted,true)
        text("N ↑",map.right-77,map.top+42,19f,muted)
        val plot=RideTrace.project(route,map.width()-128,map.height()-180)
        if(plot.isEmpty())text("No GPS trace available",map.left+64,map.centerY(),30f,muted)
        else{
            c.save();c.translate(map.left+64,map.top+100)
            val path=Path();var segment:Int?=null
            for(pt in plot){if(pt.segment!=segment){path.moveTo(pt.x,pt.y);segment=pt.segment}else path.lineTo(pt.x,pt.y)}
            p.style=Paint.Style.STROKE;p.strokeCap=Paint.Cap.ROUND;p.strokeJoin=Paint.Join.ROUND;p.color=Color.rgb(66,55,44);p.strokeWidth=17f;c.drawPath(path,p)
            p.color=orange;p.strokeWidth=7f;c.drawPath(path,p);p.style=Paint.Style.FILL
            val first=plot.first();val last=plot.last()
            p.color=Color.rgb(112,226,190);c.drawCircle(first.x,first.y,11f,p)
            p.color=ink;c.drawCircle(last.x,last.y,8f,p)
            c.restore()
        }
        text("START ●     FINISH ○",map.left+30,map.bottom-20,16f,muted)
        fun number(v:Double,format:String)=if(v.isFinite()&&v>=0)String.format(Locale.US,format,v)else "—"
        val duration=ride.optLong("durationMs",-1)
        val time=if(duration<0)"—" else String.format(Locale.US,"%d:%02d:%02d",duration/3600000,(duration/60000)%60,(duration/1000)%60)
        val distance=ride.optDouble("distanceMeters",Double.NaN)
        val moving=ride.optLong("movingMs",-1)
        val stats=listOf("DISTANCE" to "${number(distance/1000,"%.1f")} km","RIDE TIME" to time,"MOVING AVG" to "${number(if(moving>=0&&distance.isFinite())TripMath.averageKmh(distance,moving)else Double.NaN,"%.1f")} km/h","TOP SPEED" to "${number(ride.optDouble("maxKmh",Double.NaN),"%.0f")} km/h")
        stats.forEachIndexed{i,(label,value)->
            val x=if(wide)64f else 64f+(i%2)*490f
            val y=if(wide)maxOf(304f,dateY+55)+i*116 else 946f+(i/2)*132f
            text(label,x,y,20f,muted,true);text(value,x,y+57,if(wide)46f else 53f,ink,true)
        }
        val note=when{ride.optBoolean("interrupted")->"RECOVERED RIDE · GPS estimates";ride.optInt("statsVersion",1)<2->"EARLY TEST RECORDING · Statistics may include GPS drift";else->"Recorded with RideOS · GPS estimates"}
        p.color=Color.rgb(43,62,75);p.strokeWidth=1f;c.drawLine(64f,height-93f,width-64f,height-93f,p)
        text(note,64f,height-48f,19f,muted)
        return bitmap
    }
}
