package me.tayebyassine.homestead.commands.standard;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.chunk.ChunkClaimEvent;
import me.tayebyassine.homestead.api.events.land.LandCreateEvent;
import me.tayebyassine.homestead.borders.ChunkBorder;
import me.tayebyassine.homestead.commands.CommandBuilder;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.database.models.Area;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.LandType;
import me.tayebyassine.homestead.exceptions.ChunkException;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.integrations.WorldGuardAPI;
import me.tayebyassine.homestead.listeners.selection.SelectionToolListener;
import me.tayebyassine.homestead.listeners.selection.SelectionToolListener.Selection;
import me.tayebyassine.homestead.managers.AreaManager;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.chunk.ChunkUtility;
import me.tayebyassine.homestead.utility.limit.Limits;
import me.tayebyassine.homestead.utility.player.PlayerBank;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

/**
 * Player command ({@code /claim}) that claims chunks or areas, depending on the claim type.
 */
public final class ClaimCommand extends CommandBuilder {

    private static final int MAX_RADIUS = 10;

    /* Creates a new ClaimCommand instance. */
    public ClaimCommand() {
        super("claim");
        setPermission(List.of(
                "homestead.commands.claim",
                "homestead.actions.lands.create",
                "homestead.actions.lands.chunks.claim"
        ));
        setUsages(List.of("/claim radius [radius]"));
        setAllowedCommandSenders(CommandSenderType.PLAYER);
    }

