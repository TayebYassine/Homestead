package me.tayebyassine.homestead.managers;

import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.database.models.*;
import me.tayebyassine.homestead.database.models.Chunk;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import me.tayebyassine.homestead.resources.files.LanguageFile;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.storage.StorageManager;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.economy.UpkeepUtility;
import me.tayebyassine.homestead.utility.player.OwedMoney;
import me.tayebyassine.homestead.utility.player.PlayerBank;
import me.tayebyassine.homestead.utility.time.LandTime;
import me.tayebyassine.homestead.utility.weather.LandWeather;
import org.bukkit.*;
import org.bukkit.entity.Player;
import org.jetbrains.annotations.NotNull;

import java.util.*;
import java.util.stream.Collectors;
import org.jetbrains.annotations.Nullable;

/**
 * Manages {@link Land} instances stored in the land cache.
 */
public final class LandManager {
    private LandManager() {
        throw new AssertionError("Uninstantiable class");
    }

    /**
     * Creates a land, appending a counter until the name is unique.
     *
     * @param name Name to use.
     * @param player Target player.
     * @return Newly created land.
     */
    public static Land createLand(@NotNull String name, @NotNull OfflinePlayer player) {
        if (!Database.acceptsChanges()) {
            throw new IllegalStateException(Database.getRefusalMessage());
        }

        String newName = name;
        int counter = 1;

        while (LandManager.isNameUsed(newName)) {
            newName = name + counter;
            counter++;
        }

        final Land land = new Land(newName, player.getUniqueId(), Homestead.CLAIM_TYPE);
        land.setDisplayName(newName);
        land.setDescription(Resources.<LanguageFile>get(ResourceType.Language).getDefaultLandDescription());
        land.setPlayerFlags(Resources.<FlagsFile>get(ResourceType.Flags).getDefaultPlayerFlags());
        land.setWorldFlags(Resources.<FlagsFile>get(ResourceType.Flags).getDefaultWorldFlags());

        if (Resources.<LandsFile>get(ResourceType.Lands).isUpkeepEnabled()) {
            final int delay = Resources.<LandsFile>get(ResourceType.Lands).getStartUpkeep();
            land.setUpkeepAt(UpkeepUtility.getNewUpkeepAt() + (delay != 0 ? delay * 1000L : 0));
        }

        Homestead.LAND_CACHE.putOrUpdate(land);

        GroupManager.createDefaultGroups(land, Resources.<LandsFile>get(ResourceType.Lands).getDefaultGroups());

        return land;
    }

    /**
     * Returns the total number of lands.
     *
     * @return Total number of lands.
     */
    public static int getLandCount() {
        return getAll().size();
    }

    /**
     * Returns every loaded land directly from the cache.
     *
     * @return Every loaded land directly from the cache.
     */
    public static List<Land> getAll() {
        return Homestead.LAND_CACHE.getAll();
    }

    /**
     * Returns the land with the given ID, or {@code null} if none exists.
     *
     * @param id ID of the land.
     * @return Land with the given ID, or {@code null} if none exists.
     */
    @Nullable
    public static Land findLand(long id) {
        return Homestead.LAND_CACHE.get(id);
    }

    /**
     * Returns the land with the given name, ignoring case, or {@code null}.
     *
     * @param name Name to look up.
     * @return Land with the given name, ignoring case, or {@code null}.
     */
    @Nullable
    public static Land findLand(@NotNull String name) {
        for (Land land : getAll()) {
            if (land.getName().equalsIgnoreCase(name)) {
                return land;
            }
        }
        return null;
    }

    /**
     * Returns all land names for tab completion.
     *
     * @return All land names for tab completion.
     */
    public static List<String> getLandNames() {
        return getAll().stream()
                .map(Land::getName)
                .collect(Collectors.toList());
    }

    /**
     * Returns a random land, or {@code null} if none exist.
     *
     * @return Random land, or {@code null} if none exist.
     */
    @Nullable
    public static Land getRandomLand() {
        final List<Land> all = getAll();
        if (all.isEmpty()) return null;
        return all.get(new Random().nextInt(all.size()));
    }

    /**
     * Returns every unique owner across all lands.
     *
     * @return Every unique owner across all lands.
     */
    public static List<OfflinePlayer> getAllOwners() {
        return getAll().stream()
                .map(Land::getOwner)
                .distinct()
                .collect(Collectors.toList());
    }


