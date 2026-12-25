package me.tayebyassine.homestead.commands.operator.subcommands;

import biz.princeps.landlord.api.ILandLord;
import biz.princeps.landlord.api.IOwnedLand;
import com.cjburkey.claimchunk.ClaimChunk;
import com.cjburkey.claimchunk.chunk.ChunkPos;
import me.angeschossen.lands.api.integration.LandsIntegration;
import me.angeschossen.lands.api.land.ChunkCoordinate;
import me.angeschossen.lands.api.land.Land;
import me.ryanhamshire.GriefPrevention.Claim;
import me.ryanhamshire.GriefPrevention.ClaimPermission;
import me.ryanhamshire.GriefPrevention.GriefPrevention;
import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.commands.CommandSenderType;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.exceptions.ChunkException;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.util.java.ListUtils;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import me.tayebyassine.homestead.util.minecraft.plugins.IntegrationUtility;
import net.william278.huskclaims.api.BukkitHuskClaimsAPI;
import net.william278.huskclaims.claim.ClaimWorld;
import org.bukkit.Bukkit;
import org.bukkit.Chunk;
import org.bukkit.OfflinePlayer;
import org.bukkit.World;
import org.bukkit.command.CommandSender;

import java.util.*;

/**
 * Admin sub-command ({@code /hsadmin import}) that imports lands and members from another
 * land-claiming plugin.
 */
public final class ImportSubCmd extends SubCommandBuilder {

    /* Creates the import subcommand. */
    public ImportSubCmd() {
        super("import");
        setAdminPermission();
        setUsage("/hsadmin import [plugin]");
        setAllowedCommandSenders(CommandSenderType.CONSOLE);
    }

    /* Runs the command logic. */
    @Override
    public boolean onExecution(CommandSender sender, String[] args) {
        if (Database.refusesChanges(sender)) {
            return true;
        }

        if (args.length < 1) {
            Logger.error("Insufficient arguments, usage: ", getUsage());
            return true;
        }

        switch (args[0].toLowerCase()) {
            case "griefprevention" -> importFromGriefPrevention();
            case "landlord" -> importFromLandLord();
            case "claimchunk" -> importFromClaimChunk();
            case "lands" -> importFromLands();
            case "huskclaims" -> importFromHuskClaims();
            default -> {
                Logger.error("Invalid plugin name provided.");
                return true;
            }
        }

        return true;
    }

    /* Imports data from GriefPrevention. */
    private void importFromGriefPrevention() {
        if (!isInstalled("GriefPrevention")) {
            Logger.error("The plugin 'GriefPrevention' was not found, or probably disabled.");
            return;
        }

        Collection<Claim> claims = GriefPrevention.instance.dataStore.getClaims();

        for (Claim claim : claims) {
            OfflinePlayer owner = Homestead.getInstance().getOfflinePlayerSync(claim.getOwnerID());

            if (owner == null) {
                continue;
            }

            me.tayebyassine.homestead.database.models.Land land = LandManager.createLand(owner.getName(), owner);

            for (Chunk chunk : claim.getChunks()) {
                if (!ChunkManager.isChunkClaimed(chunk)) {
                    tryClaimChunk(land.getUniqueId(), chunk);
                }
            }

            for (OfflinePlayer player : Homestead.getInstance().getOfflinePlayersSync()) {
                if (PlayerUtility.equals(player, owner)) {
                    continue;
                }

                ClaimPermission permission = claim.getPermission(player.getUniqueId().toString());

                if (!MemberManager.isMemberOfLand(land, player) && permission != null) {
                    addMemberWithLandFlags(player, land);
                }
            }

            logImportedLand(land, owner.getName(), owner.getUniqueId());
        }

        Logger.info("Done!");
        ListUtils.printTable(new String[]{"Model", "Imported"}, DataStats.dataRows());
    }

