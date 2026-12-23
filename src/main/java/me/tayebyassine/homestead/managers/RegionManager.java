package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.models.*;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import me.tayebyassine.homestead.resources.files.LanguageFile;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import me.tayebyassine.homestead.sessions.TargetRegionSession;
import me.tayebyassine.homestead.storage.StorageManager;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.economy.UpkeepUtility;
import me.tayebyassine.homestead.util.minecraft.players.OwedMoney;
import me.tayebyassine.homestead.util.minecraft.players.PlayerBank;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Manages {@link Region} instances stored in the region cache.
 */
public final class RegionManager {
    private RegionManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Creates a region, appending a counter until the name is unique.
     *
     * @param name the name
     * @param player the player
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static Region createRegion(@NotNull String name, @NotNull OfflinePlayer player) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        if (!Database.acceptsChanges()) {
            throw new IllegalStateException(Database.getRefusalMessage());
        }

        String newName = name;
        int counter = 1;

        while (RegionManager.isNameUsed(newName)) {
            newName = name + counter;
            counter++;
        }

        Region region = new Region(newName, player);
        region.setDisplayName(newName);
        region.setDescription(Resources.<LanguageFile>get(ResourceType.Language).getDefaultRegionDescription());
        region.setPlayerFlags(Resources.<FlagsFile>get(ResourceType.Flags).getDefaultPlayerFlags());
        region.setWorldFlags(Resources.<FlagsFile>get(ResourceType.Flags).getDefaultWorldFlags());

        if (Resources.<RegionsFile>get(ResourceType.Regions).isUpkeepEnabled()) {
            int delay = Resources.<RegionsFile>get(ResourceType.Regions).getStartUpkeep();
            region.setUpkeepAt(UpkeepUtility.getNewUpkeepAt() + (delay != 0 ? delay * 1000L : 0));
        }

        Homestead.REGION_CACHE.putOrUpdate(region);

