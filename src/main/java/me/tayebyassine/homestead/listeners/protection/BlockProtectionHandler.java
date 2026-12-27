package me.tayebyassine.homestead.listeners.protection;

import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.Entity;
import org.bukkit.entity.FallingBlock;
import org.bukkit.entity.Player;
import org.bukkit.entity.Snowman;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.weather.LightningStrikeEvent;
import org.bukkit.event.world.PortalCreateEvent;
import org.bukkit.event.world.StructureGrowEvent;

import java.util.List;

/**
 * Handles land protection for block-related world events: placement, destruction, fire, growth,
 * pistons, dispensers, liquids, explosions, and weather.
 */
public final class BlockProtectionHandler extends ProtectionHandler implements Listener {

    private static final int[][] LIGHTNING_REACH = {{0, 0}, {4, 4}, {4, -4}, {-4, 4}, {-4, -4}};

    /**
     * Takes every block out of a list that stands in a claim of another land than the source.
     *
     * @param blocks Blocks to process.
     * @param source Source chunk.
     */
    private static void keepInSameLand(List<BlockState> blocks, Chunk source) {
        blocks.removeIf(state -> {
            final Chunk land = land(state.getBlock());
            return land != null && !sameLand(source, land);
        });
    }

    /**
     * Where an entity came into the world, or {@code null} before that and on servers that do not remember it.
     *
     * @param entity Target entity.
     * @return Location where an entity came into the world, or {@code null} before that and on servers that do not remember it.
     */
    private static Location origin(Entity entity) {
        try {
            return entity.getOrigin();
        } catch (NoSuchMethodError e) {
            return null;
        }
    }