    /* Imports data from LandLord. */
    private void importFromLandLord() {
        if (!isInstalled("LandLord")) {
            Logger.error("The plugin 'LandLord' was not found, or probably disabled.");
            return;
        }

        ILandLord landlord = (ILandLord) Bukkit.getPluginManager().getPlugin("Landlord");
        Set<IOwnedLand> chunks = landlord.getWGManager().getRegions();

        for (IOwnedLand chunk : chunks) {
            OfflinePlayer owner = Bukkit.getOfflinePlayer(chunk.getOwner());

            me.tayebyassine.homestead.database.models.Land land = LandManager.getLandsOwnedByPlayer(owner).isEmpty()
                    ? LandManager.createLand(owner.getName(), owner)
                    : LandManager.getLandsOwnedByPlayer(owner).getFirst();

            if (!ChunkManager.isChunkClaimed(chunk.getChunk())) {
                tryClaimChunk(land.getUniqueId(), chunk.getChunk());
            }

            for (UUID friendUuid : chunk.getFriends()) {
                OfflinePlayer friend = Homestead.getInstance().getOfflinePlayerSync(friendUuid);

                if (friend == null || PlayerUtility.equals(friend, owner)) {
                    continue;
                }

                if (!MemberManager.isMemberOfLand(land, friend)) {
                    addMemberWithLandFlags(friend, land);
                }
            }

            if (LandManager.getLandsOwnedByPlayer(owner).size() == 1) {
                logImportedLand(land, owner.getName(), owner.getUniqueId());
            }
        }

        Logger.info("Done!");
        ListUtils.printTable(new String[]{"Model", "Imported"}, DataStats.dataRows());
    }

    /* Imports data from ClaimChunk. */
    private void importFromClaimChunk() {
        if (!isInstalled("ClaimChunk")) {
            Logger.error("The plugin 'ClaimChunk' was not found, or probably disabled.");
            return;
        }

        ClaimChunk claimChunk = ClaimChunk.getInstance();

        for (OfflinePlayer offlinePlayer : Homestead.getInstance().getOfflinePlayersSync()) {
            if (offlinePlayer.getName() == null) {
                continue;
            }

            ChunkPos[] chunkPositions = claimChunk.getChunkHandler()
                    .getClaimedChunks(offlinePlayer.getUniqueId());

            if (chunkPositions.length == 0) {
                continue;
            }

            me.tayebyassine.homestead.database.models.Land land = LandManager.createLand(offlinePlayer.getName(), offlinePlayer);

            for (ChunkPos chunkPos : chunkPositions) {
                Chunk chunk = ChunkManager.getFromLocation(Bukkit.getWorld(chunkPos.world()),
                        chunkPos.x(), chunkPos.z());

                if (!ChunkManager.isChunkClaimed(chunk)) {
                    tryClaimChunk(land.getUniqueId(), chunk);
                }
            }

            logImportedLand(land, offlinePlayer.getName(), offlinePlayer.getUniqueId());
        }

        Logger.info("Done!");
        ListUtils.printTable(new String[]{"Model", "Imported"}, DataStats.dataRows());
    }

    /* Imports data from Lands. */
    private void importFromLands() {
        if (!isInstalled("Lands")) {
            Logger.error("The plugin 'Lands' was not found, or probably disabled.");
            return;
        }

        LandsIntegration landsApi = new LandsIntegration(Homestead.getInstance());

        for (Land land : landsApi.getLands()) {
            OfflinePlayer owner = Homestead.getInstance().getOfflinePlayerSync(land.getOwnerUID());

            if (owner == null) {
                continue;
            }

            me.tayebyassine.homestead.database.models.Land importedLand = LandManager.createLand(owner.getName(), owner);

            for (World world : Bukkit.getWorlds()) {
                for (ChunkCoordinate chunkCoord : Objects.requireNonNull(land.getChunks(world))) {
                    Chunk chunk = ChunkManager.getFromLocation(world, chunkCoord.getX(), chunkCoord.getZ());

                    if (!ChunkManager.isChunkClaimed(chunk)) {
                        tryClaimChunk(importedLand.getUniqueId(), chunk);
                    }
                }
            }

            for (UUID trustedUuid : land.getTrustedPlayers()) {
                OfflinePlayer trusted = Homestead.getInstance().getOfflinePlayerSync(trustedUuid);

                if (trusted == null || PlayerUtility.equals(trusted, owner)) {
                    continue;
                }

                if (!MemberManager.isMemberOfLand(importedLand, trusted)) {
                    addMemberWithLandFlags(trusted, importedLand);
                }
            }

            logImportedLand(importedLand, owner.getName(), owner.getUniqueId());
        }

        Logger.info("Done!");
        ListUtils.printTable(new String[]{"Model", "Imported"}, DataStats.dataRows());
    }

