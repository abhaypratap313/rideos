package `in`.rideos.dashboard

import org.junit.Assert.*
import org.junit.Test

class PowerPolicyTest {
    @Test fun manuallyPreparedScreenWakesWithoutGpsOrAutomation(){assertTrue(PowerPolicy.canWakeOnPower(false,true,false,null))}
    @Test fun manualWakeReturnsEvenIfARecordingStillHasMovingSpeed(){assertTrue(PowerPolicy.canWakeOnPower(true,true,false,40f))}
    @Test fun ordinaryPowerDoesNotWakeWhenAutomationDisabled(){assertFalse(PowerPolicy.canWakeOnPower(false,false,false,0f))}
    @Test fun phoneModeAndAutomaticMovingGuardRemain(){assertFalse(PowerPolicy.canWakeOnPower(true,true,true,0f));assertFalse(PowerPolicy.canWakeOnPower(true,false,false,40f))}
    @Test fun looseCableDuringRideMustNotBlankNavigation() { assertFalse(PowerPolicy.canStandby(60f)) }
    @Test fun lostGpsMustNotBeTreatedAsStopped() {
        assertFalse(PowerPolicy.canStandby(null))
        assertFalse(PowerPolicy.canStandby(Float.NaN))
    }
    @Test fun validStationaryFixAllowsStandby() { assertTrue(PowerPolicy.canStandby(0f)) }
    @Test fun reconnectDuringMotionDoesNotCoverNavigation(){assertFalse(PowerPolicy.canShowWake(40f));assertTrue(PowerPolicy.canShowWake(0f));assertTrue(PowerPolicy.canShowWake(null))}
    @Test fun slowMovingBikeIsNotStationary(){assertFalse(PowerPolicy.canStandby(2f));assertFalse(PowerPolicy.canStandby(5f));assertTrue(PowerPolicy.canStandby(1f))}
    @Test fun immediateSleepRequiresFreshStationaryFix(){
        assertTrue(PowerPolicy.canSleep(false,true,false,0f,500))
        assertFalse(PowerPolicy.canSleep(false,true,false,0f,3001))
        assertFalse(PowerPolicy.canSleep(false,true,false,0f,-1))
        assertFalse(PowerPolicy.canSleep(false,true,false,null,0))
    }
    @Test fun powerReturnOrPhoneModeCancelsSleep(){
        assertFalse(PowerPolicy.canSleep(true,true,false,0f,0))
        assertFalse(PowerPolicy.canSleep(false,true,true,0f,0))
        assertFalse(PowerPolicy.canSleep(false,false,false,0f,0))
    }
}