    /* Handles the block place event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockPlace(BlockPlaceEvent event) {
        final Block block = event.getBlock();
        final Runnable cancel = () -> event.setCancelled(true);

        checkPlayerFlag(event.getPlayer(), block.getChunk(), block.getLocation(),
                PlayerFlag.PLACE_BLOCKS, cancel);

        if (event instanceof BlockMultiPlaceEvent multiple) {
            for (BlockState part : multiple.getReplacedBlockStates()) {
                if (event.isCancelled()) return;

                checkClaimedPlayerFlag(event.getPlayer(), part.getLocation(), PlayerFlag.PLACE_BLOCKS, cancel);
            }
        }

        // A chest that joins another one opens both.
        checkOtherHalf(event.getPlayer(), block, cancel);
    }

    /* Handles the block break event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBreak(BlockBreakEvent event) {
        final Block block = event.getBlock();
        final Runnable cancel = () -> event.setCancelled(true);

        checkPlayerFlag(event.getPlayer(), block.getChunk(), block.getLocation(),
                PlayerFlag.BREAK_BLOCKS, cancel);
    }

    /* Handles the block ignite event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockIgnite(BlockIgniteEvent event) {
        final Player player = event.getPlayer();
        final Location location = event.getBlock().getLocation();
        final org.bukkit.Chunk chunk = location.getChunk();
        final Runnable cancel = () -> event.setCancelled(true);

        if (player == null) {
            checkWorldFlag(chunk, WorldFlag.FIRE_SPREAD, cancel);
            return;
        }

        checkPlayerFlag(player, chunk, location, PlayerFlag.IGNITE, cancel);
    }

    /* Handles the block spread event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockSpread(BlockSpreadEvent event) {
        final org.bukkit.Chunk chunk = event.getBlock().getLocation().getChunk();
        final Runnable cancel = () -> event.setCancelled(true);

        // Judged by what appears, never by the source: the source may lie in land that is not loaded,
        // and asking for its type would make the server wait for the disk.
        final WorldFlag flag = switch (event.getNewState().getType()) {
            case FIRE -> WorldFlag.FIRE_SPREAD;
            case GRASS_BLOCK, MYCELIUM -> WorldFlag.GRASS_GROWTH;
            case SCULK, SCULK_VEIN, SCULK_SENSOR, SCULK_SHRIEKER -> WorldFlag.SCULK_SPREAD;
            default -> WorldFlag.PLANT_GROWTH;
        };

        checkWorldFlag(chunk, flag, cancel);

        final Chunk land = land(event.getBlock());

        // The coordinates of the source, and nothing else of it.
        if (land != null && !sameLand(land(event.getSource()), land)) {
            event.setCancelled(true);
        }
    }

    /* Handles the block grow event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockGrow(BlockGrowEvent event) {
        final org.bukkit.Chunk chunk = event.getBlock().getLocation().getChunk();
        final Runnable cancel = () -> event.setCancelled(true);

        checkWorldFlag(chunk, WorldFlag.PLANT_GROWTH, cancel);
    }

    /* Handles the block burn event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockBurn(BlockBurnEvent event) {
        final org.bukkit.Chunk chunk = event.getBlock().getLocation().getChunk();
        final Runnable cancel = () -> event.setCancelled(true);

        checkWorldFlag(chunk, WorldFlag.FIRE_SPREAD, cancel);
    }

    /* Handles the block fade event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockFade(BlockFadeEvent event) {
        final Material blockType = event.getBlock().getType();
        final org.bukkit.Chunk chunk = event.getBlock().getLocation().getChunk();
        final Runnable cancel = () -> event.setCancelled(true);

        if (blockType == Material.SNOW) {
            checkWorldFlag(chunk, WorldFlag.SNOW_MELTING, cancel);
        } else if (blockType == Material.ICE) {
            checkWorldFlag(chunk, WorldFlag.ICE_MELTING, cancel);
        }
    }

    /* Handles the leaves decay event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLeavesDecay(LeavesDecayEvent event) {
        final org.bukkit.Chunk chunk = event.getBlock().getLocation().getChunk();
        final Runnable cancel = () -> event.setCancelled(true);

        checkWorldFlag(chunk, WorldFlag.LEAVES_DECAY, cancel);
    }

    /* Handles the tree grow event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTreeGrow(StructureGrowEvent event) {
        final org.bukkit.Chunk chunk = event.getLocation().getChunk();
        final Runnable cancel = () -> event.setCancelled(true);

        checkWorldFlag(chunk, WorldFlag.PLANT_GROWTH, cancel);
        keepInSameLand(event.getBlocks(), land(event.getLocation()));
    }

    /* Handles the fertilize event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFertilize(BlockFertilizeEvent event) {
        keepInSameLand(event.getBlocks(), land(event.getBlock()));
    }

    /* Handles the sponge absorb event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSpongeAbsorb(SpongeAbsorbEvent event) {
        keepInSameLand(event.getBlocks(), land(event.getBlock()));
    }

    /* Handles the portal pair event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPortalPair(PortalCreateEvent event) {
        // The portal on the other side is built by the game, over whatever stands there.
        if (event.getReason() != PortalCreateEvent.CreateReason.NETHER_PAIR) {
            return;
        }

        final Runnable cancel = () -> event.setCancelled(true);

        for (BlockState part : event.getBlocks()) {
            if (event.getEntity() instanceof Player player) {
                checkClaimedPlayerFlag(player, part.getLocation(), PlayerFlag.PLACE_BLOCKS, cancel);
            } else {
                checkClaimedWorldFlag(part.getLocation(), WorldFlag.ENTITY_GRIEFING, cancel);
            }

            if (event.isCancelled()) return;
        }
    }

    /* Handles the falling block land event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFallingBlockLand(EntityChangeBlockEvent event) {
        final Location start = event.getEntity() instanceof FallingBlock ? origin(event.getEntity()) : null;
        final Chunk land = land(event.getBlock());

        if (start == null || start.getWorld() == null || land == null) {
            return;
        }

        if (land(start) != land && !sameLand(land(start), land)) {
            event.setCancelled(true);
        }
    }

    /* Handles the liquid flow event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLiquidFlow(BlockFromToEvent event) {
        final Block from = event.getBlock();
        final Block to = event.getToBlock();

        if (from.getX() >> 4 == to.getX() >> 4 && from.getZ() >> 4 == to.getZ() >> 4) {
            return;
        }

        final Chunk source = land(from);
        final Chunk target = land(to);

        if (sameLand(source, target)) {
            return;
        }

        final Land land = source == null ? null : source.getLand();

        if (!mayReach(source, target, WorldFlag.LIQUID_FLOW)
                || land != null && !land.isWorldFlagSet(WorldFlag.LIQUID_FLOW)) {
            event.setCancelled(true);
        }
    }

    /* Handles the piston extend event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        final Block head = event.getBlock().getRelative(event.getDirection());

        if (!mayReach(land(event.getBlock()), land(head), WorldFlag.WILDERNESS_PISTONS)
                || !canPistonMoveBlocks(event.getBlock(), event.getBlocks(), event.getDirection())) {
            event.setCancelled(true);
        }
    }

    /* Handles the piston retract event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        // The direction is the one the blocks move in, towards the piston.
        if (!canPistonMoveBlocks(event.getBlock(), event.getBlocks(), event.getDirection())) {
            event.setCancelled(true);
        }
    }

    /**
     * Every block a piston moves or breaks is judged by its place and by its destination.
     *
     * @param piston Piston involved in the event.
     * @param blocks Blocks to process.
     * @param direction Direction of the edge.
     * @return Whether the piston may move the blocks.
     */
    private boolean canPistonMoveBlocks(Block piston, List<Block> blocks, BlockFace direction) {
        final Chunk source = land(piston);

        for (Block block : blocks) {
            if (!mayReach(source, land(block), WorldFlag.WILDERNESS_PISTONS)
                    || !mayReach(source, land(block.getRelative(direction)), WorldFlag.WILDERNESS_PISTONS)) {
                return false;
            }
        }

        return true;
    }

