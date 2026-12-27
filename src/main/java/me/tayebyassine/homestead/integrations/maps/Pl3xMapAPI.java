package me.tayebyassine.homestead.integrations.maps;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Chunk;
import me.tayebyassine.homestead.utility.plugin.MapIcon;
import net.pl3x.map.core.Pl3xMap;
import net.pl3x.map.core.image.IconImage;
import net.pl3x.map.core.markers.Point;
import net.pl3x.map.core.markers.layer.SimpleLayer;
import net.pl3x.map.core.markers.marker.Marker;
import net.pl3x.map.core.markers.marker.Polyline;
import net.pl3x.map.core.markers.marker.Rectangle;
import net.pl3x.map.core.markers.option.Options;
import net.pl3x.map.core.registry.Registry;
import net.pl3x.map.core.util.Colors;
import org.bukkit.Location;
import org.bukkit.World;

import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.jetbrains.annotations.Nullable;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/* Integration with Pl3xMap. */
public final class Pl3xMapAPI extends AbstractMapIntegration {

    private final Map<World, SimpleLayer> layers = new HashMap<>();

    /* Creates a new Pl3xMapAPI instance. */
    public Pl3xMapAPI(Homestead plugin) {
        super(plugin);
        try {
            update();
        } catch (NoClassDefFoundError ignored) {
        }
    }

    /* Clears all map markers. */
    @Override
    public void clearAllMarkers() {
        for (SimpleLayer layer : layers.values()) {
            if (layer != null) layer.getMarkers().removeIf(__ -> true);
        }
    }

    /* Redraws the map markers. */
    @Override
    public void update() {
        clearAllMarkers();
        for (Land land : LandManager.getAll()) {
            for (Chunk chunk : ChunkManager.getChunksOfLand(land)) {
                addChunkMarker(land, chunk);
            }
        }
    }

    /* Adds the chunk marker. */
    public void addChunkMarker(Land land, Chunk chunk) {
        if (land.getOwner() == null) return;

        final World world = chunk.getWorld();
        if (world == null) return;
        final SimpleLayer layer = getOrCreateLayer(world);
        if (layer == null) return;

        final boolean isOperator = PlayerPermissions.isOperator(land.getOwner());
        final String hoverText = resolveHoverText(land, isOperator);
        final int chunkColor = resolveChunkColor(land, isOperator);

        addChunkVisuals(layer, chunk, hoverText, chunkColor, land);

        if (getConfigBoolean("icons.enabled") && isHomeChunk(land, chunk)) {
            plugin.runAsyncTask(() -> addLandIcon(layer, land, hoverText));
        }
    }

    /* Returns the map layer, or creates it when missing. */
    @Nullable
    private SimpleLayer getOrCreateLayer(World world) {
        if (world == null) return null;

        SimpleLayer layer = layers.get(world);
        if (layer != null) return layer;

        final String layerId = "claims_" + world.getName();
        final Registry<net.pl3x.map.core.world.@org.jetbrains.annotations.NotNull World> registry = Pl3xMap.api().getWorldRegistry();
        final net.pl3x.map.core.world.World mapWorld = registry.get(world.getName());

        if (mapWorld == null) return null;

        layer = new SimpleLayer(layerId, () -> LAYER_LABEL);
        layer.setPriority(1);
        layer.setZIndex(1);
        layer.setLiveUpdate(true);

        mapWorld.getLayerRegistry().register(layer);
        layers.put(world, layer);
        return layer;
    }

    /* Adds the chunk visuals. */
    private void addChunkVisuals(SimpleLayer layer, Chunk chunk, String hoverText,
                                 int chunkColor, Land land) {
        final boolean north = !isNeighborClaimed(land, chunk, GeoDirection.NORTH);
        final boolean east = !isNeighborClaimed(land, chunk, GeoDirection.EAST);
        final boolean south = !isNeighborClaimed(land, chunk, GeoDirection.SOUTH);
        final boolean west = !isNeighborClaimed(land, chunk, GeoDirection.WEST);

        addFillRectangle(layer, chunk, hoverText, chunkColor);
        if (north) addBorderLine(layer, chunk, GeoDirection.NORTH, chunkColor);
        if (east) addBorderLine(layer, chunk, GeoDirection.EAST, chunkColor);
        if (south) addBorderLine(layer, chunk, GeoDirection.SOUTH, chunkColor);
        if (west) addBorderLine(layer, chunk, GeoDirection.WEST, chunkColor);
    }

