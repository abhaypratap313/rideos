package `in`.rideos.dashboard

/** Monotonic session duration excludes explicit pauses; wall start is kept separately for exports. */
class RideClock {
    private var started=0L
    private var pausedAt:Long?=null
    private var excluded=0L
    val paused get()=pausedAt!=null
    fun start(now:Long){started=now;pausedAt=null;excluded=0}
    fun pause(now:Long){if(pausedAt==null)pausedAt=now}
    fun resume(now:Long){pausedAt?.let{excluded+=(now-it).coerceAtLeast(0)};pausedAt=null}
    fun elapsed(now:Long)=((pausedAt?:now)-started-excluded).coerceAtLeast(0)
}