    /**
     * Searches lands by name containing the given text (case-insensitive).
     *
     * @param query SQL query.
     * @return Lands by name containing the given text (case-insensitive).
     */
    public static List<Land> searchLands(@NotNull String query) {
        final String lower = query.toLowerCase();
        return getAll().stream()
                .filter(r -> r.getName().toLowerCase().contains(lower))
                .collect(Collectors.toList());
    }

    /**
     * Supplies all lands sorted alphabetically by name.
     *
     * @return All lands sorted alphabetically by name.
     */
    public static List<Land> sortLandsAlpha() {
        final List<Land> lands = getAll();
        lands.sort(Comparator.comparing(Land::getName, String.CASE_INSENSITIVE_ORDER));
        return lands;
    }

    /**
     * Alias for {@link #sortLandsAlpha()} with a more descriptive name.
     *
     * @return Lands sorted by name.
     */
    public static List<Land> getLandsSortedByName() {
        return sortLandsAlpha();
    }

    /**
     * Produces a list ordered by the requested metric.
     *
     * @param type Sorting metric.
     * @return List ordered by the requested metric.
     */
    public static List<Land> sortLands(@NotNull LandSorting type) {
        return switch (type) {
            case BANK -> getAll().stream()
                    .sorted(Comparator.comparingDouble(Land::getBank).reversed())
                    .collect(Collectors.toList());
            case CHUNKS_COUNT -> getAll().stream()
                    .sorted(Comparator.<Land>comparingInt(land -> ChunkManager.getChunksOfLand(land.getUniqueId()).size()).reversed())
                    .collect(Collectors.toList());
            case MEMBERS_COUNT -> getAll().stream()
                    .sorted(Comparator.<Land>comparingInt(land -> MemberManager.getMembersOfLand(land.getUniqueId()).size()).reversed())
                    .collect(Collectors.toList());
            case RATING -> getAll().stream()
                    .sorted(Comparator.<Land>comparingDouble(RateManager::getAverageRating).reversed())
                    .collect(Collectors.toList());
            case CREATION_DATE -> getAll().stream()
                    .sorted(Comparator.comparingLong(Land::getCreatedAt).reversed())
                    .collect(Collectors.toList());
            default -> new ArrayList<>();
        };
    }


    /**
     * Gives the money of a land that is about to be deleted to its owner. The bank takes no money afterwards.
     *
     * @param land Target land.
     * @param ownerId Owner when the deletion was allowed.
     * @return {@code false} if the land must not be deleted: it has another owner now, or the economy refused the money and it is still in the bank.
     */
    public static boolean payBankToOwner(@NotNull Land land, @NotNull UUID ownerId) {
        final double amount;

        synchronized (land) {
            if (!land.getOwnerId().equals(ownerId)) {
                return false;
            }

            amount = land.closeBank();
        }

        final OfflinePlayer owner = land.getOwner();

        if (owner == null || !Homestead.VAULT.isEconomyReady()) {
            OwedMoney.pay(ownerId, amount);
        } else if (!PlayerBank.deposit(owner, amount)) {
            land.reopenBank(amount);

            if (findLand(land.getUniqueId()) == land) {
                return false;
            }

            // Another thread deleted it meanwhile.
            OwedMoney.pay(ownerId, land.closeBank());
        }

        return true;
    }

