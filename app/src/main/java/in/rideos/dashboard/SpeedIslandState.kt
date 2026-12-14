package `in`.rideos.dashboard

/** Visibility only: never changes GPS samples, recording or speed calculations. */
class SpeedIslandState {
    var expanded=false
        private set
    private var movingSince:Long?=null
    private var stoppedSince:Long?=null
    private var lastUpdate:Long?=null
    fun update(speed:Float?,now:Long):Boolean {
        // A background/stale-sample gap cannot count as sustained motion or stopping.
        if(lastUpdate?.let{now<it || now-it>2500}==true)resetTiming()
        lastUpdate=now
        val valid=SpeedDialMath.valid(speed)
        if(valid==null){movingSince=null;stoppedSince=null;return expanded}
        if(!expanded){
            stoppedSince=null
            if(valid>=4f){
                if(movingSince==null)movingSince=now
                if(now-movingSince!!>=1000){expanded=true;movingSince=null}
            }else movingSince=null
        }else{
            movingSince=null
            if(valid<=2f){
                if(stoppedSince==null)stoppedSince=now
                if(now-stoppedSince!!>=5000){expanded=false;stoppedSince=null}
            }else stoppedSince=null
        }
        return expanded
    }
    fun resetTiming(){movingSince=null;stoppedSince=null;lastUpdate=null}
}
