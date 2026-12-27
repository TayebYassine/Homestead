package me.tayebyassine.homestead;

import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.listeners.protection.*;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.*;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.vehicle.VehicleMoveEvent;
import org.bukkit.event.world.StructureGrowEvent;
import org.junit.jupiter.api.*;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Effects that start in one land and end in another. The lands lie from west to east. */
class BorderTest extends LandFixture {

    private final BlockProtectionHandler blocks = new BlockProtectionHandler();

    /** The block that stands a number of blocks behind the border between a land and the next one to the east. */
    private Block over(int land, int steps) {
        return block(land * 16 + 15 + steps, Y, 8);
    }

    private boolean extend(Block piston, BlockFace direction, Block... moved) {
        final BlockPistonExtendEvent event = event(BlockPistonExtendEvent.class);
        Mockito.when(event.getBlock()).thenReturn(piston);
        Mockito.when(event.getBlocks()).thenReturn(Arrays.asList(moved));
        Mockito.when(event.getDirection()).thenReturn(direction);
        blocks.onPistonExtend(event);
        return !event.isCancelled();
    }

    private boolean retract(Block piston, BlockFace direction, Block... moved) {
        final BlockPistonRetractEvent event = event(BlockPistonRetractEvent.class);
        Mockito.when(event.getBlock()).thenReturn(piston);
        Mockito.when(event.getBlocks()).thenReturn(Arrays.asList(moved));
        Mockito.when(event.getDirection()).thenReturn(direction);
        blocks.onPistonRetract(event);
        return !event.isCancelled();
    }

    @Test
    void pistonInsideOneLand() {
        for (int land : new int[]{OWN, NEIGHBOUR, FREE}) {
            final Block piston = over(land, -6);
            assertTrue(extend(piston, BlockFace.EAST, over(land, -5), over(land, -4)));
            assertTrue(retract(piston, BlockFace.WEST, over(land, -4)));
        }
    }

    @Test
    void pistonBetweenTheLandsOfOneOwner() {
        assertTrue(extend(over(OWN, 0), BlockFace.EAST, over(OWN, 1)));
        assertTrue(extend(over(OWN, 0), BlockFace.EAST));
        assertTrue(retract(over(OWN, 0), BlockFace.WEST, over(OWN, 2)));
        assertTrue(extend(over(OWN, 1), BlockFace.WEST, over(OWN, 0)));
    }

    @Test
    void pistonOfUnclaimedLandInUnclaimedLand() {
        assertTrue(extend(over(FREE, 0), BlockFace.EAST, over(FREE, 1)));
        assertTrue(retract(over(FREE, 0), BlockFace.WEST, over(FREE, 2)));
    }

    @Test
    void pistonReachesANeighbour() {
        assertFalse(extend(over(SECOND, 0), BlockFace.EAST), "the head alone");
        assertFalse(extend(over(SECOND, -1), BlockFace.EAST, over(SECOND, 0)), "pushed in");
        assertFalse(retract(over(SECOND, 0), BlockFace.WEST, over(SECOND, 2)), "pulled out");
        assertFalse(retract(over(SECOND, 0), BlockFace.WEST, over(SECOND, 1)), "pulled out at the border");
        // a slime block takes more blocks with it: the first one is fine, the second one is not
        assertFalse(extend(over(SECOND, -1), BlockFace.UP, block(31, Y + 1, 8), over(SECOND, 1)), "slime, from its place");
        assertFalse(retract(over(SECOND, -1), BlockFace.EAST, over(SECOND, 0)), "slime, to its destination");
        assertTrue(retract(over(SECOND, 0), BlockFace.EAST), "an empty retract moves nothing");
        allow(neighbour, WorldFlag.WILDERNESS_PISTONS);
        assertTrue(extend(over(SECOND, 0), BlockFace.EAST));
        assertTrue(retract(over(SECOND, 0), BlockFace.WEST, over(SECOND, 2)));
    }

    @Test
    void pistonOfTheSameOwnerDoesNotCoverTheNextBlock() {
        // the first block is in the owner's second land, the next one is the neighbour's
        assertFalse(extend(over(OWN, 0), BlockFace.EAST, over(OWN, 1), over(SECOND, 1)));
        assertFalse(retract(over(OWN, 0), BlockFace.WEST, over(OWN, 1), over(SECOND, 2)));
    }

