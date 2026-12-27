package me.tayebyassine.homestead.listeners.protection;

import io.papermc.paper.entity.Leashable;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WildernessFlags;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.listeners.util.LandProtection;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Chunk;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.type.Chest;
import org.bukkit.entity.*;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;

import java.util.List;
import org.jetbrains.annotations.Nullable;

/**
 * Base class for land protection handlers providing shared permission checking and material
 * classification helpers.
 */
public abstract class ProtectionHandler {

    /**
     * Returns the claim a block stands in, by coordinates, without loading the chunk.
     *
     * @return Claim a block stands in, by coordinates, without loading the chunk.
     * @param block Target block.
     */
    protected static Chunk land(Block block) {
        return ChunkManager.findChunk(block.getWorld().getUID(), block.getX() >> 4, block.getZ() >> 4);
    }

    /* Returns the claim at the location, without loading the chunk. */
    protected static Chunk land(Location location) {
        return ChunkManager.findChunk(location.getWorld().getUID(),
                location.getBlockX() >> 4, location.getBlockZ() >> 4);
    }

    /* Returns the claim at the block coordinates. */
    protected static Chunk land(World world, int x, int z) {
        return ChunkManager.findChunk(world.getUID(), x >> 4, z >> 4);
    }

    /**
     * Two places are the same land when both are unclaimed, or when both belong to the same land
     * or to lands of the same owner. A claim without a land is nobody's: never the same as anything.
     *
     * @param a First value.
     * @param b Second value.
     * @return Whether both chunks belong to the same land.
     */
    protected static boolean sameLand(Chunk a, Chunk b) {
        if (a == null || b == null) return a == b;

        final Land landA = a.getLand();
        if (landA == null) return false;
        if (a.getLandId() == b.getLandId()) return true;

        final Land landB = b.getLand();
        return landB != null && landA.getOwnerId() != null
                && landA.getOwnerId().equals(landB.getOwnerId());
    }

    /**
     * Returns whether something that starts in one land may change a block or an entity of another.
     *
     * @param from Origin chunk.
     * @param to Destination chunk.
     * @param flag Flag to check.
     * @return Whether something that starts in one land may change a block or an entity of another.
     */
    protected static boolean mayReach(Chunk from, Chunk to, WorldFlag flag) {
        if (to == null) return true;

        final Land land = to.getLand();
        if (land == null) return false;


        return sameLand(from, to) || land.isWorldFlagSet(flag);
    }

    /**
     * Takes every claimed block out of an explosion that started in another land, or whose land refuses it.
     *
     * @param blocks Blocks to process.
     * @param source Source chunk.
     * @param flag Flag to use.
     */
    protected static void keepClaimedBlocks(List<Block> blocks, Chunk source, WorldFlag flag) {
        blocks.removeIf(block -> {
            final Chunk land = land(block);
            if (land == null) return false;

            final Land chunkLand = land.getLand();
            return chunkLand == null || !chunkLand.isWorldFlagSet(flag) || !sameLand(source, land);
        });
    }

    /**
     * Returns the player who shot a projectile, or {@code null}.
     *
     * @param entity Target entity.
     * @return Player who shot a projectile, or {@code null}.
     */
    protected static Player shooter(Entity entity) {
        return entity instanceof Projectile projectile && projectile.getShooter() instanceof Player player
                ? player : null;
    }

    /**
     * Returns the player who rides an entity, also on top of another passenger, or {@code null}.
     *
     * @param vehicle Vehicle involved in the event.
     * @return Player who rides an entity, also on top of another passenger, or {@code null}.
     */
    @Nullable
    protected static Player rider(Entity vehicle) {
        for (Entity passenger : vehicle.getPassengers()) {
            final Player player = passenger instanceof Player riding ? riding : rider(passenger);

            if (player != null) return player;
        }

        return null;
    }

    /**
     * Returns the player who holds the lead of an entity, or {@code null}.
     *
     * @param entity Target entity.
     * @return Player who holds the lead of an entity, or {@code null}.
     */
    protected static Player leashHolder(Entity entity) {
        Entity holder = null;

        try {
            if (entity instanceof Leashable animal && animal.isLeashed()) holder = animal.getLeashHolder();
        } catch (NoClassDefFoundError e) {
            // Not every server has leads for boats.
            if (entity instanceof LivingEntity animal && animal.isLeashed()) holder = animal.getLeashHolder();
        }

        return holder instanceof Player player ? player : null;
    }

    /**
     * Returns the player who made an entity be where it is: who shot, rides, leads or threw it, or {@code null}.
     *
     * @param entity Target entity.
     * @return Player who made an entity be where it is: who shot, rides, leads or threw it, or {@code null}.
     */
    protected static Player playerBehind(Entity entity) {
        Player player = shooter(entity);

        if (player == null) player = rider(entity);
        if (player == null) player = leashHolder(entity);

        return player == null && entity instanceof Item item && item.getThrower() != null
                ? Bukkit.getPlayer(item.getThrower()) : player;
    }

