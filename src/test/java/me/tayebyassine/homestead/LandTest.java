package me.tayebyassine.homestead;

import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.database.Driver;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.models.*;
import me.tayebyassine.homestead.models.RegionMember.LinkageType;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import org.bukkit.Bukkit;
import org.bukkit.OfflinePlayer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import java.lang.reflect.Modifier;
import java.nio.file.Path;
import java.sql.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** landReady and the members by region. */
class LandTest {

    private static final UUID WORLD = new UUID(0, 3);

    @TempDir(cleanup = CleanupMode.NEVER)
    Path folder;

    @BeforeEach
    void setUp() {
        Fixture.reset();
        ConfigFile config = Resources.get(ResourceType.Config);
        Mockito.when(config.getString("database.sqlite")).thenReturn(folder.resolve("a.db").toString());
        OfflinePlayer unknown = Mockito.mock(OfflinePlayer.class);
        Mockito.when(Bukkit.getServer().getOfflinePlayer(Mockito.any(UUID.class))).thenReturn(unknown);
        Database.clearCaches();
    }

    private static RegionMember member(long id, int player, long region) {
        return new RegionMember(id, new UUID(1, player), LinkageType.REGION, region, 0, 0, 0, 1);
    }

    private static Set<Long> ids(long region) {
        Set<Long> ids = new TreeSet<>();
        MemberManager.getMembersOfRegion(region).forEach(m -> ids.add(m.getUniqueId()));
        return ids;
    }

    private static Set<Long> scan(long region) {
        Set<Long> ids = new TreeSet<>();
        Homestead.MEMBER_CACHE.getAll().stream().filter(m -> m.getRegionId() == region).forEach(m -> ids.add(m.getUniqueId()));
        return ids;
    }

    // ---- landReady ----

