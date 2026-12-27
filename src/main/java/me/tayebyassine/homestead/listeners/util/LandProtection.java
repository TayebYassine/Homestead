package me.tayebyassine.homestead.listeners.util;

import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.SubsetAreaManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.utility.chunk.ProtectionMode;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/* Shared checks for land protection. */
public final class LandProtection {
    private LandProtection() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Checks whether the player has the permission flag. */
    public static boolean hasPermission(Player player,
                                        Chunk chunk,
                                        Location location,
                                        PlayerFlag flag) {
        if (ProtectionMode.isEnabled()) return false;

        if (Resources.<LandsFile>get(ResourceType.Lands).isLandProtectionDisabledInDisabledWorlds() && ChunkManager.isChunkInDisabledWorld(chunk))
            return true;

        if (player == null) return true;

        if (PlayerPermissions.isOperator(player)) return true;

        if (!ChunkManager.isChunkClaimed(chunk)) return true;

        final Land land = ChunkManager.getLandOwnsTheChunk(chunk);
        if (land == null) return false;

        if (land.isOwner(player)) return true;

        final SubsetArea subsetArea = SubsetAreaManager.findSubsetAreaHasLocationInside(location);

        return subsetArea != null
                ? PlayerPermissions.hasPlayerFlagPermission(land, subsetArea, player, flag)
                : PlayerPermissions.hasPlayerFlagPermission(land, player, flag);
    }

    /* Checks whether the player has the permission flag. */
    public static void hasPermission(Player player,
                                     Chunk chunk,
                                     Location location,
                                     PlayerFlag flag,
                                     Runnable onTrue,
                                     Runnable onFalse) {
        if (ProtectionMode.isEnabled()) {
            if (onFalse != null) onFalse.run();
            return;
        }

        if (Resources.<LandsFile>get(ResourceType.Lands).isLandProtectionDisabledInDisabledWorlds() && ChunkManager.isChunkInDisabledWorld(chunk)) {
            if (onTrue != null) onTrue.run();
            return;
        }

        final boolean allowed = hasPermission(player, chunk, location, flag);

        if (allowed && onTrue != null) onTrue.run();
        if (!allowed && onFalse != null) onFalse.run();
    }
}
