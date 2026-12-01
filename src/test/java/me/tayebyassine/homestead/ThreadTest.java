package me.tayebyassine.homestead;

import me.tayebyassine.homestead.listeners.player.PlayerAutoClaimListener;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.RegionChunk;
import me.tayebyassine.homestead.models.serialize.SeRent;
import me.tayebyassine.homestead.sessions.AutoClaimSession;
import me.tayebyassine.homestead.sessions.TargetRegionSession;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerMoveEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/**
 * What several world threads do at the same time.
 */
class ThreadTest {

    private static final UUID WORLD = new UUID(7, 7);
    private static final int THREADS = 4;
    private static final int ROUNDS = 3000;

    private World world;
    private Player owner;
    private Region region;

    @FunctionalInterface
    interface Step {
        void run(int thread, int round) throws Exception;
    }

    @BeforeEach
    void setUp() {
        Fixture.reset();
        world = Fixture.world(WORLD);
        Mockito.when(world.getName()).thenReturn("world");
        owner = player(1);
        region = region(10);
    }

    private Player player(int id) {
        Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(new UUID(0, id));
        Mockito.when(player.hasPermission(Mockito.anyString())).thenReturn(true);
        return player;
    }

    private Region region(long id) {
        Region region = new Region(id, "r" + id, owner.getUniqueId(), 1);
        region.setRent(new SeRent());
        Homestead.REGION_CACHE.putOrUpdate(region);
        return region;
    }

    private Chunk chunk(int x) {
        Chunk chunk = Mockito.mock(Chunk.class, Mockito.withSettings().stubOnly());
        Mockito.when(chunk.getWorld()).thenReturn(world);
        Mockito.when(chunk.getX()).thenReturn(x);
        return chunk;
    }

    /** Run the step in every thread at the same time, then the check, round after round. */
    private static void together(int threads, int rounds, Step step, Runnable check) throws Exception {
        AtomicReference<Throwable> error = new AtomicReference<>();
        AtomicInteger round = new AtomicInteger();
        CyclicBarrier start = new CyclicBarrier(threads);
        CyclicBarrier end = new CyclicBarrier(threads, () -> {
            try {
                if (error.get() == null) check.run();
            } catch (Throwable e) {
                error.compareAndSet(null, e);
            }
            round.incrementAndGet();
        });
        Thread[] all = new Thread[threads];
        for (int i = 0; i < threads; i++) {
            int thread = i;
            all[i] = new Thread(() -> {
                try {
                    while (error.get() == null && round.get() < rounds) {
                        int now = round.get();
                        start.await();
                        try {
                            step.run(thread, now);
                        } catch (Throwable e) {
                            error.compareAndSet(null, e);
                        }
                        end.await();
                    }
                } catch (Exception e) {
                    error.compareAndSet(null, e);
                }
            });
            all[i].setDaemon(true);
            all[i].start();
        }
        for (Thread each : all) {
            each.join(60_000);
            assertFalse(each.isAlive(), "a thread did not end");
        }
        if (error.get() != null) throw new AssertionError("round " + round.get(), error.get());
    }

    private static void assertOneRow(RegionChunk expected) {
        assertEquals(List.of(expected), ChunkManager.getAll());
        assertEquals(1, ChunkManager.getChunksOfRegion(expected.getRegionId()).size());
        assertSame(expected, ChunkManager.findChunk(WORLD, expected.getX(), expected.getZ()));
    }

    @Test
    void aChunkIsClaimedOnce() throws Exception {
        Chunk chunk = chunk(1);
        for (int i = 11; i <= 10 + THREADS; i++) region(i);
        AtomicInteger claimed = new AtomicInteger();
        together(THREADS, ROUNDS, (thread, round) -> {
            ChunkManager.Error error = ChunkManager.claimChunk(11 + thread, chunk);
            if (error == null) claimed.incrementAndGet();
            else assertEquals(ChunkManager.Error.CHUNK_ALREADY_CLAIMED, error);
        }, () -> {
            assertEquals(1, claimed.getAndSet(0));
            assertOneRow(ChunkManager.getAll().getFirst());
            ChunkManager.forceUnclaimChunk(ChunkManager.getAll().getFirst().getRegionId(), chunk);
            assertTrue(ChunkManager.getAll().isEmpty());
        });
    }

    @Test
    void aClaimedChunkIsRefused() {
        assertNull(ChunkManager.claimChunk(10, chunk(1)));
        region(20);
        assertEquals(ChunkManager.Error.CHUNK_ALREADY_CLAIMED, ChunkManager.claimChunk(20, chunk(1)));
        assertEquals(ChunkManager.Error.CHUNK_ALREADY_CLAIMED, ChunkManager.claimChunk(10, chunk(1)));
        // Its region is gone, the row is not.
        Homestead.REGION_CACHE.remove(10L);
        assertEquals(ChunkManager.Error.CHUNK_ALREADY_CLAIMED, ChunkManager.claimChunk(20, chunk(1)));
        assertOneRow(ChunkManager.getAll().getFirst());
        assertNull(ChunkManager.claimChunk(20, chunk(2)));
    }

