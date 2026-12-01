package me.tayebyassine.homestead;

import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.listeners.protection.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.Minecart;
import org.bukkit.event.block.*;
import org.bukkit.event.vehicle.VehicleMoveEvent;
import org.junit.jupiter.api.*;
import org.mockito.Mockito;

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
        BlockPistonExtendEvent event = event(BlockPistonExtendEvent.class);
        Mockito.when(event.getBlock()).thenReturn(piston);
        Mockito.when(event.getBlocks()).thenReturn(Arrays.asList(moved));
        Mockito.when(event.getDirection()).thenReturn(direction);
        blocks.onPistonExtend(event);
        return !event.isCancelled();
    }

    private boolean retract(Block piston, BlockFace direction, Block... moved) {
        BlockPistonRetractEvent event = event(BlockPistonRetractEvent.class);
        Mockito.when(event.getBlock()).thenReturn(piston);
        Mockito.when(event.getBlocks()).thenReturn(Arrays.asList(moved));
        Mockito.when(event.getDirection()).thenReturn(direction);
        blocks.onPistonRetract(event);
        return !event.isCancelled();
    }

    @Test
    void pistonInsideOneLand() {
        for (int land : new int[]{OWN, NEIGHBOUR, FREE}) {
            Block piston = over(land, -6);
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
        assertFalse(extend(over(LOST, -4), BlockFace.EAST, over(LOST, -3)), "a claim without a region is closed");
        assertTrue(extend(over(LOST, 0), BlockFace.EAST, over(LOST, 1)), "to unclaimed land");
        assertTrue(retract(over(LOST, 1), BlockFace.WEST, over(LOST, 3)));
    }

    private boolean flow(Block from, Block to) {
        BlockFromToEvent event = event(BlockFromToEvent.class);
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
        for (int from : new int[]{OWN, FREE}) assertFalse(flow(block(from), block(LOST)), "no region");
        allow(region, WorldFlag.LIQUID_FLOW);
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
        Directional data = Mockito.mock(Directional.class);
        Mockito.when(data.getFacing()).thenReturn(face);
        Mockito.when(dispenser.getBlockData()).thenReturn(data);
        BlockDispenseEvent event = event(BlockDispenseEvent.class);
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
        assertFalse(dispense(over(LOST, 1), BlockFace.WEST), "no region");
        assertFalse(dispense(over(LOST, -3), BlockFace.EAST), "no region");
        assertFalse(dispense(over(SECOND, 0), BlockFace.EAST));
        allow(neighbour, WorldFlag.WILDERNESS_DISPENSERS);
        assertTrue(dispense(over(SECOND, 0), BlockFace.EAST));
        BlockDispenseEvent other = event(BlockDispenseEvent.class);
        Block block = block(OWN);
        Mockito.when(other.getBlock()).thenReturn(block);
        blocks.onDispense(other);
        assertFalse(other.isCancelled(), "a block without a direction");
    }

    private boolean ride(int from, int to) {
        Minecart cart = entity(Minecart.class, from);
        VehicleMoveEvent event = Mockito.mock(VehicleMoveEvent.class);
        Mockito.when(event.getVehicle()).thenReturn(cart);
        Mockito.when(event.getFrom()).thenReturn(at(from));
        Mockito.when(event.getTo()).thenReturn(at(to));
        new PlayerActionHandler().onVehicleMove(event);
        return Mockito.mockingDetails(cart).getInvocations().stream()
                .noneMatch(call -> call.getMethod().getName().equals("remove"));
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
        assertFalse(ride(FREE, LOST), "no region");
        allow(region, WorldFlag.WILDERNESS_MINECARTS);
        assertTrue(ride(FREE, OWN));
        assertTrue(ride(NEIGHBOUR, OWN));
    }
}