    @Test
    void readyOnlyAfterACompleteImport() throws Exception {
        assertFalse(Homestead.landReady);
        Database database = Database.open(Driver.SQLITE, null);
        assertTrue(Homestead.landReady);
        Homestead.REGION_CACHE.putOrUpdate(new Region(10, "a", new UUID(1, 1), 1));
        RegionChunk chunk = new RegionChunk(11, 10, WORLD, 0, 0, 1, false);
        Homestead.CHUNK_CACHE.putOrUpdate(chunk);
        database.exportFromCache();

        AtomicReference<Boolean> during = new AtomicReference<>();
        Homestead.REGION_CACHE = Mockito.spy(Homestead.REGION_CACHE);
        Mockito.doAnswer(call -> {
            during.set(Homestead.landReady);
            return call.callRealMethod();
        }).when(Homestead.REGION_CACHE).putAll(Mockito.anyList());
        AtomicReference<Boolean> clearing = new AtomicReference<>();
        Mockito.doAnswer(call -> {
            clearing.compareAndSet(null, Homestead.landReady);
            return call.callRealMethod();
        }).when(Homestead.REGION_CACHE).clear();
        database.importToCache();
        assertEquals(false, clearing.get(), "while the caches are cleared");
        assertEquals(false, during.get(), "while they are filled");
        assertTrue(Homestead.landReady);

        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + folder.resolve("a.db")); Statement s = c.createStatement()) {
            s.executeUpdate("UPDATE region_chunks SET worldId = 'broken'");
        }
        assertThrows(Exception.class, database::importToCache);
        assertFalse(Homestead.landReady);
    }

    @Test
    void notReadyWhenDisabledDuringTheImport() {
        Homestead plugin = Homestead.getInstance();
        Mockito.when(plugin.isEnabled()).thenReturn(true, false);
        assertDoesNotThrow(() -> Database.open(Driver.SQLITE, null));
        assertFalse(Homestead.landReady);
    }

    @Test
    void notReadyFromTheStartOfTheDisable() throws Exception {
        AtomicReference<Boolean> seen = new AtomicReference<>();
        Homestead.database = Mockito.mock(Database.class);
        Mockito.doAnswer(call -> {
            seen.set(Homestead.landReady);
            return null;
        }).when(Homestead.database).exportFromCache();
        Homestead.landReady = true;
        Fixture.imported(true);
        Mockito.doCallRealMethod().when(Homestead.getInstance()).onDisable();
        Homestead.getInstance().onDisable();
        assertEquals(false, seen.get());
        Homestead.database = null;
    }

    @Test
    void fieldsReadByOtherThreadsAreVolatile() throws Exception {
        assertTrue(Modifier.isVolatile(Homestead.class.getField("landReady").getModifiers()));
        assertTrue(Modifier.isVolatile(Region.class.getDeclaredField("ownerId").getModifiers()));
        assertTrue(Modifier.isVolatile(RegionChunk.class.getDeclaredField("regionId").getModifiers()));
        assertTrue(Modifier.isVolatile(RegionMember.class.getDeclaredField("regionId").getModifiers()));
        assertTrue(Modifier.isVolatile(RegionMember.class.getDeclaredField("playerId").getModifiers()));
    }

    @Test
    void lookupsWorkOnAnotherThreadWithoutEvents() throws Exception {
        Homestead.REGION_CACHE.putOrUpdate(new Region(10, "a", new UUID(1, 1), 1));
        RegionChunk chunk = new RegionChunk(11, 10, WORLD, 4, 5, 1, false);
        Homestead.CHUNK_CACHE.putOrUpdate(chunk);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(chunk);
        Mockito.clearInvocations(Homestead.getInstance());
        AtomicReference<Object> owner = new AtomicReference<>();
        Thread thread = new Thread(() -> owner.set(ChunkManager.findChunk(WORLD, 4, 5).getRegion().getOwnerId()));
        thread.start();
        thread.join();
        assertEquals(new UUID(1, 1), owner.get());
        Mockito.verifyNoInteractions(Homestead.getInstance());
        assertNotNull(RegionManager.findRegion(10L));
    }

    // ---- members by region ----

    @Test
    void otherRegionsAreNotScanned() {
        RegionMember other = Mockito.mock(RegionMember.class);
        Mockito.when(other.getUniqueId()).thenReturn(5L);
        Mockito.when(other.getRegionId()).thenReturn(20L);
        Homestead.MEMBER_CACHE.putOrUpdate(other);
        Homestead.MEMBER_CACHE.putOrUpdate(member(1, 1, 10));
        Mockito.clearInvocations(other);
        assertEquals(Set.of(1L), ids(10));
        assertTrue(MemberManager.isMemberOfRegion(10, new UUID(1, 1)));
        assertFalse(MemberManager.isMemberOfRegion(10, new UUID(1, 2)));
        Mockito.verifyNoInteractions(other);
    }

    @Test
    void indexFollowsEveryChange() {
        RegionMember a = member(1, 1, 10);
        Homestead.MEMBER_CACHE.putOrUpdate(a);
        Homestead.MEMBER_CACHE.putAll(List.of(member(2, 2, 10), member(3, 3, 20)));
        Homestead.MEMBER_CACHE.putOrUpdate(new RegionMember(4, new UUID(1, 4), LinkageType.SUBAREA, 12, 0, 0, 0, 1));
        assertEquals(Set.of(1L, 2L), ids(10));
        assertEquals(Set.of(4L), ids(-1));

        a.setRegionId(20);
        assertEquals(Set.of(2L), ids(10));
        assertEquals(Set.of(1L, 3L), ids(20));
        assertFalse(MemberManager.isMemberOfRegion(10, new UUID(1, 1)));
        assertTrue(MemberManager.isMemberOfRegion(20, new UUID(1, 1)));

        a.setPlayerId(new UUID(1, 9));
        assertTrue(MemberManager.isMemberOfRegion(20, new UUID(1, 9)));
        assertFalse(MemberManager.isMemberOfRegion(20, new UUID(1, 1)));

        RegionMember replaced = member(1, 7, 10);
        Homestead.MEMBER_CACHE.putOrUpdate(replaced);
        assertEquals(Set.of(1L, 2L), ids(10));
        assertEquals(Set.of(3L), ids(20));

        // The old object was replaced, so it no longer counts anywhere.
        a.setRegionId(30);
        assertEquals(Set.of(), ids(30));
        assertEquals(Set.of(1L, 2L), ids(10));

        Homestead.MEMBER_CACHE.remove(1L);
        assertEquals(Set.of(2L), ids(10));
        Homestead.MEMBER_CACHE.remove(2L, Homestead.MEMBER_CACHE.get(2L));
        assertEquals(Set.of(), ids(10));
        Homestead.MEMBER_CACHE.putIfAbsent(6L, member(6, 6, 10));
        Homestead.MEMBER_CACHE.putIfAbsent(6L, member(6, 8, 30));
        assertEquals(Set.of(6L), ids(10));
        assertEquals(Set.of(), ids(30));
        Homestead.MEMBER_CACHE.clear();
        assertEquals(Set.of(), ids(20));
    }

    @Test
    void nothingStaysBehindInTheIndex() throws Exception {
        java.lang.reflect.Field field = Homestead.MEMBER_CACHE.getClass().getDeclaredField("regions");
        field.setAccessible(true);
        java.util.Map<?, ?> index = (java.util.Map<?, ?>) field.get(Homestead.MEMBER_CACHE);
        RegionMember a = member(1, 1, 10);
        Homestead.MEMBER_CACHE.putOrUpdate(a);
        a.setRegionId(20);
        assertEquals(Set.of(20L), index.keySet(), "moved");
        Homestead.MEMBER_CACHE.putOrUpdate(member(1, 1, 30));
        assertEquals(Set.of(30L), index.keySet(), "replaced");
        Homestead.MEMBER_CACHE.putIfAbsent(1L, member(1, 1, 40));
        assertEquals(Set.of(30L), index.keySet(), "not stored");
        Homestead.MEMBER_CACHE.remove(1L);
        assertEquals(Set.of(), index.keySet(), "removed");
        Homestead.MEMBER_CACHE.putOrUpdate(a);
        Homestead.MEMBER_CACHE.clear();
        assertEquals(Set.of(), index.keySet(), "cleared");
    }

    @Test
    void theListIsACopy() {
        Homestead.MEMBER_CACHE.putOrUpdate(member(1, 1, 10));
        List<RegionMember> list = MemberManager.getMembersOfRegion(10);
        list.clear();
        assertEquals(Set.of(1L), ids(10));
    }

    @Test
    void sameResultsAsAScan() {
        Random random = new Random(7);
        for (int i = 0; i < 20_000; i++) {
            long id = random.nextInt(60);
            RegionMember now = Homestead.MEMBER_CACHE.get(id);
            switch (random.nextInt(4)) {
                case 0, 1 -> Homestead.MEMBER_CACHE.putOrUpdate(member(id, (int) id, random.nextInt(5)));
                case 2 -> Homestead.MEMBER_CACHE.remove(id);
                default -> {
                    if (now != null) now.setRegionId(random.nextInt(5));
                }
            }
            long region = random.nextInt(5);
            assertEquals(scan(region), ids(region));
        }
    }

    @Test
    void aMovingMemberIsAlwaysInExactlyOneRegion() throws Exception {
        RegionMember member = member(1, 1, 10);
        UUID player = new UUID(1, 1);
        Homestead.MEMBER_CACHE.putOrUpdate(member);
        AtomicInteger moves = new AtomicInteger();
        AtomicBoolean stop = new AtomicBoolean();
        AtomicReference<String> error = new AtomicReference<>();
        Runnable read = () -> {
            while (!stop.get()) {
                int before = moves.get();
                long from = before % 2 == 0 ? 10 : 20;
                long to = 30 - from;
                boolean here = MemberManager.isMemberOfRegion(from, player);
                boolean there = MemberManager.isMemberOfRegion(to, player);
                // Between two moves counted, "from" turns into "to" at most once.
                if (moves.get() == before && !here && !there) error.set("in neither region");
                before = moves.get();
                from = before % 2 == 0 ? 10 : 20;
                to = 30 - from;
                there = MemberManager.isMemberOfRegion(to, player);
                here = MemberManager.isMemberOfRegion(from, player);
                if (moves.get() == before && here && there) error.set("in both regions");
            }
        };
        Thread[] readers = {new Thread(read), new Thread(read)};
        for (Thread reader : readers) reader.start();
        for (int i = 0; i < 400_000; i++) {
            member.setRegionId(i % 2 == 0 ? 20 : 10);
            moves.incrementAndGet();
        }
        stop.set(true);
        for (Thread reader : readers) reader.join();
        assertNull(error.get());
    }

    @Test
    void aCachedMemberIsAlwaysListed() throws Exception {
        UUID player = new UUID(1, 1);
        AtomicInteger stored = new AtomicInteger();
        AtomicBoolean stop = new AtomicBoolean();
        AtomicReference<String> error = new AtomicReference<>();
        Thread reader = new Thread(() -> {
            while (!stop.get()) {
                // Only a member that is in the cache before and after the lookup counts.
                RegionMember before = Homestead.MEMBER_CACHE.get(1L);
                boolean listed = MemberManager.isMemberOfRegion(10, player);
                if (before != null && !listed && Homestead.MEMBER_CACHE.get(1L) == before) error.set("cached but not listed");
            }
        });
        reader.start();
        for (int i = 0; i < 400_000; i++) {
            Homestead.MEMBER_CACHE.putOrUpdate(member(1, 1, 10));
            Homestead.MEMBER_CACHE.remove(1L);
            stored.incrementAndGet();
        }
        stop.set(true);
        reader.join();
        assertNull(error.get());
        assertEquals(Set.of(), ids(10));
    }
}