    @Test
    void aChunkIsNotClaimedForARegionThatIsDeleted() throws Exception {
        Chunk chunk = chunk(1);
        together(2, ROUNDS, (thread, round) -> {
            if (thread == 0) ChunkManager.claimChunk(10, chunk);
            else RegionManager.deleteRegion(10);
        }, () -> {
            assertTrue(ChunkManager.getAll().isEmpty());
            assertNull(ChunkManager.findChunk(chunk));
            region(10);
        });
    }

    @Test
    void aChunkThatWasRemovedStaysRemoved() throws Exception {
        Chunk chunk = chunk(1);
        AtomicReference<RegionChunk> row = new AtomicReference<>();
        region(20);
        assertNull(ChunkManager.claimChunk(10, chunk));
        row.set(ChunkManager.findChunk(chunk));
        together(3, ROUNDS, (thread, round) -> {
            switch (thread) {
                case 0 -> row.get().setForceLoaded(round % 2 == 0);
                case 1 -> row.get().setRegionId(20);
                default -> ChunkManager.forceUnclaimChunk(10, chunk);
            }
        }, () -> {
            for (RegionChunk left : ChunkManager.getAll()) {
                ChunkManager.forceUnclaimChunk(left.getRegionId(), chunk);
            }
            assertNull(ChunkManager.findChunk(chunk));
            assertTrue(ChunkManager.getChunksOfRegion(10).isEmpty());
            assertTrue(ChunkManager.getChunksOfRegion(20).isEmpty());
            assertNull(ChunkManager.claimChunk(10, chunk));
            row.set(ChunkManager.findChunk(chunk));
        });
    }

    @Test
    void changesOfARemovedChunkDoNotBringItBack() {
        assertNull(ChunkManager.claimChunk(10, chunk(1)));
        RegionChunk old = ChunkManager.findChunk(chunk(1));
        ChunkManager.forceUnclaimChunk(10, chunk(1));
        old.setForceLoaded(true);
        old.setClaimedAt(3);
        old.setRegionId(20);
        assertTrue(ChunkManager.getAll().isEmpty());
        assertNull(ChunkManager.findChunk(chunk(1)));
        assertTrue(ChunkManager.getChunksOfRegion(20).isEmpty());

        // Nor do they take the place of the chunk that is there now.
        assertNull(ChunkManager.claimChunk(10, chunk(1)));
        RegionChunk now = ChunkManager.findChunk(chunk(1));
        old.setRegionId(10);
        old.setForceLoaded(false);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.remove(old);
        Homestead.REGION_INDEXED_CHUNK_CACHE.remove(old);
        Homestead.REGION_INDEXED_CHUNK_CACHE.removeFromRegion(old, 10);
        assertOneRow(now);
        assertSame(now, ChunkManager.getChunksOfRegion(10).getFirst());
    }

    @Test
    void aMovedChunkIsInItsNewRegionOnly() {
        assertNull(ChunkManager.claimChunk(10, chunk(1)));
        RegionChunk row = ChunkManager.findChunk(chunk(1));
        row.setRegionId(20);
        assertTrue(ChunkManager.getChunksOfRegion(10).isEmpty());
        assertOneRow(row);
    }

    @Test
    void autoClaimRefusesAChunkWithoutRegion() {
        assertNull(ChunkManager.claimChunk(10, chunk(1)));
        Homestead.REGION_CACHE.remove(10L);
        region(20);
        Chunk chunk = chunk(1);
        Location location = Mockito.mock(Location.class);
        Mockito.when(location.getChunk()).thenReturn(chunk);
        Mockito.when(owner.getLocation()).thenReturn(location);
        PlayerMoveEvent event = Mockito.mock(PlayerMoveEvent.class);
        Mockito.when(event.getPlayer()).thenReturn(owner);
        AutoClaimSession.newSession(owner);
        try (MockedStatic<TargetRegionSession> target = Mockito.mockStatic(TargetRegionSession.class);
             MockedStatic<Messages> messages = Mockito.mockStatic(Messages.class)) {
            target.when(() -> TargetRegionSession.getRegion(owner)).thenReturn(Homestead.REGION_CACHE.get(20L));
            new PlayerAutoClaimListener().onPlayerMove(event);
            messages.verify(() -> Messages.send(owner, "commands.claim.3"));
        }
        AutoClaimSession.removeSession(owner);
        assertOneRow(Objects.requireNonNull(ChunkManager.findChunk(chunk)));
    }
}