    /**
     * Permanently deletes the specified land and all related data.
     *
     * @param id ID of the land.
     */
    public static void deleteLand(long id) {
        final Land land = findLand(id);

        if (land == null) {
            return;
        }

        // Deposits are refused from here on
        land.closeBank();

        // The renters get their deposits back
        land.endRent();

        // Delete related subset-areas
        SubsetAreaManager.deleteSubsetAreasOfLand(id);

        // Delete related chunks
        for (Chunk chunk : new ArrayList<>(ChunkManager.getChunksOfLand(id))) {
            ChunkManager.forceUnclaimChunk(land, chunk);
        }

        // Delete related areas
        AreaManager.deleteAreasOfLand(id);

        // Delete related members
        MemberManager.removeAllMembersOfLand(id);

        // Delete related groups
        GroupManager.deleteGroupsOfLand(id);

        // Delete related logs
        LogManager.deleteLogsOfLand(id);

        // Delete related rates
        RateManager.deleteAll(id);

        // Delete related invites
        InviteManager.deleteInvitesOfLand(id);

        // Delete related banned players
        BanManager.unbanAllPlayers(id);

        // Delete related level
        LevelManager.deleteLevelByLand(id);

        // Delete related storage
        StorageManager.deleteStorage(id);

        // Clear player sessions
        for (Player onlinePlayer : Bukkit.getOnlinePlayers()) {
            final Land target = SelectedLandSession.has(onlinePlayer) ? SelectedLandSession.get(onlinePlayer) : null;

            if (target != null && target.getUniqueId() == id) {
                SelectedLandSession.randomize(onlinePlayer);
            }
        }

        Homestead.LAND_CACHE.remove(id);

        // What was added while the rest was deleted.
        ChunkManager.deleteChunksOfLand(id);
        StorageManager.deleteStorage(id);
    }

    /**
     * Merges all data from one land into another and deletes the source land.
     *
     * @param from Source land.
     * @param to Target land.
     */
    public static void mergeLands(@NotNull Land from, @NotNull Land to) {
        tryToMerge(from, to, from.getOwnerId());
    }

    /**
     * Merges all data from one land into another and deletes the source land.
     *
     * @param from Land to merge from (will be deleted).
     * @param to Land to merge into.
     * @param ownerId Owner of the source land when the merge was allowed.
     * @return {@code null} if they were merged, otherwise the path of the message that says why not.
     */
    @Nullable
    public static String tryToMerge(@NotNull Land from, @NotNull Land to, @NotNull UUID ownerId) {
        final double bank;

        // No chunk is claimed or moved, and no land is deleted, until all of it is moved.
        synchronized (Homestead.CHUNK_CACHE) {
            synchronized (from) {
                if (from.getUniqueId() == to.getUniqueId()
                        || findLand(from.getUniqueId()) != from || findLand(to.getUniqueId()) != to
                        || from.isBankClosed() || to.isBankClosed() || !from.getOwnerId().equals(ownerId)) {
                    return "commands.mergeaccept.requesting_land_not_found";
                }

                if (WarManager.isLandInWar(from.getUniqueId()) || WarManager.isLandInWar(to.getUniqueId())) {
                    return "commands.mergeaccept.land_in_war";
                }

                if (!StorageManager.deleteStorageIfEmpty(from.getUniqueId())) {
                    return "commands.mergeaccept.other_storage_not_empty";
                }

                bank = from.closeBank();
            }

            moveRows(from, to);
        }

        // The other land is being deleted.
        if (bank > 0 && !to.addToBank(bank, Double.POSITIVE_INFINITY)) {
            OwedMoney.pay(from.getOwnerId(), bank);
        }

        deleteLand(from.getUniqueId());

        return null;
    }

    /* Moves the chunks, subset areas and members to the target land. */
    private static void moveRows(Land from, Land to) {
        final List<Chunk> chunks = new ArrayList<>(ChunkManager.getChunksOfLand(from.getUniqueId()));
        final List<Area> areas = new ArrayList<>(AreaManager.getAreasOfLand(from.getUniqueId()));
        final List<SubsetArea> subsetAreas = SubsetAreaManager.getSubsetAreasOfLand(from.getUniqueId());
        final List<Member> members = MemberManager.getMembersOfLand(from.getUniqueId());

        for (Chunk chunk : chunks) {
            chunk.setLandId(to.getUniqueId());
        }

        for (Area area : areas) {
            area.setLandId(to.getUniqueId());
        }

        for (SubsetArea subsetArea : subsetAreas) {
            subsetArea.setLandId(to.getUniqueId());
        }

        for (Member member : members) {
            // The owner and the members of the other land keep their own role.
            if (to.isOwner(member.getPlayerId()) || MemberManager.isMemberOfLand(to.getUniqueId(), member.getPlayerId())) {
                continue;
            }

            member.setLandId(to.getUniqueId());
        }
    }

