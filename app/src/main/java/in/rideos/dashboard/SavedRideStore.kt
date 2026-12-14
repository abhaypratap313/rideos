package `in`.rideos.dashboard

import java.io.File
import java.io.IOException

/** Deletes only the selected completed ride's same-name summary/track pair. */
object SavedRideStore {
    fun delete(directory:File, summary:File, activeTrackName:String?=null) {
        val root=directory.canonicalFile
        require(summary.name.matches(Regex("ride-[0-9]+\\.json"))) {"Unrecognized ride filename"}
        val metadata=summary.canonicalFile
        val track=File(root,summary.nameWithoutExtension+".gpx").canonicalFile
        require(metadata.parentFile==root && track.parentFile==root) {"Ride is outside saved rides"}
        require(metadata.name==summary.name && track.name==summary.nameWithoutExtension+".gpx") {"Ride points to a different file"}
        require(track.name!=activeTrackName) {"Finish the active ride before deleting it"}
        require(metadata.isFile) {"Saved ride is no longer available"}
        require(!track.exists() || track.isFile) {"Ride track is not a file"}
        // Keep the summary available for retry if removing the track fails.
        if(track.exists() && !track.delete())throw IOException("Could not remove ride track")
        if(!metadata.delete())throw IOException("Could not remove ride summary; retry deletion")
    }
}
