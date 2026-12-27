package me.tayebyassine.homestead.integrations.maps.listeners;

import me.tayebyassine.homestead.integrations.maps.DynmapAPI;
import me.tayebyassine.homestead.logs.Logger;
import org.dynmap.DynmapCommonAPI;
import org.dynmap.DynmapCommonAPIListener;
import org.dynmap.markers.MarkerAPI;
import org.dynmap.markers.MarkerSet;

/* Listener for Dynmap events. */
public class DynmapListener extends DynmapCommonAPIListener {
    /* Checks whether the Dynmap API is available. */
    @Override
    public void apiEnabled(DynmapCommonAPI api) {
        final MarkerAPI markerAPI = api.getMarkerAPI();

        if (markerAPI == null) {
            Logger.error("Failed to load dynmap API.");
            return;
        }

        final MarkerSet markerSet = markerAPI.createMarkerSet(
                "claimedChunks",
                "Homestead Lands",
                null,
                false);

        if (markerSet == null) {
            Logger.error("Failed to load dynmap API.");
            return;
        }

        markerSet.setLayerPriority(10);
        markerSet.setHideByDefault(false);

        DynmapAPI.markerSet = markerSet;
    }
}