    /**
     * Safely renames a land, ensuring the new name is unique.
     *
     * @param land Target land.
     * @param newName New name.
     * @return Whether the rename succeeded.
     */
    public static String renameLand(@NotNull Land land, @NotNull String newName) {
        String actualName = newName;
        int counter = 1;

        while (isNameUsed(actualName) && !actualName.equalsIgnoreCase(land.getName())) {
            actualName = newName + counter;
            counter++;
        }

        land.setName(actualName);
        return actualName;
    }

    /**
     * Sends a private chat message to all online members and the owner of a land.
     *
     * @param land Target land.
     * @param author Name of the author.
     * @param message Message to send.
     */
    public static void sendPrivateChat(@NotNull Land land, @NotNull Player author, @NotNull String message) {
        final List<Player> receivers = MemberManager.getOnlineMembers(land);
        final OfflinePlayer owner = land.getOwner();

        if (owner != null && owner.isOnline()) receivers.add(owner.getPlayer());

        final String formatted = Formatter.formatPrivateChat(land, author, message);

        for (Player receiver : receivers) {
            Messages.sendString(receiver, formatted);
        }

        if (Resources.<LandsFile>get(ResourceType.Lands).isLogPrivateChat()) {
            Logger.info(String.format("[Chat] %s (UUID: %s) -> %s: %s", author.getName(), author.getUniqueId(), land.getName(), message));
        }
    }


    /**
     * Checks if a land has no chunks and no members (essentially empty).
     *
     * @param land Target land.
     * @return Whether a land has no chunks and no members (essentially empty).
     */
    public static boolean isLandEmpty(@NotNull Land land) {
        return ChunkManager.getChunksOfLand(land.getUniqueId()).isEmpty()
                && MemberManager.getMembersOfLand(land.getUniqueId()).isEmpty();
    }

    /**
     * Returns how many milliseconds ago the land was created.
     *
     * @param land Target land.
     * @return Number of milliseconds ago the land was created.
     */
    public static long getLandAge(@NotNull Land land) {
        return System.currentTimeMillis() - land.getCreatedAt();
    }


    /**
     * Supplies every land whose owner matches the given player.
     *
     * @param player Target player.
     * @return Lands owned by player.
     */
    public static List<Land> getLandsOwnedByPlayer(@NotNull OfflinePlayer player) {
        return getLandsOwnedByPlayer(player.getUniqueId());
    }

    /**
     * Supplies every land whose owner matches the given UUID.
     *
     * @param ownerId UUID of the owner.
     * @return Lands owned by player.
     */
    public static List<Land> getLandsOwnedByPlayer(@NotNull UUID ownerId) {
        return getAll().stream()
                .filter(r -> r.getOwnerId().equals(ownerId))
                .collect(Collectors.toList());
    }

    /**
     * Supplies every land that lists the given player as a member.
     *
     * @param player Target player.
     * @return Lands has player as member.
     */
    public static List<Land> getLandsHasPlayerAsMember(@NotNull OfflinePlayer player) {
        return getLandsHasPlayerAsMember(player.getUniqueId());
    }

    /**
     * Supplies every land that lists the given player as a member.
     *
     * @param playerId UUID of the player.
     * @return Lands has player as member.
     */
    public static List<Land> getLandsHasPlayerAsMember(@NotNull UUID playerId) {
        final List<Land> lands = new ArrayList<>();
        for (Land land : getAll()) {
            if (MemberManager.isMemberOfLand(land.getUniqueId(), playerId)) {
                lands.add(land);
            }
        }
        return lands;
    }

    /**
     * Supplies lands flagged as public (passthrough + teleport-spawn).
     *
     * @return Public lands.
     */
    public static List<Land> getPublicLands() {
        final List<Land> lands = new ArrayList<>();
        for (Land land : getAll()) {
            if (land.isPublic()) {
                lands.add(land);
            }
        }
        return lands;
    }

    /**
     * Tests whether the player's current chunk is claimed by the supplied land.
     *
     * @param player Player to check.
     * @param land Target land.
     * @return Whether the player's current chunk is claimed by the supplied land.
     */
    public static boolean isPlayerInsideLand(@NotNull Player player, @NotNull Land land) {
        final org.bukkit.Chunk location = player.getLocation().getChunk();
        final Chunk rc = ChunkManager.findChunk(location);
        return rc != null && rc.getLandId() == land.getUniqueId();
    }


