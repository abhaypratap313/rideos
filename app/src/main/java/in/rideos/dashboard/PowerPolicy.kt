package `in`.rideos.dashboard

object PowerPolicy {
    fun canWakeOnPower(automation:Boolean,manualStandby:Boolean,phoneMode:Boolean,speedKmh:Float?):Boolean =
        !phoneMode && (manualStandby || automation && canShowWake(speedKmh))
    fun canShowWake(speedKmh:Float?):Boolean = speedKmh==null || !speedKmh.isFinite() || speedKmh<=1f
    fun canStandby(speedKmh: Float?): Boolean = speedKmh != null && speedKmh.isFinite() && speedKmh in 0f..1f
    fun canSleep(plugged:Boolean,automation:Boolean,phoneMode:Boolean,speedKmh:Float?,ageMs:Long):Boolean =
        !plugged && automation && !phoneMode && ageMs in 0..3000 && canStandby(speedKmh)
}
