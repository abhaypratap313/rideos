package `in`.rideos.dashboard

import android.app.AlertDialog
import android.text.InputType
import android.widget.EditText

/** UI-only change: existing hash, attempt limit and private PIN entry stay intact. */
class AdminGate(private val a:MainActivity) {
    private var dialog:AlertDialog?=null
    private var busy=false
    fun show(){
        if(busy || dialog?.isShowing==true)return
        if(System.currentTimeMillis()<a.prefs.getLong("pinUntil",0)){a.message("Try again shortly","Too many attempts. Wait one minute before trying again.");return}
        val pin=PinStore(a)
        val input=EditText(a).apply{inputType=InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD;hint=if(pin.configured)"Admin PIN" else "Choose 6–16 digits";setTextColor(a.ui.p.ink);setPadding(a.ui.dp(20),a.ui.dp(12),a.ui.dp(20),a.ui.dp(12))}
        val d=a.ui.dialogBuilder().setTitle(if(pin.configured)"Administration" else "Set administration PIN")
            .setView(input).setPositiveButton("Continue",null).setNegativeButton("Cancel",null).create()
        dialog=d
        d.setOnDismissListener{input.text.clear();if(dialog===d)dialog=null}
        d.setOnShowListener{d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
            if(busy)return@setOnClickListener
            if(System.currentTimeMillis()<a.prefs.getLong("pinUntil",0)){input.error="Wait one minute before trying again";return@setOnClickListener}
            val value=CharArray(input.length()){input.text[it]};input.text.clear()
            if(!pin.configured){
                if(value.size !in 6..16 || !value.all{it.isDigit()}){value.fill('\u0000');input.error="Use 6–16 digits";return@setOnClickListener}
                d.dismiss();confirm(value);return@setOnClickListener
            }
            busy=true;input.error=null;input.isEnabled=false
            val go=d.getButton(AlertDialog.BUTTON_POSITIVE);go.isEnabled=false;go.text="Checking…"
            Thread{
                val ok=pin.verify(value)
                a.runOnUiThread{
                    busy=false
                    if(a.isDestroyed || a.isFinishing)return@runOnUiThread
                    if(ok){
                        a.prefs.edit().putInt("pinFailures",0).apply()
                        if(d.isShowing){d.dismiss();AdminPanel(a).show()}
                    }else{
                        val failures=a.prefs.getInt("pinFailures",0)+1
                        a.prefs.edit().putInt("pinFailures",if(failures>=5)0 else failures)
                            .putLong("pinUntil",if(failures>=5)System.currentTimeMillis()+60000 else 0).apply()
                        if(d.isShowing){input.isEnabled=true;go.isEnabled=true;go.text="Continue";input.error=if(failures>=5)"Too many attempts. Wait one minute." else "Incorrect PIN. Try again.";input.requestFocus()}
                    }
                }
            }.start()
        }}
        d.show()
    }
    private fun confirm(first:CharArray){
        val input=EditText(a).apply{inputType=InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD;hint="Enter the PIN again";setTextColor(a.ui.p.ink)}
        val d=a.ui.dialogBuilder().setTitle("Confirm PIN").setView(input).setPositiveButton("Save",null).setNegativeButton("Cancel",null).create()
        dialog=d;d.setOnDismissListener{first.fill('\u0000');input.text.clear();if(dialog===d)dialog=null}
        d.setOnShowListener{d.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
            if(busy)return@setOnClickListener
            val second=CharArray(input.length()){input.text[it]};input.text.clear()
            val matches=first.contentEquals(second);second.fill('\u0000')
            if(!matches){input.error="PINs do not match. Try again.";return@setOnClickListener}
            val copy=first.copyOf();first.fill('\u0000');busy=true;input.isEnabled=false
            val save=d.getButton(AlertDialog.BUTTON_POSITIVE);save.isEnabled=false;save.text="Saving…"
            Thread{
                val saved=try{PinStore(a).save(copy);true}catch(_:Exception){false}finally{copy.fill('\u0000')}
                a.runOnUiThread{
                    busy=false
                    if(a.isDestroyed || a.isFinishing || !d.isShowing)return@runOnUiThread
                    d.dismiss()
                    if(saved)AdminPanel(a).show()else a.message("PIN not saved","Please try setting the PIN again.")
                }
            }.start()
        }};d.show()
    }
}
