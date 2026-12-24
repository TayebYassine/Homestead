package me.tayebyassine.homestead.borders;

import me.tayebyassine.homestead.borders.blocks.BorderBlockRenderer;
import me.tayebyassine.homestead.borders.glow.ChunkGlowSpawner;
import me.tayebyassine.homestead.borders.glow.GlowEntityCleanup;
import me.tayebyassine.homestead.borders.glow.SelectedAreaGlowSpawner;
import me.tayebyassine.homestead.borders.particles.ChunkParticlesSpawner;
import me.tayebyassine.homestead.borders.particles.SelectedAreaParticlesSpawner;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.SubAreaManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * Renders region borders using particles, fake blocks, or glowing entities.
 */
public final class ChunkBorder {
    private ChunkBorder() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Returns the configured border type, or {@code null} if borders are disabled.
     *
     * @return the border type
     */
    public static BorderType getBorderType() {
        RegionsFile config = Resources.get(ResourceType.Regions);

        if (!config.isBordersEnabled()) {
            return null;
        }

        String type = config.getString("borders.type");

        return switch (type) {
            case "particles" -> BorderType.PARTICLES;
            case "blocks" -> BorderType.BLOCKS;
            case "glow" -> BorderType.GLOW;
            default -> null;
        };
    }

    /**
     * Returns the configured border block, defaulting to gold blocks.
     *
     * @return the block type
     */
    public static Material getBlockType() {
        String blockType = Resources.<RegionsFile>get(ResourceType.Regions).getBordersBlockType();
        Material material = Material.getMaterial(blockType);
        return material != null ? material : Material.GOLD_BLOCK;
    }

    /**
     * Stops all border visualizations owned by a player.
     *
     * @param player the player
     */
    public static void stop(Player player) {
        if (player == null) return;
        BorderBlockRenderer.removeAll(player);
        ChunkParticlesSpawner.cancelTask(player);
        SelectedAreaParticlesSpawner.cancelTask(player);
        ChunkGlowSpawner.cancelTask(player);
        SelectedAreaGlowSpawner.cancelTask(player);
        GlowEntityCleanup.removeOwnedBy(player.getUniqueId());
    }

    /**
     * Stops border visualizations for every online player, usually after a config reload.
     */
    public static void stopAll() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            stop(player);
        }
    }

    /**
     * Shows the border for the player's current region or sub-area.
     *
     * @param player the player
     */
    public static void show(Player player) {
        if (player == null) return;

        Land region = ChunkManager.getRegionOwnsTheChunk(player.getLocation().getChunk());
        SubsetArea subArea = null;

        if (region != null) {
            subArea = SubAreaManager.findSubAreaHasLocationInside(player.getLocation());
        }

        BorderType borderType = getBorderType();

        switch (borderType) {
            case PARTICLES -> showParticles(player, region, subArea);
            case BLOCKS -> showBlocks(player, region, subArea);
            case GLOW -> showGlow(player, region, subArea);
            case null, default -> {
            }
        }
    }

    /* Shows the particles. */
    private static void showParticles(Player player, Land region, SubsetArea subArea) {
        if (region == null) {
            new ChunkParticlesSpawner(player);
        } else if (subArea != null) {
            new SelectedAreaParticlesSpawner(player, subArea.getPoint1(), subArea.getPoint2());
        } else {
            new ChunkParticlesSpawner(player);
        }
    }

    /* Shows the blocks. */
    private static void showBlocks(Player player, Land region, SubsetArea subArea) {
        BorderBlockRenderer.removeAll(player);

        if (region != null) {
            if (subArea != null) {
                new SelectedAreaParticlesSpawner(player, subArea.getPoint1(), subArea.getPoint2());
            } else {
                BorderBlockRenderer.show(player, region);
            }
        }
    }

    /* Shows the glow. */
    private static void showGlow(Player player, Land region, SubsetArea subArea) {
        if (region == null) {
            new ChunkGlowSpawner(player);
        } else if (subArea != null) {
            new SelectedAreaGlowSpawner(player, subArea.getPoint1(), subArea.getPoint2());
        } else {
            new ChunkGlowSpawner(player);
        }
    }

    /**
     * Available border visualization types.
     */
    public enum BorderType {
        /**
         * Dust particles along chunk edges.
         */
        PARTICLES,

        /**
         * Client-side fake blocks.
         */
        BLOCKS,

        /**
         * Invisible glowing entities at border positions.
         */
        GLOW
    }
}