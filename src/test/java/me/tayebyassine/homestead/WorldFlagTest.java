package me.tayebyassine.homestead;

import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.listeners.protection.*;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Chunk;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.data.Directional;
import org.bukkit.entity.*;
import org.bukkit.event.Cancellable;
import org.bukkit.event.block.*;
import org.bukkit.event.entity.*;
import org.junit.jupiter.api.*;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.BooleanSupplier;

import static org.junit.jupiter.api.Assertions.*;

/** Claimed land whose land is missing is closed; a land that allows it still allows it. */
class WorldFlagTest {

    private static final UUID WORLD = new UUID(0, 99);

    private World world;
    private org.bukkit.Chunk claimed;
    private org.bukkit.Chunk free;
    private BlockProtectionHandler blocks;
    private EntityProtectionHandler entities;

    private org.bukkit.Chunk chunk(int x) {
        org.bukkit.Chunk chunk = Mockito.mock(org.bukkit.Chunk.class);
        Mockito.when(chunk.getWorld()).thenReturn(world);
        Mockito.when(chunk.getX()).thenReturn(x);
        return chunk;
    }

    private Location location(org.bukkit.Chunk chunk) {
        Location location = Mockito.mock(Location.class);
        Mockito.when(location.getChunk()).thenReturn(chunk);
        Mockito.when(location.getWorld()).thenReturn(world);
        int x = chunk.getX() * 16;
        Mockito.when(location.getBlockX()).thenReturn(x);
        return location;
    }

    private Block block(org.bukkit.Chunk chunk) {
        Location location = location(chunk);
        Block block = Mockito.mock(Block.class);
        Mockito.when(block.getChunk()).thenReturn(chunk);
        Mockito.when(block.getLocation()).thenReturn(location);
        int x = chunk.getX() * 16;
        Mockito.when(block.getWorld()).thenReturn(world);
        Mockito.when(block.getX()).thenReturn(x);
        return block;
    }

    private <T extends Cancellable> T event(Class<T> type) {
        T event = Mockito.mock(type);
        boolean[] cancelled = {false};
        Mockito.doAnswer(call -> {
            cancelled[0] = call.getArgument(0);
            return null;
        }).when(event).setCancelled(Mockito.anyBoolean());
        Mockito.when(event.isCancelled()).thenAnswer(call -> cancelled[0]);
        return event;
    }

    @BeforeEach
    void setUp() {
        Fixture.reset();
        world = Fixture.world(WORLD);
        claimed = chunk(0);
        free = chunk(1);
        blocks = new BlockProtectionHandler();
        entities = new EntityProtectionHandler();
        Chunk data = new Chunk(30, 10, WORLD, 0, 0, 1, false);
        Homestead.CHUNK_CACHE.putOrUpdate(data);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(data);
    }

    private boolean piston(boolean retract) {
        Block piston = block(free);
        Block moved = block(retract ? claimed : free);
        Block next = block(claimed);
        Mockito.when(moved.getRelative(BlockFace.WEST)).thenReturn(next);
        Mockito.when(piston.getRelative(BlockFace.WEST)).thenReturn(moved);
        if (retract) {
            BlockPistonRetractEvent event = event(BlockPistonRetractEvent.class);
            Mockito.when(event.getBlock()).thenReturn(piston);
            Mockito.when(event.getBlocks()).thenReturn(List.of(moved));
            Mockito.when(event.getDirection()).thenReturn(BlockFace.WEST);
            blocks.onPistonRetract(event);
            return !event.isCancelled();
        }
        BlockPistonExtendEvent event = event(BlockPistonExtendEvent.class);
        Mockito.when(event.getBlock()).thenReturn(piston);
        Mockito.when(event.getBlocks()).thenReturn(List.of(moved));
        Mockito.when(event.getDirection()).thenReturn(BlockFace.WEST);
        blocks.onPistonExtend(event);
        return !event.isCancelled();
    }

    private boolean dispenser() {
        Block dispenser = block(free);
        Block target = block(claimed);
        Directional data = Mockito.mock(Directional.class);
        Mockito.when(data.getFacing()).thenReturn(BlockFace.WEST);
        Mockito.when(dispenser.getBlockData()).thenReturn(data);
        Mockito.when(dispenser.getRelative(BlockFace.WEST)).thenReturn(target);
        BlockDispenseEvent event = event(BlockDispenseEvent.class);
        Mockito.when(event.getBlock()).thenReturn(dispenser);
        blocks.onDispense(event);
        return !event.isCancelled();
    }

    private boolean blockExplosion() {
        Block block = block(claimed);
        BlockExplodeEvent event = event(BlockExplodeEvent.class);
        Mockito.when(event.getBlock()).thenReturn(block);
        blocks.onBlockExplode(event);
        return !event.isCancelled();
    }

    private boolean grow() {
        Block block = block(claimed);
        BlockGrowEvent event = event(BlockGrowEvent.class);
        Mockito.when(event.getBlock()).thenReturn(block);
        blocks.onBlockGrow(event);
        return !event.isCancelled();
    }

    private boolean explosion(Class<? extends Entity> type) {
        Location location = location(claimed);
        Entity entity = Mockito.mock(type);
        Block block = block(claimed);
        EntityExplodeEvent event = event(EntityExplodeEvent.class);
        Mockito.when(event.getEntity()).thenReturn(entity);
        Mockito.when(event.getLocation()).thenReturn(location);
        Mockito.when(event.blockList()).thenReturn(new ArrayList<>(List.of(block)));
        Mockito.when(entity.getLocation()).thenReturn(location);
        entities.onEntityExplode(event);
        return !event.isCancelled() && !event.blockList().isEmpty();
    }

    private boolean door() {
        Location location = location(claimed);
        Zombie zombie = Mockito.mock(Zombie.class);
        Mockito.when(zombie.getLocation()).thenReturn(location);
        EntityBreakDoorEvent event = event(EntityBreakDoorEvent.class);
        Mockito.when(event.getEntity()).thenReturn(zombie);
        entities.onEntityBreakDoor(event);
        return !event.isCancelled();
    }

    @TestFactory
    List<DynamicTest> missingLand() {
        Map<String, BooleanSupplier> actions = new LinkedHashMap<>();
        actions.put("piston extends", () -> piston(false));
        actions.put("piston retracts", () -> piston(true));
        actions.put("dispenser", this::dispenser);
        actions.put("block explodes", this::blockExplosion);
        actions.put("plant grows", this::grow);
        actions.put("tnt", () -> explosion(TNTPrimed.class));
        actions.put("wither", () -> explosion(Wither.class));
        actions.put("door", this::door);
        List<DynamicTest> tests = new ArrayList<>();
        actions.forEach((name, action) -> tests.add(DynamicTest.dynamicTest(name, () -> {
            Homestead.LAND_CACHE.remove(10L);
            assertFalse(action.getAsBoolean(), "land missing");
            long all = 0;
            for (WorldFlag flag : WorldFlag.values()) all |= flag.getBitmask();
            Land land = new Land(10, "a", new UUID(1, 1), 1);
            Homestead.LAND_CACHE.putOrUpdate(land);
            land.setWorldFlags(all);
            assertTrue(action.getAsBoolean(), "flag on");
            land.setWorldFlags(0);
            assertFalse(action.getAsBoolean(), "flag off");
        })));
        return tests;
    }
}
