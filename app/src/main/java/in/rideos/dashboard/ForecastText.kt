package `in`.rideos.dashboard

object ForecastText {
    fun age(fetched:Long,now:Long):String {
        if(fetched<=0L)return "age unknown"
        if(fetched>now+60000L)return "check device clock"
        val minutes=((now-fetched).coerceAtLeast(0)/60000)
        return when {
            minutes<1->"just now"
            minutes<60->"$minutes min old"
            minutes<1440->"${minutes/60} h old"
            else->"${minutes/1440} d old · refresh recommended"
        }
    }
}
