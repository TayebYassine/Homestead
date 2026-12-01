package me.tayebyassine.homestead;

import me.tayebyassine.homestead.listeners.util.CopperGolemTracker;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.RegionChunk;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.CopperGolem;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class GolemTest {

    @Test
    void golemsOutsideClaimsHaveNoHome() {
        Fixture.reset();
        UUID worldId = new UUID(0, 99);
        World world = Fixture.world(worldId);
        Chunk chunk = Mockito.mock(Chunk.class);
        Mockito.when(chunk.getWorld()).thenReturn(world);
        Location location = Mockito.mock(Location.class);
        Mockito.when(location.getChunk()).thenReturn(chunk);
        CopperGolem golem = Mockito.mock(CopperGolem.class);
        UUID id = new UUID(2, 2);
        Mockito.when(golem.getUniqueId()).thenReturn(id);
        Mockito.when(golem.getLocation()).thenReturn(location);

        assertDoesNotThrow(() -> CopperGolemTracker.recordSpawnRegion(golem));
        assertNull(CopperGolemTracker.getSpawnRegionId(golem));

        RegionChunk claimed = new RegionChunk(30, 10, worldId, 0, 0, 1, false);
        Homestead.CHUNK_CACHE.putOrUpdate(claimed);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(claimed);
        assertDoesNotThrow(() -> CopperGolemTracker.recordSpawnRegion(golem));
        assertNull(CopperGolemTracker.getSpawnRegionId(golem));

        Homestead.REGION_CACHE.putOrUpdate(new Region(10, "a", new UUID(1, 1), 1));
        CopperGolemTracker.recordSpawnRegion(golem);
        assertEquals(10L, CopperGolemTracker.getSpawnRegionId(golem));
    }
}
