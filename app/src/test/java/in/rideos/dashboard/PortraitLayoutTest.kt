package `in`.rideos.dashboard

import org.junit.Assert.*
import org.junit.Test

class PortraitLayoutTest{
    @Test fun portraitPacksCockpitWithoutChangingLandscape(){
        val landscape=WidgetLayout.preset("cockpit")
        val original=landscape.toList()
        val portrait=WidgetLayout.reflow(landscape,4)!!
        assertTrue(WidgetLayout.valid(portrait,4))
        assertEquals(original,landscape)
        assertEquals(landscape.map{it.id}.toSet(),portrait.map{it.id}.toSet())
        assertEquals(WidgetSize.LARGE,portrait.first{it.id=="clock"}.size)
        assertTrue(portrait.all{it.column+it.size.columns<=4})
    }
    @Test fun portraitMovesAndResizesStayWithinFourColumns(){
        val p=WidgetLayout.reflow(WidgetLayout.preset("cockpit"),4)!!
        val map=p.first{it.id=="maps"}
        assertNull(WidgetLayout.arrange(p,map.copy(column=3),4))
        val resized=WidgetLayout.arrange(p,map.copy(size=WidgetSize.LARGE),4)!!
        assertTrue(WidgetLayout.valid(resized,4))
        assertEquals(p.size,resized.size)
    }
    @Test fun appsAreSharedButOtherOrientationPositionsAreRetained(){
        val landscape=WidgetLayout.preset("cockpit")
        val portrait=WidgetLayout.reflow(landscape,4)!!
        val changed=WidgetLayout.append(portrait.filter{it.id!="nearby"},"app:com.android.chrome",columns=4)!!
        val shared=WidgetLayout.reconcile(landscape,changed,6)!!
        assertFalse(shared.any{it.id=="nearby"})
        assertTrue(shared.any{it.id=="app:com.android.chrome"})
        for(s in landscape.filter{it.id!="nearby"})assertEquals(s,shared.first{it.id==s.id})
    }
    @Test fun manyAppsRemainReachableInPortrait(){
        var p=WidgetLayout.reflow(WidgetLayout.preset("cockpit"),4)!!
        repeat(60){p=WidgetLayout.append(p,"app:com.example.app$it",columns=4)!!}
        assertTrue(WidgetLayout.valid(p,4));assertEquals(65,p.size)
    }
}