    @Test
    void pistonFromOutside() {
        assertFalse(extend(over(LOST, 1), BlockFace.WEST, over(LOST, 0)));
        assertFalse(extend(over(LOST, 1), BlockFace.WEST));
        assertFalse(retract(over(LOST, 1), BlockFace.EAST, over(LOST, -1)));
        assertFalse(retract(over(LOST, 2), BlockFace.EAST, over(LOST, 0)), "pulled out");
        assertFalse(extend(over(LOST, -4), BlockFace.EAST, over(LOST, -3)), "a claim without a land is closed");
        assertTrue(extend(over(LOST, 0), BlockFace.EAST, over(LOST, 1)), "to unclaimed land");
        assertTrue(retract(over(LOST, 1), BlockFace.WEST, over(LOST, 3)));
    }

    private boolean flow(Block from, Block to) {
        final BlockFromToEvent event = event(BlockFromToEvent.class);
        Mockito.when(event.getBlock()).thenReturn(from);
        Mockito.when(event.getToBlock()).thenReturn(to);
        blocks.onLiquidFlow(event);
        return !event.isCancelled();
    }

    @Test
    void liquids() {
        assertTrue(flow(block(OWN), block(OWN)));
        assertTrue(flow(block(OWN), block(SECOND)), "same owner");
        assertTrue(flow(block(FREE), block(FREE2)));
        assertFalse(flow(block(FREE), block(OWN)));
        assertFalse(flow(block(NEIGHBOUR), block(SECOND)));
        assertFalse(flow(block(OWN), block(FREE)), "out of land that keeps its liquids");
        for (int from : new int[]{OWN, FREE}) assertFalse(flow(block(from), block(LOST)), "no land");
        allow(land, WorldFlag.LIQUID_FLOW);
        assertTrue(flow(block(FREE), block(OWN)));
        assertTrue(flow(block(OWN), block(FREE)));
        assertTrue(flow(block(LOST), block(OWN)));
        assertTrue(flow(block(LOST), block(FREE)));
        assertFalse(flow(block(FREE), block(LOST)));
        assertFalse(flow(block(OWN), block(NEIGHBOUR)));
        assertFalse(flow(block(NEIGHBOUR), block(OWN)), "the neighbour keeps his");
        for (Block block : List.of(block(OWN), block(SECOND), block(NEIGHBOUR), block(LOST), block(FREE), block(FREE2))) {
            Mockito.verify(block, Mockito.never()).getChunk();
        }
    }

    private boolean dispense(Block dispenser, BlockFace face) {
        final Directional data = Mockito.mock(Directional.class);
        Mockito.when(data.getFacing()).thenReturn(face);
        Mockito.when(dispenser.getBlockData()).thenReturn(data);
        final BlockDispenseEvent event = event(BlockDispenseEvent.class);
        Mockito.when(event.getBlock()).thenReturn(dispenser);
        blocks.onDispense(event);
        return !event.isCancelled();
    }

    @Test
    void dispensers() {
        assertTrue(dispense(over(OWN, -3), BlockFace.EAST));
        assertTrue(dispense(over(OWN, 0), BlockFace.EAST), "same owner");
        assertTrue(dispense(over(FREE, 0), BlockFace.EAST));
        assertTrue(dispense(over(LOST, 0), BlockFace.EAST), "to unclaimed land");
        assertFalse(dispense(over(LOST, 1), BlockFace.WEST), "no land");
        assertFalse(dispense(over(LOST, -3), BlockFace.EAST), "no land");
        assertFalse(dispense(over(SECOND, 0), BlockFace.EAST));
        allow(neighbour, WorldFlag.WILDERNESS_DISPENSERS);
        assertTrue(dispense(over(SECOND, 0), BlockFace.EAST));
        final BlockDispenseEvent other = event(BlockDispenseEvent.class);
        final Block block = block(OWN);
        Mockito.when(other.getBlock()).thenReturn(block);
        blocks.onDispense(other);
        assertFalse(other.isCancelled(), "a block without a direction");
    }

    private boolean ride(int from, int to) {
        return ride(from, to, null);
    }

    private boolean ride(int from, int to, Player rider) {
        return ride(from, to, rider, call -> true);
    }

    private boolean ride(int from, int to, Player rider, org.mockito.stubbing.Answer<Boolean> teleport) {
        final Minecart cart = entity(Minecart.class, from);
        if (rider != null) Mockito.when(cart.getPassengers()).thenReturn(List.of(rider));
        Mockito.when(cart.teleport(Mockito.any(Location.class), Mockito.any(io.papermc.paper.entity.TeleportFlag[].class))).thenAnswer(teleport);
        final VehicleMoveEvent event = Mockito.mock(VehicleMoveEvent.class);
        Mockito.when(event.getVehicle()).thenReturn(cart);
        Mockito.when(event.getFrom()).thenReturn(at(from));
        Mockito.when(event.getTo()).thenReturn(at(to));
        new PlayerActionHandler().onVehicleMove(event);
        Mockito.verify(cart, Mockito.never()).remove();
        final boolean stopped = Mockito.mockingDetails(cart).getInvocations().stream()
                .anyMatch(call -> call.getMethod().getName().equals("setVelocity")
                        && call.getArgument(0, org.bukkit.util.Vector.class).isZero());
        Mockito.verify(cart, Mockito.times(stopped ? 1 : 0)).teleport(at(from),
                io.papermc.paper.entity.TeleportFlag.EntityState.RETAIN_PASSENGERS);
        return !stopped;
    }

