package `in`.rideos.dashboard
import org.junit.Assert.*
import org.junit.Test
class WidgetLayoutTest {
    @Test fun clockMigrationKeepsEveryPositionAndSize(){
        val old=WidgetLayout.preset("cockpit").map{if(it.id=="clock")it.copy(id="speed",size=WidgetSize.SMALL)else it}
        val withApp=WidgetLayout.append(old,"app:com.android.chrome")!!
        val migrated=WidgetLayout.withClock(withApp)!!
        assertEquals(withApp.first().copy(id="clock"),migrated.first())
        assertEquals(withApp.drop(1),migrated.drop(1))
        assertEquals(migrated,WidgetLayout.withClock(migrated))
    }

    @Test fun resetRestoresCoreAndKeepsAddedAppsBelowIt(){
        var original=WidgetLayout.preset("cockpit")
        original=WidgetLayout.arrange(original,original.first().copy(size=WidgetSize.SMALL,column=5,row=7))!!
        original=WidgetLayout.append(original,"app:com.android.chrome",WidgetSize.LARGE)!!
        original=WidgetLayout.append(original,"weather",WidgetSize.SMALL)!!
        val reset=WidgetLayout.resetCockpit(original)!!
        assertEquals(WidgetLayout.preset("cockpit"),reset.take(5))
        assertEquals(original.map{it.id}.toSet(),reset.map{it.id}.toSet())
        assertTrue(reset.drop(5).all{it.row>=2})
        assertEquals(WidgetSize.LARGE,reset.first{it.id=="app:com.android.chrome"}.size)
        assertTrue(WidgetLayout.valid(reset))
        assertEquals(reset,WidgetLayout.resetCockpit(reset))
    }
    @Test fun resetRestoresRemovedCoreWithoutDuplicatingApps(){
        val old=listOf(WidgetSlot("maps",WidgetSize.SMALL,0,9),WidgetSlot("app:com.android.vending",WidgetSize.MEDIUM,2,9))
        val reset=WidgetLayout.resetCockpit(old)!!
        assertEquals(6,reset.size)
        assertEquals(WidgetLayout.preset("cockpit"),reset.take(5))
        assertEquals(2,reset.last().row)
        assertTrue(WidgetLayout.valid(reset))
    }
    @Test fun resetRefusesCapacityOverflowInsteadOfLosingApps(){
        var full=emptyList<WidgetSlot>()
        for(i in 0 until WidgetLayout.MAX_WIDGETS)full=WidgetLayout.append(full,"app:com.example.app$i")!!
        assertNull(WidgetLayout.resetCockpit(full))
        assertEquals(WidgetLayout.MAX_WIDGETS,full.size)
    }
    @Test fun presetsFitAndKeepCoreApps(){for(n in listOf("touring","cockpit")){val s=WidgetLayout.preset(n);assertTrue(WidgetLayout.valid(s));assertTrue(s.map{it.id}.containsAll(listOf("maps",if(n=="cockpit")"clock" else "speed","osmand")))}}
    @Test fun movingIntoOccupiedCellsReflowsWithoutLoss(){val s=WidgetLayout.preset("touring");val moved=WidgetLayout.arrange(s,s[0].copy(column=4,row=1))!!;assertTrue(WidgetLayout.valid(moved));assertEquals(s.map{it.id}.toSet(),moved.map{it.id}.toSet());assertEquals(4,moved.first{it.id=="maps"}.column)}
    @Test fun largerResizeGrowsDrawerWithoutDeletingWidgets(){val s=WidgetLayout.preset("touring");val grown=WidgetLayout.arrange(s,s[1].copy(size=WidgetSize.LARGE,row=0))!!;assertTrue(WidgetLayout.valid(grown));assertEquals(s.map{it.id}.toSet(),grown.map{it.id}.toSet());assertTrue(grown.any{it.row>=2})}
    @Test fun shrinkThenGrowPreservesEveryWidget(){var s=WidgetLayout.preset("touring");for(id in listOf("maps","nearby"))s=WidgetLayout.arrange(s,s.first{it.id==id}.copy(size=WidgetSize.SMALL))!!;s=WidgetLayout.arrange(s,s.first{it.id=="speed"}.copy(size=WidgetSize.LARGE,row=0))!!;assertTrue(WidgetLayout.valid(s));assertEquals(6,s.size)}
    @Test fun invalidPersistedLayoutsRejected(){val s=WidgetLayout.preset("touring");assertFalse(WidgetLayout.valid(s+s[0]));assertFalse(WidgetLayout.valid(listOf(s[0].copy(column=6))));assertFalse(WidgetLayout.valid(listOf(s[0].copy(id="carplay"))))}
    @Test fun everyPresetWidgetCanMoveToEveryFittingAnchor(){for(name in listOf("touring","cockpit")){val s=WidgetLayout.preset(name);for(w in s)for(y in 0..1)for(x in 0..5){val r=WidgetLayout.arrange(s,w.copy(column=x,row=y))?:continue;assertTrue(WidgetLayout.valid(r));assertEquals(s.size,r.size)}}}
    @Test fun appRowsAppendWithoutChangingExistingWidgets(){val s=WidgetLayout.preset("touring");var all=s;for(id in listOf("app:com.android.vending","app:com.android.chrome","app:com.google.android.youtube"))all=WidgetLayout.append(all,id)!!;assertEquals(s,all.take(s.size));assertEquals(listOf(2,2,2),all.drop(s.size).map{it.row});assertTrue(WidgetLayout.valid(all))}
    @Test fun rowsBeyondIntegerBitMaskRemainIndependent(){val a=WidgetSlot("maps",WidgetSize.MEDIUM,0,0);val b=WidgetSlot("app:com.example.reader",WidgetSize.MEDIUM,0,32);assertTrue(WidgetLayout.valid(listOf(a,b)));assertFalse(WidgetLayout.valid(listOf(a,b.copy(row=0))))}
    @Test fun drawerCapacityAndInvalidIdsAreBounded(){var s=emptyList<WidgetSlot>();for(i in 0 until WidgetLayout.MAX_WIDGETS)s=WidgetLayout.append(s,"app:com.example.app$i")!!;assertTrue(WidgetLayout.valid(s));assertNull(WidgetLayout.append(s,"app:com.example.extra"));assertFalse(WidgetLayout.known("app:../../etc"));assertNull(WidgetLayout.arrange(s,s.first().copy(row=WidgetLayout.ROWS)))}
    @Test fun movingBetweenDistantRowsPreservesOtherPositions(){val s=WidgetLayout.preset("touring");val withApp=WidgetLayout.append(s,"app:com.android.chrome")!!;val moved=WidgetLayout.arrange(withApp,withApp.last().copy(row=12))!!;assertEquals(s,moved.take(s.size));assertEquals(12,moved.last().row);assertTrue(WidgetLayout.valid(moved))}
}
