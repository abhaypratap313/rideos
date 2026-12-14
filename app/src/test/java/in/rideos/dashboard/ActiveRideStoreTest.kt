package `in`.rideos.dashboard
import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
class ActiveRideStoreTest {
    @get:Rule val temp=TemporaryFolder()
    private fun fixture():Triple<File,File,File>{val root=temp.newFolder();val dir=File(root,"trips").apply{mkdir()};return Triple(dir,File(dir,"ride-123.gpx").apply{writeText("active")},File(root,"active-trip.json").apply{writeText("discarded")})}
    @Test fun discardsActiveOnly(){val(d,t,m)=fixture();val saved=File(d,"ride-456.json").apply{writeText("saved")};ActiveRideStore.discard(d,t,m);assertFalse(t.exists());assertFalse(m.exists());assertEquals("saved",saved.readText())}
    @Test fun refusesSavedRide(){val(d,t,m)=fixture();File(d,"ride-123.json").writeText("saved");try{ActiveRideStore.discard(d,t,m);fail()}catch(_:IllegalArgumentException){};assertTrue(t.exists());assertTrue(m.exists())}
    @Test fun cleanupCanResumeAfterTrackWasDeleted(){val(d,t,m)=fixture();t.delete();ActiveRideStore.discard(d,t,m);assertFalse(m.exists())}
    @Test fun refusesOutsideTrack(){val(d,_,m)=fixture();val outside=File(temp.newFolder(),"ride-123.gpx").apply{writeText("keep")};try{ActiveRideStore.discard(d,outside,m);fail()}catch(_:IllegalArgumentException){};assertTrue(outside.exists());assertTrue(m.exists())}
    @Test fun refusesDifferentCheckpoint(){val(d,t,_)=fixture();val other=File(temp.newFolder(),"active-trip.json").apply{writeText("keep")};try{ActiveRideStore.discard(d,t,other);fail()}catch(_:IllegalArgumentException){};assertTrue(t.exists());assertTrue(other.exists())}
}
