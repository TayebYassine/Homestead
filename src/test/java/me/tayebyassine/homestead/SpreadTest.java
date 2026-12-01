package me.tayebyassine.homestead;

import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.listeners.protection.BlockProtectionHandler;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.RegionChunk;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockState;
import org.bukkit.event.block.BlockSpreadEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** What spreads is judged by what appears; the source, which may lie in land that is not loaded, is never asked. */
class SpreadTest {

    private static final UUID WORLD = new UUID(0, 98);

    private Region region;
    private Block block;
    private Block source;

    @BeforeEach
    void setUp() {
        Fixture.reset();
        World world = Fixture.world(WORLD);
        Chunk chunk = Mockito.mock(Chunk.class);
        Mockito.when(chunk.getWorld()).thenReturn(world);
        Location location = Mockito.mock(Location.class);
        Mockito.when(location.getChunk()).thenReturn(chunk);
        block = Mockito.mock(Block.class);
        Mockito.when(block.getLocation()).thenReturn(location);
        source = Mockito.mock(Block.class);
        RegionChunk data = new RegionChunk(30, 10, WORLD, 0, 0, 1, false);
        Homestead.CHUNK_CACHE.putOrUpdate(data);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(data);
        region = new Region(10, "a", new UUID(1, 1), 1);
        Homestead.REGION_CACHE.putOrUpdate(region);
    }

    private boolean spreads(Material type) {
        BlockState state = Mockito.mock(BlockState.class);
        Mockito.when(state.getType()).thenReturn(type);
        BlockSpreadEvent event = new BlockSpreadEvent(block, source, state);
        new BlockProtectionHandler().onBlockSpread(event);
        Mockito.verifyNoInteractions(source);
        return !event.isCancelled();
    }

    private void only(WorldFlag flag, Material... types) {
        long all = 0;
        for (WorldFlag other : WorldFlag.values()) all |= other.getBitmask();
        for (Material type : types) {
            region.setWorldFlags(flag.getBitmask());
            assertTrue(spreads(type), type + " with only " + flag);
            region.setWorldFlags(all & ~flag.getBitmask());
            assertFalse(spreads(type), type + " with everything but " + flag);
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
