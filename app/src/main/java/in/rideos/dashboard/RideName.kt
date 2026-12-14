package `in`.rideos.dashboard

object RideName {
    fun clean(value:String):String {
        val singleLine=value.replace(Regex("[\\p{Cntrl}\\s]+")," ").trim()
        val count=singleLine.codePointCount(0,singleLine.length)
        return if(count<=60)singleLine else singleLine.substring(0,singleLine.offsetByCodePoints(0,60)).trimEnd()
    }
}