        return region;
    }

    /**
     * Returns the total number of regions.
     *
     * @return the region count
     */
    public static int getRegionCount() {
        return getAll().size();
    }

    /**
     * Returns every loaded region directly from the cache.
     *
     * @return the all
     */
    public static List<Region> getAll() {
        return Homestead.REGION_CACHE.getAll();
    }

    /**
     * Returns the region with the given ID, or {@code null} if none exists.
     *
     * @param id the id
     * @return the result
     */
    public static Region findRegion(long id) {
        return Homestead.REGION_CACHE.get(id);
    }

    /**
     * Returns the region with the given name, ignoring case, or {@code null}.
     *
     * @param name the name
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static Region findRegion(@NotNull String name) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

        for (Region region : getAll()) {
            if (region.getName().equalsIgnoreCase(name)) {
                return region;
            }
        }
        return null;
    }

    /**
     * Returns all region names for tab completion.
     *
     * @return the region names
     */
    public static List<String> getRegionNames() {
        return getAll().stream()
                .map(Region::getName)
                .collect(Collectors.toList());
    }

    /**
     * Returns a random region, or {@code null} if none exist.
     *
     * @return the random region
     */
    public static Region getRandomRegion() {
        List<Region> all = getAll();
        if (all.isEmpty()) return null;
        return all.get(new Random().nextInt(all.size()));
    }

    /**
     * Returns every unique owner across all regions.
     *
     * @return the all owners
     */
    public static List<OfflinePlayer> getAllOwners() {
        return getAll().stream()
                .map(Region::getOwner)
                .distinct()
                .collect(Collectors.toList());
    }


    /**
     * Searches regions by name containing the given text (case-insensitive).
     *
     * @param query the query
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Region> searchRegions(@NotNull String query) {
        if (query == null) {
            throw new IllegalArgumentException("Parameter 'query' must not be null.");
        }

        String lower = query.toLowerCase();
        return getAll().stream()
                .filter(r -> r.getName().toLowerCase().contains(lower))
                .collect(Collectors.toList());
    }

    /**
     * Supplies all regions sorted alphabetically by name.
     *
     * @return the result
     */
    public static List<Region> sortRegionsAlpha() {
        List<Region> regions = getAll();
        regions.sort(Comparator.comparing(Region::getName, String.CASE_INSENSITIVE_ORDER));
        return regions;
    }

    /**
     * Alias for {@link #sortRegionsAlpha()} with a more descriptive name.
     *
     * @return the regions sorted by name
     */
    public static List<Region> getRegionsSortedByName() {
        return sortRegionsAlpha();
    }

    /**
     * Produces a list ordered by the requested metric.
     *
     * @param type the type
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Region> sortRegions(@NotNull RegionSorting type) {
        if (type == null) {
            throw new IllegalArgumentException("Parameter 'type' must not be null.");
        }

        return switch (type) {
            case BANK -> getAll().stream()
                    .sorted(Comparator.comparingDouble(Region::getBank).reversed())
                    .collect(Collectors.toList());
            case CHUNKS_COUNT -> getAll().stream()
                    .sorted(Comparator.<Region>comparingInt(region -> ChunkManager.getChunksOfRegion(region.getUniqueId()).size()).reversed())
                    .collect(Collectors.toList());
            case MEMBERS_COUNT -> getAll().stream()
                    .sorted(Comparator.<Region>comparingInt(region -> MemberManager.getMembersOfRegion(region.getUniqueId()).size()).reversed())
                    .collect(Collectors.toList());
            case RATING -> getAll().stream()
                    .sorted(Comparator.<Region>comparingDouble(RateManager::getAverageRating).reversed())
                    .collect(Collectors.toList());
            case CREATION_DATE -> getAll().stream()
                    .sorted(Comparator.comparingLong(Region::getCreatedAt).reversed())
                    .collect(Collectors.toList());
            default -> new ArrayList<>();
        };
    }


    /**
     * Gives the money of a region that is about to be deleted to its owner. The bank takes no money afterwards.
     *
     * @param region  the region
     * @param ownerId the owner when the deletion was allowed
     * @return {@code false} if the region must not be deleted: it has another owner now, or the economy refused the
     * money and it is still in the bank
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean payBankToOwner(@NotNull Region region, @NotNull UUID ownerId) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (ownerId == null) {
            throw new IllegalArgumentException("Parameter 'ownerId' must not be null.");
        }

        double amount;

        synchronized (region) {
            if (!region.getOwnerId().equals(ownerId)) {
                return false;
            }

            amount = region.closeBank();
        }

        OfflinePlayer owner = region.getOwner();

        if (owner == null || !Homestead.VAULT.isEconomyReady()) {
            OwedMoney.pay(ownerId, amount);
        } else if (!PlayerBank.deposit(owner, amount)) {
            region.reopenBank(amount);

            if (findRegion(region.getUniqueId()) == region) {
                return false;
            }

            // Another thread deleted it meanwhile.
            OwedMoney.pay(ownerId, region.closeBank());
        }

        return true;
    }

    /**
     * Permanently deletes the specified region and all related data.
     *
     * @param id the id
     */
    public static void deleteRegion(long id) {
        Region region = findRegion(id);

        if (region == null) {
            return;
        }

        // Deposits are refused from here on
        region.closeBank();

        // The renters get their deposits back
        region.endRent();

        // Delete related sub-areas
        SubAreaManager.deleteSubAreasOfRegion(id);

        // Delete related chunks
        for (RegionChunk chunk : new ArrayList<>(ChunkManager.getChunksOfRegion(id))) {
            ChunkManager.forceUnclaimChunk(region, chunk);
        }

        // Delete related members
        MemberManager.removeAllMembersOfRegion(id);

        // Delete related logs
        LogManager.deleteLogsOfRegion(id);

        // Delete related rates
        RateManager.deleteAll(id);

        // Delete related invites
        InviteManager.deleteInvitesOfRegion(id);

        // Delete related banned players
        BanManager.unbanAllPlayers(id);

        // Delete related level
        LevelManager.deleteLevelByRegion(id);

        // Delete related storage
        StorageManager.deleteStorage(id);

        // Clear player sessions
        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            Region target = TargetRegionSession.hasSession(onlinePlayer) ? TargetRegionSession.getRegion(onlinePlayer) : null;

            if (target != null && target.getUniqueId() == id) {
                TargetRegionSession.randomizeRegion(onlinePlayer);
            }
        }

        Homestead.REGION_CACHE.remove(id);

        // What was added while the rest was deleted.
        ChunkManager.deleteChunksOfRegion(id);
        StorageManager.deleteStorage(id);
    }

    /**
     * Merges all data from one region into another and deletes the source region.
     *
     * @param from the from
     * @param to the to
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void mergeRegions(@NotNull Region from, @NotNull Region to) {
        if (from == null) {
            throw new IllegalArgumentException("Parameter 'from' must not be null.");
        }

        if (to == null) {
            throw new IllegalArgumentException("Parameter 'to' must not be null.");
        }

        tryToMerge(from, to, from.getOwnerId());
    }

    /**
     * Merges all data from one region into another and deletes the source region.
     *
     * @param from    the region to merge from (will be deleted)
     * @param to      the region to merge into
     * @param ownerId the owner of the source region when the merge was allowed
     * @return {@code null} if they were merged, otherwise the path of the message that says why not
     * @throws IllegalArgumentException if a parameter is null
     */
    public static String tryToMerge(@NotNull Region from, @NotNull Region to, @NotNull UUID ownerId) {
        if (from == null) {
            throw new IllegalArgumentException("Parameter 'from' must not be null.");
        }

        if (to == null) {
            throw new IllegalArgumentException("Parameter 'to' must not be null.");
        }

        if (ownerId == null) {
            throw new IllegalArgumentException("Parameter 'ownerId' must not be null.");
        }

        final double bank;

        // No chunk is claimed or moved, and no region is deleted, until all of it is moved.
        synchronized (Homestead.CHUNK_CACHE) {
            synchronized (from) {
                if (from.getUniqueId() == to.getUniqueId()
                        || findRegion(from.getUniqueId()) != from || findRegion(to.getUniqueId()) != to
                        || from.isBankClosed() || to.isBankClosed() || !from.getOwnerId().equals(ownerId)) {
                    return "commands.mergeaccept.3";
                }

                if (WarManager.isRegionInWar(from.getUniqueId()) || WarManager.isRegionInWar(to.getUniqueId())) {
                    return "commands.mergeaccept.6";
                }

                if (!StorageManager.deleteStorageIfEmpty(from.getUniqueId())) {
                    return "commands.mergeaccept.5";
                }

                bank = from.closeBank();
            }

            moveRows(from, to);
        }

        // The other region is being deleted.
        if (bank > 0 && !to.addToBank(bank, Double.POSITIVE_INFINITY)) {
            OwedMoney.pay(from.getOwnerId(), bank);
        }

        deleteRegion(from.getUniqueId());

        return null;
    }

    /* Moves the chunks, sub areas and members to the target region. */
    private static void moveRows(Region from, Region to) {
        final List<RegionChunk> chunks = new ArrayList<>(ChunkManager.getChunksOfRegion(from.getUniqueId()));
        final List<SubArea> subAreas = SubAreaManager.getSubAreasOfRegion(from.getUniqueId());
        final List<RegionMember> members = MemberManager.getMembersOfRegion(from.getUniqueId());

        for (RegionChunk chunk : chunks) {
            chunk.setRegionId(to.getUniqueId());
        }

        for (SubArea subArea : subAreas) {
            subArea.setRegionId(to.getUniqueId());
        }

        for (RegionMember member : members) {
            // The owner and the members of the other region keep their own role.
            if (to.isOwner(member.getPlayerId()) || MemberManager.isMemberOfRegion(to.getUniqueId(), member.getPlayerId())) {
                continue;
            }

            member.setRegionId(to.getUniqueId());
        }
    }

    /**
     * Safely renames a region, ensuring the new name is unique.
     *
     * @param region the region
     * @param newName the new name
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static String renameRegion(@NotNull Region region, @NotNull String newName) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (newName == null) {
            throw new IllegalArgumentException("Parameter 'newName' must not be null.");
        }

        String actualName = newName;
        int counter = 1;

        while (isNameUsed(actualName) && !actualName.equalsIgnoreCase(region.getName())) {
            actualName = newName + counter;
            counter++;
        }

        region.setName(actualName);
        return actualName;
    }

    /**
     * Sends a private chat message to all online members and the owner of a region.
     *
     * @param region the region
     * @param author the author
     * @param message the message
     * @throws IllegalArgumentException if a parameter is null
     */
    public static void sendPrivateChat(@NotNull Region region, @NotNull Player author, @NotNull String message) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        if (author == null) {
            throw new IllegalArgumentException("Parameter 'author' must not be null.");
        }

        if (message == null) {
            throw new IllegalArgumentException("Parameter 'message' must not be null.");
        }

        List<Player> receivers = MemberManager.getOnlineMembers(region);
        OfflinePlayer owner = region.getOwner();

        if (owner != null && owner.isOnline()) receivers.add(owner.getPlayer());

        String formatted = Formatter.formatPrivateChat(region, author, message);

        for (Player receiver : receivers) {
            Messages.sendString(receiver, formatted);
        }

        if (Resources.<RegionsFile>get(ResourceType.Regions).isLogPrivateChat()) {
            Logger.info(String.format("[Chat] %s (UUID: %s) -> %s: %s", author.getName(), author.getUniqueId(), region.getName(), message));
        }
    }


    /**
     * Checks if a region has no chunks and no members (essentially empty).
     *
     * @param region the region
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isRegionEmpty(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return ChunkManager.getChunksOfRegion(region.getUniqueId()).isEmpty()
                && MemberManager.getMembersOfRegion(region.getUniqueId()).isEmpty();
    }

    /**
     * Returns how many milliseconds ago the region was created.
     *
     * @param region the region
     * @return the region age
     * @throws IllegalArgumentException if a parameter is null
     */
    public static long getRegionAge(@NotNull Region region) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return System.currentTimeMillis() - region.getCreatedAt();
    }


    /**
     * Supplies every region whose owner matches the given player.
     *
     * @param player the player
     * @return the regions owned by player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Region> getRegionsOwnedByPlayer(@NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getRegionsOwnedByPlayer(player.getUniqueId());
    }

    /**
     * Supplies every region whose owner matches the given UUID.
     *
     * @param ownerId the owner id
     * @return the regions owned by player
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Region> getRegionsOwnedByPlayer(@NotNull UUID ownerId) {
        if (ownerId == null) {
            throw new IllegalArgumentException("Parameter 'ownerId' must not be null.");
        }

        return getAll().stream()
                .filter(r -> r.getOwnerId().equals(ownerId))
                .collect(Collectors.toList());
    }

    /**
     * Supplies every region that lists the given player as a member.
     *
     * @param player the player
     * @return the regions has player as member
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Region> getRegionsHasPlayerAsMember(@NotNull OfflinePlayer player) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        return getRegionsHasPlayerAsMember(player.getUniqueId());
    }

    /**
     * Supplies every region that lists the given player as a member.
     *
     * @param playerId the player id
     * @return the regions has player as member
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Region> getRegionsHasPlayerAsMember(@NotNull UUID playerId) {
        if (playerId == null) {
            throw new IllegalArgumentException("Parameter 'playerId' must not be null.");
        }

        List<Region> regions = new ArrayList<>();
        for (Region region : getAll()) {
            if (MemberManager.isMemberOfRegion(region.getUniqueId(), playerId)) {
                regions.add(region);
            }
        }
        return regions;
    }

    /**
     * Supplies regions flagged as public (passthrough + teleport-spawn).
     *
     * @return the public regions
     */
    public static List<Region> getPublicRegions() {
        List<Region> regions = new ArrayList<>();
        for (Region region : getAll()) {
            if (region.isPublic()) {
                regions.add(region);
            }
        }
        return regions;
    }

    /**
     * Tests whether the player's current chunk is claimed by the supplied region.
     *
     * @param player the player
     * @param region the region
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isPlayerInsideRegion(@NotNull Player player, @NotNull Region region) {
        if (player == null) {
            throw new IllegalArgumentException("Parameter 'player' must not be null.");
        }

        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        Chunk location = player.getLocation().getChunk();
        RegionChunk rc = ChunkManager.findChunk(location);
        return rc != null && rc.getRegionId() == region.getUniqueId();
    }


    /**
     * Returns all regions in a specific world.
     *
     * @param world the world
     * @return the regions in world
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Region> getRegionsInWorld(@NotNull World world) {
        if (world == null) {
            throw new IllegalArgumentException("Parameter 'world' must not be null.");
        }

        return getRegionsInWorld(world.getUID());
    }

    /**
     * Returns all regions in a specific world.
     *
     * @param worldId the world id
     * @return the regions in world
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Region> getRegionsInWorld(@NotNull UUID worldId) {
        if (worldId == null) {
            throw new IllegalArgumentException("Parameter 'worldId' must not be null.");
        }

        Set<Long> regionIds = ChunkManager.getChunksInWorld(worldId).stream()
                .map(RegionChunk::getRegionId)
                .collect(Collectors.toSet());

        List<Region> regions = new ArrayList<>();
        for (Long id : regionIds) {
            Region region = findRegion(id);
            if (region != null) regions.add(region);
        }
        return regions;
    }

    /**
     * Returns regions within a chunk radius of a location.
     *
     * @param location the location
     * @param chunkRadius the chunk radius
     * @return the regions near location
     * @throws IllegalArgumentException if a parameter is null
     */
    public static List<Region> getRegionsNearLocation(@NotNull Location location, int chunkRadius) {
        if (location == null) {
            throw new IllegalArgumentException("Parameter 'location' must not be null.");
        }

        World world = location.getWorld();
        if (world == null) return Collections.emptyList();
        UUID worldId = world.getUID();
        Chunk center = location.getChunk();
        int cx = center.getX(), cz = center.getZ();
        Set<Long> nearbyRegions = new HashSet<>();

        for (int x = -chunkRadius; x <= chunkRadius; x++) {
            for (int z = -chunkRadius; z <= chunkRadius; z++) {
                RegionChunk rc = ChunkManager.findChunk(worldId, cx + x, cz + z);
                if (rc != null) {
                    nearbyRegions.add(rc.getRegionId());
                }
            }
        }

        List<Region> result = new ArrayList<>();
        for (Long id : nearbyRegions) {
            Region region = findRegion(id);
            if (region != null) result.add(region);
        }
        return result;
    }

    /**
     * Returns the region that owns the chunk at the given location.
     *
     * @param location the location
     * @return the region at location
     * @throws IllegalArgumentException if a parameter is null
     */
    public static Region getRegionAtLocation(@NotNull Location location) {
        if (location == null) {
            throw new IllegalArgumentException("Parameter 'location' must not be null.");
        }

        if (location.getWorld() == null) return null;
        return getRegionAtChunk(location.getChunk());
    }

    /**
     * Returns the region that owns the given chunk.
     *
     * @param chunk the chunk
     * @return the region at chunk
     * @throws IllegalArgumentException if a parameter is null
     */
    public static Region getRegionAtChunk(@NotNull Chunk chunk) {
        if (chunk == null) {
            throw new IllegalArgumentException("Parameter 'chunk' must not be null.");
        }

        RegionChunk rc = ChunkManager.findChunk(chunk);
        if (rc == null) return null;
        return findRegion(rc.getRegionId());
    }

    /**
     * Returns regions with bank balance within a range.
     *
     * @param min the min
     * @param max the max
     * @return the regions by bank range
     */
    public static List<Region> getRegionsByBankRange(double min, double max) {
        return getAll().stream()
                .filter(r -> r.getBank() >= min && r.getBank() <= max)
                .collect(Collectors.toList());
    }

    /**
     * Returns the sum of all region bank balances.
     *
     * @return the total server bank
     */
    public static double getTotalServerBank() {
        return getAll().stream()
                .mapToDouble(Region::getBank)
                .sum();
    }

    /**
     * Returns the average bank balance across all regions.
     *
     * @return the average bank
     */
    public static double getAverageBank() {
        List<Region> all = getAll();
        if (all.isEmpty()) return 0.0;
        return getTotalServerBank() / all.size();
    }

    /**
     * Returns the richest region.
     *
     * @return the richest region
     */
    public static Region getRichestRegion() {
        return getAll().stream()
                .max(Comparator.comparingDouble(Region::getBank))
                .orElse(null);
    }

    /**
     * Returns the poorest region.
     *
     * @return the poorest region
     */
    public static Region getPoorestRegion() {
        return getAll().stream()
                .min(Comparator.comparingDouble(Region::getBank))
                .orElse(null);
    }

    /**
     * Supplies only regions that have a welcome sign configured.
     *
     * @return the regions with welcome signs
     */
    public static List<Region> getRegionsWithWelcomeSigns() {
        List<Region> filtered = new ArrayList<>();
        for (Region region : getAll()) {
            if (region.getWelcomeSign() != null) {
                filtered.add(region);
            }
        }
        return filtered;
    }

    /**
     * Supplies owners of regions that possess a welcome sign.
     *
     * @return the players with regions has welcome signs
     */
    public static List<OfflinePlayer> getPlayersWithRegionsHasWelcomeSigns() {
        List<OfflinePlayer> filtered = new ArrayList<>();
        for (Region region : getAll()) {
            if (region.getWelcomeSign() != null) {
                filtered.add(region.getOwner());
            }
        }
        return filtered;
    }

    /**
     * Returns regions that have at least one sub-area.
     *
     * @return the regions with sub areas
     */
    public static List<Region> getRegionsWithSubAreas() {
        Set<Long> regionIds = SubAreaManager.getAll().stream()
                .map(SubArea::getRegionId)
                .collect(Collectors.toSet());

        List<Region> result = new ArrayList<>();
        for (Long id : regionIds) {
            Region region = findRegion(id);
            if (region != null) result.add(region);
        }
        return result;
    }

    /**
     * Returns regions that have at least one member.
     *
     * @return the regions with members
     */
    public static List<Region> getRegionsWithMembers() {
        return getAll().stream()
                .filter(r -> MemberManager.getMemberCount(r) > 0)
                .collect(Collectors.toList());
    }

    /**
     * Returns regions that have at least one ban.
     *
     * @return the regions with bans
     */
    public static List<Region> getRegionsWithBans() {
        return getAll().stream()
                .filter(BanManager::hasActiveBans)
                .collect(Collectors.toList());
    }

    /**
     * Returns regions that have pending invites.
     *
     * @return the regions with invites
     */
    public static List<Region> getRegionsWithInvites() {
        return getAll().stream()
                .filter(r -> InviteManager.getInviteCount(r) > 0)
                .collect(Collectors.toList());
    }

    /**
     * Returns regions with no activity (no logs) since a given timestamp.
     *
     * @param since the since
     * @return the inactive regions
     */
    public static List<Region> getInactiveRegions(long since) {
        return getAll().stream()
                .filter(r -> {
                    RegionLog latest = LogManager.getLatestLog(r);
                    return latest == null || latest.getSentAt() < since;
                })
                .collect(Collectors.toList());
    }

    /**
     * Returns regions whose upkeep is due (upkeepAt &lt;= current time + buffer).
     *
     * @param bufferMillis the buffer millis
     * @return the regions needing upkeep
     */
    public static List<Region> getRegionsNeedingUpkeep(long bufferMillis) {
        long threshold = System.currentTimeMillis() + bufferMillis;
        return getAll().stream()
                .filter(r -> r.getUpkeepAt() <= threshold)
                .collect(Collectors.toList());
    }

    /**
     * Checks if a region can afford its upkeep based on current bank balance.
     *
     * @param region the region
     * @param upkeepCost the upkeep cost
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean canAffordUpkeep(@NotNull Region region, double upkeepCost) {
        if (region == null) {
            throw new IllegalArgumentException("Parameter 'region' must not be null.");
        }

        return region.getBank() >= upkeepCost;
    }

    /**
     * Computes the 1-based rank of a region within the given sorting; 0 if not found.
     *
     * @param type the type
     * @param id the id
     * @return the rank
     * @throws IllegalArgumentException if a parameter is null
     */
    public static int getRank(@NotNull RegionSorting type, long id) {
        if (type == null) {
            throw new IllegalArgumentException("Parameter 'type' must not be null.");
        }

        List<Region> regions = sortRegions(type);
        for (int i = 0; i < regions.size(); i++) {
            if (regions.get(i).getUniqueId() == id) {
                return i + 1;
            }
        }
        return 0;
    }

    /**
     * Averages the region's ranks across all metrics to give a global standing.
     *
     * @param id the id
     * @return the global rank
     */
    public static int getGlobalRank(long id) {
        Region target = findRegion(id);
        if (target == null) return 0;

        int sum = 0;
        int categories = 0;
        for (RegionSorting type : RegionSorting.values()) {
            List<Region> sorted = sortRegions(type);
            int rank = sorted.size();
            for (int i = 0; i < sorted.size(); i++) {
                if (sorted.get(i).getUniqueId() == id) {
                    rank = i + 1;
                    break;
                }
            }
            sum += rank;
            categories++;
        }
        return categories == 0 ? 0 : (int) Math.round((double) sum / categories);
    }

    /**
     * Checks whether any region already carries the supplied name, ignoring case.
     *
     * @param name the name
     * @return the result
     * @throws IllegalArgumentException if a parameter is null
     */
    public static boolean isNameUsed(@NotNull String name) {
        if (name == null) {
            throw new IllegalArgumentException("Parameter 'name' must not be null.");
        }

        return findRegion(name) != null;
    }

    /**
     * Removes all regions without an owner. An owner whose name is not known, or a world that is not loaded
     * now, may be there again later: nothing is deleted or reset, one warning says how many there are.
     *
     * @return the result
     */
    public static int cleanupInvalidRegions() {
        List<Long> toRemove = new ArrayList<>();
        int names = 0;
        int places = 0;

        for (Region region : getAll()) {
            if (region.getOwnerId() == null) {
                toRemove.add(region.getUniqueId());
                continue;
            }

            OfflinePlayer owner = region.getOwner();

            if (owner == null || owner.getName() == null) names++;
            if (region.getLocation() != region.getStoredLocation()) places++;
            if (region.getWelcomeSign() != region.getStoredWelcomeSign()) places++;
        }

        for (RegionMember member : Homestead.MEMBER_CACHE.getAll()) {
            OfflinePlayer player = member.getPlayer();

            if (player == null || player.getName() == null) names++;
        }

        for (RegionChunk chunk : ChunkManager.getAll()) {
            if (chunk.getWorld() == null) places++;
        }

        if (names + places > 0) {
            Logger.warning(names + " owners or members whose name is not known and " + places + " chunks, homes or signs of worlds that are not loaded: they are kept.");
        }

        for (Long id : toRemove) {
            deleteRegion(id);
        }
        return toRemove.size();
    }

    /* Sorting options for regions. */
    public enum RegionSorting {
        BANK,
        CHUNKS_COUNT,
        MEMBERS_COUNT,
        RATING,
        CREATION_DATE
    }
}
