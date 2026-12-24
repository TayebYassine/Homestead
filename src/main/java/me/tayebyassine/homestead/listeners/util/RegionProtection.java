package me.tayebyassine.homestead.listeners.util;

import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.SubAreaManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import me.tayebyassine.homestead.util.minecraft.chunks.ProtectionMode;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.entity.Player;

/* Shared checks for region protection. */
public final class RegionProtection {
    private RegionProtection() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Checks whether the player has the permission flag. */
    public static boolean hasPermission(Player player,
                                        Chunk chunk,
                                        Location location,
                                        PlayerFlag flag) {
        if (ProtectionMode.isEnabled()) return false;

        if (Resources.<RegionsFile>get(ResourceType.Regions).isRegionProtectionDisabledInDisabledWorlds() && ChunkManager.isChunkInDisabledWorld(chunk))
            return true;

        if (player == null) return true;

        if (PlayerUtility.isOperator(player)) return true;

        if (!ChunkManager.isChunkClaimed(chunk)) return true;

        Land region = ChunkManager.getRegionOwnsTheChunk(chunk);
        if (region == null) return false;

        if (region.isOwner(player)) return true;

        SubsetArea subArea = SubAreaManager.findSubAreaHasLocationInside(location);

        return subArea != null
                ? PlayerUtility.hasPermissionFlag(region, subArea, player, flag, true)
                : PlayerUtility.hasPermissionFlag(region, player, flag, true);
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

        if (Resources.<RegionsFile>get(ResourceType.Regions).isRegionProtectionDisabledInDisabledWorlds() && ChunkManager.isChunkInDisabledWorld(chunk)) {
            if (onTrue != null) onTrue.run();
            return;
        }

        boolean allowed = hasPermission(player, chunk, location, flag);

        if (allowed && onTrue != null) onTrue.run();
        if (!allowed && onFalse != null) onFalse.run();
    }
}