    @Test
    void ridersOfMinecarts() {
        for (Player player : List.of(owner, friend, op)) assertTrue(ride(FREE, OWN, player));
        for (Player player : List.of(visitor, stranger)) assertFalse(ride(FREE, OWN, player));
        assertTrue(ride(FREE, NEIGHBOUR, stranger));
        assertFalse(ride(FREE, LOST, stranger));
        flags(visitor, me.tayebyassine.homestead.flags.PlayerFlag.VEHICLES);
        assertTrue(ride(FREE, OWN, visitor));
        // it cannot be put back
        assertFalse(ride(FREE, OWN, stranger, call -> { throw new UnsupportedOperationException(); }));
        assertFalse(ride(FREE, OWN, stranger, call -> { throw new NoSuchMethodError(); }));
    }

    @Test
    void aRefusedRiderIsToldOnceInAWhile() {
        for (int i = 0; i < 4; i++) ride(FREE, OWN, stranger);
        messages.verify(() -> me.tayebyassine.homestead.utility.chat.Messages.send(Mockito.any(Player.class),
                Mockito.eq("common.no_flag_permission"), Mockito.any(me.tayebyassine.homestead.utility.java.Placeholder.class)), Mockito.atMost(1));
        messages.verify(() -> me.tayebyassine.homestead.utility.chat.Messages.send(Mockito.any(Player.class),
                Mockito.eq("common.no_flag_permission"), Mockito.any(Object[].class)), Mockito.atMost(1));
    }

    @Test
    void minecarts() {
        for (int land : new int[]{OWN, NEIGHBOUR, LOST, FREE}) assertTrue(ride(land, land));
        assertTrue(ride(OWN, SECOND), "same owner");
        assertTrue(ride(FREE, FREE2));
        assertTrue(ride(OWN, FREE));
        assertTrue(ride(LOST, FREE));
        assertFalse(ride(FREE, OWN));
        assertFalse(ride(NEIGHBOUR, SECOND));
        assertFalse(ride(FREE, LOST), "no land");
        allow(land, WorldFlag.WILDERNESS_MINECARTS);
        assertTrue(ride(FREE, OWN));
        assertTrue(ride(NEIGHBOUR, OWN));
    }

    private static final int[] LANDS = {OWN, SECOND, NEIGHBOUR, LOST, FREE};

    private List<BlockState> states() {
        final List<BlockState> states = new ArrayList<>();
        for (int land : LANDS) states.add(block(land).getState());
        return states;
    }

    private static List<Integer> chunks(List<BlockState> states) {
        return states.stream().map(state -> state.getX() >> 4).toList();
    }

    private List<Integer> tree(int from) {
        final List<BlockState> states = states();
        final StructureGrowEvent event = event(StructureGrowEvent.class);
        Mockito.when(event.getLocation()).thenReturn(at(from));
        Mockito.when(event.getBlocks()).thenReturn(states);
        blocks.onTreeGrow(event);
        return event.isCancelled() ? null : chunks(states);
    }

    private List<Integer> fertilize(int from) {
        final List<BlockState> states = states();
        final Block block = block(from);
        final BlockFertilizeEvent event = event(BlockFertilizeEvent.class);
        Mockito.when(event.getBlock()).thenReturn(block);
        Mockito.when(event.getBlocks()).thenReturn(states);
        blocks.onFertilize(event);
        return chunks(states);
    }

    private List<Integer> sponge(int from) {
        final List<BlockState> states = states();
        final Block block = block(from);
        final SpongeAbsorbEvent event = event(SpongeAbsorbEvent.class);
        Mockito.when(event.getBlock()).thenReturn(block);
        Mockito.when(event.getBlocks()).thenReturn(states);
        blocks.onSpongeAbsorb(event);
        return chunks(states);
    }

