package me.tayebyassine.homestead.commands.standard;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.api.events.chunk.ChunkClaimEvent;
import me.tayebyassine.homestead.api.events.land.LandCreateEvent;
import me.tayebyassine.homestead.borders.ChunkBorder;
import me.tayebyassine.homestead.commands.CommandBuilder;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.exceptions.ChunkException;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.integrations.WorldGuardAPI;
import me.tayebyassine.homestead.listeners.selection.SelectionToolListener;
import me.tayebyassine.homestead.listeners.selection.SelectionToolListener.Selection;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.TargetLandSession;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.chunks.ChunkUtility;
import me.tayebyassine.homestead.util.minecraft.limits.Limits;
import me.tayebyassine.homestead.util.minecraft.players.PlayerBank;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.Chunk;
import org.bukkit.block.Block;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;

import java.util.ArrayList;
import java.util.List;

/**
 * Player command ({@code /claim}) that claims chunks, either from a wand selection or around the
 * player with an optional radius.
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
        Player player = asPlayer(sender);
        if (player == null) {
            return false;
        }

        if (Cooldown.hasCooldown(player, Cooldown.Type.LAND_CHUNK_CLAIM)) {
            Cooldown.sendCooldownMessage(player);
            return true;
        }

        Selection session = SelectionToolListener.getPlayerSession(player);

        if (session != null) {
            return claimWithSelection(player, session);
        }

        return claimWithRadius(player, args);
    }

    /* Claims the chunks inside the current selection. */
    private boolean claimWithSelection(Player player, Selection session) {
        Land land = getOrCreateLand(player);
        if (land == null) {
            return true;
        }

        if (!PlayerUtility.hasControlPermissionFlag(
                land,
                player,
                ControlFlag.CLAIM_CHUNKS,
                true)) {
            return true;
        }

        Block firstCorner = session.getFirstPosition();
        Block secondCorner = session.getSecondPosition();

        if (!firstCorner.getWorld().equals(secondCorner.getWorld())) {
            Messages.send(player, "commands.claim.0");
            return true;
        }

        if (!fitsInLimit(player, land, ChunkUtility.countChunksInArea(firstCorner, secondCorner))) {
            return true;
        }

        Cooldown.startCooldown(player, Cooldown.Type.LAND_CHUNK_CLAIM);

        List<Chunk> chunksToClaim = new ArrayList<>();

        for (Chunk chunk : ChunkUtility.getChunksInArea(firstCorner, secondCorner)) {
            if (ChunkManager.isChunkInDisabledWorld(chunk)) {
                Messages.send(player, "commands.claim.1");
                return true;
            }

            if (Resources.<ConfigFile>get(ResourceType.Config).protectWorldGuardLands()
                    && WorldGuardAPI.isChunkInLand(chunk)) {
                Messages.send(player, "commands.claim.2");
                return true;
            }

            if (ChunkManager.findChunk(chunk) != null) {
                Messages.send(player, "commands.claim.3");
                return true;
            }

            chunksToClaim.add(chunk);
        }

        if (chunksToClaim.isEmpty()) {
            Messages.send(player, "commands.claim.4");
            return true;
        }

        if (!validateAndClaim(player, land, chunksToClaim)) {
            return true;
        }

        SelectionToolListener.cancelPlayerSession(player);

        return true;
    }

    /* Claims the chunks around the player in a radius. */
    private boolean claimWithRadius(Player player, String[] args) {
        int radius = 1;

        if (args.length > 1 && args[0].equalsIgnoreCase("radius")) {
            try {
                radius = Integer.parseInt(args[1]);

                if (radius < 1 || radius > MAX_RADIUS) {
                    Messages.send(player, "commands.claim.5");
                    return true;
                }
            } catch (NumberFormatException e) {
                Messages.send(player, "commands.claim.6");
                return true;
            }
        }

        Cooldown.startCooldown(player, Cooldown.Type.LAND_CHUNK_CLAIM);

        Chunk centerChunk = player.getLocation().getChunk();
        int centerX = centerChunk.getX();
        int centerZ = centerChunk.getZ();

        List<Chunk> chunksToClaim = new ArrayList<>();
        for (int x = centerX - (radius - 1); x <= centerX + (radius - 1); x++) {
            for (int z = centerZ - (radius - 1); z <= centerZ + (radius - 1); z++) {
                Chunk chunk = centerChunk.getWorld().getChunkAt(x, z, false);

                if (ChunkManager.isChunkInDisabledWorld(chunk)) {
                    Messages.send(player, radius == 1 ? "commands.claim.14" : "commands.claim.1");
                    return true;
                }

                if (Resources.<ConfigFile>get(ResourceType.Config).protectWorldGuardLands()
                        && WorldGuardAPI.isChunkInLand(chunk)) {
                    Messages.send(player, radius == 1 ? "commands.claim.15" : "commands.claim.2");
                    return true;
                }

                if (ChunkManager.findChunk(chunk) != null) {
                    Messages.send(player, radius == 1 ? "commands.claim.16" : "commands.claim.3");
                    return true;
                }

                chunksToClaim.add(chunk);
            }
        }

        Land land = getOrCreateLand(player);
        if (land == null) {
            return true;
        }

        if (!PlayerUtility.hasControlPermissionFlag(
                land,
                player,
                ControlFlag.CLAIM_CHUNKS,
                true)) {
            return true;
        }

        validateAndClaim(player, land, chunksToClaim);

        return true;
    }

    /* Checks whether the claim fits the limit. */
    private boolean fitsInLimit(Player player, Land land, long count) {
        int maxChunks = Limits.getLandLimit(land, Limits.LimitType.CHUNKS_PER_LAND);

        if (ChunkManager.getChunkCount(land) + count > maxChunks) {
            Messages.send(player, "commands.claim.8");
            return false;
        }

        return true;
    }

    /* Validates the claim and claims the chunks. */
    private boolean validateAndClaim(Player player, Land land, List<Chunk> chunksToClaim) {
        ChunkClaimEvent claimEvent = new ChunkClaimEvent(land, chunksToClaim.getFirst());
        Homestead.callEvent(claimEvent);
        if (claimEvent.isCancelled()) return false;

        double chunkPrice = Resources.<LandsFile>get(ResourceType.Lands).getChunkPrice();
        double totalPrice = chunkPrice * chunksToClaim.size();

        if (totalPrice > 0 && PlayerBank.get(land.getOwner()) < totalPrice) {
            Messages.send(player, "commands.claim.7", Formatter.getBalance(totalPrice));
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
                Messages.send(player, "commands.claim.7", Formatter.getBalance(totalPrice));
                return false;
            }

            if (claimedCount == 1) {
                Messages.send(player, "commands.claim.11", land.getName(), Formatter.getBalance(totalPrice));
            } else {
                Messages.send(player, "commands.claim.12",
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

    /* Returns the land, or creates it when missing. */
    private Land getOrCreateLand(Player player) {
        Land land = TargetLandSession.getLand(player);

        if (land == null) {
            if (!LandManager.getLandsOwnedByPlayer(player).isEmpty()) {
                TargetLandSession.randomizeLand(player);
                land = TargetLandSession.getLand(player);
            } else {
                if (!player.hasPermission("homestead.actions.lands.create")) {
                    return null;
                }

                if (Limits.hasReachedLimit(player, null, Limits.LimitType.LANDS)) {
                    Messages.send(player, "commands.claim.13");
                    return null;
                }

                land = LandManager.createLand(player.getName(), player);

                LandCreateEvent createEvent = new LandCreateEvent(land, player);
                Homestead.callEvent(createEvent);
                if (createEvent.isCancelled()) {
                    LandManager.deleteLand(land.getUniqueId());
                    return null;
                }

                TargetLandSession.newSession(player, land);
            }
        }

        return land;
    }

    /* Provides the default tab completion. */
    @Override
    public List<String> onDefaultTabComplete(CommandSender sender, String[] args) {
        List<String> suggestions = new ArrayList<>();

        if (args.length == 1) {
            for (int i = 1; i <= MAX_RADIUS; i++) {
                suggestions.add(String.valueOf(i));
            }
        }

        return suggestions;
    }
}




