package `in`.rideos.dashboard

import java.io.File
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class SavedRideStoreTest {
    @get:Rule val temp=TemporaryFolder()
    private fun pair(dir:File,id:String="1"):File {File(dir,"ride-$id.gpx").writeText("track");return File(dir,"ride-$id.json").apply{writeText("summary")}}
    @Test fun removesOnlySelectedPair(){val dir=temp.newFolder();val selected=pair(dir);val other=pair(dir,"2");SavedRideStore.delete(dir,selected);assertFalse(selected.exists());assertFalse(File(dir,"ride-1.gpx").exists());assertTrue(other.exists());assertTrue(File(dir,"ride-2.gpx").exists())}
    @Test fun missingTrackStillAllowsRemovingSummary(){val dir=temp.newFolder();val summary=pair(dir);File(dir,"ride-1.gpx").delete();SavedRideStore.delete(dir,summary);assertFalse(summary.exists())}
    @Test fun activeRideIsPreserved(){val dir=temp.newFolder();val summary=pair(dir);try{SavedRideStore.delete(dir,summary,"ride-1.gpx");fail()}catch(_:IllegalArgumentException){};assertTrue(summary.exists());assertTrue(File(dir,"ride-1.gpx").exists())}
    @Test fun refusesFilesOutsideRideDirectory(){val dir=temp.newFolder();val outside=pair(temp.newFolder());try{SavedRideStore.delete(dir,outside);fail()}catch(_:IllegalArgumentException){};assertTrue(outside.exists())}
    @Test fun refusesDirectoryInsteadOfTrack(){val dir=temp.newFolder();val summary=File(dir,"ride-1.json").apply{writeText("summary")};File(dir,"ride-1.gpx").mkdir();try{SavedRideStore.delete(dir,summary);fail()}catch(_:IllegalArgumentException){};assertTrue(summary.exists())}
}
