package `in`.rideos.dashboard

import android.animation.ValueAnimator
import android.content.ClipData
import android.graphics.*
import android.graphics.drawable.Drawable
import android.os.SystemClock
import android.os.Bundle
import android.view.accessibility.AccessibilityNodeInfo
import android.text.TextPaint
import android.text.TextUtils
import android.view.*
import android.view.animation.PathInterpolator
import android.widget.*
import android.text.Editable
import android.text.TextWatcher
import org.json.JSONArray
import org.json.JSONObject
import java.util.ArrayDeque
import java.util.Locale
import kotlin.math.*

class WidgetBoard(private val a:MainActivity):FrameLayout(a) {
    var editing=false;private set
    var selected:String?=null;private set
    var profile="cockpit";private set
    var onEditorChanged:()->Unit={}
    var onAction:(String)->Unit={}
    private var drafts=mutableMapOf<String,List<WidgetSlot>>()
    private val history=ArrayDeque<Pair<String,Map<String,List<WidgetSlot>>>>()
    private val tiles=mutableMapOf<String,WidgetTile>()
    private var jitter:ValueAnimator?=null
    private var dragBase:List<WidgetSlot>?=null
    private var dragId:String?=null
    private var candidate:List<WidgetSlot>?=null
    private var hoverCell=""
    private var active=true
    private val gap get()=a.ui.dp(10)
    private val slots get()=drafts[profile]?:WidgetLayout.preset(profile)
    private val columns get()=if(profile=="portrait")4 else 6
    private val cw get()=(width+gap)/columns.toFloat()
    private var viewport=0
    private var contentRows=2
    private val ch get()=if(profile=="portrait")a.ui.dp((140*resources.configuration.fontScale).roundToInt()).toFloat() else maxOf(((if(viewport>0)viewport else a.ui.dp(220))+gap)/2f,a.ui.dp((112*resources.configuration.fontScale).roundToInt()).toFloat())
    private val scroll get()=parent as? DrawerScroll
    private var edgeDirection=0
    private var grabX=0f
    private var grabY=0f
    private var dragX=0f
    private var dragViewportY=0f
    private val edgeScroll=object:Runnable{override fun run(){
        val host=scroll?:return
        if(dragId==null||edgeDirection==0)return
        host.scrollBy(0,edgeDirection*a.ui.dp(9))
        previewDrag(dragX,dragViewportY+host.scrollY)
        postDelayed(this,32)
    }}
    fun saveScroll(){
        if(editing || viewport<=0)return
        val y=scroll?.scrollY?:return
        val anchor=slots.filter{it.row*ch<=y}.maxByOrNull{it.row}?:slots.minByOrNull{it.row}?:return
        a.prefs.edit().putString("drawer_anchor_$profile",anchor.id).putFloat("drawer_offset_$profile",(y-anchor.row*ch)/ch).apply()
    }
    fun restoreScroll(){post{
        if(viewport<=0 || editing)return@post
        val id=a.prefs.getString("drawer_anchor_$profile",null)
        val anchor=slots.firstOrNull{it.id==id}?:return@post
        scroll?.scrollTo(0,((anchor.row+a.prefs.getFloat("drawer_offset_$profile",0f))*ch).roundToInt())
    }}
    fun setViewport(height:Int){if(height!=viewport){viewport=height;post{sync(false);requestLayout()}}}
    override fun onMeasure(w:Int,h:Int){super.onMeasure(w,MeasureSpec.makeMeasureSpec((contentRows*ch-gap).roundToInt().coerceAtLeast(viewport),MeasureSpec.EXACTLY))}
    var weatherSummary="No saved forecast"
    var weatherDetail="Tap to refresh"
    init {
        clipChildren=false;clipToPadding=false;isLongClickable=true
        setOnLongClickListener{beginEdit();true}
        setOnDragListener{_,e->handleDrag(e)}
        load()
    }
    private fun read(name:String):List<WidgetSlot> = try {
        val json=JSONArray(a.prefs.getString("widgets_${name}_v1",null)?:throw IllegalArgumentException())
        require(json.length()<=WidgetLayout.MAX_WIDGETS)
        val result=(0 until json.length()).map {i->val j=json.getJSONObject(i);WidgetSlot(j.getString("id"),WidgetSize.valueOf(j.getString("size")),j.getInt("x"),j.getInt("y"))}
        require(WidgetLayout.valid(result,if(name=="portrait")4 else 6));result
    }catch(_:Exception){if(name=="portrait")WidgetLayout.reflow(read("cockpit"),4)?:emptyList() else WidgetLayout.preset(name)}
    private fun encode(s:List<WidgetSlot>)=JSONArray().apply{s.forEach{put(JSONObject().put("id",it.id).put("size",it.size.name).put("x",it.column).put("y",it.row))}}.toString()
    private fun load(){
        profile="cockpit";drafts=mutableMapOf("touring" to read("touring"),"cockpit" to read("cockpit"))
        if(!a.prefs.getBoolean("clockLayoutMigrated",false)){
            WidgetLayout.withClock(drafts.getValue("cockpit"))?.let{layout->
                drafts["cockpit"]=layout
                val editor=a.prefs.edit().putString("widgets_cockpit_v1",encode(layout)).putBoolean("clockLayoutMigrated",true)
                if(a.prefs.getString("drawer_anchor_cockpit",null)=="speed")editor.putString("drawer_anchor_cockpit","clock")
                editor.apply()
            }
        }
        drafts["portrait"]=WidgetLayout.reconcile(read("portrait"),drafts.getValue("cockpit"),4)?:WidgetLayout.reflow(drafts.getValue("cockpit"),4)?:emptyList()
        profile=if(resources.configuration.orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT)"portrait" else "cockpit"
        sync(false)
    }
    fun orientationChanged(){
        val next=if(resources.configuration.orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT)"portrait" else "cockpit"
        if(next==profile)return
        saveScroll();stopMotion();removeCallbacks(edgeScroll)
        dragId=null;dragBase=null;candidate=null;edgeDirection=0;selected=null;history.clear()
        drafts[next]=WidgetLayout.reconcile(drafts.getValue(next),slots,if(next=="portrait")4 else 6)?:drafts.getValue(next)
        profile=next;sync(false);requestLayout();restoreScroll()
        if(editing)startMotion()
        onEditorChanged()
    }
    fun catalogChanged(){
        if(!editing && !a.prefs.getBoolean("drawerSeeded",false) && a.appCatalog.apps.isNotEmpty()){
            val defaults=listOf("com.android.vending","com.android.chrome","com.google.android.youtube").map{"app:$it"}.filter{id->a.appCatalog.apps.any{it.id==id}}
            val p=a.prefs.edit()
            for(name in listOf("touring","cockpit")){
                var layout=drafts.getValue(name)
                for(id in defaults)if(layout.none{it.id==id})layout=WidgetLayout.append(layout,id)?:layout
                drafts[name]=layout;p.putString("widgets_${name}_v1",encode(layout))
            }
            drafts["portrait"]=WidgetLayout.reconcile(drafts.getValue("portrait"),drafts.getValue("cockpit"),4)?:drafts.getValue("portrait")
            p.putString("widgets_portrait_v1",encode(drafts.getValue("portrait")))
            p.putBoolean("drawerSeeded",true).apply();sync(false)
        }
        tiles.values.forEach{it.update()}
    }
    fun beginEdit(){
        if(editing)return
        if((RideService.live?.currentSpeed?:0f)>=5){a.toast("Park before editing the dashboard");return}
        editing=true;selected=null;history.clear();sync(false);startMotion();onEditorChanged()
        a.toast("Drag to move · tap a tile to resize · Done to save")
    }
    fun done(){
        if(!editing)return
        val other=if(profile=="portrait")"cockpit" else "portrait"
        val shared=WidgetLayout.reconcile(drafts.getValue(other),slots,if(other=="portrait")4 else 6)
        if(shared==null){a.toast("Layout could not be saved in both orientations");return}
        drafts[other]=shared
        val p=a.prefs.edit();for((name,s)in drafts){if(!WidgetLayout.valid(s,if(name=="portrait")4 else 6)){a.toast("Layout could not be saved");return};p.putString("widgets_${name}_v1",encode(s))}
        p.putString("widgetProfile",profile).apply();editing=false;selected=null;stopMotion();sync(false);onEditorChanged();a.toast("Layout saved")
    }
    fun cancel(){if(!editing)return;editing=false;selected=null;stopMotion();load();onEditorChanged()}
    private fun remember(){history.addLast(profile to drafts.toMap());if(history.size>30)history.removeFirst()}
    fun undo(){if(history.isEmpty())return;val last=history.removeLast();profile=last.first;drafts=last.second.toMutableMap();selected=null;sync();onEditorChanged()}
    fun resetCockpit(){
        if((RideService.live?.currentSpeed?:0f)>=5){a.toast("Park before resetting the dashboard");return}
        a.ui.dialogBuilder().setTitle("Restore the original Cockpit layout?")
            .setMessage("Restore default widget positions and sizes. Added apps and widgets stay below the Cockpit. Rides and settings stay unchanged.")
            .setNegativeButton("Cancel",null).setPositiveButton("Reset layout"){_,_->
                if((RideService.live?.currentSpeed?:0f)>=5){a.toast("Park before resetting the dashboard");return@setPositiveButton}
                val defaults=WidgetLayout.resetCockpit(slots)
                val layout=if(profile=="portrait")defaults?.let{WidgetLayout.reflow(it,4)} else defaults
                if(layout==null){a.toast("Not enough room to restore all widgets. Remove a tile first.");return@setPositiveButton}
                drafts[profile]=layout;editing=false;selected=null;history.clear();stopMotion()
                a.prefs.edit().putString("widgets_${profile}_v1",encode(layout)).putString("widgetProfile",profile)
                    .remove("drawer_anchor_$profile").remove("drawer_offset_$profile").apply()
                sync();scroll?.scrollTo(0,0);onEditorChanged();a.toast("Cockpit layout restored")
            }.show()
    }
    fun add(){
        val available=WidgetLayout.ids.filter{id->slots.none{it.id==id}}.map{it to title(it)}+
            a.appCatalog.apps.filter{it.packageName !in setOf("com.google.android.apps.maps","net.osmand.plus") && slots.none{s->s.id==it.id}}.map{it.id to title(it.id)}
        val(d,body)=a.ui.panel("Add apps & widgets")
        val search=EditText(a).apply{hint="Search installed apps";setSingleLine(true);setTextColor(a.ui.p.ink);setHintTextColor(a.ui.p.muted);textSize=18f;contentDescription="Search installed apps and widgets"}
        body.addView(search,LinearLayout.LayoutParams(-1,a.ui.dp(52)))
        body.addView(a.ui.label("Install apps from Play Store first, then add them here.",13f,true))
        val results=ListView(a).apply{divider=null;dividerHeight=a.ui.dp(6);isVerticalScrollBarEnabled=true}
        body.addView(results,LinearLayout.LayoutParams(-1,a.ui.dp(220)))
        var matches=available
        val adapter=object:BaseAdapter(){
            override fun getCount()=matches.size
            override fun getItem(position:Int)=matches[position]
            override fun getItemId(position:Int)=position.toLong()
            override fun getView(position:Int,recycled:View?,parent:ViewGroup):View {
                val(id,label)=matches[position]
                return ((recycled as? RideButton)?:a.ui.button(""){}).apply {
                    text=label;contentDescription="Add $label to home"
                    setOnClickListener{
                        val layout=WidgetLayout.append(slots,id,columns=columns)
                        if(layout==null){a.toast("Drawer is full. Remove a tile first.");return@setOnClickListener}
                        remember();drafts[profile]=layout;selected=id;d.dismiss();sync();reveal(id);onEditorChanged()
                    }
                }
            }
        }
        results.adapter=adapter
        val empty=a.ui.label("No matching apps available to add",16f,true);body.addView(empty);results.emptyView=empty
        fun show(query:String){
            matches=available.filter{it.second.contains(query,true)};adapter.notifyDataSetChanged()
        }
        search.addTextChangedListener(object:TextWatcher{override fun beforeTextChanged(s:CharSequence?,start:Int,count:Int,after:Int){};override fun onTextChanged(s:CharSequence?,start:Int,before:Int,count:Int){show(s?.toString().orEmpty())};override fun afterTextChanged(s:Editable?) {}})
        show("")
        d.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN or WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
    }
    fun remove(id:String){if(!editing)return;remember();drafts[profile]=slots.filter{it.id!=id};selected=null;sync();onEditorChanged()}
    fun moveSelected(){
        val s=slots.firstOrNull{it.id==selected}?:run{a.toast("Tap a tile first");return}
        a.ui.dialogBuilder().setTitle(title(s.id)).setItems(arrayOf("Move left","Move right","Move up","Move down","Remove widget")){_,i->
            if(i==4)remove(s.id) else {
                val dx=if(i==0)-1 else if(i==1)1 else 0;val dy=if(i==2)-1 else if(i==3)1 else 0
                val result=WidgetLayout.arrange(slots,s.copy(column=s.column+dx,row=s.row+dy),columns)
                if(result==null)a.toast("No space in that direction")else{remember();drafts[profile]=result;sync();reveal(s.id);onEditorChanged()}
            }
        }.setNegativeButton("Close",null).show()
    }
    fun resize(size:WidgetSize){
        val current=slots.firstOrNull{it.id==selected}?:run{a.toast("Tap a tile first");return}
        val anchor=current.copy(size=size,column=current.column.coerceAtMost(columns-size.columns),row=current.row.coerceAtMost(WidgetLayout.ROWS-size.rows))
        val result=WidgetLayout.arrange(slots,anchor,columns)
        if(result==null){a.toast("Drawer is full. Shrink or remove another tile.");return}
        remember();drafts[profile]=result;sync();onEditorChanged()
    }
    private fun select(id:String){selected=id;tiles.values.forEach{it.updateSemantics();it.invalidate()};onEditorChanged()}
    private fun resizeMenu(id:String){select(id);a.ui.dialogBuilder().setTitle("${title(id)} size").setItems(arrayOf("Small · 1 × 1","Medium · 2 × 1","Large · 2 × 2")){_,i->resize(WidgetSize.values()[i])}.setNegativeButton("Cancel",null).show()}
    fun themeChanged(){tiles.values.forEach{it.style();it.invalidate()};invalidate()}
    override fun onSizeChanged(w:Int,h:Int,oldw:Int,oldh:Int){super.onSizeChanged(w,h,oldw,oldh);if(w!=oldw)post{sync(false,candidate);requestLayout()}}
    private fun sync(animate:Boolean=true,preview:List<WidgetSlot>?=null){
        val layout=preview?:slots
        val rows=maxOf(2,(layout.maxOfOrNull{it.row+it.size.rows}?:2)+(if(editing)2 else 0)).coerceAtMost(WidgetLayout.ROWS)
        if(contentRows!=rows){contentRows=rows;requestLayout()}
        val removed=tiles.keys.filter{key->layout.none{it.id==key}}
        removed.forEach{removeView(tiles.remove(it))}
        layout.forEach{s->
            val tile=tiles.getOrPut(s.id){WidgetTile(s.id).also{addView(it)}}
            tile.slot=s
            val left=(s.column*cw).roundToInt();val top=(s.row*ch).roundToInt()
            val w=(s.size.columns*cw-gap).roundToInt().coerceAtLeast(1);val h=(s.size.rows*ch-gap).roundToInt().coerceAtLeast(1)
            val prior=tile.layoutParams as? LayoutParams
            val changed=prior==null || prior.width!=w || prior.height!=h || prior.leftMargin!=left || prior.topMargin!=top || tile.measuredWidth!=w || tile.measuredHeight!=h
            if(changed){
                val oldX=(prior?.leftMargin?:left)+tile.translationX
                val oldY=(prior?.topMargin?:top)+tile.translationY
                tile.layoutParams=LayoutParams(w,h).apply{leftMargin=left;topMargin=top}
                tile.settlePosition(oldX-left,oldY-top,animate && prior!=null && width>0 && isInTouchMode)
            }else if(!animate)tile.settlePosition(0f,0f,false)
            tile.alpha=if(dragId==s.id).25f else 1f
            tile.setLayerType(if(editing && active && visibleTile(tile) && ValueAnimator.areAnimatorsEnabled())View.LAYER_TYPE_HARDWARE else View.LAYER_TYPE_NONE,null)
            tile.updateSemantics();tile.invalidate()
        }
        update()
    }
    fun update(){
        if(editing && (RideService.live?.currentSpeed?:0f)>=5){cancel();a.toast("Editing closed because movement was detected")}
        tiles.values.forEach{if(visibleTile(it))it.update()}
    }
    private fun visibleTile(t:WidgetTile):Boolean {val y=scroll?.scrollY?:0;val top=t.slot.row*ch;return top<y+viewport && top+t.slot.size.rows*ch>y}
    private fun reveal(id:String){
        fun show(){slots.firstOrNull{it.id==id}?.let{scroll?.smoothScrollTo(0,(it.row*ch).toInt())}}
        if(isLayoutRequested)addOnLayoutChangeListener(object:OnLayoutChangeListener{
            override fun onLayoutChange(v:View,l:Int,t:Int,r:Int,b:Int,ol:Int,ot:Int,or:Int,ob:Int){removeOnLayoutChangeListener(this);post{show()}}
        })else post{show()}
    }
    private fun previewDrag(x:Float,y:Float){
        val id=dragId?:return;val base=dragBase?:return;val item=base.first{it.id==id}
        val column=((x-grabX)/cw).roundToInt().coerceIn(0,columns-item.size.columns)
        val row=((y-grabY)/ch).roundToInt().coerceIn(0,WidgetLayout.ROWS-item.size.rows)
        val key="$column:$row";if(key!=hoverCell){hoverCell=key;candidate=WidgetLayout.arrange(base,item.copy(column=column,row=row),columns);candidate?.let{sync(preview=it)}}
    }
    private fun handleDrag(e:DragEvent):Boolean {
        if(!editing)return false
        when(e.action){
            DragEvent.ACTION_DRAG_STARTED->{return e.localState is String && tiles.containsKey(e.localState as String)}
            DragEvent.ACTION_DRAG_LOCATION->{
                dragX=e.x;dragViewportY=e.y-(scroll?.scrollY?:0)
                previewDrag(e.x,e.y)
                val direction=when{dragViewportY<a.ui.dp(30)->-1;dragViewportY>viewport-a.ui.dp(30)->1;else->0}
                if(direction!=edgeDirection){edgeDirection=direction;removeCallbacks(edgeScroll);if(direction!=0)postDelayed(edgeScroll,32)}
            }
            DragEvent.ACTION_DROP->{candidate?.let{remember();drafts[profile]=it};return true}
            DragEvent.ACTION_DRAG_EXITED->{edgeDirection=0;removeCallbacks(edgeScroll)}
            DragEvent.ACTION_DRAG_ENDED->{edgeDirection=0;removeCallbacks(edgeScroll);dragId=null;dragBase=null;candidate=null;hoverCell="";sync(false);onEditorChanged()}
        };return true
    }
    fun suspendMotion(){active=false;stopMotion();tiles.values.forEach{it.stopArtwork()}}
    fun resumeMotion(){active=true;if(editing)startMotion()}
    fun wakeTiles():List<View> = tiles.values.filter{visibleTile(it)}.sortedWith(compareBy({it.top},{it.left}))
    private fun startMotion(){
        stopMotion();if(!active||!editing||!ValueAnimator.areAnimatorsEnabled())return
        // Cache each tile while rotating; release the GPU layers when editing ends.
        tiles.values.forEach{it.setLayerType(if(visibleTile(it))View.LAYER_TYPE_HARDWARE else View.LAYER_TYPE_NONE,null)}
        jitter=ValueAnimator.ofFloat(-.55f,.55f).apply{duration=260;repeatCount=ValueAnimator.INFINITE;repeatMode=ValueAnimator.REVERSE;addUpdateListener{val v=it.animatedValue as Float;tiles.values.forEachIndexed{i,t->val shown=visibleTile(t);val layer=if(shown)View.LAYER_TYPE_HARDWARE else View.LAYER_TYPE_NONE;if(t.layerType!=layer)t.setLayerType(layer,null);t.rotation=if(!shown||t.widgetId==dragId)0f else if(i%2==0)v else -v}};start()}
    }
    private fun stopMotion(){jitter?.cancel();jitter=null;tiles.values.forEach{it.rotation=0f;it.setLayerType(View.LAYER_TYPE_NONE,null)}}
    override fun onDetachedFromWindow(){stopMotion();removeCallbacks(edgeScroll);super.onDetachedFromWindow()}
    private fun title(id:String)=if(id.startsWith("app:"))a.appCatalog.label(id)else when(id){"maps"->"Google Maps";"osmand"->"OsmAnd+";"speed"->"Speedometer";"clock"->"Clock";"record"->"Ride recording";"weather"->"Weather";"nearby"->"Nearby";"trips"->"My rides";else->"Trip stats"}
    private inner class WidgetTile(val widgetId:String):RideButton(a){
        var slot=WidgetSlot(widgetId,WidgetSize.SMALL,0,0)
        private val pen=TextPaint(Paint.ANTI_ALIAS_FLAG)
        private val d=resources.displayMetrics.density
        private val sp=resources.displayMetrics.scaledDensity
        private var summary=""
        private var detail=""
        private var value="—"
        private var displayTitle=title(widgetId)
        private var downX=0f;private var downY=0f
        private var localDownX=0f;private var localDownY=0f
        private val medium=Typeface.create("sans-serif-medium",Typeface.NORMAL)
        private var ignoreEditUp=false
        private var art:Drawable?=null
        private val clockFace=if(widgetId=="clock")ClockFace(this)else null
        private val mapBackdrop=if(widgetId=="maps")MapBackdrop(this)else null
        init {
            text=title(widgetId);contentDescription=text;minWidth=0;minimumWidth=0;minHeight=0;minimumHeight=0;setPadding(0,0,0,0)
            try{val pkg=when(widgetId){"maps"->"com.google.android.apps.maps";"osmand"->"net.osmand.plus";else->widgetId.takeIf{it.startsWith("app:")}?.removePrefix("app:")};if(pkg!=null)art=a.packageManager.getApplicationIcon(pkg)}catch(_:Exception){}
            clockFace?.update(a.prefs.getString("clockStyle","dial")=="split")
            style()
            setOnClickListener{if(editing)select(widgetId) else onAction(widgetId)}
            setOnLongClickListener{
                if(widgetId=="clock" && !editing){
                    a.ui.dialogBuilder().setTitle("Clock").setItems(arrayOf("Clock style","Move or resize")){_,index->if(index==0)a.clockOptions()else{beginEdit();if(editing)select(widgetId)}}.setNegativeButton("Close",null).show()
                }else{if(!editing){beginEdit();ignoreEditUp=editing};if(editing){parent.requestDisallowInterceptTouchEvent(true);select(widgetId)}};true
            }
        }
        fun update(){
            if(clockFace!=null){
                val day=a.isDayTheme()
                fun saved(hour:Boolean):Int?{val key=ClockColors.key(day,hour);return if(a.prefs.contains(key))a.prefs.getInt(key,0)else null}
                if(clockFace.setColors(saved(true),saved(false)))invalidate()
            }
            if(clockFace?.update(a.prefs.getString("clockStyle","dial")=="split")==true)invalidate()
            val s=RideService.live
            val nextTitle=if(widgetId=="record")when{ s?.paused==true->"Resume ride";s?.recording==true->"Pause ride";else->"Start ride" }else title(widgetId)
            val nextValue=if(widgetId=="speed")s?.currentSpeed?.let{String.format(Locale.US,"%.0f",it)}?:"—" else ""
            val nextSummary=when(widgetId){"speed"->"km/h";"weather"->weatherSummary;"record","stats"->if(s?.recording==true)String.format(Locale.US,"%.1f km · %02d:%02d",s.distance/1000,s.durationMs/60000,(s.durationMs/1000)%60)else if(widgetId=="record")"Record your route" else "No active ride";"maps","osmand"->"";"nearby"->"Fuel · food · repair";else->if(widgetId.startsWith("app:"))"" else "Saved rides & GPX"}
            val nextDetail=when(widgetId){"speed","stats"->if(s?.recording==true)String.format(Locale.US,"MAX %.0f     AVG %.0f",s.maxSpeed,TripMath.averageKmh(s.distance,s.movingMs))else "";"weather"->weatherDetail;"record"->if(s?.paused==true)"Paused · distance held" else "Tap to ${if(s?.recording==true)"pause" else "record"}";"maps","osmand"->"";else->"Tap to open"}
            if(displayTitle!=nextTitle||value!=nextValue||summary!=nextSummary||detail!=nextDetail){displayTitle=nextTitle;value=nextValue;summary=nextSummary;detail=nextDetail;invalidate()}
            updateSemantics()
        }
        fun stopArtwork(){clockFace?.stop();mapBackdrop?.stop()}
        override fun setPressed(pressed:Boolean){super.setPressed(pressed);if(isAttachedToWindow)mapBackdrop?.press(pressed)}
        override fun onDetachedFromWindow(){stopArtwork();super.onDetachedFromWindow()}
        fun style(){
            a.ui.styleButton(this,widgetId=="maps")
            if(widgetId=="clock"){
                background=a.ui.shape(if(a.isDayTheme())Color.WHITE else Color.rgb(13,18,22))
            }
            if(widgetId=="record"){
                val p=a.ui.p
                background=android.graphics.drawable.StateListDrawable().apply{
                    addState(intArrayOf(android.R.attr.state_pressed),a.ui.shape(p.pressed))
                    addState(intArrayOf(android.R.attr.state_focused),a.ui.shape(p.successSurface,p.success))
                    addState(intArrayOf(),a.ui.shape(p.successSurface))
                }
            }
            if(widgetId=="speed"){
                background=android.graphics.drawable.StateListDrawable().apply{
                    addState(intArrayOf(android.R.attr.state_pressed),a.ui.shape(Color.rgb(35,61,76)))
                    addState(intArrayOf(),a.ui.shape(Color.rgb(17,36,49)))
                }
                setTextColor(Color.rgb(243,249,252))
            }
        }
        fun updateSemantics(){
            isSelected=editing && selected==widgetId
            val description=if(widgetId=="clock")clockFace!!.description+if(editing)". Editing; resize and move actions available" else "" else "$displayTitle. ${if(widgetId=="speed")"${if(value=="—")"GPS unavailable" else "$value kilometres per hour"}. " else ""}$summary. $detail. ${if(editing)"${if(isSelected)"Selected. " else ""}Editing. Activate to select. Resize and move actions available." else ""}"
            if(contentDescription!=description)contentDescription=description
        }
        override fun onInitializeAccessibilityNodeInfo(info:AccessibilityNodeInfo){
            super.onInitializeAccessibilityNodeInfo(info)
            if(editing){
                for((id,label)in listOf(0x01010001 to "Resize widget",0x01010002 to "Move widget",0x01010003 to "Remove from home"))info.addAction(AccessibilityNodeInfo.AccessibilityAction(id,label))
            }
        }
        override fun performAccessibilityAction(action:Int,args:Bundle?):Boolean {
            if(editing)when(action){
                0x01010001->{resizeMenu(widgetId);return true}
                0x01010002->{select(widgetId);moveSelected();return true}
                0x01010003->{remove(widgetId);return true}
            }
            return super.performAccessibilityAction(action,args)
        }
        override fun onTouchEvent(e:android.view.MotionEvent):Boolean {
            if(e.actionMasked==android.view.MotionEvent.ACTION_DOWN){downX=e.rawX;downY=e.rawY;localDownX=e.x;localDownY=e.y;ignoreEditUp=false;if(editing)parent.requestDisallowInterceptTouchEvent(true)}
            if(!editing)return super.onTouchEvent(e)
            when(e.actionMasked){
                android.view.MotionEvent.ACTION_DOWN->{ignoreEditUp=false;downX=e.rawX;downY=e.rawY;return true}
                android.view.MotionEvent.ACTION_MOVE->{
                    if(dragId==null && hypot(e.rawX-downX,e.rawY-downY)>a.ui.dp(10)){
                        select(widgetId);dragId=widgetId;dragBase=slots.toList();candidate=null;hoverCell="";rotation=0f
                        grabX=localDownX.coerceIn(0f,width.toFloat());grabY=localDownY.coerceIn(0f,height.toFloat())
                        val shadow=object:View.DragShadowBuilder(this){override fun onProvideShadowMetrics(size:Point,touch:Point){size.set(width,height);touch.set(grabX.roundToInt(),grabY.roundToInt())}}
                        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS)
                        if(!startDragAndDrop(ClipData.newPlainText("RideOS widget",widgetId),shadow,widgetId,0)){dragId=null;dragBase=null}else alpha=.25f
                    };return true
                }
                android.view.MotionEvent.ACTION_UP->{isPressed=false;if(ignoreEditUp){ignoreEditUp=false;return true};if(dragId==null){if(e.x<44*d&&e.y<44*d)remove(widgetId)else if(e.x>width-44*d&&e.y>height-44*d)resizeMenu(widgetId)else performClick()};return true}
                android.view.MotionEvent.ACTION_CANCEL->{isPressed=false;return true}
            };return true
        }
        override fun onDraw(c:Canvas){
            val large=slot.size==WidgetSize.LARGE;val small=slot.size==WidgetSize.SMALL
            val speed=widgetId=="speed"
            val fg=currentTextColor
            val muted=if(speed)Color.rgb(167,195,210)else a.ui.p.muted
            val accent=when{speed->Color.rgb(119,222,199);widgetId=="record"->a.ui.p.success;else->a.ui.p.accent}
            val inset=if(small)12*d else 18*d
            val top=if(editing)30*d else if(speed)16*d else 14*d
            val available=(width-2*inset).coerceAtLeast(1f)
            fun words(t:String,y:Float,size:Float,color:Int=fg,bold:Boolean=false,fit:Boolean=false):Float {
                pen.color=color;pen.style=Paint.Style.FILL;pen.textSize=size*sp;pen.typeface=if(bold)medium else Typeface.DEFAULT
                if(fit && pen.measureText(t)>available)pen.textSize*=available/pen.measureText(t)
                val baseline=y-pen.ascent()
                c.drawText(if(fit)t else TextUtils.ellipsize(t,pen,available,TextUtils.TruncateAt.END).toString(),inset,baseline,pen)
                return baseline+pen.descent()
            }
            if(widgetId=="clock"){
                clockFace!!.draw(c,width.toFloat(),height.toFloat(),a.isDayTheme(),editing,small)
            }else if(widgetId=="maps"){
                mapBackdrop!!.draw(c,width.toFloat(),height.toFloat(),a.isDayTheme())
                val labelY=maxOf(if(editing)35*d else 8*d,height-(if(small)35 else 42)*sp)
                words(if(small)"Maps" else "Google Maps",labelY,if(small)16f else 20f,fg,true,true)
            }else if(speed && !small){
                var y=words("GPS SPEED",top,10f,muted,true)+4*d
                val recording=RideService.live?.recording==true
                val footerHeight=if(large && recording)54*sp else 0f
                val numberSize=minOf(if(large)84f else 48f,((height-y-footerHeight-29*sp)/sp).coerceAtLeast(22f))
                y=words(value,y,numberSize,fg,true,true)
                words("km/h",y+2*d,12f,accent)
                if(large && recording){
                    val footer=height-48*sp
                    pen.color=Color.rgb(48,73,88);pen.strokeWidth=d;c.drawLine(inset,footer-10*d,width-inset,footer-10*d,pen)
                    words(detail,footer,10f,accent,true)
                    words(String.format(Locale.US,"Trip %.1f km",RideService.live!!.distance/1000),footer+20*sp,12f,muted)
                }
            }else{
                val icon=(if(art!=null)30 else 25)*d
                val well=icon+10*d
                pen.color=a.ui.p.raised;pen.style=Paint.Style.FILL
                if(art==null && widgetId!="record")c.drawRoundRect(inset,top,inset+well,top+well,12*d,12*d,pen)
                c.save();c.translate(inset+5*d,top+5*d)
                if(art!=null){art!!.setBounds(0,0,icon.toInt(),icon.toInt());art!!.draw(c)}else{c.scale(icon/24,icon/24);Symbols.draw(context,c,when(widgetId){"record"->if(RideService.live?.recording==true&&RideService.live?.paused!=true)"pause" else "play";"weather"->"cloud";"trips","stats"->"trips";"nearby"->"nearby";"speed"->"speed";else->"map"},accent)}
                c.restore()
                val compactTitle=when(widgetId){"maps"->"Maps";"record"->when{RideService.live?.paused==true->"Resume";RideService.live?.recording==true->"Pause";else->"Record"};else->displayTitle}
                val titleY=if(small)top+well+5*d else maxOf(top+well+4*d, height-(if(large)78 else if(summary.isNotEmpty())48 else 34)*sp)
                val y=words(if(small&&speed)"$value km/h" else if(small)compactTitle else displayTitle,titleY,if(small)12f else 17f,fg,true,small&&speed)
                if(!small && !editing && y+19*sp<height-8*d && !widgetId.startsWith("app:"))words(summary,y+3*d,11f,muted)
                if(large)words(detail,height-32*sp,12f,muted)
            }
            if(editing){
                pen.style=Paint.Style.STROKE;pen.strokeWidth=2*d;pen.color=if(selected==widgetId)a.ui.p.accent else a.ui.p.border
                c.drawRoundRect(2*d,2*d,width-2*d,height-2*d,19*d,19*d,pen)
                pen.style=Paint.Style.FILL;pen.color=a.ui.p.ink;c.drawCircle(15*d,15*d,10*d,pen);pen.color=a.ui.p.surface;pen.strokeWidth=2*d;c.drawLine(10*d,15*d,20*d,15*d,pen)
                pen.color=a.ui.p.accent;pen.strokeWidth=2*d;c.drawLine(width-23*d,height-12*d,width-12*d,height-23*d,pen);c.drawLine(width-16*d,height-10*d,width-10*d,height-16*d,pen)
            }
        }
    }
}
