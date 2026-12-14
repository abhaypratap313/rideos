package `in`.rideos.dashboard
import org.junit.Assert.*
import org.junit.Test
class ClockColorsTest {
    @Test fun parsesSixDigitRgbWithOpaqueAlpha(){assertEquals(0xffd92d20.toInt(),ClockColors.parse(" #d92d20 "));assertEquals(0xff0099aa.toInt(),ClockColors.parse("0099aa"))}
    @Test fun rejectsInvalidOrAmbiguousInputs(){for(value in listOf("","#abc","red","1234567","#12345Z","#80123456"))assertNull(ClockColors.parse(value))}
    @Test fun hexRoundTrips(){for(color in listOf(0xff000000.toInt(),0xffffffff.toInt(),0xffd92d20.toInt()))assertEquals(color,ClockColors.parse(ClockColors.hex(color)))}
    @Test fun themeAndDigitPreferencesAreIndependent(){assertEquals(4,setOf(ClockColors.key(true,true),ClockColors.key(true,false),ClockColors.key(false,true),ClockColors.key(false,false)).size)}
    @Test fun contrastMatchesReferenceEndpoints(){assertEquals(21.0,ClockColors.contrast(0xff000000.toInt(),0xffffffff.toInt()),.001);assertEquals(1.0,ClockColors.contrast(0xff123456.toInt(),0xff123456.toInt()),.001)}
}
