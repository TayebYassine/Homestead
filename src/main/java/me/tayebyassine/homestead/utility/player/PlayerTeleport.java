package me.tayebyassine.homestead.utility.player;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.models.Chunk;
import me.tayebyassine.homestead.utility.chunk.ChunkUtility;
import org.bukkit.Location;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.jetbrains.annotations.Nullable;

/* Teleports players to lands and chunks. */
public final class PlayerTeleport {
    private PlayerTeleport() {
        throw new AssertionError("Uninstantiable class");
    }

    /* Teleports the player to the chunk. */
    public static void teleportPlayerToChunkSafely(Player player, Chunk chunk, @Nullable Runnable after) {
        if (chunk == null) return;

        final Location chunkLocation = chunk.toBukkitDisplayLocation();
        if (chunkLocation == null) return;

        final float yaw = player.getLocation().getYaw();
        final float pitch = player.getLocation().getPitch();

        Homestead.getInstance().runLocationTask(chunkLocation, () -> {
            final Location location = ChunkUtility.getLocationWithoutYawPitch(chunk);
            if (location == null) return;

            location.setYaw(yaw);
            location.setPitch(pitch);

            Homestead.getInstance().runPlayerTask(player, () -> {
                if (after != null) after.run();

                new DelayedTeleport(player, location);
            });
        });
    }

    /* Teleports the player to the center of the chunk. */
    public static void teleportPlayerToChunk(Player player, org.bukkit.Chunk chunk) {
        final Location location = ChunkUtility.getLocation(player, chunk);

        teleportPlayer(player, location);
    }

    /* Teleports the player to the location. */
    public static void teleportPlayer(Player player, Location location) {
        if (location == null) return;

        if (Homestead.isFolia()) {
            player.teleportAsync(location, PlayerTeleportEvent.TeleportCause.PLUGIN);
        } else {
            player.teleport(location, PlayerTeleportEvent.TeleportCause.PLUGIN);
        }
    }
}
