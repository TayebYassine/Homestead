package me.tayebyassine.homestead.integrations.maps;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Chunk;
import me.tayebyassine.homestead.database.models.Member;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.java.Placeholder;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import org.bukkit.World;

import java.util.List;
import java.util.UUID;
import org.jetbrains.annotations.Nullable;

/* Base class for map plugin integrations. */
public abstract class AbstractMapIntegration {

    protected static final String LAYER_LABEL = "Homestead Lands";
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

    /* Resolves the land world. */
    @Nullable
    protected World resolveLandWorld(Land land) {
        if (land.getLocation() != null && land.getLocation().getWorld() != null) {
            return land.getLocation().getWorld();
        }

        for (Chunk chunk : ChunkManager.getChunksOfLand(land)) {
            if (chunk == null) continue;

            final World world = chunk.getWorld();
            if (world != null) return world;

            final World byName = org.bukkit.Bukkit.getWorld(chunk.getWorldId());
            if (byName != null) return byName;
        }
        return null;
    }

    /* Resolves the hover text. */
    protected String resolveHoverText(Land land, boolean isOperator) {
        final List<Chunk> chunks = ChunkManager.getChunksOfLand(land);

        final List<Member> members = MemberManager.getMembersOfLand(land);
        final List<String> landMembers = members.stream().map(Member::getPlayerName).toList();

        final Placeholder placeholder = new Placeholder()
                .add("{land}", land.getName())
                .add("{land-owner}", land.getOwnerName())
                .add("{land-owner-uuid}", land.getOwnerId().toString())
                .add("{land-created-at}", ColorTranslator.preserve(Formatter.getDate(land.getCreatedAt())))
                .add("{land-members}", ColorTranslator.preserve(members.isEmpty() ? Formatter.getNone() : String.join(", ", landMembers)))
                .add("{land-chunks}", chunks.size())
                .add("{global-rank}", LandManager.getGlobalRank(land.getUniqueId()))
                .add("{land-description}", ColorTranslator.preserve(land.getDescription()))
                .add("{land-size}", chunks.size() * 256);

        final String path = isOperator ? "chunks.operator-description" : "chunks.description";
        return Formatter.applyPlaceholders(String.join("<br>", getConfigStringList(path)), placeholder);
    }

    /* Resolves the plain label. */
    protected String resolvePlainLabel(Land land) {
        final String label = land.getName() + " (#" + LandManager.getGlobalRank(land.getUniqueId()) + ")";
        return ColorTranslator.preserve(label)
                .replaceAll("<[^>]*>", "")
                .replaceAll("&lt;[^&]*&gt;", "")
                .trim();
    }

    /* Resolves the chunk color. */
    protected int resolveChunkColor(Land land, boolean isOperator) {
        if (land.getMapColor() != 0) {
            return land.getMapColor();
        }
        final String path = isOperator ? "chunks.operator-color" : "chunks.color";
        return getConfigInt(path);
    }

    /* Checks whether the neighbor is claimed. */
    protected boolean isNeighborClaimed(Land land, Chunk chunk, GeoDirection direction) {
        int x = chunk.getX();
        int z = chunk.getZ();
        final UUID worldId = chunk.getWorldId();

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
        return ChunkManager.getChunksOfLand(land).stream()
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