    @Test
    void listsOverTheBorder() {
        for (int own : new int[]{OWN, SECOND}) {
            assertEquals(List.of(OWN, SECOND, FREE), fertilize(own));
            assertEquals(List.of(OWN, SECOND, FREE), sponge(own));
        }
        assertEquals(List.of(NEIGHBOUR, FREE), fertilize(NEIGHBOUR));
        assertEquals(List.of(NEIGHBOUR, FREE), sponge(NEIGHBOUR));
        for (int other : new int[]{LOST, FREE}) {
            assertEquals(List.of(FREE), fertilize(other));
            assertEquals(List.of(FREE), sponge(other));
        }
        assertEquals(List.of(FREE), tree(FREE));
        assertNull(tree(OWN), "the growth flag stays");
        assertNull(tree(LOST));
        allow(land, WorldFlag.PLANT_GROWTH);
        assertEquals(List.of(OWN, SECOND, FREE), tree(OWN));
    }

    private boolean placeBed(Player player, Block foot, Block head) {
        final BlockMultiPlaceEvent event = event(BlockMultiPlaceEvent.class);
        final BlockState first = foot.getState();
        final BlockState other = head.getState();
        Mockito.when(event.getPlayer()).thenReturn(player);
        Mockito.when(event.getBlock()).thenReturn(foot);
        Mockito.when(event.getReplacedBlockStates()).thenReturn(List.of(first, other));
        blocks.onBlockPlace(event);
        return !event.isCancelled();
    }

    @Test
    void beds() {
        for (Player player : List.of(owner, friend, op)) assertTrue(placeBed(player, over(OWN, -1), over(OWN, 0)));
        assertTrue(placeBed(owner, over(OWN, 0), over(OWN, 1)), "second land");
        assertFalse(placeBed(visitor, over(OWN, -1), over(OWN, 0)));
        assertFalse(placeBed(owner, over(SECOND, 0), over(SECOND, 1)), "the head is the neighbour's");
        assertFalse(placeBed(stranger, over(LOST, 1), over(LOST, 0)), "no land");
        assertTrue(placeBed(stranger, over(NEIGHBOUR, 0), over(NEIGHBOUR, -1)));
        assertTrue(placeBed(stranger, over(FREE, 0), over(FREE, 1)));
        assertFalse(placeBed(friend, over(OWN, 0), over(OWN, 1)), "the friend has no flag in the second land");
        flags(visitor, PlayerFlag.PLACE_BLOCKS);
        assertTrue(placeBed(visitor, over(OWN, -1), over(OWN, 0)));
    }

    private boolean fall(Location start, int to, Class<? extends Entity> type) {
        final Block block = block(to);
        final Entity entity = entity(type, to);
        Mockito.when(entity.getOrigin()).thenReturn(start);
        final EntityChangeBlockEvent event = event(EntityChangeBlockEvent.class);
        Mockito.when(event.getEntity()).thenReturn(entity);
        Mockito.when(event.getBlock()).thenReturn(block);
        blocks.onFallingBlockLand(event);
        return !event.isCancelled();
    }

    @Test
    void fallingBlocks() {
        for (int land : LANDS) {
            assertTrue(fall(at(land), land, FallingBlock.class), "straight down");
            assertTrue(fall(null, land, FallingBlock.class), "start unknown");
            assertTrue(fall(new Location(null, 0, 0, 0), land, FallingBlock.class), "world unknown");
            assertTrue(fall(at(FREE), land, Enderman.class), "other entities are judged elsewhere");
        }
        assertTrue(fall(at(OWN), SECOND, FallingBlock.class));
        assertTrue(fall(at(OWN), FREE, FallingBlock.class));
        assertTrue(fall(at(FREE2), FREE, FallingBlock.class));
        assertFalse(fall(at(FREE), OWN, FallingBlock.class));
        assertFalse(fall(at(NEIGHBOUR), OWN, FallingBlock.class));
        assertFalse(fall(at(OWN), NEIGHBOUR, FallingBlock.class));
        assertFalse(fall(at(FREE), LOST, FallingBlock.class));
    }

    @Test
    void insideOneChunkNothingIsChecked() {
        for (int land : LANDS) {
            assertTrue(flow(block(land), block(land).getRelative(BlockFace.DOWN)), "liquid in " + land);
        }
    }

    @Test
    void serversThatRememberNoOrigin() {
        final FallingBlock entity = entity(FallingBlock.class, OWN);
        Mockito.when(entity.getOrigin()).thenThrow(new NoSuchMethodError());
        final EntityChangeBlockEvent event = event(EntityChangeBlockEvent.class);
        final Block block = block(OWN);
        Mockito.when(event.getEntity()).thenReturn(entity);
        Mockito.when(event.getBlock()).thenReturn(block);
        assertDoesNotThrow(() -> blocks.onFallingBlockLand(event));
        assertFalse(event.isCancelled());
    }
}
