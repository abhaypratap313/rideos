package `in`.rideos.dashboard

/** The number remains exact above the dial range; only the pointer stops at the last tick. */
object SpeedDialMath {
    const val MAX=140f
    fun valid(speed:Float?):Float?=speed?.takeIf{it.isFinite() && it>=0f}
    fun angle(speed:Float):Float=-135f+speed.coerceIn(0f,MAX)/MAX*270f
}