    /* Imports data from HuskClaims. */
    private void importFromHuskClaims() {
        if (!isInstalled("HuskClaims")) {
            Logger.error("The plugin 'HuskClaims' was not found, or probably disabled.");
            return;
        }

        BukkitHuskClaimsAPI api = BukkitHuskClaimsAPI.getInstance();

        for (OfflinePlayer offlinePlayer : Homestead.getInstance().getOfflinePlayersSync()) {
            if (offlinePlayer.getName() == null) {
                continue;
            }

            me.tayebyassine.homestead.database.models.Land land = LandManager.createLand(offlinePlayer.getName(), offlinePlayer);

            for (World world : Bukkit.getWorlds()) {
                net.william278.huskclaims.position.World huskWorld = api.getWorld(world.getName());
                Optional<ClaimWorld> claimWorld = api.getClaimWorld(huskWorld);

                claimWorld.ifPresent(worldClaims -> worldClaims.getClaims().forEach(claim -> {
                    claim.getRegion().getChunks().forEach(chunkPos -> {
                        Chunk chunk = ChunkManager.getFromLocation(world, chunkPos[0], chunkPos[1]);

                        if (!ChunkManager.isChunkClaimed(chunk)) {
                            tryClaimChunk(land.getUniqueId(), chunk);
                        }
                    });
                }));

                logImportedLand(land, offlinePlayer.getName(), offlinePlayer.getUniqueId());
            }
        }

        Logger.info("Done!");
        ListUtils.printTable(new String[]{"Model", "Imported"}, DataStats.dataRows());
    }

    /* Claims a chunk and ignores chunks that cannot be claimed. */
    private static void tryClaimChunk(long landId, Chunk chunk) {
        try {
            ChunkManager.claimChunk(landId, chunk);
        } catch (ChunkException ignored) {
        }
    }

    /* Returns tab completion options. */
    @Override
    public List<String> onTabComplete(CommandSender sender, String[] args) {
        List<String> suggestions = new ArrayList<>();

        if (args.length == 1) {
            suggestions.addAll(List.of("GriefPrevention", "LandLord", "ClaimChunk", "Lands", "HuskClaims"));
        }

        return suggestions;
    }

    /* Adds the member with land flags. */
    private void addMemberWithLandFlags(OfflinePlayer player, me.tayebyassine.homestead.database.models.Land land) {
        MemberManager.addMemberToLand(player, land);
        MemberManager.getMemberOfLand(land, player).setPlayerFlags(land.getPlayerFlags());
    }

    /* Logs one imported land. */
    private void logImportedLand(me.tayebyassine.homestead.database.models.Land land, String ownerName, UUID ownerId) {
        Logger.info(String.format("Imported land: Name=%s, ID=%s, Owner=%s (%s)",
                land.getName(), land.getUniqueId(), ownerName, ownerId));
    }

    /* Checks whether the plugin is installed. */
    private boolean isInstalled(String pluginName) {
        try {
            return IntegrationUtility.isEnabled(pluginName);
        } catch (NoClassDefFoundError e) {
            return false;
        }
    }
}





