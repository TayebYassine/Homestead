package me.tayebyassine.homestead;

import me.tayebyassine.homestead.listeners.player.CommandsCooldownListener;
import me.tayebyassine.homestead.listeners.player.EntityDeathListener;
import me.tayebyassine.homestead.listeners.player.PlayerAutoClaimListener;
import me.tayebyassine.homestead.integrations.FastAsyncWorldEditAPI;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.RegionChunk;
import me.tayebyassine.homestead.models.serialize.SeRent;
import me.tayebyassine.homestead.sessions.AutoClaimSession;
import me.tayebyassine.homestead.sessions.ClaimFlySession;
import me.tayebyassine.homestead.sessions.MergeRegionRequest;
import me.tayebyassine.homestead.util.minecraft.players.OwedMoney;
import me.tayebyassine.homestead.sessions.TargetRegionSession;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.commands.standard.subcommands.*;
import me.tayebyassine.homestead.events.*;
import me.tayebyassine.homestead.integrations.vault.EconomyProvider;
import me.tayebyassine.homestead.managers.LevelManager;
import me.tayebyassine.homestead.models.*;
import me.tayebyassine.homestead.resources.*;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import me.tayebyassine.homestead.util.java.Formatter;
import me.tayebyassine.homestead.util.minecraft.economy.UpkeepUtility;
import me.tayebyassine.homestead.util.minecraft.limits.Limits;
import org.bukkit.OfflinePlayer;
import org.mockito.invocation.InvocationOnMock;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import me.tayebyassine.homestead.models.serialize.SeBlock;
import me.tayebyassine.homestead.models.serialize.SeLocation;
import me.tayebyassine.homestead.storage.StorageManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.gui.InventoryManager;
import me.tayebyassine.homestead.gui.menus.region.MiscellaneousSettingsMenu;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.sessions.PrivateChatSession;
import me.tayebyassine.homestead.sessions.SessionQuitListener;
import me.tayebyassine.homestead.util.minecraft.plugins.MapIcon;
import org.bukkit.NamespacedKey;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.PlayerMoveEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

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

    /** The task starts while another thread holds the lock: it does nothing that can be seen until the lock is free. */
    private static void waitsFor(Object lock, Runnable task, Runnable unchanged) throws Exception {
        Thread thread = new Thread(task);
        thread.setDaemon(true);
        synchronized (lock) {
            thread.start();
            thread.join(300);
            assertTrue(thread.isAlive(), "did not wait");
            unchanged.run();
        }
        thread.join(10_000);
        assertFalse(thread.isAlive());
    }

    @Test
    void changesOfChunksWaitForEachOther() throws Exception {
        assertNull(ChunkManager.claimChunk(10, chunk(1)));
        region(20);
        RegionChunk row = ChunkManager.findChunk(chunk(1));
        waitsFor(Homestead.CHUNK_CACHE, () -> row.setRegionId(20), () -> assertEquals(10, row.getRegionId()));
        assertOneRow(row);
        Chunk chunk = chunk(1);
        waitsFor(Homestead.CHUNK_CACHE, () -> ChunkManager.forceUnclaimChunk(20, chunk), () -> assertOneRow(row));
        assertTrue(ChunkManager.getAll().isEmpty());
        // A row without its region, cleaned up at the start.
        Homestead.CHUNK_CACHE.putOrUpdate(new RegionChunk(9999, 99, WORLD, 5, 0, 1, false));
        waitsFor(Homestead.CHUNK_CACHE, ChunkManager::cleanupInvalidChunks, () -> assertNotNull(Homestead.CHUNK_CACHE.get(9999L)));
        assertTrue(ChunkManager.getAll().isEmpty());
    }

    @Test
    void changesOfABankWaitForEachOther() throws Exception {
        assertTrue(java.lang.reflect.Modifier.isVolatile(Region.class.getDeclaredField("bank").getModifiers()));
        waitsFor(region, () -> region.setBank(5), () -> assertEquals(0, region.getBank()));
        assertEquals(5, region.getBank());
        waitsFor(region, () -> region.payFromBank(6), () -> { });
        waitsFor(region, region::closeBank, () -> assertDoesNotThrow(() -> assertEquals(false, field(region, Region.class, "bankClosed"))));
        assertEquals(0, region.getBank());
    }

    @Test
    void nothingIsMovedForNothing() {
        region.setBank(5);
        for (double none : new double[]{0, -3, Double.NaN, Double.NEGATIVE_INFINITY}) {
            assertFalse(region.addToBank(none, 100));
            assertEquals(0, region.takeFromBank(none));
            if (Double.isNaN(none)) assertFalse(region.payFromBank(none));
            assertEquals(5, region.getBank());
        }
        EconomyProvider economy = economy();
        Player member = player(2);
        Mockito.when(Homestead.getInstance().getOfflinePlayerSync(Mockito.any(UUID.class))).thenReturn(member);
        Homestead.MEMBER_CACHE.putOrUpdate(new RegionMember(11, member.getUniqueId(), RegionMember.LinkageType.REGION, 10, 0, 0, 1, 1));
        region = Mockito.spy(region);
        Homestead.REGION_CACHE.putOrUpdate(region);
        Mockito.when(region.getTaxes()).thenReturn(-5d);
        MemberTaxes.trigger();
        Mockito.verify(economy, Mockito.never()).withdraw(Mockito.any(), Mockito.anyDouble());
        Mockito.verify(economy, Mockito.never()).deposit(Mockito.any(), Mockito.anyDouble());
        Mockito.verify(region, Mockito.atLeastOnce()).getTaxes();
        assertNotNull(Homestead.MEMBER_CACHE.get(11L), "nobody is put out for a tax of nothing");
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

    /** What a thread said, with the statics of the claim command replaced in this thread. */
    private static List<String> claims(Player player, Region region, Chunk chunk) throws Exception {
        List<String> sent = new ArrayList<>();
        java.lang.reflect.Method claim = me.tayebyassine.homestead.commands.standard.ClaimCommand.class
                .getDeclaredMethod("validateAndClaim", Player.class, Region.class, List.class);
        claim.setAccessible(true);
        try (MockedStatic<Limits> limits = Mockito.mockStatic(Limits.class, call -> call.getMethod().getReturnType() == int.class ? 100 : null);
             MockedStatic<Formatter> ignored = Mockito.mockStatic(Formatter.class);
             MockedStatic<me.tayebyassine.homestead.managers.LogManager> ignored4 = Mockito.mockStatic(me.tayebyassine.homestead.managers.LogManager.class);
             MockedStatic<me.tayebyassine.homestead.borders.ChunkBorder> ignored2 = Mockito.mockStatic(me.tayebyassine.homestead.borders.ChunkBorder.class);
             MockedStatic<Messages> ignored3 = Mockito.mockStatic(Messages.class, call -> {
                 if (call.getMethod().getName().equals("send")) sent.add(call.getArgument(1).toString());
                 return null;
             })) {
            claim.invoke(new me.tayebyassine.homestead.commands.standard.ClaimCommand(), player, region, List.of(chunk));
        }
        return sent;
    }

    @Test
    void whoIsSecondAtAClaimPaysNothing() throws Exception {
        Mockito.when(Resources.<RegionsFile>get(ResourceType.Regions).getChunkPrice()).thenReturn(5.0);
        EconomyProvider economy = economy();
        Player[] players = {player(1), player(2)};
        Region[] regions = {new Region(10, "a", players[0].getUniqueId(), 1), new Region(11, "b", players[1].getUniqueId(), 1)};
        for (int i = 0; i < 2; i++) {
            Player player = players[i];
            UUID id = player.getUniqueId();
            Homestead.REGION_CACHE.putOrUpdate(regions[i]);
            regions[i].setLocation(new SeLocation(WORLD, 1, 64, 1, 0, 0));
            Mockito.when(Homestead.getInstance().getOfflinePlayerSync(id)).thenReturn(player);
        }
        Map<UUID, Double> money = new ConcurrentHashMap<>();
        Mockito.doAnswer(call -> money.getOrDefault(id(call), 0d)).when(economy).getBalance(Mockito.any());
        Mockito.doAnswer(call -> {
            money.merge(id(call), -call.getArgument(1, Double.class), Double::sum);
            return true;
        }).when(economy).withdraw(Mockito.any(), Mockito.anyDouble());
        Chunk chunk = chunk(1);
        // Both have seen that nobody has the chunk.
        CyclicBarrier seen = new CyclicBarrier(2);
        org.bukkit.plugin.PluginManager plugins = org.bukkit.Bukkit.getServer().getPluginManager();
        Mockito.doAnswer(call -> {
            seen.await();
            return null;
        }).when(plugins).callEvent(Mockito.any(me.tayebyassine.homestead.api.events.chunk.ChunkClaimEvent.class));
        List<List<String>> said = java.util.Collections.synchronizedList(new ArrayList<>(Arrays.asList(null, null)));
        for (Player player : players) money.put(player.getUniqueId(), 100d);
        together(2, 40, (thread, round) -> said.set(thread, claims(players[thread], regions[thread], chunk)), () -> {
            int winner = (int) ChunkManager.getAll().getFirst().getRegionId() - 10;
            assertOneRow(ChunkManager.getAll().getFirst());
            assertEquals(List.of("commands.claim.11"), said.get(winner));
            assertEquals(List.of("commands.claim.16"), said.get(1 - winner));
            assertEquals(95, money.get(players[winner].getUniqueId()));
            assertEquals(100, money.get(players[1 - winner].getUniqueId()));
            money.put(players[winner].getUniqueId(), 100d);
            assertTrue(ChunkManager.undoClaim(10 + winner, chunk));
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

    private final Map<UUID, Double> balances = new ConcurrentHashMap<>();
    /** Runs once, right after the next change of a balance. */
    private Runnable afterPayment;

    private EconomyProvider economy() {
        EconomyProvider economy = Mockito.mock(EconomyProvider.class);
        Mockito.when(Homestead.VAULT.getEconomy()).thenReturn(economy);
        Mockito.when(economy.getBalance(Mockito.any())).thenAnswer(call -> balances.getOrDefault(id(call), 0d));
        Mockito.when(economy.deposit(Mockito.any(), Mockito.anyDouble())).thenAnswer(call -> pay(id(call), call.getArgument(1, Double.class)));
        Mockito.when(economy.withdraw(Mockito.any(), Mockito.anyDouble())).thenAnswer(call -> pay(id(call), -call.getArgument(1, Double.class)));
        Mockito.when(Homestead.getInstance().getOfflinePlayerSync(Mockito.any(UUID.class))).thenReturn(owner);
        return economy;
    }

    private static UUID id(InvocationOnMock call) {
        return call.getArgument(0, OfflinePlayer.class).getUniqueId();
    }

    private boolean pay(UUID id, double amount) {
        balances.merge(id, amount, Double::sum);
        Runnable then = afterPayment;
        afterPayment = null;
        if (then != null) then.run();
        return true;
    }

    private double balance() {
        return balances.getOrDefault(owner.getUniqueId(), 0d);
    }

    /** Run a command of the owner whose target is the region, and return the messages he got. */
    private List<String> command(SubCommandBuilder command, Player player, String... args) {
        List<String> sent = new ArrayList<>();
        try (MockedStatic<TargetRegionSession> target = Mockito.mockStatic(TargetRegionSession.class);
             MockedStatic<Limits> limits = Mockito.mockStatic(Limits.class);
             MockedStatic<Formatter> ignored = Mockito.mockStatic(Formatter.class);
             MockedStatic<Messages> ignored2 = Mockito.mockStatic(Messages.class, call -> {
                 if (call.getMethod().getName().equals("send")) sent.add(call.getArgument(1).toString());
                 return null;
             })) {
            target.when(() -> TargetRegionSession.getRegion(player)).thenReturn(region);
            limits.when(() -> Limits.getRegionLimit(region, Limits.LimitType.MAX_BANK_DEPOSIT)).thenReturn(1000);
            command.onExecution(player, args);
        }
        return sent;
    }

    @Test
    void theMoneyLeavesTheBankBeforeThePlayerGetsIt() {
        economy();
        for (String amount : new String[]{"all", "100"}) {
            balances.clear();
            region.setBank(100);
            double[] seen = {-1};
            afterPayment = () -> seen[0] = region.getBank();
            assertEquals(List.of("commands.withdraw.8"), command(new WithdrawBankSubCmd(), owner, amount));
            assertEquals(0, seen[0]);
            assertEquals(100, balance());
            assertEquals(List.of(amount.equals("all") ? "commands.withdraw.6" : "commands.withdraw.7"), command(new WithdrawBankSubCmd(), owner, amount));
            assertEquals(100, balance());
        }
        region.setBank(100);
        assertEquals(List.of("commands.withdraw.7"), command(new WithdrawBankSubCmd(), owner, "101"));
        assertEquals(100, region.getBank());
        for (String bad : new String[]{"0", "-5", "NaN", "Infinity", "x"}) {
            command(new WithdrawBankSubCmd(), owner, bad);
            assertEquals(100, region.getBank());
        }
    }

    @Test
    void moneyOfTheBankIsTakenOnce() throws Exception {
        double[] taken = new double[THREADS];
        together(THREADS, ROUNDS, (thread, round) -> {
            for (int i = 0; i < 50; i++) {
                switch (round % 3) {
                    case 0 -> taken[thread] += region.payFromBank(3) ? 3 : 0;
                    case 1 -> taken[thread] += region.takeFromBank(3);
                    default -> taken[thread] -= region.addToBank(1, 100) ? 1 : 0;
                }
            }
            if (thread == 0 && round % 3 == 1) taken[0] += region.takeFromBank(Double.POSITIVE_INFINITY);
        }, () -> {
            assertEquals(0, region.getBank() + Arrays.stream(taken).sum(), 0.001);
            assertTrue(region.getBank() >= 0 && region.getBank() < 100, "bank " + region.getBank());
            region.depositBank(31);
            taken[0] -= 31;
            if (region.getBank() >= 100) taken[0] += region.takeFromBank(Double.POSITIVE_INFINITY);
        });
    }

    @Test
    void depositsAndWithdrawalsOfOtherThreadsAreNotLost() throws Exception {
        region.setBank(1000);
        together(THREADS, ROUNDS, (thread, round) -> {
            for (int i = 0; i < 50; i++) {
                if (thread % 2 == 0) region.depositBank(1);
                else region.withdrawBank(1);
            }
        }, () -> assertEquals(1000, region.getBank()));
    }

    @Test
    void aBankThatWasFilledMeanwhileGivesTheMoneyBack() {
        economy();
        balances.put(owner.getUniqueId(), 500d);
        afterPayment = () -> region.depositBank(600);
        assertEquals(List.of("commands.deposit.8"), command(new DepositBankSubCmd(), owner, "400"));
        assertEquals(500, balance());
        assertEquals(600, region.getBank());
        assertEquals(List.of("commands.deposit.9"), command(new DepositBankSubCmd(), owner, "399"));
        assertEquals(101, balance());
        assertEquals(999, region.getBank());
    }

    @Test
    void aDepositIntoARegionThatIsDeletedComesBack() {
        economy();
        balances.put(owner.getUniqueId(), 500d);
        afterPayment = () -> RegionManager.deleteRegion(10);
        assertEquals(List.of("commands.deposit.8"), command(new DepositBankSubCmd(), owner, "all"));
        assertEquals(500, balance());
        assertEquals(0, region.getBank());
    }

    @Test
    void theBankOfADeletedRegionIsPaidOnce() {
        economy();
        region.setBank(100);
        double[] seen = {-1};
        afterPayment = () -> {
            seen[0] = region.getBank();
            // Two more at the same moment.
            RegionManager.payBankToOwner(region, region.getOwnerId());
            region.depositBank(7);
        };
        command(new DeleteRegionSubCmd(), owner, "confirm");
        assertEquals(0, seen[0]);
        assertEquals(100, balance());
        assertNull(RegionManager.findRegion(10));
        assertEquals(0, region.getBank());
        command(new DeleteRegionSubCmd(), owner, "confirm");
        assertEquals(List.of(), command(new WithdrawBankSubCmd(), owner, "all"));
        assertEquals(100, balance());
    }

    @Test
    void theBankOfAMergedRegionIsMovedOnce() throws Exception {
        economy();
        Region to = region(20);
        region.setBank(100);
        RegionManager.mergeRegions(region, to);
        assertEquals(100, to.getBank());
        assertEquals(0, region.getBank());
        assertEquals(0, region.takeFromBank(100));

        // The other one is being deleted.
        region = region(10);
        region.setBank(30);
        to.closeBank();
        assertEquals("commands.mergeaccept.3", RegionManager.tryToMerge(region, to, region.getOwnerId()));
        assertEquals(30, region.getBank());
        assertSame(region, RegionManager.findRegion(10));
        // Or is deleted after that was asked.
        Region late = Mockito.spy(region(20));
        Mockito.doReturn(false).when(late).addToBank(Mockito.anyDouble(), Mockito.anyDouble());
        Homestead.REGION_CACHE.putOrUpdate(late);
        RegionManager.mergeRegions(region, late);
        assertEquals(30, balance());

        AtomicReference<Region> from = new AtomicReference<>(region(10));
        AtomicReference<Region> into = new AtomicReference<>(region(20));
        from.get().setBank(100);
        balances.clear();
        together(2, 1000, (thread, round) -> {
            if (thread == 0) RegionManager.mergeRegions(from.get(), into.get());
            else if (round % 2 == 0) pay(owner.getUniqueId(), from.get().takeFromBank(40));
            else from.get().depositBank(5);
        }, () -> {
            double sum = balance() + into.get().getBank();
            // A late deposit is refused as a whole.
            assertTrue(sum == 100 || sum == 105, "sum " + sum);
            balances.clear();
            from.set(region(10));
            into.set(region(20));
            from.get().setBank(100);
        });
    }

    @Test
    void upkeepIsPaidExactlyOrNotAtAll() {
        RegionsFile regions = Resources.get(ResourceType.Regions);
        Mockito.when(regions.isUpkeepEnabled()).thenReturn(true);
        economy();
        region = Mockito.spy(region);
        Homestead.REGION_CACHE.putOrUpdate(region);
        region.setBank(100);
        try (MockedStatic<UpkeepUtility> upkeep = Mockito.mockStatic(UpkeepUtility.class)) {
            upkeep.when(() -> UpkeepUtility.getAmountToPay(region)).thenReturn(60d);
            upkeep.when(UpkeepUtility::getNewUpkeepAt).thenReturn(5L);
            // The owner withdraws between the check and the payment.
            Mockito.when(region.getBank()).thenAnswer(call -> {
                double seen = (double) call.callRealMethod();
                region.takeFromBank(90);
                return seen;
            });
            RegionUpkeep.trigger();
        }
        Mockito.doCallRealMethod().when(region).getBank();
        assertEquals(40, region.getBank());
    }

    @Test
    void taxesForADeletedRegionComeBack() {
        economy();
        region.setTaxes(10);
        Player member = player(2);
        Mockito.when(Homestead.getInstance().getOfflinePlayerSync(Mockito.any(UUID.class))).thenReturn(member);
        balances.put(member.getUniqueId(), 50d);
        RegionMember row = new RegionMember(11, member.getUniqueId(), RegionMember.LinkageType.REGION, 10, 0, 0, 1, 1);
        Homestead.MEMBER_CACHE.putOrUpdate(row);
        afterPayment = region::closeBank;
        MemberTaxes.trigger();
        assertEquals(50, balances.get(member.getUniqueId()));
        assertEquals(1, row.getTaxesAt());

        region = region(10);
        region.setTaxes(10);
        MemberTaxes.trigger();
        assertEquals(40, balances.get(member.getUniqueId()));
        assertEquals(10, region.getBank());
    }

    @Test
    void aSurrenderPaysNoMoreThanTheBankHas() {
        Mockito.when(Resources.<RegionsFile>get(ResourceType.Regions).isWarsEnabled()).thenReturn(true);
        Region winner = region(20);
        for (int bank : new int[]{30, 300}) {
            region.setBank(bank);
            winner.setBank(0);
            War war = new War(50, "w", "w", "", List.of(10L, 20L), 100, 1, null, 0, 0, 0, 0);
            Homestead.WAR_CACHE.putOrUpdate(war);
            assertEquals("commands.war.16", command(new WarSubCmd(), owner, "surrender").getLast());
            assertEquals(Math.min(bank, 100), winner.getBank());
            assertEquals(Math.max(0, bank - 100), region.getBank());
            Homestead.WAR_CACHE.clear();
        }

        // The winner is being deleted.
        region.setBank(300);
        winner.closeBank();
        Homestead.WAR_CACHE.putOrUpdate(new War(50, "w", "w", "", List.of(10L, 20L), 100, 1, null, 0, 0, 0, 0));
        assertEquals("commands.war.16", command(new WarSubCmd(), owner, "surrender").getLast());
        assertEquals(300, region.getBank());
        Homestead.WAR_CACHE.clear();
    }

    @Test
    void aRegionHasOneLevel() throws Exception {
        together(THREADS, ROUNDS, (thread, round) -> assertNotNull(LevelManager.getOrCreateLevel(10)), () -> {
            assertEquals(1, LevelManager.getLevelCount());
            Homestead.LEVEL_CACHE.clear();
        });
        together(THREADS, ROUNDS, (thread, round) -> LevelManager.createLevel(10), () -> {
            assertEquals(1, LevelManager.getLevelCount());
            Homestead.LEVEL_CACHE.clear();
        });
    }

    @Test
    void changesOfALevelDoNotBringItBack() {
        List<java.util.function.Consumer<Long>> changes = List.of(id -> LevelManager.addXp(id, 1), id -> LevelManager.addXpPercentage(id, 100),
                id -> LevelManager.multiplyXp(id, 2), id -> LevelManager.removeXp(id, 1), id -> LevelManager.setXp(id, 1),
                id -> LevelManager.setLevel(id, 1), id -> LevelManager.grantLevels(id, 1), id -> LevelManager.resetLevel(id), id -> LevelManager.delevel(id, 1), id -> LevelManager.resetAllLevels());
        for (java.util.function.Consumer<Long> change : changes) {
            Homestead.LEVEL_CACHE.clear();
            Level level = Mockito.spy(LevelManager.createLevel(10));
            Homestead.LEVEL_CACHE.putOrUpdate(level);
            // Deleted by another thread while it is changed.
            org.mockito.stubbing.Answer<Object> gone = call -> {
                LevelManager.deleteLevelByRegion(10);
                return call.callRealMethod();
            };
            Mockito.doAnswer(gone).when(level).addXp(Mockito.anyLong());
            Mockito.doAnswer(gone).when(level).removeXp(Mockito.anyLong());
            Mockito.doAnswer(gone).when(level).setXp(Mockito.anyLong());
            Mockito.doAnswer(gone).when(level).setLevel(Mockito.anyInt());
            Mockito.doAnswer(gone).when(level).reset();
            Mockito.doReturn(100L).when(level).getXpForNextLevel();
            change.accept(10L);
            assertEquals(0, LevelManager.getLevelCount());
        }
    }

    private static final UUID AWAY = new UUID(8, 8);

    private static RegionChunk row(long id, UUID world, int x) {
        RegionChunk row = new RegionChunk(id, 10, world, x, 0, 1, true);
        Homestead.CHUNK_CACHE.putOrUpdate(row);
        Homestead.REGION_INDEXED_CHUNK_CACHE.add(row);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(row);
        return row;
    }

    @Test
    void aDeletedRegionLeavesNoRowInAWorldThatIsNotLoaded() {
        row(30, AWAY, 1);
        row(31, WORLD, 2);
        // An older row at the same place, which no index knows.
        row(33, AWAY, 1);
        RegionManager.deleteRegion(10);
        assertNull(RegionManager.findRegion(10));
        assertTrue(ChunkManager.getAll().isEmpty());
        assertNull(ChunkManager.findChunk(AWAY, 1, 0));
        // No chunk is loaded for it.
        Mockito.verify(world, Mockito.never()).getChunkAt(Mockito.anyInt(), Mockito.anyInt());
        Mockito.verify(world).removePluginChunkTicket(2, 0, Homestead.getInstance());
    }

    @Test
    void aRandomChunkOfAWorldThatIsNotLoadedIsRemoved() {
        row(30, AWAY, 1);
        ChunkManager.removeRandomChunk(10);
        assertTrue(ChunkManager.getAll().isEmpty());
        ChunkManager.removeRandomChunk(10);
        ChunkManager.removeRandomChunk(99);
        row(30, AWAY, 1);
        Homestead.REGION_CACHE.clear();
        ChunkManager.removeRandomChunk(10);
    }

    @Test
    void anUnclaimedChunkTakesItsHomeAndItsSubAreasWithIt() {
        Mockito.when(world.getChunkAt(Mockito.anyInt(), Mockito.anyInt())).thenAnswer(call -> chunk(call.getArgument(0)));
        for (int x : new int[]{-1, 0, 1}) {
            row(30, WORLD, 0);
            region.setLocation(new SeLocation(WORLD, x * 16 + 15.5, 64, 0.5, 0, 0));
            Homestead.SUBAREA_CACHE.clear();
            Homestead.SUBAREA_CACHE.putOrUpdate(new SubArea(40, 10, "in", WORLD, new SeBlock(WORLD, x * 16 + 15, 0, 3), new SeBlock(WORLD, x * 16, 9, 3), 0, new SeRent(), 1));
            Homestead.SUBAREA_CACHE.putOrUpdate(new SubArea(41, 10, "away", AWAY, new SeBlock(AWAY, 0, 0, 0), new SeBlock(AWAY, 5, 9, 5), 0, new SeRent(), 1));
            Homestead.SUBAREA_CACHE.putOrUpdate(new SubArea(42, 10, "z", WORLD, new SeBlock(WORLD, 0, 0, -1), new SeBlock(WORLD, 5, 9, -5), 0, new SeRent(), 1));
            Homestead.SUBAREA_CACHE.putOrUpdate(new SubArea(44, 10, "z2", WORLD, new SeBlock(WORLD, 0, 0, 16), new SeBlock(WORLD, 5, 9, 20), 0, new SeRent(), 1));
            Homestead.SUBAREA_CACHE.putOrUpdate(new SubArea(43, 10, "over", WORLD, new SeBlock(WORLD, -40, 0, -40), new SeBlock(WORLD, 40, 9, 40), 0, new SeRent(), 1));
            assertNull(ChunkManager.forceUnclaimChunk(10, chunk(0)));
            assertEquals(x == 0, region.getLocation() == null, "home " + x);
            assertEquals(x != 0, Homestead.SUBAREA_CACHE.containsKey(40L), "area " + x);
            assertEquals(Set.of(41L, 42L, 44L), new HashSet<>(Homestead.SUBAREA_CACHE.keySet()).stream().filter(id -> id != 40).collect(java.util.stream.Collectors.toSet()));
        }
    }

    @Test
    void theHomeInAnotherChunkStays() {
        for (SeLocation home : List.of(new SeLocation(AWAY, 1, 64, 1, 0, 0), new SeLocation(WORLD, 1, 64, 16.5, 0, 0), new SeLocation(WORLD, 1, 64, -0.5, 0, 0))) {
            row(30, WORLD, 0);
            region.setLocation(home);
            assertNull(ChunkManager.forceUnclaimChunk(10, chunk(0)));
            assertSame(home, region.getStoredLocation());
        }
    }

    @Test
    void aChunkOfAnotherRegionIsNotUnclaimed() {
        region(20);
        RegionChunk row = row(30, WORLD, 1);
        region.setLocation(new SeLocation(WORLD, 16, 64, 0, 0, 0));
        assertEquals(ChunkManager.Error.CHUNK_NOT_FOUND, ChunkManager.forceUnclaimChunk(20, chunk(1)));
        assertEquals(ChunkManager.Error.CHUNK_NOT_FOUND, ChunkManager.unclaimChunk(20, chunk(1)));
        assertEquals(ChunkManager.Error.CHUNK_NOT_FOUND, ChunkManager.forceUnclaimChunk(10, chunk(2)));
        assertOneRow(row);
        assertNotNull(region.getLocation());
        Mockito.verify(world, Mockito.never()).removePluginChunkTicket(Mockito.anyInt(), Mockito.anyInt(), Mockito.any());
    }

    @Test
    void nothingIsAddedToARegionThatIsDeleted() {
        Region to = region(20);
        RegionChunk row = row(30, WORLD, 1);
        to.closeBank();
        row.setRegionId(20);
        assertOneRow(row);
        assertEquals(10, row.getRegionId());
        assertFalse(ChunkManager.transferChunk(chunk(1), 10, 20));
        assertEquals(0, ChunkManager.mergeRegions(10, 20));
        assertEquals(ChunkManager.Error.REGION_NOT_FOUND, ChunkManager.claimChunk(20, chunk(2)));
        assertOneRow(row);
        to.reopenBank(0);
        assertNull(ChunkManager.claimChunk(20, chunk(2)));
        assertTrue(ChunkManager.transferChunk(chunk(1), 10, 20));
        assertEquals(2, ChunkManager.mergeRegions(20, 10));
    }

    @Test
    void aMergeIsOneStep() throws Exception {
        Region to = region(20);
        row(30, WORLD, 1);
        row(31, WORLD, 2);
        waitsFor(Homestead.CHUNK_CACHE, () -> RegionManager.mergeRegions(region, to), () -> {
            assertEquals(2, ChunkManager.getChunksOfRegion(10).size());
            assertFalse(region.isBankClosed());
        });
        assertEquals(2, ChunkManager.getChunksOfRegion(20).size());
        assertNull(RegionManager.findRegion(10));

        Region again = region(10);
        RegionChunk row = row(32, WORLD, 3);
        MemberManager.addMemberToRegion(player(2), again);
        // Between the rows nobody claims, unclaims or deletes.
        RegionChunk spy = Mockito.spy(row);
        Homestead.CHUNK_CACHE.putOrUpdate(spy);
        Homestead.REGION_INDEXED_CHUNK_CACHE.removeFromRegion(row, 10);
        Homestead.REGION_INDEXED_CHUNK_CACHE.add(spy);
        Mockito.doAnswer(call -> {
            assertTrue(Thread.holdsLock(Homestead.CHUNK_CACHE));
            assertTrue(again.isBankClosed());
            return call.callRealMethod();
        }).when(spy).setRegionId(Mockito.anyLong());
        assertNull(RegionManager.tryToMerge(again, to, owner.getUniqueId()));
        Mockito.verify(spy).setRegionId(20);
        assertEquals(1, MemberManager.getMembersOfRegion(20).size());
    }

    @Test
    void aMergeThatIsRefusedChangesNothing() throws Exception {
        storages();
        Region to = region(20);
        RegionChunk row = row(30, WORLD, 1);
        region.setBank(9);
        UUID id = owner.getUniqueId();
        List<java.util.concurrent.Callable<String>> refused = List.of(
                () -> RegionManager.tryToMerge(region, to, new UUID(9, 9)),
                () -> RegionManager.tryToMerge(region, region, id),
                () -> RegionManager.tryToMerge(region, new Region(99, "x", id, 1), id),
                () -> RegionManager.tryToMerge(new Region(99, "x", id, 1), to, id),
                () -> {
                    to.closeBank();
                    String answer = RegionManager.tryToMerge(region, to, id);
                    to.reopenBank(0);
                    return answer;
                },
                () -> {
                    region.closeBank();
                    String answer = RegionManager.tryToMerge(region, to, id);
                    region.reopenBank(9);
                    return answer;
                });
        for (java.util.concurrent.Callable<String> each : refused) {
            StorageManager.createStorage(10, 9);
            assertEquals("commands.mergeaccept.3", each.call());
            assertSame(region, RegionManager.findRegion(10));
            assertOneRow(row);
            assertEquals(10, row.getRegionId());
            assertEquals(9, region.getBank());
            assertFalse(region.isBankClosed());
            assertTrue(StorageManager.hasStorage(10));
        }
        // Something is in the storage.
        me.tayebyassine.homestead.storage.SharedStorage storage = StorageManager.getStorage(10);
        org.bukkit.inventory.ItemStack item = Mockito.mock(org.bukkit.inventory.ItemStack.class);
        Mockito.when(item.getType()).thenReturn(org.bukkit.Material.STONE);
        Mockito.when(item.clone()).thenReturn(item);
        storage.setItem(1, item);
        assertEquals("commands.mergeaccept.5", RegionManager.tryToMerge(region, to, id));
        assertEquals(9, region.getBank());
        assertFalse(region.isBankClosed());
        assertOneRow(row);
        assertSame(storage, StorageManager.getStorage(10));
        storage.setItem(1, null);
        assertNull(RegionManager.tryToMerge(region, to, id));
        assertFalse(StorageManager.hasStorage(10));
        assertEquals(20, row.getRegionId());
        assertEquals(9, to.getBank());
    }

    @Test
    void theAnswerOfAMergeIsTold() {
        MergeRegionRequest.newMergeRequest(region(20), region);
        try (MockedStatic<RegionManager> regions = Mockito.mockStatic(RegionManager.class, Mockito.CALLS_REAL_METHODS)) {
            regions.when(() -> RegionManager.tryToMerge(Mockito.any(), Mockito.any(), Mockito.any())).thenReturn("commands.mergeaccept.5");
            assertEquals(List.of("commands.mergeaccept.5"), command(new MergeAcceptRegionSubCmd(), owner));
        }
    }

    @Test
    void aMergeAndADeletionLeaveNoChunkWithoutARegion() throws Exception {
        for (boolean source : new boolean[]{true, false}) {
            AtomicReference<Region> from = new AtomicReference<>();
            AtomicReference<Region> to = new AtomicReference<>();
            Runnable fill = () -> {
                from.set(region(10));
                to.set(region(20));
                for (int i = 0; i < 10; i++) row(30 + i, WORLD, i);
            };
            fill.run();
            together(3, 700, (thread, round) -> {
                if (thread == 0) RegionManager.mergeRegions(from.get(), to.get());
                else if (thread == 1) RegionManager.deleteRegion(source ? 10 : 20);
                else ChunkManager.claimChunk(source ? 10 : 20, chunk(50));
            }, () -> {
                for (RegionChunk row : ChunkManager.getAll()) assertNotNull(RegionManager.findRegion(row.getRegionId()), "row of no region");
                ChunkManager.getAll().forEach(row -> ChunkManager.forceUnclaimChunk(row.getRegionId(), chunk(row.getX())));
                Homestead.REGION_CACHE.clear();
                assertTrue(ChunkManager.getAll().isEmpty());
                fill.run();
            });
            ChunkManager.getAll().forEach(row -> ChunkManager.undoClaim(row.getRegionId(), chunk(row.getX())));
        }
    }

    /** The way of the upkeep and of a deletion. */
    private static void forceUnclaim(Region region, RegionChunk row) {
        try {
            java.lang.reflect.Method method = ChunkManager.class.getDeclaredMethod("forceUnclaimChunk", Region.class, RegionChunk.class);
            method.setAccessible(true);
            method.invoke(null, region, row);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void onlyTheOneWhoRemovedTheRowReleasesTheChunk() throws Exception {
        ConfigFile config = Resources.get(ResourceType.Config);
        Mockito.when(config.regenerateChunksWithFAWE()).thenReturn(true);
        List<Runnable> later = new ArrayList<>();
        Mockito.doAnswer(call -> {
            later.add(call.getArgument(0));
            return null;
        }).when(Homestead.getInstance()).runAsyncTask(Mockito.any());
        region.setLocation(new SeLocation(WORLD, 16.5, 64, 0.5, 0, 0));
        try (MockedStatic<FastAsyncWorldEditAPI> fawe = Mockito.mockStatic(FastAsyncWorldEditAPI.class)) {
            // Somebody removed the row before, and somebody else claimed the chunk.
            RegionChunk row = row(30, WORLD, 1);
            assertTrue(ChunkManager.undoClaim(10, chunk(1)));
            region(20);
            assertNull(ChunkManager.claimChunk(20, chunk(1)));
            forceUnclaim(region, row);
            assertEquals(ChunkManager.Error.CHUNK_NOT_FOUND, ChunkManager.forceUnclaimChunk(region, chunk(1)));
            assertEquals(ChunkManager.Error.CHUNK_NOT_FOUND, ChunkManager.unclaimChunk(region, chunk(1)));

            // Moved into another region at the same moment.
            RegionChunk moved = row(31, WORLD, 2);
            waitsFor(Homestead.CHUNK_CACHE, () -> forceUnclaim(region, moved), () -> moved.setRegionId(20));
            assertSame(moved, ChunkManager.findChunk(WORLD, 2, 0));
            assertEquals(20, moved.getRegionId());

            Mockito.verify(world, Mockito.never()).removePluginChunkTicket(Mockito.anyInt(), Mockito.anyInt(), Mockito.any());
            assertNotNull(region.getLocation());
            assertTrue(later.isEmpty());

            // Really unclaimed. Claimed again before the regeneration: not regenerated.
            forceUnclaim(RegionManager.findRegion(20), moved);
            Mockito.verify(world).removePluginChunkTicket(2, 0, Homestead.getInstance());
            assertNull(ChunkManager.claimChunk(20, chunk(2)));
            later.forEach(Runnable::run);
            fawe.verifyNoInteractions();
            assertTrue(ChunkManager.undoClaim(20, chunk(2)));
            later.forEach(Runnable::run);
            fawe.verify(() -> FastAsyncWorldEditAPI.regenerateChunk(world, 2, 0));
            RegionManager.deleteRegion(20);
            later.clear();
            row(33, WORLD, 5);
            RegionManager.deleteRegion(10);
            later.forEach(Runnable::run);
            fawe.verify(() -> FastAsyncWorldEditAPI.regenerateChunk(world, 5, 0));
        }
        Mockito.verify(world, Mockito.never()).getChunkAt(Mockito.anyInt(), Mockito.anyInt());
    }

    @Test
    void ticketsAreReleasedOnTheServerThread() {
        Mockito.when(org.bukkit.Bukkit.getServer().isPrimaryThread()).thenReturn(false);
        List<Runnable> later = new ArrayList<>();
        List<org.bukkit.Location> where = new ArrayList<>();
        Mockito.doAnswer(call -> {
            where.add(call.getArgument(0));
            later.add(call.getArgument(1));
            return null;
        }).when(Homestead.getInstance()).runLocationTask(Mockito.any(), Mockito.any());
        row(30, WORLD, 3);
        row(31, WORLD, 4);
        ChunkManager.removeRandomChunk(10);
        ChunkManager.removeRandomChunk(10);
        assertTrue(ChunkManager.getAll().isEmpty());
        Mockito.verify(world, Mockito.never()).removePluginChunkTicket(Mockito.anyInt(), Mockito.anyInt(), Mockito.any());
        assertEquals(Set.of(3, 4), where.stream().map(place -> place.getBlockX() >> 4).collect(java.util.stream.Collectors.toSet()));
        // Claimed again, and kept loaded.
        assertNull(ChunkManager.claimChunk(10, chunk(3)));
        later.forEach(Runnable::run);
        Mockito.verify(world).removePluginChunkTicket(4, 0, Homestead.getInstance());
        Mockito.verify(world, Mockito.never()).removePluginChunkTicket(Mockito.eq(3), Mockito.anyInt(), Mockito.any());
        Mockito.verify(world, Mockito.never()).getChunkAt(Mockito.anyInt(), Mockito.anyInt());
    }

    @Test
    void theDepositsOfADeletedRegionComeBack() {
        economy();
        Player renter = player(2);
        UUID id = renter.getUniqueId();
        UUID unknown = new UUID(5, 5);
        Mockito.when(Homestead.getInstance().getOfflinePlayerSync(id)).thenReturn(renter);
        Mockito.when(Homestead.getInstance().getOfflinePlayerSync(unknown)).thenReturn(null);
        region.setRent(new SeRent(id, 1000, 1, 2, 30, 5));
        Homestead.SUBAREA_CACHE.putOrUpdate(new SubArea(40, 10, "a", WORLD, new SeBlock(WORLD, 0, 0, 0), new SeBlock(WORLD, 5, 9, 5), 0, new SeRent(id, 1000, 1, 2, 4, 5), 1));
        Homestead.SUBAREA_CACHE.putOrUpdate(new SubArea(41, 10, "b", WORLD, new SeBlock(WORLD, 0, 0, 0), new SeBlock(WORLD, 5, 9, 5), 0, new SeRent(unknown, 1000, 1, 2, 7, 5), 1));
        RegionManager.deleteRegion(10);
        RegionManager.deleteRegion(10);
        assertEquals(34, balances.get(id));
        assertEquals(7, OwedMoney.get(unknown));
        assertTrue(Homestead.SUBAREA_CACHE.isEmpty());
    }

    @Test
    void aStorageIsMadeOnceWhenTwoAskAtTheSameTime() throws Exception {
        storages();
        me.tayebyassine.homestead.storage.SharedStorage[] second = new me.tayebyassine.homestead.storage.SharedStorage[1];
        Thread[] other = new Thread[1];
        me.tayebyassine.homestead.storage.SharedStorage first;
        // The other one asks while the first is being made; it must wait for it.
        try (org.mockito.MockedConstruction<me.tayebyassine.homestead.storage.SharedStorage> made = Mockito.mockConstruction(
                me.tayebyassine.homestead.storage.SharedStorage.class, (storage, context) -> {
                    other[0] = new Thread(() -> second[0] = StorageManager.createStorage(10, 9));
                    other[0].start();
                    other[0].join(500);
                })) {
            first = StorageManager.createStorage(10, 9);
        }
        other[0].join(5000);
        assertSame(first, second[0]);
    }

    @Test
    void aStorageOpenedDuringTheDeletionIsDeletedToo() throws Exception {
        storages();
        StorageManager.createStorage(10, 9);
        Mockito.doReturn(List.of(owner)).when(org.bukkit.Bukkit.getServer()).getOnlinePlayers();
        try (MockedStatic<TargetRegionSession> target = Mockito.mockStatic(TargetRegionSession.class)) {
            target.when(() -> TargetRegionSession.hasSession(owner)).thenAnswer(call -> {
                assertFalse(StorageManager.hasStorage(10));
                StorageManager.createStorage(10, 9);
                return false;
            });
            RegionManager.deleteRegion(10);
        }
        assertFalse(StorageManager.hasStorage(10));
    }

    @Test
    void theDeletionEndsWhenATargetIsLostMeanwhile() {
        Mockito.doReturn(List.of(owner)).when(org.bukkit.Bukkit.getServer()).getOnlinePlayers();
        try (MockedStatic<TargetRegionSession> target = Mockito.mockStatic(TargetRegionSession.class)) {
            target.when(() -> TargetRegionSession.hasSession(owner)).thenReturn(true);
            RegionManager.deleteRegion(10);
            assertNull(RegionManager.findRegion(10));
            region(10);
            target.when(() -> TargetRegionSession.getRegion(owner)).thenReturn(Homestead.REGION_CACHE.get(10L));
            RegionManager.deleteRegion(10);
            target.verify(() -> TargetRegionSession.randomizeRegion(owner));
        }
    }

    @TempDir(cleanup = org.junit.jupiter.api.io.CleanupMode.NEVER)
    Path folder;

    private Path storages() throws Exception {
        Mockito.when(Homestead.getInstance().getDataFolder()).thenReturn(folder.toFile());
        Mockito.doAnswer(call -> {
            call.getArgument(0, Runnable.class).run();
            return null;
        }).when(Homestead.getInstance()).runAsyncTask(Mockito.any());
        java.lang.reflect.Field all = StorageManager.class.getDeclaredField("STORAGES");
        all.setAccessible(true);
        ((Map<?, ?>) all.get(null)).clear();
        StorageManager.init();
        return folder.resolve("storages.yml");
    }

    @AfterEach
    void closeStorages() throws Exception {
        java.lang.reflect.Field config = StorageManager.class.getDeclaredField("storageConfig");
        config.setAccessible(true);
        config.set(null, null);
    }

    private static Set<String> stored(Path file) {
        org.bukkit.configuration.ConfigurationSection section = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file.toFile()).getConfigurationSection("storages");
        return section == null ? Set.of() : section.getKeys(false);
    }

    @Test
    void storagesAreSavedByOneThreadAtATime() throws Exception {
        Path file = storages();
        List<String> errors = Collections.synchronizedList(new ArrayList<>());
        org.bukkit.Bukkit.getServer();
        together(THREADS, 40, (thread, round) -> {
            for (int i = 0; i < 4; i++) StorageManager.createStorage(1000L * round + 10 * thread + i, 9);
            if (round > 0) for (int i = 0; i < 4; i++) StorageManager.deleteStorage(1000L * (round - 1) + 10 * thread + i);
            StorageManager.hasStorage(round);
            StorageManager.getStorage(1000L * round + 10 * thread);
        }, () -> {
            if (stored(file).size() != 4 * THREADS) errors.add(stored(file).toString());
            assertTrue(errors.isEmpty(), errors.toString());
        });
        assertFalse(Files.exists(folder.resolve("storages.yml.new")));
    }

    @Test
    void aSaveThatFailsLeavesTheOldFile() throws Exception {
        Path file = storages();
        StorageManager.createStorage(1, 9);
        assertEquals(Set.of("1"), stored(file));
        // Nothing can be written in this place.
        Files.createDirectory(folder.resolve("storages.yml.new"));
        Files.createFile(folder.resolve("storages.yml.new").resolve("x"));
        StorageManager.createStorage(2, 9);
        try (MockedStatic<me.tayebyassine.homestead.logs.Logger> log = Mockito.mockStatic(me.tayebyassine.homestead.logs.Logger.class)) {
            StorageManager.saveAll();
            log.verify(() -> me.tayebyassine.homestead.logs.Logger.error(Mockito.any(java.io.IOException.class)));
        }
        assertEquals(Set.of("1"), stored(file));
        Files.delete(folder.resolve("storages.yml.new").resolve("x"));
        Files.delete(folder.resolve("storages.yml.new"));
        StorageManager.saveAll();
        assertEquals(Set.of("1", "2"), stored(file));
        StorageManager.init();
        assertTrue(StorageManager.hasStorage(2));
    }

    @Test
    void aStorageThatIsDeletedWhileItIsSavedStaysDeleted() throws Exception {
        Path file = storages();
        together(2, 60, (thread, round) -> {
            StorageManager.createStorage(5000 + thread, 9);
            if (thread == 0) StorageManager.saveStorage(5001);
            else StorageManager.deleteStorage(5001);
        }, () -> assertEquals(Set.of("5000"), stored(file)));

        // Asked for during the deletion: a new one, without the old items.
        for (int i = 0; i < 60; i++) {
            StorageManager.createStorage(5001, 18);
            StorageManager.saveStorage(5001);
            Thread thread = new Thread(() -> StorageManager.deleteStorage(5001));
            thread.start();
            long until = System.nanoTime() + 5_000_000_000L;
            while (StorageManager.getStorage(5001).getSize() == 18 && System.nanoTime() < until) Thread.onSpinWait();
            thread.join(10_000);
            assertEquals(StorageManager.getExistingStorage(5001).getSize(), StorageManager.getStorage(5001).getSize());
            assertNotEquals(18, StorageManager.getStorage(5001).getSize());
            StorageManager.deleteStorage(5001);
        }
    }

    @Test
    void storagesWaitForASave() throws Exception {
        Path file = storages();
        Object lock = field(null, StorageManager.class, "SAVE_LOCK");
        StorageManager.createStorage(1, 9);
        waitsFor(lock, () -> StorageManager.getStorage(2), () -> { });
        waitsFor(lock, () -> StorageManager.hasStorage(3), () -> { });
        // The contents are put together under the lock, too.
        me.tayebyassine.homestead.storage.SharedStorage storage = Mockito.mock(me.tayebyassine.homestead.storage.SharedStorage.class);
        Mockito.when(storage.serialize()).thenReturn("x");
        @SuppressWarnings("unchecked") Map<Long, Object> all = (Map<Long, Object>) field(null, StorageManager.class, "STORAGES");
        all.put(4L, storage);
        waitsFor(lock, StorageManager::saveAll, () -> Mockito.verify(storage, Mockito.never()).serialize());
        all.clear();
        assertTrue(stored(file).contains("4"));
    }

    private static Object field(Object of, Class<?> type, String name) throws Exception {
        java.lang.reflect.Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(of);
    }

    @Test
    void whatSeveralThreadsUseIsConcurrent() throws Exception {
        PlayerAutoClaimListener listener = new PlayerAutoClaimListener();
        Map<String, Object> all = new LinkedHashMap<>();
        all.put("auto claim", AutoClaimSession.SESSIONS);
        all.put("chat", PrivateChatSession.SESSIONS);
        all.put("target", TargetRegionSession.SESSIONS);
        for (String name : List.of("PLAYER_MENUS", "CLICK_COOLDOWNS", "CLICK_TIMESTAMPS", "BAN_EXPIRY")) {
            all.put(name, field(null, InventoryManager.class, name));
        }
        for (String name : List.of("lastChunks", "lastClaimAttempt")) all.put(name, field(listener, PlayerAutoClaimListener.class, name));
        for (String name : List.of("DELETE_CONFIRM_REGION", "DELETE_CONFIRM_TIME")) all.put(name, field(null, MiscellaneousSettingsMenu.class, name));
        all.put("icons", field(null, MapIcon.class, "ICONS"));
        all.put("command cooldown", field(null, CommandsCooldownListener.class, "COOLDOWN"));
        all.put("kill cooldown", field(null, EntityDeathListener.class, "COOLDOWN"));
        all.put("claim fly", ClaimFlySession.SESSIONS);
        all.put("war", field(new War("w", List.of()), War.class, "regionIds"));
        all.forEach((name, value) -> assertTrue(value.getClass().getName().startsWith("java.util.concurrent."), name + " " + value.getClass()));
        assertTrue(java.lang.reflect.Modifier.isVolatile(MapIcon.class.getDeclaredField("DEFAULT_ICON").getModifiers()));
        assertTrue(java.lang.reflect.Modifier.isVolatile(War.class.getDeclaredField("regionIds").getModifiers()));
    }

    @Test
    void aPlayerWhoLeftIsForgotten() throws Exception {
        Player other = player(2);
        org.bukkit.persistence.PersistentDataContainer data = Mockito.mock(org.bukkit.persistence.PersistentDataContainer.class);
        Mockito.when(owner.getPersistentDataContainer()).thenReturn(data);
        PlayerAutoClaimListener listener = new PlayerAutoClaimListener();
        Location location = Mockito.mock(Location.class);
        Chunk chunk = chunk(1);
        Mockito.when(location.getChunk()).thenReturn(chunk);
        Map<?, ?>[] maps = {(Map<?, ?>) field(listener, PlayerAutoClaimListener.class, "lastChunks"),
                (Map<?, ?>) field(listener, PlayerAutoClaimListener.class, "lastClaimAttempt"),
                TargetRegionSession.SESSIONS, (Map<?, ?>) field(null, InventoryManager.class, "PLAYER_MENUS"),
                (Map<?, ?>) field(null, InventoryManager.class, "CLICK_COOLDOWNS"),
                (Map<?, ?>) field(null, InventoryManager.class, "CLICK_TIMESTAMPS"),
                (Map<?, ?>) field(null, MiscellaneousSettingsMenu.class, "DELETE_CONFIRM_REGION"),
                (Map<?, ?>) field(null, MiscellaneousSettingsMenu.class, "DELETE_CONFIRM_TIME")};
        for (Map<?, ?> map : maps) map.clear();
        for (Player player : List.of(owner, other)) {
            AutoClaimSession.newSession(player);
            PrivateChatSession.newSession(player);
            PlayerMoveEvent move = Mockito.mock(PlayerMoveEvent.class);
            Mockito.when(move.getPlayer()).thenReturn(player);
            Mockito.when(player.getLocation()).thenReturn(location);
            Database.setExportFailing(true);
            listener.onPlayerMove(move);
            Database.setExportFailing(false);
            TargetRegionSession.SESSIONS.put(player.getUniqueId(), 10L);
            InventoryManager.register(player, Mockito.mock(me.tayebyassine.homestead.gui.Menu.class));
            InventoryManager.updateCooldown(player);
            InventoryManager.recordAndCheckClick(player);
            for (Object map : new Object[]{maps[6], maps[7]}) {
                @SuppressWarnings("unchecked") Map<UUID, Long> longs = (Map<UUID, Long>) map;
                longs.put(player.getUniqueId(), 1L);
            }
        }
        PlayerQuitEvent quit = Mockito.mock(PlayerQuitEvent.class);
        Mockito.when(quit.getPlayer()).thenReturn(owner);
        new SessionQuitListener().onPlayerQuit(quit);
        listener.onPlayerQuit(quit);
        for (Class<?> type : List.of(SessionQuitListener.class, PlayerAutoClaimListener.class)) {
            assertNotNull(type.getMethod("onPlayerQuit", PlayerQuitEvent.class).getAnnotation(org.bukkit.event.EventHandler.class));
        }
        for (int i = 0; i < maps.length; i++) {
            assertEquals(1, maps[i].size(), "map " + i);
            assertFalse(maps[i].containsKey(owner) || maps[i].containsKey(owner.getUniqueId()), "map " + i);
        }
        assertFalse(AutoClaimSession.hasSession(owner));
        assertFalse(PrivateChatSession.hasSession(owner));
        assertTrue(AutoClaimSession.hasSession(other));
        assertTrue(PrivateChatSession.hasSession(other));
        // The target of the next join.
        Mockito.verify(data, Mockito.never()).remove(Mockito.any(NamespacedKey.class));
        for (Map<?, ?> map : maps) map.clear();
        AutoClaimSession.SESSIONS.clear();
        PrivateChatSession.SESSIONS.clear();
    }

    @Test
    @SuppressWarnings({"unchecked", "rawtypes"})
    void theSelectionOfAPlayerWhoLeftIsForgotten() throws Exception {
        var listener = new me.tayebyassine.homestead.listeners.selection.SelectionToolListener();
        Map sessions = (Map) field(null, listener.getClass(), "SESSIONS");
        Map tasks = (Map) field(null, listener.getClass(), "TASKS");
        Set<UUID> cooldown = (Set<UUID>) field(null, listener.getClass(), "COOLDOWN");
        var selection = Mockito.mock(me.tayebyassine.homestead.listeners.selection.SelectionToolListener.Selection.class);
        var task = Mockito.mock(me.tayebyassine.homestead.util.minecraft.threads.TaskHandle.class);
        UUID id = owner.getUniqueId(), other = new UUID(0, 99);
        for (UUID each : List.of(id, other)) {
            sessions.put(each, selection);
            tasks.put(each, task);
            cooldown.add(each);
        }
        listener.onPlayerQuit(new PlayerQuitEvent(owner, ""));
        Mockito.verify(task).cancel();
        assertEquals(Set.of(other), sessions.keySet());
        assertEquals(Set.of(other), tasks.keySet());
        assertEquals(Set.of(other), cooldown);
        sessions.clear();
        tasks.clear();
        cooldown.clear();
    }

    @Test
    void theQuitListenerIsRegistered() throws Exception {
        org.bukkit.plugin.PluginManager plugins = Mockito.mock(org.bukkit.plugin.PluginManager.class);
        Mockito.when(org.bukkit.Bukkit.getServer().getPluginManager()).thenReturn(plugins);
        org.bukkit.Server server = org.bukkit.Bukkit.getServer();
        Mockito.when(Homestead.getInstance().getServer()).thenReturn(server);
        java.lang.reflect.Method register = Homestead.class.getDeclaredMethod("registerEvents");
        register.setAccessible(true);
        register.invoke(Homestead.getInstance());
        Mockito.verify(plugins).registerEvents(Mockito.any(SessionQuitListener.class), Mockito.any());
        Mockito.verify(plugins).registerEvents(Mockito.any(PlayerAutoClaimListener.class), Mockito.any());
    }

    @Test
    void aTargetCanBeTakenAway() {
        Homestead.REGION_CACHE.clear();
        TargetRegionSession.SESSIONS.put(owner.getUniqueId(), 10L);
        TargetRegionSession.randomizeRegion(owner);
        assertFalse(TargetRegionSession.SESSIONS.containsKey(owner.getUniqueId()));
        assertNull(TargetRegionSession.getRegion(owner));
    }

    @Test
    @SuppressWarnings("unchecked")
    void clicksOfSeveralThreadsAreAllCounted() throws Exception {
        Map<Player, List<Long>> clicks = (Map<Player, List<Long>>) field(null, InventoryManager.class, "CLICK_TIMESTAMPS");
        clicks.clear();
        AtomicReference<Player> player = new AtomicReference<>(player(3));
        java.util.concurrent.atomic.AtomicLong started = new java.util.concurrent.atomic.AtomicLong(System.currentTimeMillis());
        together(THREADS, ROUNDS, (thread, round) -> {
            for (int i = 0; i < 4; i++) InventoryManager.recordAndCheckClick(player.get());
        }, () -> {
            if (System.currentTimeMillis() - started.get() < 900) assertEquals(4 * THREADS, clicks.get(player.get()).size());
            clicks.get(player.get()).clear();
            started.set(System.currentTimeMillis());
        });
        clicks.clear();
    }

    @Test
    @SuppressWarnings("unchecked")
    void aBanOfAPlayerWhoLeftEndsWithItsTime() throws Exception {
        Map<Player, Long> bans = (Map<Player, Long>) field(null, InventoryManager.class, "BAN_EXPIRY");
        Player past = player(4);
        bans.put(past, 1L);
        bans.put(owner, Long.MAX_VALUE);
        InventoryManager.forget(owner);
        assertFalse(bans.containsKey(past));
        assertTrue(InventoryManager.isBanned(owner));
        bans.clear();
    }

    @Test
    void theRegionsOfAWarAreOneList() throws Exception {
        War war = new War("w", List.of(1L, 2L));
        together(THREADS, ROUNDS, (thread, round) -> {
            war.addRegionId(100 + round);
            if (thread == 0) war.setRegionIds(List.of(1L, 2L));
            else assertTrue(war.getRegionIds().containsAll(List.of(1L, 2L)));
        }, () -> {
            assertEquals(war.getRegionIds().size(), new HashSet<>(war.getRegionIds()).size());
            war.setRegionIds(List.of(1L, 2L));
        });
        together(2, ROUNDS, (thread, round) -> {
            if (thread == 0) war.removeRegionId(1);
            else if (thread == 1) war.getWinner();
        }, () -> war.setRegionIds(List.of(1L)));
    }

    @Test
    void anIconThatCannotBeLoadedIsNotStored() throws Exception {
        ConfigFile config = Resources.get(ResourceType.Config);
        Mockito.when(config.getDynamicMapsIconKeys()).thenReturn(List.of("home"));
        // No address at all.
        Mockito.when(config.getDynamicMapsIconValue("home")).thenReturn("none");
        MapIcon.downloadAllIcons();
        assertTrue(((Map<?, ?>) field(null, MapIcon.class, "ICONS")).isEmpty());
        assertNull(MapIcon.getIconBufferedImage("home"));
    }
}
