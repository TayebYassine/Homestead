package me.tayebyassine.homestead;

import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.listeners.protection.BlockProtectionHandler;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.event.block.BlockSpreadEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** What spreads is judged by what appears; the source, which may lie in land that is not loaded, is never asked. */
class SpreadTest {

    private static final UUID WORLD = new UUID(0, 98);

    private Land land;
    private Block block;
    private Block source;

    @BeforeEach
    void setUp() {
        Fixture.reset();
        final World world = Fixture.world(WORLD);
        final org.bukkit.Chunk chunk = Mockito.mock(org.bukkit.Chunk.class);
        Mockito.when(chunk.getWorld()).thenReturn(world);
        final Location location = Mockito.mock(Location.class);
        Mockito.when(location.getChunk()).thenReturn(chunk);
        block = Mockito.mock(Block.class);
        Mockito.when(block.getLocation()).thenReturn(location);
        source = Mockito.mock(Block.class);
        Mockito.when(source.getWorld()).thenReturn(world);
        Mockito.when(block.getWorld()).thenReturn(world);
        final Chunk data = new Chunk(30, 10, WORLD, 0, 0, 1, false);
        Homestead.CHUNK_CACHE.putOrUpdate(data);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(data);
        land = new Land(10, "a", new UUID(1, 1), 1);
        Homestead.LAND_CACHE.putOrUpdate(land);
    }

    private boolean spreads(Material type) {
        final BlockState state = Mockito.mock(BlockState.class);
        Mockito.when(state.getType()).thenReturn(type);
        final BlockSpreadEvent event = new BlockSpreadEvent(block, source, state);
        new BlockProtectionHandler().onBlockSpread(event);
        Mockito.verify(source, Mockito.never()).getType();
        Mockito.verify(source, Mockito.never()).getState();
        Mockito.verify(source, Mockito.never()).getBlockData();
        Mockito.verify(source, Mockito.never()).getChunk();
        return !event.isCancelled();
    }

    private void only(WorldFlag flag, Material... types) {
        long all = 0;
        for (WorldFlag other : WorldFlag.values()) all |= other.getBitmask();
        for (Material type : types) {
            land.setWorldFlags(flag.getBitmask());
            assertTrue(spreads(type), type + " with only " + flag);
            land.setWorldFlags(all & ~flag.getBitmask());
            assertFalse(spreads(type), type + " with everything but " + flag);
        }
    }

    @Test
    void theSourceMustStandInTheSameLand() {
        long all = 0;
        for (WorldFlag flag : WorldFlag.values()) all |= flag.getBitmask();
        final Land other = new Land(11, "b", new UUID(1, 2), 1);
        Homestead.LAND_CACHE.putOrUpdate(other);
        land.setWorldFlags(all);
        other.setWorldFlags(all);
        for (Material type : List.of(Material.SCULK, Material.MYCELIUM, Material.VINE, Material.FIRE)) {
            for (int from : new int[]{1, 2}) {
                final Chunk data = new Chunk(31, 11, WORLD, 1, 0, 1, false);
                Homestead.POSITION_INDEXED_CHUNK_CACHE.add(data);
                Mockito.when(source.getX()).thenReturn(from * 16);
                assertFalse(spreads(type), type + " from outside");
                // out of the claim
                Mockito.when(source.getX()).thenReturn(0);
                Mockito.when(block.getX()).thenReturn(48);
                assertTrue(spreads(type));
                Mockito.when(block.getX()).thenReturn(0);
                assertTrue(spreads(type), "inside");
            }
            Mockito.when(source.getX()).thenReturn(16);
            other.setOwnerId(new UUID(1, 1));
            assertTrue(spreads(type), type + " from land of the same owner");
            other.setOwnerId(new UUID(1, 2));
        }
    }

    @Test
    void whatAppearsDecides() {
        only(WorldFlag.FIRE_SPREAD, Material.FIRE);
        only(WorldFlag.GRASS_GROWTH, Material.GRASS_BLOCK, Material.MYCELIUM);
        only(WorldFlag.SCULK_SPREAD, Material.SCULK, Material.SCULK_VEIN, Material.SCULK_SENSOR, Material.SCULK_SHRIEKER);
        only(WorldFlag.PLANT_GROWTH, Material.VINE, Material.BAMBOO, Material.RED_MUSHROOM, Material.CHORUS_FLOWER,
                Material.SMALL_AMETHYST_BUD, Material.POINTED_DRIPSTONE, Material.GLOW_LICHEN, Material.HANGING_ROOTS);
    }
}
