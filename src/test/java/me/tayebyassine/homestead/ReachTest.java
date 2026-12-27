package me.tayebyassine.homestead;

import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.listeners.protection.*;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.type.Chest;
import org.bukkit.entity.*;
import org.bukkit.event.Event;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.PortalCreateEvent;
import org.bukkit.event.world.PortalCreateEvent.CreateReason;
import org.bukkit.inventory.EquipmentSlot;
import org.junit.jupiter.api.*;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Chests, mobs and portals that reach from one land into another. The lands lie from west to east. */
class ReachTest extends LandFixture {

    /** Unclaimed land west of the owner's. */
    private static final int WEST = -1;
    private static final Chest.Type SINGLE = Chest.Type.SINGLE, LEFT = Chest.Type.LEFT, RIGHT = Chest.Type.RIGHT;

    private final BlockProtectionHandler blocks = new BlockProtectionHandler();
    private final EntityProtectionHandler entities = new EntityProtectionHandler();
    private final PlayerActionHandler actions = new PlayerActionHandler();

    /** A chest on the last block of a land, seen from the next land in the east. */
    private Block chest(int land, BlockFace facing, Chest.Type type) {
        final Block block = edge(land);
        final Chest data = Mockito.mock(Chest.class);
        Mockito.when(data.getFacing()).thenReturn(facing);
        Mockito.when(data.getType()).thenReturn(type);
        Mockito.when(block.getType()).thenReturn(Material.CHEST);
        Mockito.when(block.getBlockData()).thenReturn(data);
        return block;
    }

    private boolean open(Player player, int land, BlockFace facing, Chest.Type type) {
        final PlayerInteractEvent event = new PlayerInteractEvent(player, Action.RIGHT_CLICK_BLOCK, null,
                chest(land, facing, type), BlockFace.UP, EquipmentSlot.HAND);
        actions.onPlayerInteract(event);
        return event.useInteractedBlock() != Event.Result.DENY;
    }

    private boolean place(Player player, int land, BlockFace facing, Chest.Type type) {
        final Block block = chest(land, facing, type);
        final BlockPlaceEvent event = event(BlockPlaceEvent.class);
        Mockito.when(event.getPlayer()).thenReturn(player);
        Mockito.when(event.getBlock()).thenReturn(block);
        blocks.onBlockPlace(event);
        return !event.isCancelled();
    }

    /** Both ways to make a chest whose other half is the next block to the east. */
    private void joined(boolean allowed, Player player, int land) {
        for (Object[] way : new Object[][]{{BlockFace.NORTH, LEFT}, {BlockFace.SOUTH, RIGHT}}) {
            final BlockFace facing = (BlockFace) way[0];
            final Chest.Type type = (Chest.Type) way[1];
            assertEquals(allowed, open(player, land, facing, type), player.getName() + " opens in " + land);
            assertEquals(allowed, place(player, land, facing, type), player.getName() + " places in " + land);
        }
    }

    @Test
    void chestOutsideJoinedWithOneInTheLand() {
        for (Player player : List.of(owner, friend, op)) joined(true, player, WEST);
        for (Player player : List.of(visitor, stranger)) joined(false, player, WEST);
        flags(visitor, PlayerFlag.CONTAINERS);
        joined(true, visitor, WEST);
        flags(visitor, PlayerFlag.PLACE_BLOCKS);
        joined(false, visitor, WEST);
    }

    @Test
    void chestBetweenTwoLands() {
        joined(true, owner, OWN);
        joined(false, friend, OWN);
        joined(false, owner, SECOND);
        joined(false, stranger, NEIGHBOUR);
        joined(true, op, NEIGHBOUR);
        joined(true, stranger, FREE);
    }

    @Test
    void chestsThatDoNotReachOver() {
        for (Object[] way : new Object[][]{{BlockFace.SOUTH, LEFT}, {BlockFace.NORTH, RIGHT}, {BlockFace.EAST, LEFT},
                {BlockFace.WEST, LEFT}, {BlockFace.EAST, RIGHT}, {BlockFace.WEST, RIGHT}, {BlockFace.NORTH, SINGLE},
                {BlockFace.SOUTH, SINGLE}}) {
            final BlockFace facing = (BlockFace) way[0];
            final Chest.Type type = (Chest.Type) way[1];
            assertTrue(open(stranger, WEST, facing, type), facing + " " + type);
            assertTrue(place(stranger, WEST, facing, type), facing + " " + type);
            assertTrue(open(owner, SECOND, facing, type), facing + " " + type);
        }
    }

    private boolean change(Class<? extends Entity> type, int land) {
        final Block block = block(land);
        Mockito.when(block.getType()).thenReturn(Material.SAND);
        final Entity entity = entity(type, land);
        final EntityChangeBlockEvent event = event(EntityChangeBlockEvent.class);
        Mockito.when(event.getEntity()).thenReturn(entity);
        Mockito.when(event.getBlock()).thenReturn(block);
        entities.onEntityChangeBlock(event);
        return !event.isCancelled();
    }

    @Test
    void blocksThatFallAreNotOpenToMobs() {
        for (int land : new int[]{OWN, LOST}) {
            assertFalse(change(Enderman.class, land));
            assertFalse(change(Wither.class, land));
            assertFalse(change(WitherSkull.class, land));
            assertTrue(change(FallingBlock.class, land), "sand that falls and lands");
        }
        assertTrue(change(Enderman.class, FREE));
        assertTrue(change(Wither.class, FREE));
        allow(land, WorldFlag.ENTITY_GRIEFING);
        assertTrue(change(Enderman.class, OWN));
        assertFalse(change(Wither.class, OWN));
        allow(land, WorldFlag.WITHER_DAMAGE);
        assertTrue(change(Wither.class, OWN));
        assertFalse(change(Enderman.class, OWN));
    }

    private boolean portal(Entity through, CreateReason reason, int... lands) {
        final List<BlockState> parts = new ArrayList<>();
        for (int land : lands) parts.add(block(land).getState());
        final PortalCreateEvent event = event(PortalCreateEvent.class);
        Mockito.when(event.getEntity()).thenReturn(through);
        Mockito.when(event.getReason()).thenReturn(reason);
        Mockito.when(event.getBlocks()).thenReturn(parts);
        blocks.onPortalPair(event);
        return !event.isCancelled();
    }

    @Test
    void portalsTheGameBuildsOnTheOtherSide() {
        final Entity item = entity(Item.class, FREE);
        final CreateReason pair = CreateReason.NETHER_PAIR;

        for (Player player : List.of(owner, friend, op)) assertTrue(portal(player, pair, FREE, OWN));
        for (Player player : List.of(visitor, stranger)) {
            assertFalse(portal(player, pair, OWN));
            assertFalse(portal(player, pair, FREE, OWN, FREE));
        }
        assertFalse(portal(owner, pair, OWN, NEIGHBOUR));
        assertFalse(portal(stranger, pair, NEIGHBOUR, LOST));
        assertTrue(portal(stranger, pair, FREE, FREE2, NEIGHBOUR));
        assertTrue(portal(item, pair, FREE, FREE2));
        assertFalse(portal(item, pair, FREE, OWN));
        assertFalse(portal(item, pair, LOST));
        assertFalse(portal(null, pair, OWN));
        assertTrue(portal(stranger, CreateReason.FIRE, OWN), "a frame that is lit is a fire that is lit");
        flags(visitor, PlayerFlag.PLACE_BLOCKS);
        assertTrue(portal(visitor, pair, OWN));
        allow(land, WorldFlag.ENTITY_GRIEFING);
        assertTrue(portal(item, pair, OWN));
    }
}