    /* Checks the player flag. */
    protected void checkPlayerFlag(Player player, org.bukkit.Chunk chunk, Location location, PlayerFlag flag, Runnable deny) {
        if (!ChunkManager.isChunkClaimed(chunk)
                && !WildernessFlags.isPlayerFlagAllowed(chunk.getWorld(), flag)) {
            deny.run();
            return;
        }

        LandProtection.hasPermission(player, chunk, location, flag, null, deny);
    }

    /* Checks the world flag. */
    protected void checkWorldFlag(org.bukkit.Chunk chunk, WorldFlag flag, Runnable deny) {
        if (ChunkManager.isChunkClaimed(chunk)) {
            final Land land = ChunkManager.getLandOwnsTheChunk(chunk);

            if ((land == null || !land.isWorldFlagSet(flag))) {
                deny.run();
            }
        } else {
            if (!WildernessFlags.isWorldFlagAllowed(chunk.getWorld(), flag)) {
                deny.run();
            }
        }
    }

    /**
     * Like {@link #checkPlayerFlag}, but leaves unclaimed land alone.
     *
     * @param player Player to check.
     * @param location Target location.
     * @param flag Flag to check.
     * @param deny {@code true} to deny the action.
     */
    protected void checkClaimedPlayerFlag(Player player, Location location, PlayerFlag flag, Runnable deny) {
        if (land(location) != null) {
            checkPlayerFlag(player, location.getChunk(), location, flag, deny);
        }
    }

    /**
     * Like {@link #checkWorldFlag}, but leaves unclaimed land alone.
     *
     * @param location Target location.
     * @param flag Flag to check.
     * @param deny {@code true} to deny the action.
     */
    protected void checkClaimedWorldFlag(Location location, WorldFlag flag, Runnable deny) {
        final Chunk land = land(location);

        if (land != null && (land.getLand() == null || !land.getLand().isWorldFlagSet(flag))) {
            deny.run();
        }
    }

    /**
     * Checks a double chest also by its other half, which may stand in another land.
     *
     * @param player Player to check.
     * @param block Target block.
     * @param deny {@code true} to deny the action.
     */
    protected void checkOtherHalf(Player player, Block block, Runnable deny) {
        if (block.getBlockData() instanceof Chest chest && chest.getType() != Chest.Type.SINGLE) {
            // A left half has the other one clockwise of the side it faces.
            final int turn = chest.getType() == Chest.Type.LEFT ? 1 : -1;
            final BlockFace face = chest.getFacing();

            checkClaimedPlayerFlag(player, block.getLocation().add(-turn * face.getModZ(), 0, turn * face.getModX()),
                    PlayerFlag.CONTAINERS, deny);
        }
    }

    /**
     * Checks in claims whether a player may damage an entity of any kind. Hanging entities and vehicles have
     * their own events; projectiles and interaction entities have nothing to lose.
     *
     * @param player Player to check.
     * @param entity Target entity.
     * @param cancel Callback to run when the action is cancelled.
     */
    protected void checkClaimedDamage(Player player, Entity entity, Runnable cancel) {
        final PlayerFlag flag = flagToHurt(entity);

        if (flag != null) checkClaimedPlayerFlag(player, entity.getLocation(), flag, cancel);
    }

    /**
     * Entities that are also judged in unclaimed land.
     *
     * @param entity Target entity.
     * @return Whether the entity is also judged in unclaimed land.
     */
    protected boolean isCommonVictim(Entity entity) {
        return entity instanceof Player || entity instanceof Mob || entity instanceof ArmorStand || isCushion(entity);
    }

    /* Returns the flag that allows hurting the entity. */
    protected PlayerFlag flagToHurt(Entity entity) {
        if (isCushion(entity)) return PlayerFlag.BREAK_BLOCKS;
        if (entity instanceof Player) return PlayerFlag.PVP;
        if (entity instanceof Monster || entity instanceof IronGolem) return PlayerFlag.DAMAGE_HOSTILE_ENTITIES;
        if (entity instanceof LivingEntity && !(entity instanceof ArmorStand))
            return PlayerFlag.DAMAGE_PASSIVE_ENTITIES;

        return entity instanceof Hanging || entity instanceof Vehicle
                || entity instanceof Projectile || entity instanceof Interaction ? null : PlayerFlag.BREAK_BLOCKS;
    }

    /**
     * Returns whether a player may hurt an entity where it stands. In claims only.
     *
     * @param player Target player.
     * @param entity Target entity.
     * @return Whether a player may hurt an entity where it stands. In claims only.
     */
    protected boolean mayHurt(Player player, Entity entity) {
        final boolean[] may = {true};
        checkClaimedDamage(player, entity, () -> may[0] = false);
        return may[0];
    }

