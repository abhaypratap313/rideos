package `in`.rideos.dashboard
import android.content.Intent
import android.content.res.ColorStateList
import android.media.AudioManager
import android.provider.Settings
import android.view.Gravity
import android.widget.*
class QuickControls(private val a:MainActivity){
    fun show(){
        val(d,b)=a.ui.panel("Quick controls")
        fun action(label:String,run:()->Unit){b.addView(a.ui.button(label,action=run).apply{gravity=Gravity.START or Gravity.CENTER_VERTICAL},LinearLayout.LayoutParams(-1,-2).apply{topMargin=a.ui.dp(7)})}
        fun tint(slider:SeekBar){
            slider.progressTintList=ColorStateList.valueOf(a.ui.p.accent)
            slider.thumbTintList=ColorStateList.valueOf(a.ui.p.accent)
            slider.progressBackgroundTintList=ColorStateList.valueOf(a.ui.p.border)
        }
        b.addView(a.ui.section("Display & sound"))
        val value=a.prefs.getInt("brightness",-1)
        val brightnessLabel=a.ui.label(if(value<0)"Brightness · System" else "Brightness · $value%",18f)
        b.addView(brightnessLabel)
        val systemPercent=Settings.System.getInt(a.contentResolver,Settings.System.SCREEN_BRIGHTNESS,128)*100/255
        b.addView(SeekBar(a).apply{max=95;progress=(if(value<0)systemPercent else value).coerceIn(5,100)-5;contentDescription="RideOS brightness from 5 to 100 percent"
            tint(this)
            setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onStartTrackingTouch(s:SeekBar){}
                override fun onStopTrackingTouch(s:SeekBar){}
                override fun onProgressChanged(s:SeekBar,v:Int,user:Boolean){if(user){val n=v+5;brightnessLabel.text="Brightness · $n%";a.prefs.edit().putInt("brightness",n).apply();a.refreshAppearance();d.window?.attributes=d.window?.attributes?.apply{screenBrightness=n/100f}}}
            })},LinearLayout.LayoutParams(-1,a.ui.dp(48)))
        b.addView(a.ui.label("Other apps use Android's display brightness.",13f,true))
        action("Use system brightness"){a.prefs.edit().putInt("brightness",-1).apply();a.refreshAppearance();d.dismiss()}
        val am=a.getSystemService(AudioManager::class.java)
        b.addView(a.ui.label("Phone volume",18f).apply{setPadding(0,a.ui.dp(18),0,a.ui.dp(6))})
        b.addView(SeekBar(a).apply{max=am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);progress=am.getStreamVolume(AudioManager.STREAM_MUSIC);contentDescription="OPPO media volume"
            tint(this)
            setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{override fun onStartTrackingTouch(s:SeekBar){};override fun onStopTrackingTouch(s:SeekBar){};override fun onProgressChanged(s:SeekBar,v:Int,user:Boolean){if(user)am.setStreamVolume(AudioManager.STREAM_MUSIC,v,0)}})
        },LinearLayout.LayoutParams(-1,a.ui.dp(48)))
        b.addView(a.ui.label("CarPlay audio stays on your iPhone or its headset.",13f,true))
        b.addView(a.ui.section("Your ride"))
        val ride=RideService.live
        action(when{ride?.paused==true->"Resume ride";ride?.recording==true->"Pause ride";else->"Start ride"}){d.dismiss();a.toggleRecording()}
        if(ride?.recording==true){
            action("Finish & save ride"){d.dismiss();a.finishRecording()}
            action("Cancel ride"){d.dismiss();a.cancelRecording()}
        }
        action("Weather"){d.dismiss();a.openWidget("weather")}
        b.addView(a.ui.section("Make it yours"))
        action("Edit home"){d.dismiss();a.editHome()}
        action("Clock style"){d.dismiss();a.clockOptions()}
        action("Clock colours"){d.dismiss();ClockColorPanel(a).show()}
        action("Preview wake animation"){d.dismiss();a.previewWake()}
        action("Floating home switcher"){
            val enabled=HomeSwitcher.prefs(a).getBoolean("enabled",false)
            a.ui.dialogBuilder().setTitle("Floating home switcher")
                .setMessage("Tap for black standby without locking. Unlock before mounting, tap the ball, then the next charging connection restores RideOS with its wake animation. Hold the black screen to return manually. Tapping the ball does not stop a recording.\n\nHold the ball to switch directly between RideOS and phone mode. Drag anywhere on the screen. Restarting returns to RideOS. Choose home below selects a different installed launcher.\n\nThe button needs Display over other apps. Turn off OPPO's Assistive Ball to avoid duplicate buttons.")
                .setPositiveButton(if(enabled && Settings.canDrawOverlays(a))"Choose home" else "Enable"){_,_->d.dismiss();if(enabled && Settings.canDrawOverlays(a))HomeSwitcher.chooser(a)else HomeSwitcher.enable(a)}
                .setNeutralButton("Disable"){_,_->HomeSwitcher.disable(a)}
                .setNegativeButton("Close",null).show()
        }
        b.addView(a.ui.section("Connections & device"))
        action("Bluetooth / headset"){a.openIntent(Intent(Settings.ACTION_BLUETOOTH_SETTINGS))}
        action("Wi-Fi / hotspot"){a.openIntent(Intent(Settings.ACTION_WIFI_SETTINGS))}
        action("Android display settings"){a.openIntent(Intent(Settings.ACTION_DISPLAY_SETTINGS))}
        b.addView(a.ui.section("About"))
        action("Map artwork credits"){
            a.ui.dialogBuilder().setTitle("Map artwork credits")
                .setMessage("Map data © OpenStreetMap contributors · Open Database License (ODbL).\n\nThe Google Maps shortcut uses bundled sample street artwork from Bengaluru. It is not a live map or Google traffic data.\n\nopenstreetmap.org/copyright")
                .setPositiveButton("Data licence"){_,_->a.openIntent(Intent(Intent.ACTION_VIEW,android.net.Uri.parse("https://www.openstreetmap.org/copyright")))}
                .setNegativeButton("Close",null).show()
        }
    }
}
