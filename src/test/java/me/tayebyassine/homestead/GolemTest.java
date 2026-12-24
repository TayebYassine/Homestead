package me.tayebyassine.homestead;

import me.tayebyassine.homestead.listeners.util.CopperGolemTracker;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.LandChunk;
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

        LandChunk claimed = new LandChunk(30, 10, worldId, 0, 0, 1, false);
        Homestead.LAND_CHUNK_CACHE.putOrUpdate(claimed);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(claimed);
        assertDoesNotThrow(() -> CopperGolemTracker.recordSpawnRegion(golem));
        assertNull(CopperGolemTracker.getSpawnRegionId(golem));

        Homestead.LAND_CACHE.putOrUpdate(new Land(10, "a", new UUID(1, 1), 1));
        CopperGolemTracker.recordSpawnRegion(golem);
        assertEquals(10L, CopperGolemTracker.getSpawnRegionId(golem));

        // Loaded after the start: nobody saw it spawn.
        CopperGolem later = Mockito.mock(CopperGolem.class);
        Mockito.when(later.getUniqueId()).thenReturn(new UUID(2, 3));
        Mockito.when(later.getLocation()).thenReturn(location);
        assertEquals(10L, CopperGolemTracker.getSpawnRegionId(later));

        // One that spawned outside does not move in.
        CopperGolem wild = Mockito.mock(CopperGolem.class);
        Mockito.when(wild.getUniqueId()).thenReturn(new UUID(2, 4));
        Mockito.when(wild.getLocation()).thenReturn(location);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.remove(claimed);
        assertNull(CopperGolemTracker.getSpawnRegionId(wild));
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(claimed);
        assertNull(CopperGolemTracker.getSpawnRegionId(wild));
        CopperGolemTracker.forgetGolem(wild);
        assertEquals(10L, CopperGolemTracker.getSpawnRegionId(wild));
    }
}
