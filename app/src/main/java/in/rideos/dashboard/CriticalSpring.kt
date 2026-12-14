package `in`.rideos.dashboard

import kotlin.math.abs
import kotlin.math.exp

/** Exact critically damped solution; retargeting retains both position and velocity. */
class CriticalSpring(var value:Float=0f, var target:Float=value, private val omega:Float=24f) {
    var velocity=0f
    fun advance(seconds:Float):Boolean {
        val t=seconds.coerceIn(0f,.064f)
        val offset=value-target
        val coefficient=velocity+omega*offset
        val decay=exp(-omega*t)
        value=target+(offset+coefficient*t)*decay
        velocity=(velocity-omega*coefficient*t)*decay
        if(abs(value-target)<.0005f && abs(velocity)<.005f){snap(target);return false}
        return true
    }
    fun snap(to:Float){value=to;target=to;velocity=0f}
}
