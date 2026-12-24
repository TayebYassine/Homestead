package me.tayebyassine.homestead.integrations.maps;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.LandChunk;
import me.tayebyassine.homestead.database.models.LandMember;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.java.Placeholder;
import me.tayebyassine.homestead.util.minecraft.chat.ColorTranslator;
import org.bukkit.World;

import java.util.List;
import java.util.UUID;

/* Base class for map plugin integrations. */
public abstract class AbstractMapIntegration {

    protected static final String LAYER_LABEL = "Homestead Regions";
    protected static final String CONFIG_PATH = "dynamic-maps";

    protected final Homestead plugin;

    /* Creates a new AbstractMapIntegration instance. */
    protected AbstractMapIntegration(Homestead plugin) {
        this.plugin = plugin;
    }

    /* Clears all map markers. */
    public abstract void clearAllMarkers();

    /* Redraws the map markers. */
    public abstract void update();

    /* Resolves the region world. */
    protected World resolveRegionWorld(Land region) {
        if (region.getLocation() != null && region.getLocation().getWorld() != null) {
            return region.getLocation().getWorld();
        }

        for (LandChunk chunk : ChunkManager.getChunksOfRegion(region)) {
            if (chunk == null) continue;

            World world = chunk.getWorld();
            if (world != null) return world;

            World byName = org.bukkit.Bukkit.getWorld(chunk.getWorldId());
            if (byName != null) return byName;
        }
        return null;
    }

    /* Resolves the hover text. */
    protected String resolveHoverText(Land region, boolean isOperator) {
        List<LandChunk> chunks = ChunkManager.getChunksOfRegion(region);

        List<LandMember> members = MemberManager.getMembersOfRegion(region);
        List<String> regionMembers = members.stream().map(LandMember::getPlayerName).toList();

        Placeholder placeholder = new Placeholder()
                .add("{region}", region.getName())
                .add("{region-owner}", region.getOwnerName())
                .add("{region-owner-uuid}", region.getOwnerId().toString())
                .add("{region-created-at}", ColorTranslator.preserve(Formatter.getDate(region.getCreatedAt())))
                .add("{region-members}", ColorTranslator.preserve(members.isEmpty() ? Formatter.getNone() : String.join(", ", regionMembers)))
                .add("{region-chunks}", chunks.size())
                .add("{global-rank}", RegionManager.getGlobalRank(region.getUniqueId()))
                .add("{region-description}", ColorTranslator.preserve(region.getDescription()))
                .add("{region-size}", chunks.size() * 256);

        String path = isOperator ? "chunks.operator-description" : "chunks.description";
        return Formatter.applyPlaceholders(String.join("<br>", getConfigStringList(path)), placeholder);
    }

    /* Resolves the plain label. */
    protected String resolvePlainLabel(Land region) {
        String label = region.getName() + " (#" + RegionManager.getGlobalRank(region.getUniqueId()) + ")";
        return ColorTranslator.preserve(label)
                .replaceAll("<[^>]*>", "")
                .replaceAll("&lt;[^&]*&gt;", "")
                .trim();
    }

    /* Resolves the chunk color. */
    protected int resolveChunkColor(Land region, boolean isOperator) {
        if (region.getMapColor() != 0) {
            return region.getMapColor();
        }
        String path = isOperator ? "chunks.operator-color" : "chunks.color";
        return getConfigInt(path);
    }

    /* Checks whether the neighbor is claimed. */
    protected boolean isNeighborClaimed(Land region, LandChunk chunk, GeoDirection direction) {
        int x = chunk.getX();
        int z = chunk.getZ();
        UUID worldId = chunk.getWorldId();

        switch (direction) {
            case NORTH -> z -= 1;
            case EAST -> x += 1;
            case SOUTH -> z += 1;
            case WEST -> x -= 1;
            default -> {
                return false;
            }
        }

        final int nx = x, nz = z;
        return ChunkManager.getChunksOfRegion(region).stream()
                .anyMatch(c -> c.getWorldId().equals(worldId) && c.getX() == nx && c.getZ() == nz);
    }

    /* Returns a text value from the map config. */
    protected String getConfigString(String path) {
        return Resources.<ConfigFile>get(ResourceType.Config).getString(CONFIG_PATH + "." + path);
    }

    /* Returns a text list from the map config. */
    protected List<String> getConfigStringList(String path) {
        return Resources.<ConfigFile>get(ResourceType.Config).getStringList(CONFIG_PATH + "." + path);
    }

    /* Returns an integer from the map config. */
    protected int getConfigInt(String path) {
        return Resources.<ConfigFile>get(ResourceType.Config).getInt(CONFIG_PATH + "." + path);
    }

    /* Returns a boolean from the map config. */
    protected boolean getConfigBoolean(String path) {
        return Resources.<ConfigFile>get(ResourceType.Config).getBoolean(CONFIG_PATH + "." + path);
    }

    /* Returns the transparency fill. */
    protected int getTransparencyFill() {
        return getConfigInt("chunks.transparency-fill");
    }

    /* Returns the transparency outline. */
    protected int getTransparencyOutline() {
        return getConfigInt("chunks.transparency-outline");
    }

    /* Compass directions for map shapes. */
    protected enum GeoDirection {
        NORTH, EAST, SOUTH, WEST
    }
}