    /* Runs the default command logic. */
    @Override
    public boolean onDefaultExecution(CommandSender sender, String[] args) {
        final Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.LAND_CLAIM)) {
            Cooldown.sendCooldownMessage(player);
            return true;
        }

        if (Homestead.CLAIM_TYPE == LandType.CHUNK) {
            final Selection session = SelectionToolListener.getPlayerSession(player);

            if (session != null) {
                return claimChunksWithSelection(player, session);
            }

            return claimChunksWithRadius(player, args);
        }

        return claimArea(player);
    }

    /* Returns the selected land, or creates a new one when the player has none. */
    private Land getOrCreateLand(Player player) {
        Land land = SelectedLandSession.get(player);

        if (land != null) {
            return land;
        }

        if (!player.hasPermission("homestead.actions.lands.create")) {
            Messages.send(player, "commands.claim.no_create_permission");
            return null;
        }

        if (Limits.hasReachedLimit(player, Limits.LimitType.LANDS)) {
            Messages.send(player, "commands.claim.land_limit_reached");
            return null;
        }

        land = LandManager.createLand(player.getName(), player);

        final LandCreateEvent createEvent = new LandCreateEvent(land, player);
        Homestead.callEvent(createEvent);
        if (createEvent.isCancelled()) {
            LandManager.deleteLand(land.getUniqueId());
            return null;
        }

        SelectedLandSession.set(player, land);

        return land;
    }

    /* Claims the chunks inside the current selection. */
    private boolean claimChunksWithSelection(Player player, Selection session) {
        final Land land = getOrCreateLand(player);
        if (land == null) {
            return true;
        }

        if (!PlayerPermissions.hasControlFlagPermission(
                land,
                player,
                ControlFlag.CLAIM_CHUNKS)) {
            return true;
        }

        final Block firstCorner = session.getFirstPosition();
        final Block secondCorner = session.getSecondPosition();

        if (!firstCorner.getWorld().equals(secondCorner.getWorld())) {
            Messages.send(player, "commands.claim.corners_different_worlds");
            return true;
        }

        if (!fitsInLimit(player, land, ChunkUtility.countChunksInArea(firstCorner, secondCorner))) {
            return true;
        }

        Cooldown.startCooldown(player, Cooldown.Type.LAND_CLAIM);

        final List<Chunk> chunksToClaim = new ArrayList<>();

        for (Chunk chunk : ChunkUtility.getChunksInArea(firstCorner, secondCorner)) {
            if (ChunkManager.isChunkInDisabledWorld(chunk)) {
                Messages.send(player, "commands.claim.world_disabled");
                return true;
            }

            final ConfigFile config = Resources.<ConfigFile>get(ResourceType.Config);
            if (config.protectWorldGuardRegions()
                    && WorldGuardAPI.isChunkInProtectedRegion(chunk, config.getWorldGuardProtectedRegions())) {
                Messages.send(player, "commands.claim.protected_by_worldguard");
                return true;
            }

            if (ChunkManager.findChunk(chunk) != null) {
                Messages.send(player, "commands.claim.chunks_already_claimed");
                return true;
            }

            chunksToClaim.add(chunk);
        }

        if (chunksToClaim.isEmpty()) {
            Messages.send(player, "commands.claim.no_chunks_to_claim");
            return true;
        }

        if (!validateAndClaim(player, land, chunksToClaim)) {
            return true;
        }

        SelectionToolListener.cancelPlayerSession(player);

        return true;
    }

    /* Claims the chunks around the player in a radius. */
    private boolean claimChunksWithRadius(Player player, String[] args) {
        int radius = 1;

        if (args.length > 1 && args[0].equalsIgnoreCase("radius")) {
            try {
                radius = Integer.parseInt(args[1]);

                if (radius < 1 || radius > MAX_RADIUS) {
                    Messages.send(player, "commands.claim.radius_out_of_range");
                    return true;
                }
            } catch (NumberFormatException e) {
                Messages.send(player, "commands.claim.invalid_radius");
                return true;
            }
        }

        Cooldown.startCooldown(player, Cooldown.Type.LAND_CLAIM);

        final Chunk centerChunk = player.getLocation().getChunk();
        final int centerX = centerChunk.getX();
        final int centerZ = centerChunk.getZ();

        final List<Chunk> chunksToClaim = new ArrayList<>();
        for (int x = centerX - (radius - 1); x <= centerX + (radius - 1); x++) {
            for (int z = centerZ - (radius - 1); z <= centerZ + (radius - 1); z++) {
                final Chunk chunk = centerChunk.getWorld().getChunkAt(x, z, false);

                if (ChunkManager.isChunkInDisabledWorld(chunk)) {
                    Messages.send(player, radius == 1 ? "commands.claim.single_chunk_world_disabled" : "commands.claim.world_disabled");
                    return true;
                }

                final ConfigFile config = Resources.<ConfigFile>get(ResourceType.Config);
                if (config.protectWorldGuardRegions()
                        && WorldGuardAPI.isChunkInProtectedRegion(chunk, config.getWorldGuardProtectedRegions())) {
                    Messages.send(player, radius == 1 ? "commands.claim.single_chunk_protected_by_worldguard" : "commands.claim.protected_by_worldguard");
                    return true;
                }

                if (ChunkManager.findChunk(chunk) != null) {
                    Messages.send(player, radius == 1 ? "commands.claim.single_chunk_already_claimed" : "commands.claim.chunks_already_claimed");
                    return true;
                }

                chunksToClaim.add(chunk);
            }
        }

        final Land land = getOrCreateLand(player);
        if (land == null) {
            return true;
        }

        if (!PlayerPermissions.hasControlFlagPermission(
                land,
                player,
                ControlFlag.CLAIM_CHUNKS)) {
            return true;
        }

        validateAndClaim(player, land, chunksToClaim);

        return true;
    }

    /* Claims the selected area, or the default area around the player, for the land. */
    private boolean claimArea(Player player) {
        final Selection session = SelectionToolListener.getPlayerSession(player);

        final World world;
        final int minX;
        final int minZ;
        final int maxX;
        final int maxZ;

        if (session != null) {
            final Block firstCorner = session.getFirstPosition();
            final Block secondCorner = session.getSecondPosition();

            if (!firstCorner.getWorld().equals(secondCorner.getWorld())) {
                Messages.send(player, "commands.claim.corners_different_worlds");
                return true;
            }

            world = firstCorner.getWorld();
            minX = Math.min(firstCorner.getX(), secondCorner.getX());
            minZ = Math.min(firstCorner.getZ(), secondCorner.getZ());
            maxX = Math.max(firstCorner.getX(), secondCorner.getX());
            maxZ = Math.max(firstCorner.getZ(), secondCorner.getZ());
        } else {
            world = player.getWorld();

            final int[] size = Resources.<LandsFile>get(ResourceType.Lands).getDefaultAreaClaim();
            minX = player.getLocation().getBlockX() - size[0] / 2;
            minZ = player.getLocation().getBlockZ() - size[1] / 2;
            maxX = minX + size[0] - 1;
            maxZ = minZ + size[1] - 1;
        }

        if (ChunkManager.isChunkInDisabledWorld(world.getBlockAt(minX, 0, minZ).getChunk())) {
            Messages.send(player, "commands.claim.world_disabled");
            return true;
        }

        final ConfigFile config = Resources.<ConfigFile>get(ResourceType.Config);
        if (config.protectWorldGuardRegions()
                && (WorldGuardAPI.isChunkInProtectedRegion(world.getBlockAt(minX, 0, minZ).getChunk(), config.getWorldGuardProtectedRegions())
                || WorldGuardAPI.isChunkInProtectedRegion(world.getBlockAt(maxX, 0, maxZ).getChunk(), config.getWorldGuardProtectedRegions()))) {
            Messages.send(player, "commands.claim.protected_by_worldguard");
            return true;
        }

        if (overlapsArea(world, minX, minZ, maxX, maxZ)) {
            Messages.send(player, "commands.claim.area_overlaps_claim");
            return true;
        }

        final Land land = getOrCreateLand(player);
        if (land == null) {
            return true;
        }

        if (!PlayerPermissions.hasControlFlagPermission(land, player, ControlFlag.CLAIM_CHUNKS)) {
            return true;
        }

        final long coveredChunks = countCoveredChunks(minX, minZ, maxX, maxZ);
        final int maxChunks = Limits.getLandLimit(land, Limits.LimitType.CHUNKS_PER_LAND);

        if (countCoveredChunks(land) + coveredChunks > maxChunks) {
            Messages.send(player, "commands.claim.chunk_limit_reached");
            return true;
        }

        final double chunkPrice = Resources.<LandsFile>get(ResourceType.Lands).getChunkPrice();
        final double totalPrice = chunkPrice * coveredChunks;

        if (totalPrice > 0 && PlayerBank.get(land.getOwner()) < totalPrice) {
            Messages.send(player, "commands.claim.cannot_afford", Formatter.getBalance(totalPrice));
            return true;
        }

        Cooldown.startCooldown(player, Cooldown.Type.LAND_CLAIM);

        final Area area = AreaManager.createArea(land, world, minX, minZ, maxX, maxZ);

        if (totalPrice > 0 && !PlayerBank.withdraw(land.getOwner(), totalPrice)) {
            AreaManager.deleteArea(area.getUniqueId());
            Cooldown.removePlayerCooldown(player.getUniqueId());
            Messages.send(player, "commands.claim.cannot_afford", Formatter.getBalance(totalPrice));
            return true;
        }

        if (session != null) {
            SelectionToolListener.cancelPlayerSession(player);
        }

        Messages.send(player, "commands.claim.area_claimed", land.getName(), Formatter.getBalance(totalPrice));

        LogManager.addLog(land, player, LogManager.PredefinedLog.CLAIM_AREA);

        if (land.getLocation() == null) {
            land.setLocation(player.getLocation());
        }

        return true;
    }

    /* Checks whether the rectangle overlaps an existing area. */
    private boolean overlapsArea(World world, int minX, int minZ, int maxX, int maxZ) {
        for (Area area : AreaManager.getAll()) {
            if (!area.getWorldId().equals(world.getUID())) {
                continue;
            }

            if (minX <= area.getMaxX() && maxX >= area.getMinX()
                    && minZ <= area.getMaxZ() && maxZ >= area.getMinZ()) {
                return true;
            }
        }

        return false;
    }

    /* Returns how many chunks the areas of a land touch. */
    private long countCoveredChunks(Land land) {
        long total = 0;

        for (Area area : land.getAreas()) {
            total += countCoveredChunks(area);
        }

        return total;
    }

    /* Returns how many chunks an area touches. */
    private long countCoveredChunks(Area area) {
        return countCoveredChunks(area.getMinX(), area.getMinZ(), area.getMaxX(), area.getMaxZ());
    }

    /* Returns how many chunks a rectangle touches. */
    private long countCoveredChunks(int minX, int minZ, int maxX, int maxZ) {
        final long width = ((long) maxX >> 4) - ((long) minX >> 4) + 1;
        final long depth = ((long) maxZ >> 4) - ((long) minZ >> 4) + 1;

        return width * depth;
    }

    /* Checks whether the claim fits the limit. */
    private boolean fitsInLimit(Player player, Land land, long count) {
        final int maxChunks = Limits.getLandLimit(land, Limits.LimitType.CHUNKS_PER_LAND);

        if (ChunkManager.getChunkCount(land) + count > maxChunks) {
            Messages.send(player, "commands.claim.chunk_limit_reached");
            return false;
        }

        return true;
    }

    /* Validates the claim and claims the chunks. */
    private boolean validateAndClaim(Player player, Land land, List<Chunk> chunksToClaim) {
        final ChunkClaimEvent claimEvent = new ChunkClaimEvent(land, chunksToClaim.getFirst());
        Homestead.callEvent(claimEvent);
        if (claimEvent.isCancelled()) return false;

        final double chunkPrice = Resources.<LandsFile>get(ResourceType.Lands).getChunkPrice();
        final double totalPrice = chunkPrice * chunksToClaim.size();

        if (totalPrice > 0 && PlayerBank.get(land.getOwner()) < totalPrice) {
            Messages.send(player, "commands.claim.cannot_afford", Formatter.getBalance(totalPrice));
            return false;
        }

        if (!fitsInLimit(player, land, chunksToClaim.size())) {
            return false;
        }

        int claimedCount = 0;
        ChunkException lastError = null;

        for (Chunk chunk : chunksToClaim) {
            try {
                ChunkManager.claimChunk(land, chunk);
            } catch (ChunkException e) {
                lastError = e;
                break;
            }

            claimedCount++;
        }

        if (lastError != null && claimedCount < chunksToClaim.size()) {
            rollbackClaimedChunks(land, chunksToClaim, claimedCount);

            // Another player was faster: that must not cost him the cooldown.
            if (lastError.getReason() == ChunkException.Reason.CHUNK_ALREADY_CLAIMED) {
                Cooldown.removePlayerCooldown(player.getUniqueId());
            }

            Messages.send(player, lastError.getClaimMessage(chunksToClaim.size() == 1));
            return false;
        }

        if (claimedCount > 0) {
            if (totalPrice > 0 && !PlayerBank.withdraw(land.getOwner(), totalPrice)) {
                rollbackClaimedChunks(land, chunksToClaim, claimedCount);
                Messages.send(player, "commands.claim.cannot_afford", Formatter.getBalance(totalPrice));
                return false;
            }

            if (claimedCount == 1) {
                Messages.send(player, "commands.claim.chunk_claimed", land.getName(), Formatter.getBalance(totalPrice));
            } else {
                Messages.send(player, "commands.claim.chunks_claimed",
                        claimedCount, chunksToClaim.size(), land.getName(), Formatter.getBalance(totalPrice));
            }

            LogManager.addLog(land, player, LogManager.PredefinedLog.CLAIM_CHUNK);

            if (land.getLocation() == null) {
                land.setLocation(player.getLocation());
            }

            ChunkBorder.show(player);
        }

        return true;
    }

    /* Undoes the chunks claimed so far. */
    private void rollbackClaimedChunks(Land land, List<Chunk> chunksToClaim, int claimedCount) {
        for (int i = 0; i < claimedCount; i++) {
            ChunkManager.undoClaim(land.getUniqueId(), chunksToClaim.get(i));
        }
    }

    /* Provides the default tab completion. */
    @Override
    public List<String> onDefaultTabComplete(CommandSender sender, String[] args) {
        final List<String> suggestions = new ArrayList<>();

        if (args.length == 1) {
            for (int i = 1; i <= MAX_RADIUS; i++) {
                suggestions.add(String.valueOf(i));
            }
        }

        return suggestions;
    }
}
