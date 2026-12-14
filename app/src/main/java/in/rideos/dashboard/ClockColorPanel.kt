package `in`.rideos.dashboard

import android.content.res.ColorStateList
import android.graphics.Canvas
import android.graphics.Color
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*

/** Draft-only editor: nothing is persisted until Save. */
class ClockColorPanel(private val a:MainActivity){
    fun show(){
        val(d,body)=a.ui.panel("Clock colours")
        val scroller=body.parent as ScrollView
        val panel=scroller.parent as LinearLayout
        panel.removeView(scroller)
        val landscape=a.resources.configuration.orientation==android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val composition=LinearLayout(a).apply{orientation=if(landscape)LinearLayout.HORIZONTAL else LinearLayout.VERTICAL}
        panel.addView(composition,LinearLayout.LayoutParams(-1,0,1f))
        var day=a.isDayTheme();var target=2;var syncing=false
        val draft=mutableMapOf<String,Int?>()
        for(theme in listOf(true,false))for(hour in listOf(true,false)){
            val key=ClockColors.key(theme,hour);draft[key]=if(a.prefs.contains(key))a.prefs.getInt(key,0)else null
        }
        fun chosen(hour:Boolean)=draft[ClockColors.key(day,hour)]
        fun resolved(hour:Boolean)=chosen(hour)?:if(day)Color.rgb(15,20,24)else Color.rgb(247,249,250)
        val faceHost=FrameLayout(a)
        val preview=object:View(a){
            private val face=ClockFace(this)
            override fun onDraw(c:Canvas){super.onDraw(c);face.setColors(chosen(true),chosen(false));face.update(a.prefs.getString("clockStyle","dial")=="split");face.draw(c,width.toFloat(),height.toFloat(),day,false,false)}
            override fun onDetachedFromWindow(){face.stop();super.onDetachedFromWindow()}
        }.apply{contentDescription="Live clock colour preview"}
        faceHost.addView(preview,FrameLayout.LayoutParams(a.ui.dp(if(landscape)220 else 180),a.ui.dp(if(landscape)180 else 140),Gravity.CENTER))
        composition.addView(faceHost,if(landscape)LinearLayout.LayoutParams(0,-1,.42f)else LinearLayout.LayoutParams(-1,a.ui.dp(152)))
        composition.addView(scroller,if(landscape)LinearLayout.LayoutParams(0,-1,.58f).apply{leftMargin=a.ui.dp(20)}else LinearLayout.LayoutParams(-1,0,1f))
        val hint=a.ui.label("",13f,true)
        lateinit var render:()->Unit
        fun radio(labels:List<String>,selected:Int,onSelect:(Int)->Unit):RadioGroup {
            return RadioGroup(a).apply{
                orientation=RadioGroup.HORIZONTAL
                fun paint(){for(i in 0 until childCount){val b=getChildAt(i) as RadioButton;b.background=a.ui.shape(if(b.isChecked)a.ui.p.accent else a.ui.p.surface,null,12);b.setTextColor(if(b.isChecked)Color.rgb(10,20,24)else a.ui.p.ink)}}
                labels.forEachIndexed{i,label->addView(RadioButton(a).apply{id=View.generateViewId();text=label;textSize=15f;buttonDrawable=null;gravity=Gravity.CENTER;isChecked=i==selected},LinearLayout.LayoutParams(0,a.ui.dp(48),1f).apply{setMargins(a.ui.dp(2),a.ui.dp(3),a.ui.dp(2),a.ui.dp(3))})}
                paint()
                setOnCheckedChangeListener{g,id->paint();if(!syncing)onSelect((0 until g.childCount).first{g.getChildAt(it).id==id})}
            }
        }
        body.addView(radio(listOf("Day","Night"),if(day)0 else 1){day=it==0;render()})
        body.addView(radio(listOf("Hours","Minutes","Both"),target){target=it;render()})
        body.addView(hint)
        val grid=a.ui.column();val custom=a.ui.column().apply{visibility=View.GONE}
        body.addView(radio(listOf("Palette","Custom"),0){grid.visibility=if(it==0)View.VISIBLE else View.GONE;custom.visibility=if(it==1)View.VISIBLE else View.GONE})
        body.addView(grid);body.addView(custom)
        fun choose(value:Int?){if(target!=1)draft[ClockColors.key(day,true)]=value;if(target!=0)draft[ClockColors.key(day,false)]=value;render()}
        val swatches=mutableListOf<Pair<Button,Int>>()
        val colors=mutableListOf(Color.WHITE,Color.LTGRAY,Color.GRAY,Color.DKGRAY,Color.rgb(30,40,48),Color.BLACK)
        for(value in listOf(.42f,.62f,.82f,1f))for(hue in listOf(5f,30f,52f,142f,210f,280f))colors.add(Color.HSVToColor(floatArrayOf(hue,.9f,value)))
        for(value in listOf(.75f,1f))for(hue in listOf(5f,30f,52f,142f,210f,280f))colors.add(Color.HSVToColor(floatArrayOf(hue,.4f,value)))
        colors.chunked(6).forEach{row->val strip=LinearLayout(a);row.forEach{color->
            val button=Button(a).apply{minWidth=0;minimumWidth=0;setPadding(0,0,0,0);contentDescription="Choose ${ClockColors.hex(color)}";setOnClickListener{choose(color)}}
            swatches.add(button to color);strip.addView(button,LinearLayout.LayoutParams(0,a.ui.dp(48),1f).apply{setMargins(a.ui.dp(2),a.ui.dp(2),a.ui.dp(2),a.ui.dp(2))})
        };grid.addView(strip)}
        val labels=mutableListOf<TextView>();val sliders=mutableListOf<SeekBar>()
        for((i,name)in listOf("Red","Green","Blue").withIndex()){
            val label=a.ui.label(name,15f);labels.add(label);custom.addView(label)
            val slider=SeekBar(a).apply{max=255;contentDescription="$name colour channel";progressTintList=ColorStateList.valueOf(a.ui.p.accent);thumbTintList=ColorStateList.valueOf(a.ui.p.accent)}
            sliders.add(slider);custom.addView(slider,LinearLayout.LayoutParams(-1,a.ui.dp(48)))
            slider.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
                override fun onStartTrackingTouch(s:SeekBar){};override fun onStopTrackingTouch(s:SeekBar){}
                override fun onProgressChanged(s:SeekBar,value:Int,user:Boolean){if(user&&!syncing){val old=resolved(target!=1);val shift=(2-i)*8;choose((old and (255 shl shift).inv()) or (value shl shift))}}
            })
        }
        val hex=EditText(a).apply{setSingleLine();inputType=InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS;this.hint="#RRGGBB";contentDescription="Hex colour, six digits";setTextColor(a.ui.p.ink);setHintTextColor(a.ui.p.muted)}
        custom.addView(hex,LinearLayout.LayoutParams(-1,a.ui.dp(52)))
        custom.addView(a.ui.button("Use hex colour"){val value=ClockColors.parse(hex.text.toString());if(value==null)hex.error="Enter six hex digits, for example #D92D20" else choose(value)})
        body.addView(a.ui.button("Use theme default"){choose(null)},LinearLayout.LayoutParams(-1,-2).apply{topMargin=a.ui.dp(12)})
        panel.addView(a.ui.button("Save colours",true){
            val editor=a.prefs.edit();draft.forEach{(key,value)->if(value==null)editor.remove(key)else editor.putInt(key,value)};editor.apply();a.refreshAppearance();d.dismiss()
        },LinearLayout.LayoutParams(-1,-2).apply{topMargin=a.ui.dp(8)})
        render={
            syncing=true
            val selected=resolved(target!=1)
            preview.background=a.ui.shape(if(day)Color.WHITE else Color.rgb(13,18,22));preview.invalidate()
            val mixed=target==2 && resolved(true)!=resolved(false)
            val contrast=ClockColors.contrast(selected,if(day)Color.WHITE else Color.rgb(13,18,22))
            hint.text="${if(day)"Day" else "Night"} · ${if(mixed)"Two colours" else ClockColors.hex(selected)}${if(contrast<3)" · Low contrast" else ""}"
            swatches.forEach{(button,color)->val match=!mixed && color==selected;button.backgroundTintList=null;button.background=a.ui.shape(color,if(match)a.ui.p.accent else null,8);button.text=if(match)"✓" else "";button.setTextColor(if(ClockColors.contrast(Color.WHITE,color)>ClockColors.contrast(Color.BLACK,color))Color.WHITE else Color.BLACK)}
            sliders.forEachIndexed{i,slider->val value=(selected ushr ((2-i)*8)) and 255;slider.progress=value;labels[i].text="${listOf("Red","Green","Blue")[i]} · $value"}
            if(!hex.hasFocus())hex.setText(ClockColors.hex(selected))
            syncing=false
        }
        render()
    }
}
