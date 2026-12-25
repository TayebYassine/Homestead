package me.tayebyassine.homestead.integrations.maps;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Chunk;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import me.tayebyassine.homestead.util.minecraft.plugins.MapIcon;
import org.bukkit.Location;
import org.bukkit.World;
import xyz.jpenilla.squaremap.api.*;
import xyz.jpenilla.squaremap.api.Point;
import xyz.jpenilla.squaremap.api.marker.*;
import xyz.jpenilla.squaremap.api.marker.Polygon;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.jetbrains.annotations.Nullable;

/* Integration with squaremap. */
public final class SquaremapAPI extends AbstractMapIntegration {

    private static final String LAYER_ID_PREFIX = "homestead_lands_";
    private final Map<World, SimpleLayerProvider> layers = new HashMap<>();
    private Squaremap api;

    /* Creates a new SquaremapAPI instance. */
    public SquaremapAPI(Homestead plugin) {
        super(plugin);
        try {
            this.api = SquaremapProvider.get();
            update();
        } catch (NoClassDefFoundError ignored) {
        }
    }

    /* Clears all map markers. */
    @Override
    public void clearAllMarkers() {
        for (SimpleLayerProvider layer : layers.values()) {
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

        World world = chunk.getWorld();

        if (world == null) return;

        SimpleLayerProvider layer = getOrCreateLayer(world);
        if (layer == null) return;

        boolean isOperator = PlayerUtility.isOperator(land.getOwner());
        String hoverText = resolveHoverText(land, isOperator);
        int chunkColor = resolveChunkColor(land, isOperator);

        addChunkVisuals(layer, chunk, hoverText, chunkColor, land);

        if (getConfigBoolean("icons.enabled") && isHomeChunk(land, chunk)) {
            plugin.runAsyncTask(() -> addLandIcon(layer, land, hoverText));
        }
    }

    /* Returns the map layer, or creates it when missing. */
    @Nullable
    private SimpleLayerProvider getOrCreateLayer(World world) {
        if (world == null) return null;

        SimpleLayerProvider layer = layers.get(world);
        if (layer != null) return layer;

        MapWorld mapWorld = api.getWorldIfEnabled(BukkitAdapter.worldIdentifier(world)).orElse(null);
        if (mapWorld == null) return null;

        layer = SimpleLayerProvider.builder(LAYER_LABEL)
                .showControls(true)
                .defaultHidden(false)
                .layerPriority(1)
                .zIndex(250)
                .build();

        mapWorld.layerRegistry().register(Key.of(LAYER_ID_PREFIX + world.getName()), layer);
        layers.put(world, layer);
        return layer;
    }

    /* Adds the chunk visuals. */
    private void addChunkVisuals(SimpleLayerProvider layer, Chunk chunk, String hoverText,
                                 int chunkColor, Land land) {
        boolean north = !isNeighborClaimed(land, chunk, GeoDirection.NORTH);
        boolean east = !isNeighborClaimed(land, chunk, GeoDirection.EAST);
        boolean south = !isNeighborClaimed(land, chunk, GeoDirection.SOUTH);
        boolean west = !isNeighborClaimed(land, chunk, GeoDirection.WEST);

        Key chunkKey = Key.of("chunk_" + chunk.getX() + "_" + chunk.getZ());
        addFillPolygon(layer, chunk, chunkKey, hoverText, chunkColor);

        MarkerOptions borderOpts = MarkerOptions.builder()
                .strokeColor(applyAlpha(chunkColor, 255))
                .strokeWeight(2)
                .stroke(true)
                .fill(false)
                .build();

        if (north) addBorderLine(layer, chunkKey, "north", buildPoints(chunk, GeoDirection.NORTH), borderOpts);
        if (east) addBorderLine(layer, chunkKey, "east", buildPoints(chunk, GeoDirection.EAST), borderOpts);
        if (south) addBorderLine(layer, chunkKey, "south", buildPoints(chunk, GeoDirection.SOUTH), borderOpts);
        if (west) addBorderLine(layer, chunkKey, "west", buildPoints(chunk, GeoDirection.WEST), borderOpts);
    }

    /* Adds the fill polygon. */
    private void addFillPolygon(SimpleLayerProvider layer, Chunk chunk, Key chunkKey,
                                String hoverText, int chunkColor) {
        double minX = chunk.getX() * 16.0;
        double minZ = chunk.getZ() * 16.0;
        double maxX = minX + 16.0;
        double maxZ = minZ + 16.0;

        Polygon fill = Marker.polygon(List.of(
                Point.of(minX, minZ),
                Point.of(maxX, minZ),
                Point.of(maxX, maxZ),
                Point.of(minX, maxZ),
                Point.of(minX, minZ)
        ));

        fill.markerOptions(MarkerOptions.builder()
                .hoverTooltip(hoverText)
                .fillColor(applyAlpha(chunkColor, getTransparencyFill()))
                .strokeColor(applyAlpha(chunkColor, getTransparencyOutline()))
                .strokeWeight(0)
                .fill(true)
                .stroke(false)
                .build());

        layer.addMarker(Key.of(chunkKey + "_fill"), fill);
    }

    /* Builds the points. */
    private List<Point> buildPoints(Chunk chunk, GeoDirection side) {
        double minX = chunk.getX() * 16.0;
        double minZ = chunk.getZ() * 16.0;
        double maxX = minX + 16.0;
        double maxZ = minZ + 16.0;

        return switch (side) {
            case NORTH -> List.of(Point.of(minX, minZ), Point.of(maxX, minZ));
            case EAST -> List.of(Point.of(maxX, minZ), Point.of(maxX, maxZ));
            case SOUTH -> List.of(Point.of(minX, maxZ), Point.of(maxX, maxZ));
            case WEST -> List.of(Point.of(minX, minZ), Point.of(minX, maxZ));
        };
    }

    /* Adds the border line. */
    private void addBorderLine(SimpleLayerProvider layer, Key chunkKey, String side,
                               List<Point> points, MarkerOptions options) {
        Polyline line = Marker.polyline(points);
        line.markerOptions(options);
        layer.addMarker(Key.of(chunkKey + "_" + side), line);
    }

    /* Adds the land icon. */
    private void addLandIcon(SimpleLayerProvider layer, Land land, String hoverText) {
        if (land.getLocation() == null) return;

        BufferedImage icon = MapIcon.getIconBufferedImage(land.getMapIcon());
        if (icon == null) return;

        try {
            Key iconKey = Key.of("land_icon_" + land.getName().toLowerCase().replaceAll(" ", "_"));
            Location loc = land.getLocation().toBukkit();
            if (loc == null) return;

            Point point = Point.of(loc.getX(), loc.getZ());

            if (api.iconRegistry().hasEntry(iconKey) && !api.iconRegistry().get(iconKey).equals(icon)) {
                api.iconRegistry().unregister(iconKey);
            }
            if (!api.iconRegistry().hasEntry(iconKey)) {
                api.iconRegistry().register(iconKey, icon);
            }

            Icon marker = Marker.icon(point, iconKey, getConfigInt("icons.size"), getConfigInt("icons.size"));
            marker.markerOptions(MarkerOptions.builder().hoverTooltip(hoverText).build());

            layer.addMarker(iconKey, marker);
        } catch (Exception ignored) {
        }
    }

    /* Checks whether the chunk holds the land home. */
    private boolean isHomeChunk(Land land, Chunk chunk) {
        if (land.getLocation() == null) return false;

        double locX = land.getLocation().getX();
        double locZ = land.getLocation().getZ();
        int cx = (int) Math.floor(locX) >> 4;
        int cz = (int) Math.floor(locZ) >> 4;

        return cx == chunk.getX() && cz == chunk.getZ()
                && land.getLocation().getWorldId().equals(chunk.getWorldId());
    }

    /* Applies the alpha. */
    private Color applyAlpha(int color, int alpha) {
        return new Color(
                (color >> 16) & 0xFF,
                (color >> 8) & 0xFF,
                color & 0xFF,
                alpha);
    }
}