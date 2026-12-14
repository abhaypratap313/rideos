package `in`.rideos.dashboard
import org.junit.Assert.*
import org.junit.Test
class RideNameTest {
    @Test fun normalizesWhitespaceWithoutLosingUnicode(){assertEquals("Sunday पहाड़ ride",RideName.clean("  Sunday\nपहाड़\t ride  "))}
    @Test fun blankNameRestoresDefault(){assertEquals("",RideName.clean(" \n\t"))}
    @Test fun lengthLimitDoesNotSplitEmoji(){val name=RideName.clean("🏍".repeat(65));assertEquals(60,name.codePointCount(0,name.length));assertFalse(name.last().isHighSurrogate())}
}
