package `in`.rideos.dashboard

enum class WidgetSize(val columns:Int,val rows:Int){SMALL(1,1),MEDIUM(2,1),LARGE(2,2)}
data class WidgetSlot(val id:String,val size:WidgetSize,val column:Int,val row:Int)

/** Bounded scrolling grid. Existing non-colliding tiles keep their positions. */
object WidgetLayout {
    val ids=setOf("maps","osmand","clock","speed","record","weather","nearby","trips","stats")
    const val COLUMNS=6
    const val ROWS=64
    const val MAX_WIDGETS=120
    fun known(id:String)=id in ids || (id.startsWith("app:") && id.removePrefix("app:").matches(Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+")))
    private fun inside(s:WidgetSlot,columns:Int=COLUMNS)=s.column>=0 && s.row>=0 && s.column+s.size.columns<=columns && s.row+s.size.rows<=ROWS
    private fun cells(s:WidgetSlot)=(s.row until s.row+s.size.rows).flatMap{y->(s.column until s.column+s.size.columns).map{x->y*COLUMNS+x}}
    fun valid(slots:List<WidgetSlot>,columns:Int=COLUMNS):Boolean {
        if(columns !in 2..COLUMNS)return false
        if(slots.size>MAX_WIDGETS || slots.map{it.id}.distinct().size!=slots.size)return false
        val used=BooleanArray(COLUMNS*ROWS)
        for(s in slots){if(!known(s.id)||!inside(s,columns))return false;for(c in cells(s)){if(used[c])return false;used[c]=true}}
        return true
    }
    fun arrange(slots:List<WidgetSlot>,anchor:WidgetSlot,columns:Int=COLUMNS):List<WidgetSlot>? {
        if(!valid(slots,columns)||!known(anchor.id)||!inside(anchor,columns))return null
        if(slots.none{it.id==anchor.id} && slots.size>=MAX_WIDGETS)return null
        val used=BooleanArray(COLUMNS*ROWS)
        val placed=mutableMapOf<String,WidgetSlot>()
        fun fits(s:WidgetSlot)=inside(s,columns)&&cells(s).none{used[it]}
        fun put(s:WidgetSlot){placed[s.id]=s;cells(s).forEach{used[it]=true}}
        put(anchor)
        val displaced=mutableListOf<WidgetSlot>()
        for(s in slots.filter{it.id!=anchor.id}){if(fits(s))put(s)else displaced.add(s)}
        for(s in displaced.sortedByDescending{it.size.columns*it.size.rows}){
            var found:WidgetSlot?=null
            search@for(y in 0 until ROWS)for(x in 0 until columns){val candidate=s.copy(column=x,row=y);if(fits(candidate)){found=candidate;break@search}}
            put(found?:return null)
        }
        return (slots.map{it.id}+anchor.id).distinct().map{placed.getValue(it)}
    }
    fun append(slots:List<WidgetSlot>,id:String,size:WidgetSize=WidgetSize.MEDIUM,columns:Int=COLUMNS):List<WidgetSlot>? {
        if(!known(id)||!valid(slots,columns)||slots.size>=MAX_WIDGETS||slots.any{it.id==id})return null
        val start=(slots.maxOfOrNull{it.row+it.size.rows}?:1)-1
        for(y in start until ROWS)for(x in 0 until columns){val candidate=WidgetSlot(id,size,x,y);if(valid(slots+candidate,columns))return slots+candidate}
        return null
    }
    /** Pack a new orientation without mutating the owner's original arrangement. */
    fun reflow(slots:List<WidgetSlot>,columns:Int):List<WidgetSlot>?{
        if(!valid(slots)||columns !in 2..COLUMNS)return null
        val result=mutableListOf<WidgetSlot>()
        for(s in slots.sortedWith(compareBy<WidgetSlot>{it.row}.thenBy{it.column})){
            var found:WidgetSlot?=null
            search@for(y in 0 until ROWS)for(x in 0 until columns){
                val candidate=s.copy(column=x,row=y)
                if(valid(result+candidate,columns)){found=candidate;break@search}
            }
            result.add(found?:return null)
        }
        return result
    }
    /** Share installed tile membership, while preserving each orientation's positions. */
    fun reconcile(target:List<WidgetSlot>,source:List<WidgetSlot>,columns:Int):List<WidgetSlot>?{
        var result=target.filter{t->source.any{it.id==t.id}}
        for(s in source)if(result.none{it.id==s.id})result=append(result,s.id,s.size,columns)?:return null
        return result.takeIf{valid(it,columns)}
    }
    /** Restore core positions while retaining added tiles, in order, below the cockpit. */
    fun withClock(existing:List<WidgetSlot>):List<WidgetSlot>? {
        if(!valid(existing))return null
        if(existing.any{it.id=="clock"})return existing
        if(existing.any{it.id=="speed"})return existing.map{if(it.id=="speed")it.copy(id="clock")else it}
        return append(existing,"clock",WidgetSize.LARGE)
    }
    fun resetCockpit(existing:List<WidgetSlot>):List<WidgetSlot>? {
        if(!valid(existing))return null
        var result=preset("cockpit")
        val core=result.map{it.id}.toSet()
        for(tile in existing.filter{it.id !in core})result=append(result,tile.id,tile.size)?:return null
        return result
    }
    fun preset(name:String)=if(name=="cockpit")listOf(
        WidgetSlot("clock",WidgetSize.LARGE,0,0),WidgetSlot("maps",WidgetSize.MEDIUM,2,0),WidgetSlot("osmand",WidgetSize.MEDIUM,4,0),
        WidgetSlot("record",WidgetSize.MEDIUM,2,1),WidgetSlot("nearby",WidgetSize.MEDIUM,4,1)
    )else listOf(
        WidgetSlot("maps",WidgetSize.MEDIUM,0,0),WidgetSlot("speed",WidgetSize.MEDIUM,0,1),WidgetSlot("osmand",WidgetSize.MEDIUM,2,0),
        WidgetSlot("record",WidgetSize.MEDIUM,4,0),WidgetSlot("weather",WidgetSize.MEDIUM,2,1),WidgetSlot("nearby",WidgetSize.MEDIUM,4,1)
    )
}
