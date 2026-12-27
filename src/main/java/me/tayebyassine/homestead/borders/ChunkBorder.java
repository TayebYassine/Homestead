package me.tayebyassine.homestead.borders;

import me.tayebyassine.homestead.borders.blocks.BorderBlockRenderer;
import me.tayebyassine.homestead.borders.glow.ChunkGlowSpawner;
import me.tayebyassine.homestead.borders.glow.GlowEntityCleanup;
import me.tayebyassine.homestead.borders.glow.SelectedAreaGlowSpawner;
import me.tayebyassine.homestead.borders.particles.ChunkParticlesSpawner;
import me.tayebyassine.homestead.borders.particles.SelectedAreaParticlesSpawner;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.SubsetAreaManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.entity.Player;

/**
 * Renders land borders using particles, fake blocks, or glowing entities.
 */
public final class ChunkBorder {
    private ChunkBorder() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Returns the configured border type, or {@code null} if borders are disabled.
     *
     * @return Configured border type, or {@code null} if borders are disabled.
     */
    public static BorderType getBorderType() {
        final LandsFile config = Resources.get(ResourceType.Lands);

        if (!config.isBordersEnabled()) {
            return null;
        }

        final String type = config.getString("borders.type");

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
     * @return Configured border block, defaulting to gold blocks.
     */
    public static Material getBlockType() {
        final String blockType = Resources.<LandsFile>get(ResourceType.Lands).getBordersBlockType();
        final Material material = Material.getMaterial(blockType);
        return material != null ? material : Material.GOLD_BLOCK;
    }

    /**
     * Stops all border visualizations owned by a player.
     *
     * @param player Target player.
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
     * Shows the border for the player's current land or subset-area.
     *
     * @param player Target player.
     */
    public static void show(Player player) {
        if (player == null) return;

        final Land land = ChunkManager.getLandOwnsTheChunk(player.getLocation().getChunk());
        SubsetArea subsetArea = null;

        if (land != null) {
            subsetArea = SubsetAreaManager.findSubsetAreaHasLocationInside(player.getLocation());
        }

        final BorderType borderType = getBorderType();

        switch (borderType) {
            case PARTICLES -> showParticles(player, land, subsetArea);
            case BLOCKS -> showBlocks(player, land, subsetArea);
            case GLOW -> showGlow(player, land, subsetArea);
            case null, default -> {
            }
        }
    }

    /* Shows the particles. */
    private static void showParticles(Player player, Land land, SubsetArea subsetArea) {
        if (land == null) {
            new ChunkParticlesSpawner(player);
        } else if (subsetArea != null) {
            new SelectedAreaParticlesSpawner(player, subsetArea.getPoint1(), subsetArea.getPoint2());
        } else {
            new ChunkParticlesSpawner(player);
        }
    }

    /* Shows the blocks. */
    private static void showBlocks(Player player, Land land, SubsetArea subsetArea) {
        BorderBlockRenderer.removeAll(player);

        if (land != null) {
            if (subsetArea != null) {
                new SelectedAreaParticlesSpawner(player, subsetArea.getPoint1(), subsetArea.getPoint2());
            } else {
                BorderBlockRenderer.show(player, land);
            }
        }
    }

    /* Shows the glow. */
    private static void showGlow(Player player, Land land, SubsetArea subsetArea) {
        if (land == null) {
            new ChunkGlowSpawner(player);
        } else if (subsetArea != null) {
            new SelectedAreaGlowSpawner(player, subsetArea.getPoint1(), subsetArea.getPoint2());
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