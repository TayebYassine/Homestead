package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.integrations.FastAsyncWorldEditAPI;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.models.*;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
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

import java.util.*;
import java.util.stream.Collectors;

/**
 * A utility class that manages {@link Region}.
 */
public final class RegionManager {
    private RegionManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Creates a region, optionally ensuring the name is unique by appending a counter.
     *
     * @param name   the region name
     * @param player the owner of the region
     * @return the created region
     */
    public static Region createRegion(String name, OfflinePlayer player) {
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
     * Returns the total number of regions in the server.
     *
     * @return region count
     */
    public static int getRegionCount() {
        return getAll().size();
    }

    /**
     * Returns a list of every loaded region, directly from dynamic cache.
     *
     * @return list of all regions
     */
    public static List<Region> getAll() {
        return Homestead.REGION_CACHE.getAll();
    }

    /**
     * Retrieves the region with the exact ID, or null if none exists.
     *
     * @param id the region ID
     * @return the region, or {@code null}
     */
    public static Region findRegion(long id) {
        return Homestead.REGION_CACHE.get(id);
    }

    /**
     * Retrieves the region with the exact name (case-insensitive), or null if none exists.
     *
     * @param name the region name
     * @return the region, or {@code null}
     */
    public static Region findRegion(String name) {
        for (Region region : getAll()) {
            if (region.getName().equalsIgnoreCase(name)) {
                return region;
            }
        }
        return null;
    }

    /**
     * Returns all region names for tab-completion purposes.
     *
     * @return list of region names
     */
    public static List<String> getRegionNames() {
        return getAll().stream()
                .map(Region::getName)
                .collect(Collectors.toList());
    }

    /**
     * Returns a random region from the cache.
     *
     * @return a random region, or {@code null} if none exist
     */
    public static Region getRandomRegion() {
        List<Region> all = getAll();
        if (all.isEmpty()) return null;
        return all.get(new Random().nextInt(all.size()));
    }

    /**
     * Returns every unique owner across all regions.
     *
     * @return list of owner players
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
     * @param query the search query
     * @return list of matching regions
     */
    public static List<Region> searchRegions(String query) {
        String lower = query.toLowerCase();
        return getAll().stream()
                .filter(r -> r.getName().toLowerCase().contains(lower))
                .collect(Collectors.toList());
    }

    /**
     * Supplies all regions sorted alphabetically by name.
     *
     * @return sorted list of regions
     */
    public static List<Region> sortRegionsAlpha() {
        List<Region> regions = getAll();
        regions.sort(Comparator.comparing(Region::getName, String.CASE_INSENSITIVE_ORDER));
        return regions;
    }

    /**
     * Alias for {@link #sortRegionsAlpha()} with a more descriptive name.
     *
     * @return regions sorted alphabetically
     */
    public static List<Region> getRegionsSortedByName() {
        return sortRegionsAlpha();
    }

    /**
     * Produces a list ordered by the requested metric.
     * Ordering is descending for numeric criteria, ascending for creation date.
     *
     * @param type the sorting method
     * @return sorted list of regions
     */
    public static List<Region> sortRegions(RegionSorting type) {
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
     */
    public static boolean payBankToOwner(Region region, UUID ownerId) {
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
     * If configured, all linked chunks are regenerated via FastAsyncWorldEdit.
     *
     * @param id     the region ID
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
     * Transfers bank balance, chunks, sub-areas, and members.
     *
     * @param from the region to merge from (will be deleted)
     * @param to   the region to merge into
     */
    public static void mergeRegions(Region from, Region to) {
        tryToMerge(from, to, from.getOwnerId());
    }

    /**
     * Merges all data from one region into another and deletes the source region.
     *
     * @param from    the region to merge from (will be deleted)
     * @param to      the region to merge into
     * @param ownerId the owner of the source region when the merge was allowed
     * @return {@code null} if they were merged, otherwise the path of the message that says why not
     */
    public static String tryToMerge(Region from, Region to, UUID ownerId) {
        final double bank;

        // No chunk is claimed or moved, and no region is deleted, until all of it is moved.
        synchronized (Homestead.CHUNK_CACHE) {
            synchronized (from) {
                if (from.getUniqueId() == to.getUniqueId()
                        || findRegion(from.getUniqueId()) != from || findRegion(to.getUniqueId()) != to
                        || from.isBankClosed() || to.isBankClosed() || !from.getOwnerId().equals(ownerId)) {
                    return "commands.mergeaccept.3";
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
     * @param region  the region to rename
     * @param newName the desired new name
     * @return the actual name assigned (may have counter appended)
     */
    public static String renameRegion(Region region, String newName) {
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
     * Optionally logs the message if configured.
     *
     * @param region  the region to chat in
     * @param author  the player sending the message
     * @param message the message content
     */
    public static void sendPrivateChat(Region region, Player author, String message) {
        List<Player> receivers = MemberManager.getOnlineMembers(region);
        OfflinePlayer owner = region.getOwner();

        if (owner != null && owner.isOnline()) receivers.add(owner.getPlayer());

        for (Player receiver : receivers) {
            Messages.sendString(receiver, Formatter.formatPrivateChat(region.getName(), author.getName(), message));
        }

        if (Resources.<RegionsFile>get(ResourceType.Regions).isLogPrivateChat()) {
            Logger.info(String.format("[Chat] %s (UUID: %s) -> %s: %s", author.getName(), author.getUniqueId(), region.getName(), message));
        }
    }


    /**
     * Checks if a region has no chunks and no members (essentially empty).
     *
     * @param region the region
     * @return {@code true} if the region is empty
     */
    public static boolean isRegionEmpty(Region region) {
        return ChunkManager.getChunksOfRegion(region.getUniqueId()).isEmpty()
                && MemberManager.getMembersOfRegion(region.getUniqueId()).isEmpty();
    }

    /**
     * Returns how many milliseconds ago the region was created.
     *
     * @param region the region
     * @return age in milliseconds
     */
    public static long getRegionAge(Region region) {
        return System.currentTimeMillis() - region.getCreatedAt();
    }


    /**
     * Supplies every region whose owner matches the given player.
     *
     * @param player the player
     * @return list of owned regions
     */
    public static List<Region> getRegionsOwnedByPlayer(OfflinePlayer player) {
        return getRegionsOwnedByPlayer(player.getUniqueId());
    }

    /**
     * Supplies every region whose owner matches the given UUID.
     *
     * @param ownerId the owner UUID
     * @return list of owned regions
     */
    public static List<Region> getRegionsOwnedByPlayer(UUID ownerId) {
        return getAll().stream()
                .filter(r -> r.getOwnerId().equals(ownerId))
                .collect(Collectors.toList());
    }

    /**
     * Supplies every region that lists the given player as a member.
     *
     * @param player the player
     * @return list of regions
     */
    public static List<Region> getRegionsHasPlayerAsMember(OfflinePlayer player) {
        return getRegionsHasPlayerAsMember(player.getUniqueId());
    }

    /**
     * Supplies every region that lists the given player as a member.
     *
     * @param playerId the player UUID
     * @return list of regions
     */
    public static List<Region> getRegionsHasPlayerAsMember(UUID playerId) {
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
     * @return list of public regions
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
     * @return {@code true} if the player is inside the region
     */
    public static boolean isPlayerInsideRegion(Player player, Region region) {
        Chunk location = player.getLocation().getChunk();
        RegionChunk rc = ChunkManager.findChunk(location);
        return rc != null && rc.getRegionId() == region.getUniqueId();
    }


    /**
     * Returns all regions in a specific world.
     *
     * @param world the world
     * @return list of regions with chunks in that world
     */
    public static List<Region> getRegionsInWorld(World world) {
        return getRegionsInWorld(world.getUID());
    }

    /**
     * Returns all regions in a specific world.
     *
     * @param worldId the world UUID
     * @return list of regions with chunks in that world
     */
    public static List<Region> getRegionsInWorld(UUID worldId) {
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
     * @param location    the center location
     * @param chunkRadius the radius in chunks
     * @return list of nearby regions
     */
    public static List<Region> getRegionsNearLocation(Location location, int chunkRadius) {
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
     * @return the region, or {@code null} if unclaimed
     */
    public static Region getRegionAtLocation(Location location) {
        if (location.getWorld() == null) return null;
        return getRegionAtChunk(location.getChunk());
    }

    /**
     * Returns the region that owns the given chunk.
     *
     * @param chunk the chunk
     * @return the region, or {@code null} if unclaimed
     */
    public static Region getRegionAtChunk(Chunk chunk) {
        RegionChunk rc = ChunkManager.findChunk(chunk);
        if (rc == null) return null;
        return findRegion(rc.getRegionId());
    }

    /**
     * Returns regions with bank balance within a range.
     *
     * @param min minimum bank balance (inclusive)
     * @param max maximum bank balance (inclusive)
     * @return list of regions
     */
    public static List<Region> getRegionsByBankRange(double min, double max) {
        return getAll().stream()
                .filter(r -> r.getBank() >= min && r.getBank() <= max)
                .collect(Collectors.toList());
    }

    /**
     * Returns the sum of all region bank balances.
     *
     * @return total server wealth in regions
     */
    public static double getTotalServerBank() {
        return getAll().stream()
                .mapToDouble(Region::getBank)
                .sum();
    }

    /**
     * Returns the average bank balance across all regions.
     *
     * @return average balance, or {@code 0.0} if no regions
     */
    public static double getAverageBank() {
        List<Region> all = getAll();
        if (all.isEmpty()) return 0.0;
        return getTotalServerBank() / all.size();
    }

    /**
     * Returns the richest region.
     *
     * @return the region with the highest bank balance, or {@code null}
     */
    public static Region getRichestRegion() {
        return getAll().stream()
                .max(Comparator.comparingDouble(Region::getBank))
                .orElse(null);
    }

    /**
     * Returns the poorest region.
     *
     * @return the region with the lowest bank balance, or {@code null}
     */
    public static Region getPoorestRegion() {
        return getAll().stream()
                .min(Comparator.comparingDouble(Region::getBank))
                .orElse(null);
    }

    /**
     * Supplies only regions that have a welcome sign configured.
     *
     * @return list of regions with welcome signs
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
     * @return list of players who own regions with welcome signs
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
     * @return list of regions with sub-areas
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
     * @return list of regions with members
     */
    public static List<Region> getRegionsWithMembers() {
        return getAll().stream()
                .filter(r -> MemberManager.getMemberCount(r) > 0)
                .collect(Collectors.toList());
    }

    /**
     * Returns regions that have at least one ban.
     *
     * @return list of regions with bans
     */
    public static List<Region> getRegionsWithBans() {
        return getAll().stream()
                .filter(BanManager::hasActiveBans)
                .collect(Collectors.toList());
    }

    /**
     * Returns regions that have pending invites.
     *
     * @return list of regions with invites
     */
    public static List<Region> getRegionsWithInvites() {
        return getAll().stream()
                .filter(r -> InviteManager.getInviteCount(r) > 0)
                .collect(Collectors.toList());
    }

    /**
     * Returns regions with no activity (no logs) since a given timestamp.
     *
     * @param since the timestamp threshold
     * @return list of inactive regions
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
     * @param bufferMillis buffer time in milliseconds
     * @return list of regions needing upkeep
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
     * @param region     the region
     * @param upkeepCost the upkeep cost
     * @return {@code true} if bank >= upkeep cost
     */
    public static boolean canAffordUpkeep(Region region, double upkeepCost) {
        return region.getBank() >= upkeepCost;
    }

    /**
     * Computes the 1-based rank of a region within the given sorting; 0 if not found.
     *
     * @param type the sorting method
     * @param id   the region ID
     * @return 1-based rank, or {@code 0} if not found
     */
    public static int getRank(RegionSorting type, long id) {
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
     * Missing regions in a category count as last place.
     *
     * @param id the region ID
     * @return average rank across all categories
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
     * @param name the name to check
     * @return {@code true} if the name is used
     */
    public static boolean isNameUsed(String name) {
        return findRegion(name) != null;
    }

    /**
     * Removes all regions without an owner. An owner whose name is not known, or
     * a world that is not loaded now, may be there again later: nothing is
     * deleted or reset, one warning says how many there are.
     *
     * @return number of corrupted regions removed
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

    public enum RegionSorting {
        BANK,
        CHUNKS_COUNT,
        MEMBERS_COUNT,
        RATING,
        CREATION_DATE
    }
}
