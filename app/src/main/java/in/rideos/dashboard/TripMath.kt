package `in`.rideos.dashboard

/** Reject coarse, stale and implausible jumps. GPS distance is not odometer-grade. */
object TripMath {
    fun accept(accuracy: Float, ageMs: Long, deltaSeconds: Double, distanceMeters: Float): Boolean =
        accuracy in 0f..30f && ageMs in 0..10000 && deltaSeconds > 0 && deltaSeconds <= 30 &&
            distanceMeters >= 0 && distanceMeters / deltaSeconds <= 70
    fun speedKmh(mps: Float, uncertainty: Float): Float? =
        if (mps.isFinite() && mps in 0f..70f && uncertainty in 0f..3f) mps * 3.6f else null
    fun averageKmh(meters: Double, movingMillis: Long): Double =
        if (movingMillis > 0) meters / movingMillis * 3600.0 else 0.0
    /** Integrate reported GPS speed; short-interval position jitter must not add distance. */
    fun movingMeters(previousKmh: Float?, currentKmh: Float?, seconds: Double): Double {
        if(previousKmh==null || currentKmh==null || !seconds.isFinite() || seconds<=0 || seconds>30) return 0.0
        if(!previousKmh.isFinite() || !currentKmh.isFinite() || previousKmh !in 3f..252f || currentKmh !in 3f..252f) return 0.0
        return (previousKmh.toDouble()+currentKmh)/2/3.6*seconds
    }
}