    /* Adds the fill rectangle. */
    private void addFillRectangle(SimpleLayer layer, Chunk chunk, String hoverText, int chunkColor) {
        final String markerId = "fill_" + chunk.getX() + "_" + chunk.getZ();
        final Point p1 = Point.of(chunk.getX() * 16, chunk.getZ() * 16);
        final Point p2 = Point.of(chunk.getX() * 16 + 16, chunk.getZ() * 16 + 16);

        final Rectangle rect = new Rectangle(markerId, p1, p2);
        rect.setOptions(Options.builder()
                .tooltipContent(hoverText)
                .fillColor(Colors.setAlpha(getTransparencyFill(), chunkColor))
                .strokeColor(Colors.setAlpha(getTransparencyOutline(), chunkColor))
                .strokeWeight(0)
                .fill(true)
                .stroke(false)
                .build());

        layer.addMarker(rect);
    }

    /* Adds the border line. */
    private void addBorderLine(SimpleLayer layer, Chunk chunk, GeoDirection side, int color) {
        final int x = chunk.getX(), z = chunk.getZ();
        final String markerId = "border_" + x + "_" + z + "_" + side;

        final Point p1, p2;
        switch (side) {
            case NORTH -> {
                p1 = Point.of(x * 16, z * 16);
                p2 = Point.of(x * 16 + 16, z * 16);
            }
            case EAST -> {
                p1 = Point.of(x * 16 + 16, z * 16);
                p2 = Point.of(x * 16 + 16, z * 16 + 16);
            }
            case SOUTH -> {
                p1 = Point.of(x * 16, z * 16 + 16);
                p2 = Point.of(x * 16 + 16, z * 16 + 16);
            }
            case WEST -> {
                p1 = Point.of(x * 16, z * 16);
                p2 = Point.of(x * 16, z * 16 + 16);
            }
            default -> {
                return;
            }
        }

        final Polyline line = new Polyline(markerId, List.of(p1, p2));
        line.setOptions(Options.builder()
                .strokeColor(Colors.setAlpha(255, color))
                .strokeWeight(2)
                .build());

        layer.addMarker(line);
    }

    /* Adds the land icon. */
    private void addLandIcon(SimpleLayer layer, Land land, String hoverText) {
        if (land.getLocation() == null) return;

        final BufferedImage icon = MapIcon.getIconBufferedImage(land.getMapIcon());
        if (icon == null) return;

        try {
            final String iconId = "land_icon_" + land.getName().toLowerCase().replaceAll(" ", "_");
            final Location loc = land.getLocation().toBukkit();
            if (loc == null) return;

            final Point point = Point.of(loc.getX(), loc.getZ());
            final IconImage iconImage = new IconImage(iconId, icon, "png");

            final var iconRegistry = Pl3xMap.api().getIconRegistry();
            if (iconRegistry.has(iconId) && !Objects.requireNonNull(iconRegistry.get(iconId)).getImage().equals(iconImage.getImage())) {
                iconRegistry.unregister(iconId);
            }
            if (!iconRegistry.has(iconId)) {
                iconRegistry.register(iconId, iconImage);
            }

            final Marker<?> iconMarker = Marker.icon("marker_" + iconId, point, iconId,
                    getConfigInt("icons.size"), getConfigInt("icons.size"));
            iconMarker.setOptions(Options.builder().tooltipContent(hoverText).build());

            layer.addMarker(iconMarker);
        } catch (Exception ignored) {
        }
    }

    /* Checks whether the chunk holds the land home. */
    private boolean isHomeChunk(Land land, Chunk chunk) {
        if (land.getLocation() == null) return false;

        final double locX = land.getLocation().getX();
        final double locZ = land.getLocation().getZ();
        final int cx = (int) Math.floor(locX) >> 4;
        final int cz = (int) Math.floor(locZ) >> 4;

        return cx == chunk.getX() && cz == chunk.getZ()
                && land.getLocation().getWorldId().equals(chunk.getWorldId());
    }
}