    /* Handles the dispense event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onDispense(BlockDispenseEvent event) {
        final Block block = event.getBlock();

        if (block.getBlockData() instanceof Directional data
                && !mayReach(land(block), land(block.getRelative(data.getFacing())), WorldFlag.WILDERNESS_DISPENSERS)) {
            event.setCancelled(true);
        }
    }

    /* Handles the block explode event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        final Block block = event.getBlock();

        checkWorldFlag(block.getLocation().getChunk(), WorldFlag.EXPLOSION_DAMAGE, () -> event.setCancelled(true));
        keepClaimedBlocks(event.blockList(), land(block), WorldFlag.EXPLOSION_DAMAGE);
    }

    /* Handles the TNT prime event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTntPrime(TNTPrimeEvent event) {
        final Block block = event.getBlock();
        final Chunk land = land(block);
        final Block source = event.getPrimingBlock();
        final Entity entity = event.getPrimingEntity();

        switch (event.getCause()) {
            case REDSTONE -> {
                if (land != null && source != null && land(source) != land && !sameLand(land(source), land)) {
                    event.setCancelled(true);
                }
            }
            case PLAYER, PROJECTILE -> {
                final Player player = entity instanceof Player direct ? direct : shooter(entity);

                if (player != null) {
                    checkClaimedPlayerFlag(player, block.getLocation(), PlayerFlag.IGNITE, () -> event.setCancelled(true));
                }
            }
            default -> {
            }
        }
    }

    /* Handles the trident lightning event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onTridentLightning(LightningStrikeEvent event) {
        final Player player = event.getLightning().getCausingPlayer();

        if (event.getCause() != LightningStrikeEvent.Cause.TRIDENT || player == null) {
            return;
        }

        // It changes what stands around the place: villagers, pigs, creepers.
        for (int[] offset : LIGHTNING_REACH) {
            if (event.isCancelled()) return;

            checkClaimedPlayerFlag(player, event.getLightning().getLocation().add(offset[0], 0, offset[1]),
                    PlayerFlag.DAMAGE_PASSIVE_ENTITIES, () -> event.setCancelled(true));
        }
    }

    /* Handles the snow golem trail event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onSnowGolemTrail(EntityBlockFormEvent event) {
        if (!(event.getEntity() instanceof Snowman)) {
            return;
        }

        final org.bukkit.Chunk chunk = event.getBlock().getChunk();
        final Runnable cancel = () -> event.setCancelled(true);

        checkWorldFlag(chunk, WorldFlag.SNOWMAN_TRAILS, cancel);
    }

    // Snow of the weather (BlockFormEvent without an entity) is nature and left alone.
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onWeatherSnowForm(EntityBlockFormEvent event) {
        if (event.getNewState().getType() == Material.SNOW) {
            final org.bukkit.Chunk chunk = event.getBlock().getChunk();
            final Runnable cancel = () -> event.setCancelled(true);

            checkWorldFlag(chunk, WorldFlag.WEATHER_SNOW, cancel);
        }
    }
}