    /**
     * Returns all lands in a specific world.
     *
     * @param world Target world.
     * @return All lands in a specific world.
     */
    public static List<Land> getLandsInWorld(@NotNull World world) {
        return getLandsInWorld(world.getUID());
    }

    /**
     * Returns all lands in a specific world.
     *
     * @param worldId UUID of the world.
     * @return All lands in a specific world.
     */
    public static List<Land> getLandsInWorld(@NotNull UUID worldId) {
        final Set<Long> landIds = ChunkManager.getChunksInWorld(worldId).stream()
                .map(Chunk::getLandId)
                .collect(Collectors.toSet());

        final List<Land> lands = new ArrayList<>();
        for (Long id : landIds) {
            final Land land = findLand(id);
            if (land != null) lands.add(land);
        }
        return lands;
    }

    /**
     * Returns lands within a chunk radius of a location.
     *
     * @param location Target location.
     * @param chunkRadius Radius in chunks.
     * @return Lands within a chunk radius of a location.
     */
    public static List<Land> getLandsNearLocation(@NotNull Location location, int chunkRadius) {
        final World world = location.getWorld();
        if (world == null) return Collections.emptyList();
        final UUID worldId = world.getUID();
        final org.bukkit.Chunk center = location.getChunk();
        final int cx = center.getX(), cz = center.getZ();
        final Set<Long> nearbyLands = new HashSet<>();

        for (int x = -chunkRadius; x <= chunkRadius; x++) {
            for (int z = -chunkRadius; z <= chunkRadius; z++) {
                final Chunk rc = ChunkManager.findChunk(worldId, cx + x, cz + z);
                if (rc != null) {
                    nearbyLands.add(rc.getLandId());
                }
            }
        }

        final List<Land> result = new ArrayList<>();
        for (Long id : nearbyLands) {
            final Land land = findLand(id);
            if (land != null) result.add(land);
        }
        return result;
    }

    /**
     * Returns the land that owns the chunk at the given location.
     *
     * @param location Target location.
     * @return Land that owns the chunk at the given location.
     */
    @Nullable
    public static Land getLandAtLocation(@NotNull Location location) {
        if (location.getWorld() == null) return null;

        final Land land = getLandAtChunk(location.getChunk());

        if (land != null) {
            return land;
        }

        final Area area = AreaManager.findAreaAt(location);

        return area == null ? null : findLand(area.getLandId());
    }

    /**
     * Applies the land weather to a player.
     *
     * @param player Target player.
     * @param land Target land.
     */
    public static void applyWeather(Player player, Land land) {
        if (land.getWeather() == LandWeather.SERVER) {
            if (player.getPlayerWeather() != null) player.resetPlayerWeather();
            return;
        }

        if (land.getWeather() == LandWeather.CLEAR) {
            player.setPlayerWeather(WeatherType.CLEAR);
        } else if (land.getWeather() == LandWeather.RAIN) {
            player.setPlayerWeather(WeatherType.DOWNFALL);
        }
    }

    /**
     * Applies the land time to a player.
     *
     * @param player Target player.
     * @param land Target land.
     */
    public static void applyTime(Player player, Land land) {
        if (land.getTime() == LandTime.SERVER) {
            if (player.getPlayerTimeOffset() != 0) player.resetPlayerTime();
            return;
        }

        player.setPlayerTime(land.getTime(), false);
    }

