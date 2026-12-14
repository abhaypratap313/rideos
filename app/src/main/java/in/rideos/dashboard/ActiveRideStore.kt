package `in`.rideos.dashboard

import java.io.File
import java.io.IOException

/** Removes only an unfinished recording and its fixed checkpoint, never a saved summary. */
object ActiveRideStore {
    fun discard(directory:File, track:File, checkpoint:File){
        val root=directory.canonicalFile
        val target=track.canonicalFile
        val meta=checkpoint.canonicalFile
        require(track.name.matches(Regex("ride-[0-9]+\\.gpx"))) {"Unrecognized active ride"}
        require(target.parentFile==root && target.name==track.name) {"Active ride is outside trips"}
        require(meta==File(root.parentFile,"active-trip.json").canonicalFile) {"Invalid checkpoint"}
        require(!File(root,target.nameWithoutExtension+".json").exists()) {"Cannot discard a saved ride"}
        require(!target.exists() || target.isFile) {"Active track is not a file"}
        require(!meta.exists() || meta.isFile) {"Checkpoint is not a file"}
        if(target.exists() && !target.delete())throw IOException("Could not remove active track")
        if(meta.exists() && !meta.delete())throw IOException("Could not remove cancellation checkpoint")
    }
}
