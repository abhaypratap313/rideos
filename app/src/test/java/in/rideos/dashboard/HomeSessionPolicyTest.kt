package `in`.rideos.dashboard

import org.junit.Assert.*
import org.junit.Test

class HomeSessionPolicyTest{
    private val launcher="com.oppo.launcher/.Launcher"
    @Test fun phoneModeSurvivesProcessRestartInSameBoot(){assertEquals(launcher,HomeSessionPolicy.target(launcher,12,12,setOf(launcher)))}
    @Test fun rebootReturnsToRideOS(){assertNull(HomeSessionPolicy.target(launcher,12,13,setOf(launcher)))}
    @Test fun missingLauncherAndUnknownBootFailBackToRideOS(){
        assertNull(HomeSessionPolicy.target(launcher,12,12,emptySet()))
        assertNull(HomeSessionPolicy.target(launcher,-1,-1,setOf(launcher)))
        assertNull(HomeSessionPolicy.target(null,12,12,setOf(launcher)))
    }
    @Test fun floatingButtonFitsBothOrientationsAndEdges(){
        for((w,h) in listOf(720 to 1520,1520 to 720))for(horizontal in listOf(0f,.5f,1f))for(f in listOf(-1f,0f,.5f,1f,2f,Float.NaN)){
            val(x,y)=FloatingPlacement.position(w,h,96,12,56,56,horizontal,f)
            assertTrue(x>=0);assertTrue(x+96<=w);assertTrue(y>=56);assertTrue(y+96<=h-56)
        }
    }
    @Test fun dragPositionIsProportionalAfterRotation(){
        val portrait=FloatingPlacement.position(720,1520,96,12,56,56,.5f,.5f)
        val landscape=FloatingPlacement.position(1520,720,96,12,56,56,.5f,.5f)
        assertEquals(360,portrait.first+48);assertEquals(760,landscape.first+48)
        assertEquals(760,portrait.second+48);assertEquals(360,landscape.second+48)
    }
}