    /**
     * Updates the weather for every online player inside the land.
     *
     * @param land Target land.
     */
    public static void refreshWeather(Land land) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            final Land current = getLandAtLocation(player.getLocation());
            if (current == null || current.getUniqueId() != land.getUniqueId()) continue;
            Homestead.getInstance().runPlayerTask(player, () -> applyWeather(player, land));
        }
    }

    /**
     * Updates the time for every online player inside the land.
     *
     * @param land Target land.
     */
    public static void refreshTime(Land land) {
        for (Player player : Bukkit.getOnlinePlayers()) {
            final Land current = getLandAtLocation(player.getLocation());
            if (current == null || current.getUniqueId() != land.getUniqueId()) continue;
            Homestead.getInstance().runPlayerTask(player, () -> applyTime(player, land));
        }
    }

    /**
     * Returns the land that owns the given chunk.
     *
     * @param chunk Target chunk.
     * @return Land that owns the given chunk.
     */
    @Nullable
    public static Land getLandAtChunk(@NotNull org.bukkit.Chunk chunk) {
        final Chunk rc = ChunkManager.findChunk(chunk);
        if (rc == null) return null;
        return findLand(rc.getLandId());
    }

    /**
     * Returns lands with bank balance within a range.
     *
     * @param min Minimum value.
     * @param max Maximum value.
     * @return Lands with bank balance within a range.
     */
    public static List<Land> getLandsByBankRange(double min, double max) {
        return getAll().stream()
                .filter(r -> r.getBank() >= min && r.getBank() <= max)
                .collect(Collectors.toList());
    }

    /**
     * Returns the sum of all land bank balances.
     *
     * @return Sum of all land bank balances.
     */
    public static double getTotalServerBank() {
        return getAll().stream()
                .mapToDouble(Land::getBank)
                .sum();
    }

    /**
     * Returns the average bank balance across all lands.
     *
     * @return Average bank balance across all lands.
     */
    public static double getAverageBank() {
        final List<Land> all = getAll();
        if (all.isEmpty()) return 0.0;
        return getTotalServerBank() / all.size();
    }

    /**
     * Returns the richest land.
     *
     * @return Richest land.
     */
    @Nullable
    public static Land getRichestLand() {
        return getAll().stream()
                .max(Comparator.comparingDouble(Land::getBank))
                .orElse(null);
    }

    /**
     * Returns the poorest land.
     *
     * @return Poorest land.
     */
    @Nullable
    public static Land getPoorestLand() {
        return getAll().stream()
                .min(Comparator.comparingDouble(Land::getBank))
                .orElse(null);
    }

    /**
     * Supplies only lands that have a welcome sign configured.
     *
     * @return Lands with welcome signs.
     */
    public static List<Land> getLandsWithWelcomeSigns() {
        final List<Land> filtered = new ArrayList<>();
        for (Land land : getAll()) {
            if (land.getWelcomeSign() != null) {
                filtered.add(land);
            }
        }
        return filtered;
    }

    /**
     * Supplies owners of lands that possess a welcome sign.
     *
     * @return Players with lands has welcome signs.
     */
    public static List<OfflinePlayer> getPlayersWithLandsHasWelcomeSigns() {
        final List<OfflinePlayer> filtered = new ArrayList<>();
        for (Land land : getAll()) {
            if (land.getWelcomeSign() != null) {
                filtered.add(land.getOwner());
            }
        }
        return filtered;
    }

    /**
     * Returns lands that have at least one subset-area.
     *
     * @return Lands that have at least one subset-area.
     */
    public static List<Land> getLandsWithSubsetAreas() {
        final Set<Long> landIds = SubsetAreaManager.getAll().stream()
                .map(SubsetArea::getLandId)
                .collect(Collectors.toSet());

        final List<Land> result = new ArrayList<>();
        for (Long id : landIds) {
            final Land land = findLand(id);
            if (land != null) result.add(land);
        }
        return result;
    }

    /**
     * Returns lands that have at least one member.
     *
     * @return Lands that have at least one member.
     */
    public static List<Land> getLandsWithMembers() {
        return getAll().stream()
                .filter(r -> MemberManager.getMemberCount(r) > 0)
                .collect(Collectors.toList());
    }

    /**
     * Returns lands that have at least one ban.
     *
     * @return Lands that have at least one ban.
     */
    public static List<Land> getLandsWithBans() {
        return getAll().stream()
                .filter(BanManager::hasActiveBans)
                .collect(Collectors.toList());
    }

    /**
     * Returns lands that have pending invites.
     *
     * @return Lands that have pending invites.
     */
    public static List<Land> getLandsWithInvites() {
        return getAll().stream()
                .filter(r -> InviteManager.getInviteCount(r) > 0)
                .collect(Collectors.toList());
    }

    /**
     * Returns lands with no activity (no logs) since a given timestamp.
     *
     * @param since Start timestamp in epoch milliseconds.
     * @return Lands with no activity (no logs) since a given timestamp.
     */
    public static List<Land> getInactiveLands(long since) {
        return getAll().stream()
                .filter(r -> {
                    final AuditLog latest = LogManager.getLatestLog(r);
                    return latest == null || latest.getSentAt() < since;
                })
                .collect(Collectors.toList());
    }

    /**
     * Returns lands whose upkeep is due (upkeepAt &lt;= current time + buffer).
     *
     * @param bufferMillis Buffer duration in milliseconds.
     * @return Lands whose upkeep is due (upkeepAt &lt;= current time + buffer).
     */
    public static List<Land> getLandsNeedingUpkeep(long bufferMillis) {
        final long threshold = System.currentTimeMillis() + bufferMillis;
        return getAll().stream()
                .filter(r -> r.getUpkeepAt() <= threshold)
                .collect(Collectors.toList());
    }

    /**
     * Checks if a land can afford its upkeep based on current bank balance.
     *
     * @param land Target land.
     * @param upkeepCost Upkeep cost.
     * @return Whether a land can afford its upkeep based on current bank balance.
     */
    public static boolean canAffordUpkeep(@NotNull Land land, double upkeepCost) {
        return land.getBank() >= upkeepCost;
    }

    /**
     * Computes the 1-based rank of a land within the given sorting; 0 if not found.
     *
     * @param type Sorting metric.
     * @param id ID of the land.
     * @return Rank.
     */
    public static int getRank(@NotNull LandSorting type, long id) {
        final List<Land> lands = sortLands(type);
        for (int i = 0; i < lands.size(); i++) {
            if (lands.get(i).getUniqueId() == id) {
                return i + 1;
            }
        }
        return 0;
    }

    /**
     * Averages the land's ranks across all metrics to give a global standing.
     *
     * @param id ID of the land.
     * @return Global rank.
     */
    public static int getGlobalRank(long id) {
        final Land target = findLand(id);
        if (target == null) return 0;

        int sum = 0;
        int categories = 0;
        for (LandSorting type : LandSorting.values()) {
            final List<Land> sorted = sortLands(type);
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
     * Checks whether any land already carries the supplied name, ignoring case.
     *
     * @param name Name to use.
     * @return Whether any land already carries the supplied name, ignoring case.
     */
    public static boolean isNameUsed(@NotNull String name) {
        return findLand(name) != null;
    }

    /* Checks whether the land name is valid. */
    public static boolean isValidLandName(String name) {
        if (name.length() < 2 || name.length() > 32) {
            return false;
        }

        final String regex = "^[a-zA-Z0-9-_]+$";

        return name.matches(regex);
    }

    /* Checks whether the land display name is valid. */
    public static boolean isValidLandDisplayName(String name) {
        final int length = ColorTranslator.lengthWithoutColorCodes(name);

        return length >= 2 && length <= 96;
    }

    /* Checks whether the land description is valid. */
    public static boolean isValidLandDescription(String description) {
        final int length = ColorTranslator.lengthWithoutColorCodes(description);

        return length >= 6 && length <= 256;
    }

    /**
     * Removes all lands without an owner. An owner whose name is not known, or a world that is not loaded
     * now, may be there again later: nothing is deleted or reset, one warning says how many there are.
     *
     * @return Number of removed All lands without an owners.
     */
    public static int cleanupInvalidLands() {
        final List<Long> toRemove = new ArrayList<>();
        int names = 0;
        int places = 0;

        for (Land land : getAll()) {
            if (land.getOwnerId() == null) {
                toRemove.add(land.getUniqueId());
                continue;
            }

            final OfflinePlayer owner = land.getOwner();

            if (owner == null || owner.getName() == null) names++;
            if (land.getLocation() != land.getStoredLocation()) places++;
            if (land.getWelcomeSign() != land.getStoredWelcomeSign()) places++;
        }

        for (Member member : Homestead.MEMBER_CACHE.getAll()) {
            final OfflinePlayer player = member.getPlayer();

            if (player == null || player.getName() == null) names++;
        }

        for (Chunk chunk : ChunkManager.getAll()) {
            if (chunk.getWorld() == null) places++;
        }

        if (names + places > 0) {
            Logger.warning(names + " owners or members whose name is not known and " + places + " chunks, homes or signs of worlds that are not loaded: they are kept.");
        }

        for (Long id : toRemove) {
            deleteLand(id);
        }
        return toRemove.size();
    }

    /* Sorting options for lands. */
    public enum LandSorting {
        BANK,
        CHUNKS_COUNT,
        MEMBERS_COUNT,
        RATING,
        CREATION_DATE
    }
}
