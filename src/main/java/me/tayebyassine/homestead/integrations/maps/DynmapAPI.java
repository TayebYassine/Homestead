package me.tayebyassine.homestead.integrations.maps;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.integrations.maps.listeners.DynmapListener;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.LandChunk;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.dynmap.DynmapCommonAPIListener;
import org.dynmap.markers.AreaMarker;
import org.dynmap.markers.MarkerSet;

/* Integration with Dynmap. */
public final class DynmapAPI extends AbstractMapIntegration {

    public static MarkerSet markerSet;

    /* Creates a new DynmapAPI instance. */
    public DynmapAPI(Homestead plugin) {
        super(plugin);
        try {
            DynmapCommonAPIListener.register(new DynmapListener());
        } catch (NoClassDefFoundError ignored) {
        }
    }

    /* Clears all map markers. */
    @Override
    public void clearAllMarkers() {
        if (markerSet == null) return;
        for (AreaMarker marker : markerSet.getAreaMarkers()) {
            marker.deleteMarker();
        }
    }

    /* Redraws the map markers. */
    @Override
    public void update() {
        clearAllMarkers();
        for (Land region : RegionManager.getAll()) {
            for (LandChunk chunk : ChunkManager.getChunksOfRegion(region)) {
                addChunkMarker(region, chunk);
            }
        }
    }

    /* Adds the chunk marker. */
    public void addChunkMarker(Land region, LandChunk chunk) {
        if (markerSet == null || region.getOwner() == null) return;

        String markerId = buildMarkerId(chunk);
        if (markerSet.findAreaMarker(markerId) != null) return;

        AreaMarker areaMarker = markerSet.createAreaMarker(
                markerId,
                region.getName(),
                false,
                chunk.getWorld().getName(),
                new double[]{chunk.getX() * 16, (chunk.getX() + 1) * 16},
                new double[]{chunk.getZ() * 16, (chunk.getZ() + 1) * 16},
                false
        );

        if (areaMarker == null) return;

        boolean isOperator = PlayerUtility.isOperator(region.getOwner());
        int chunkColor = resolveChunkColor(region, isOperator);

        areaMarker.setLineStyle(1, (double) getTransparencyFill() / 100, chunkColor);
        areaMarker.setFillStyle((double) getTransparencyOutline() / 100, chunkColor);
        areaMarker.setDescription(resolveHoverText(region, isOperator));
    }

    /* Builds the marker ID. */
    private String buildMarkerId(LandChunk chunk) {
        return "claimed_" + chunk.getWorld().getName() + "_" + chunk.getX() + "_" + chunk.getZ();
    }

    /* Sets the marker set. */
    public void setMarkerSet(MarkerSet markerSet) {
        DynmapAPI.markerSet = markerSet;
    }
}