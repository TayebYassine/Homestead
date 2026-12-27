package me.tayebyassine.homestead;

import me.tayebyassine.homestead.listeners.util.CopperGolemTracker;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Chunk;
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
        final UUID worldId = new UUID(0, 99);
        final World world = Fixture.world(worldId);
        final org.bukkit.Chunk chunk = Mockito.mock(org.bukkit.Chunk.class);
        Mockito.when(chunk.getWorld()).thenReturn(world);
        final Location location = Mockito.mock(Location.class);
        Mockito.when(location.getChunk()).thenReturn(chunk);
        final CopperGolem golem = Mockito.mock(CopperGolem.class);
        final UUID id = new UUID(2, 2);
        Mockito.when(golem.getUniqueId()).thenReturn(id);
        Mockito.when(golem.getLocation()).thenReturn(location);

        assertDoesNotThrow(() -> CopperGolemTracker.recordSpawnLand(golem));
        assertNull(CopperGolemTracker.getSpawnLandId(golem));

        final Chunk claimed = new Chunk(30, 10, worldId, 0, 0, 1, false);
        Homestead.CHUNK_CACHE.putOrUpdate(claimed);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(claimed);
        assertDoesNotThrow(() -> CopperGolemTracker.recordSpawnLand(golem));
        assertNull(CopperGolemTracker.getSpawnLandId(golem));

        Homestead.LAND_CACHE.putOrUpdate(new Land(10, "a", new UUID(1, 1), 1));
        CopperGolemTracker.recordSpawnLand(golem);
        assertEquals(10L, CopperGolemTracker.getSpawnLandId(golem));

        // Loaded after the start: nobody saw it spawn.
        final CopperGolem later = Mockito.mock(CopperGolem.class);
        Mockito.when(later.getUniqueId()).thenReturn(new UUID(2, 3));
        Mockito.when(later.getLocation()).thenReturn(location);
        assertEquals(10L, CopperGolemTracker.getSpawnLandId(later));

        // One that spawned outside does not move in.
        final CopperGolem wild = Mockito.mock(CopperGolem.class);
        Mockito.when(wild.getUniqueId()).thenReturn(new UUID(2, 4));
        Mockito.when(wild.getLocation()).thenReturn(location);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.remove(claimed);
        assertNull(CopperGolemTracker.getSpawnLandId(wild));
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(claimed);
        assertNull(CopperGolemTracker.getSpawnLandId(wild));
        CopperGolemTracker.forgetGolem(wild);
        assertEquals(10L, CopperGolemTracker.getSpawnLandId(wild));
    }
}