    /* Checks whether the block is a shulker box. */
    protected boolean isShulkerBox(Material type) {
        if (Tag.SHULKER_BOXES.isTagged(type)) return true;

        return type.name().endsWith("SHULKER_BOX");
    }

    /* Checks whether the block is a sign. */
    protected boolean isAnySign(Material type) {
        if (Tag.SIGNS.isTagged(type)) return true;

        return type.name().endsWith("_HANGING_SIGN")
                || type.name().endsWith("_WALL_HANGING_SIGN")
                || type.name().endsWith("_SIGN")
                || type.name().endsWith("_WALL_SIGN");
    }

    /* Checks whether the block works like a container. */
    protected boolean isContainerLike(Material type) {
        if (type == Material.ENDER_CHEST) return false;
        if (Tag.CAMPFIRES.isTagged(type)) return true;
        if (isShulkerBox(type)) return true;

        switch (type) {
            case FURNACE:
            case SMOKER:
            case BLAST_FURNACE:
            case BREWING_STAND:
            case BARREL:
            case BEACON:
            case DROPPER:
            case DISPENSER:
            case CHISELED_BOOKSHELF:
            case CAULDRON:
            case LAVA_CAULDRON:
            case WATER_CAULDRON:
            case LODESTONE:
            case HOPPER:
                return true;
            default:
                final String n = type.name();
                if (n.contains("CHEST")) return true;
                return n.contains("SHELF");
        }
    }

    /* Checks whether the block is an anvil. */
    protected boolean isAnvil(Material type) {
        return type.name().contains("ANVIL");
    }

    /* Checks whether the block is an archaeology block. */
    protected boolean isArchaeologyBlock(Material type) {
        return type == Material.SUSPICIOUS_GRAVEL || type == Material.SUSPICIOUS_SAND;
    }

    /* Checks whether the block is a brushed archaeology block. */
    protected boolean isArchaeologyBlockWithBrush(Material type, ItemStack used) {
        return isArchaeologyBlock(type) && used != null && used.getType() == Material.BRUSH;
    }

    /* Checks whether the block is a small interactable. */
    protected boolean isSmallInteractable(Material type) {
        if (type == Material.CAKE) return true;
        if (type == Material.DECORATED_POT) return true;
        if (type == Material.FLOWER_POT) return true;

        return type.name().contains("POTTED");
    }

    /* Checks whether the block is a lectern or a vault with a key. */
    protected boolean isLecternOrVaultWithKey(Material type, ItemStack used) {
        final Material inHand = used == null ? Material.AIR : used.getType();

        if (type == Material.LECTERN) {
            return inHand == Material.WRITTEN_BOOK || inHand == Material.WRITABLE_BOOK;
        }

        if (type == Material.VAULT) {
            return inHand.name().contains("TRIAL_KEY");
        }

        return false;
    }

    /* Checks whether the block is used by redstone. */
    protected boolean isRedstoneInteraction(Material type) {
        return switch (type) {
            case REPEATER, COMPARATOR, COMMAND_BLOCK, COMMAND_BLOCK_MINECART, REDSTONE, REDSTONE_WIRE, NOTE_BLOCK,
                 JUKEBOX, COMPOSTER, DAYLIGHT_DETECTOR -> true;
            default -> false;
        };
    }

    /* Checks whether the block is a crop. */
    protected boolean isCropBlock(Block block) {
        final Material type = block.getType();

        return type == Material.WHEAT || type == Material.CARROTS || type == Material.POTATOES
                || type == Material.BEETROOTS || type == Material.PITCHER_PLANT || type == Material.NETHER_WART
                || type == Material.KELP || type == Material.CACTUS || type == Material.SEA_PICKLE
                || type == Material.RED_MUSHROOM || type == Material.BROWN_MUSHROOM || type == Material.SWEET_BERRIES
                || type == Material.SWEET_BERRY_BUSH;
    }

    /* Checks whether the player wears an elytra. */
    protected boolean isWearingElytra(Player player) {
        final PlayerInventory inventory = player.getInventory();
        return inventory.getChestplate() != null && inventory.getChestplate().getType() == Material.ELYTRA;
    }

    /* Checks whether the block can be broken by a projectile. */
    protected boolean canBeBrokenByProjectile(Block block) {
        return !block.isPreferredTool(new ItemStack(Material.AIR));
    }

    /* Checks whether the entity is hanging decor. */
    protected boolean isHangingDecor(Entity entity) {
        return entity instanceof Painting
                || entity instanceof ItemFrame
                || entity instanceof ArmorStand
                || isCushion(entity);
    }

    /* Checks whether the entity is a cushion. */
    protected boolean isCushion(Entity entity) {
        return isCushion(entity.getType());
    }

    /* Checks whether the block is a cushion. */
    protected boolean isCushion(EntityType type) {
        return isCushion(type.name());
    }

    /* Checks whether the item is a cushion. */
    protected boolean isCushion(String name) {
        return name.contains("CUSHION");
    }
}
