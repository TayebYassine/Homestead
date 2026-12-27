package me.tayebyassine.homestead;

import me.tayebyassine.homestead.database.models.*;
import me.tayebyassine.homestead.listeners.player.CommandsCooldownListener;
import me.tayebyassine.homestead.listeners.player.EntityDeathListener;
import me.tayebyassine.homestead.listeners.player.PlayerAutoClaimListener;
import me.tayebyassine.homestead.integrations.FastAsyncWorldEditAPI;
import me.tayebyassine.homestead.exceptions.ChunkException;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.sessions.AutoClaimSession;
import me.tayebyassine.homestead.sessions.ClaimFlySession;
import me.tayebyassine.homestead.sessions.MergeLandRequest;
import me.tayebyassine.homestead.utility.player.OwedMoney;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.commands.standard.subcommands.*;
import me.tayebyassine.homestead.events.*;
import me.tayebyassine.homestead.integrations.vault.EconomyProvider;
import me.tayebyassine.homestead.managers.LevelManager;
import me.tayebyassine.homestead.resources.*;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.economy.UpkeepUtility;
import me.tayebyassine.homestead.utility.limit.Limits;
import org.bukkit.OfflinePlayer;
import org.mockito.invocation.InvocationOnMock;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import me.tayebyassine.homestead.database.models.serialize.SeBlock;
import me.tayebyassine.homestead.database.models.serialize.SeLocation;
import me.tayebyassine.homestead.storage.StorageManager;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.io.TempDir;
import java.nio.file.Files;
import java.nio.file.Path;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.gui.InventoryManager;
import me.tayebyassine.homestead.gui.menus.land.MiscellaneousSettingsMenu;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.sessions.PrivateChatSession;
import me.tayebyassine.homestead.sessions.listeners.SessionQuitListener;
import me.tayebyassine.homestead.utility.plugin.MapIcon;
import org.bukkit.NamespacedKey;
import org.bukkit.event.player.PlayerQuitEvent;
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
    private Land land;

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
        land = land(10);
    }

    private Player player(int id) {
        final Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(new UUID(0, id));
        Mockito.when(player.hasPermission(Mockito.anyString())).thenReturn(true);
        return player;
    }

    private Land land(long id) {
        final Land land = new Land(id, "r" + id, owner.getUniqueId(), 1);
        land.setRent(new SeRent());
        Homestead.LAND_CACHE.putOrUpdate(land);
        return land;
    }

    private org.bukkit.Chunk chunk(int x) {
        final org.bukkit.Chunk chunk = Mockito.mock(org.bukkit.Chunk.class, Mockito.withSettings().stubOnly());
        Mockito.when(chunk.getWorld()).thenReturn(world);
        Mockito.when(chunk.getX()).thenReturn(x);
        return chunk;
    }

    /** Run the step in every thread at the same time, then the check, round after round. */
    private static void together(int threads, int rounds, Step step, Runnable check) throws Exception {
        final AtomicReference<Throwable> error = new AtomicReference<>();
        final AtomicInteger round = new AtomicInteger();
        final CyclicBarrier start = new CyclicBarrier(threads);
        final CyclicBarrier end = new CyclicBarrier(threads, () -> {
            try {
                if (error.get() == null) check.run();
            } catch (Throwable e) {
                error.compareAndSet(null, e);
            }
            round.incrementAndGet();
        });
        final Thread[] all = new Thread[threads];
        for (int i = 0; i < threads; i++) {
            final int thread = i;
            all[i] = new Thread(() -> {
                try {
                    while (error.get() == null && round.get() < rounds) {
                        final int now = round.get();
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
        final Thread thread = new Thread(task);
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
        ChunkManager.claimChunk(10, chunk(1));
        land(20);
        final Chunk row = ChunkManager.findChunk(chunk(1));
        waitsFor(Homestead.CHUNK_CACHE, () -> row.setLandId(20), () -> assertEquals(10, row.getLandId()));
        assertOneRow(row);
        final org.bukkit.Chunk chunk = chunk(1);
        waitsFor(Homestead.CHUNK_CACHE, () -> ChunkManager.forceUnclaimChunk(20, chunk), () -> assertOneRow(row));
        assertTrue(ChunkManager.getAll().isEmpty());
        // A row without its land, cleaned up at the start.
        Homestead.CHUNK_CACHE.putOrUpdate(new Chunk(9999, 99, WORLD, 5, 0, 1, false));
        waitsFor(Homestead.CHUNK_CACHE, ChunkManager::cleanupInvalidChunks, () -> assertNotNull(Homestead.CHUNK_CACHE.get(9999L)));
        assertTrue(ChunkManager.getAll().isEmpty());
    }

    @Test
    void changesOfABankWaitForEachOther() throws Exception {
        assertTrue(java.lang.reflect.Modifier.isVolatile(Land.class.getDeclaredField("bank").getModifiers()));
        waitsFor(land, () -> land.setBank(5), () -> assertEquals(0, land.getBank()));
        assertEquals(5, land.getBank());
        waitsFor(land, () -> land.payFromBank(6), () -> { });
        waitsFor(land, land::closeBank, () -> assertDoesNotThrow(() -> assertEquals(false, field(land, Land.class, "bankClosed"))));
        assertEquals(0, land.getBank());
    }

    @Test
    void nothingIsMovedForNothing() {
        land.setBank(5);
        for (double none : new double[]{0, -3, Double.NaN, Double.NEGATIVE_INFINITY}) {
            assertFalse(land.addToBank(none, 100));
            assertEquals(0, land.takeFromBank(none));
            if (Double.isNaN(none)) assertFalse(land.payFromBank(none));
            assertEquals(5, land.getBank());
        }
        final EconomyProvider economy = economy();
        final Player member = player(2);
        Mockito.when(Homestead.getInstance().getOfflinePlayerSync(Mockito.any(UUID.class))).thenReturn(member);
        Homestead.MEMBER_CACHE.putOrUpdate(new Member(11, member.getUniqueId(), Member.LinkageType.LAND, 10, -1L, 1, 1));
        land = Mockito.spy(land);
        Homestead.LAND_CACHE.putOrUpdate(land);
        Mockito.when(land.getTaxes()).thenReturn(-5d);
        MemberTaxes.trigger();
        Mockito.verify(economy, Mockito.never()).withdraw(Mockito.any(), Mockito.anyDouble());
        Mockito.verify(economy, Mockito.never()).deposit(Mockito.any(), Mockito.anyDouble());
        Mockito.verify(land, Mockito.atLeastOnce()).getTaxes();
        assertNotNull(Homestead.MEMBER_CACHE.get(11L), "nobody is put out for a tax of nothing");
    }

    private static void assertOneRow(Chunk expected) {
        assertEquals(List.of(expected), ChunkManager.getAll());
        assertEquals(1, ChunkManager.getChunksOfLand(expected.getLandId()).size());
        assertSame(expected, ChunkManager.findChunk(WORLD, expected.getX(), expected.getZ()));
    }

    @Test
    void aChunkIsClaimedOnce() throws Exception {
        final org.bukkit.Chunk chunk = chunk(1);
        for (int i = 11; i <= 10 + THREADS; i++) land(i);
        final AtomicInteger claimed = new AtomicInteger();
        together(THREADS, ROUNDS, (thread, round) -> {
            try {
                ChunkManager.claimChunk(11 + thread, chunk);
                claimed.incrementAndGet();
            } catch (ChunkException e) {
                assertEquals(ChunkException.Reason.CHUNK_ALREADY_CLAIMED, e.getReason());
            }
        }, () -> {
            assertEquals(1, claimed.getAndSet(0));
            assertOneRow(ChunkManager.getAll().getFirst());
            ChunkManager.forceUnclaimChunk(ChunkManager.getAll().getFirst().getLandId(), chunk);
            assertTrue(ChunkManager.getAll().isEmpty());
        });
    }

    /** What a thread said, with the statics of the claim command replaced in this thread. */
    private static List<String> claims(Player player, Land land, org.bukkit.Chunk chunk) throws Exception {
        final List<String> sent = new ArrayList<>();
        final java.lang.reflect.Method claim = me.tayebyassine.homestead.commands.standard.ClaimCommand.class
                .getDeclaredMethod("validateAndClaim", Player.class, Land.class, List.class);
        claim.setAccessible(true);
        try (MockedStatic<Limits> limits = Mockito.mockStatic(Limits.class, call -> call.getMethod().getReturnType() == int.class ? 100 : null);
             MockedStatic<Formatter> ignored = Mockito.mockStatic(Formatter.class);
             MockedStatic<me.tayebyassine.homestead.managers.LogManager> ignored4 = Mockito.mockStatic(me.tayebyassine.homestead.managers.LogManager.class);
             MockedStatic<me.tayebyassine.homestead.borders.ChunkBorder> ignored2 = Mockito.mockStatic(me.tayebyassine.homestead.borders.ChunkBorder.class);
             MockedStatic<Messages> ignored3 = Mockito.mockStatic(Messages.class, call -> {
                 if (call.getMethod().getName().equals("send")) sent.add(call.getArgument(1).toString());
                 return null;
             })) {
            claim.invoke(new me.tayebyassine.homestead.commands.standard.ClaimCommand(), player, land, List.of(chunk));
        }
        return sent;
    }

    @Test
    void whoIsSecondAtAClaimPaysNothing() throws Exception {
        Mockito.when(Resources.<LandsFile>get(ResourceType.Lands).getChunkPrice()).thenReturn(5.0);
        final EconomyProvider economy = economy();
        final Player[] players = {player(1), player(2)};
        final Land[] lands = {new Land(10, "a", players[0].getUniqueId(), 1), new Land(11, "b", players[1].getUniqueId(), 1)};
        for (int i = 0; i < 2; i++) {
            final Player player = players[i];
            final UUID id = player.getUniqueId();
            Homestead.LAND_CACHE.putOrUpdate(lands[i]);
            lands[i].setLocation(new SeLocation(WORLD, 1, 64, 1, 0, 0));
            Mockito.when(Homestead.getInstance().getOfflinePlayerSync(id)).thenReturn(player);
        }
        final Map<UUID, Double> money = new ConcurrentHashMap<>();
        Mockito.doAnswer(call -> money.getOrDefault(id(call), 0d)).when(economy).getBalance(Mockito.any());
        Mockito.doAnswer(call -> {
            money.merge(id(call), -call.getArgument(1, Double.class), Double::sum);
            return true;
        }).when(economy).withdraw(Mockito.any(), Mockito.anyDouble());
        final org.bukkit.Chunk chunk = chunk(1);
        // Both have seen that nobody has the chunk.
        final CyclicBarrier seen = new CyclicBarrier(2);
        final org.bukkit.plugin.PluginManager plugins = org.bukkit.Bukkit.getServer().getPluginManager();
        Mockito.doAnswer(call -> {
            seen.await();
            return null;
        }).when(plugins).callEvent(Mockito.any(me.tayebyassine.homestead.api.events.chunk.ChunkClaimEvent.class));
        final List<List<String>> said = java.util.Collections.synchronizedList(new ArrayList<>(Arrays.asList(null, null)));
        for (Player player : players) money.put(player.getUniqueId(), 100d);
        together(2, 40, (thread, round) -> said.set(thread, claims(players[thread], lands[thread], chunk)), () -> {
            final int winner = (int) ChunkManager.getAll().getFirst().getLandId() - 10;
            assertOneRow(ChunkManager.getAll().getFirst());
            assertEquals(List.of("commands.claim.chunk_claimed"), said.get(winner));
            assertEquals(List.of("commands.claim.single_chunk_already_claimed"), said.get(1 - winner));
            assertEquals(95, money.get(players[winner].getUniqueId()));
            assertEquals(100, money.get(players[1 - winner].getUniqueId()));
            money.put(players[winner].getUniqueId(), 100d);
            assertTrue(ChunkManager.undoClaim(10 + winner, chunk));
        });
    }

    @Test
    void aClaimedChunkIsRefused() {
        ChunkManager.claimChunk(10, chunk(1));
        land(20);
        assertChunkError(ChunkException.Reason.CHUNK_ALREADY_CLAIMED, () -> ChunkManager.claimChunk(20, chunk(1)));
        assertChunkError(ChunkException.Reason.CHUNK_ALREADY_CLAIMED, () -> ChunkManager.claimChunk(10, chunk(1)));
        // Its land is gone, the row is not.
        Homestead.LAND_CACHE.remove(10L);
        assertChunkError(ChunkException.Reason.CHUNK_ALREADY_CLAIMED, () -> ChunkManager.claimChunk(20, chunk(1)));
        assertOneRow(ChunkManager.getAll().getFirst());
        ChunkManager.claimChunk(20, chunk(2));
    }

    @Test
    void aChunkIsNotClaimedForALandThatIsDeleted() throws Exception {
        final org.bukkit.Chunk chunk = chunk(1);
        together(2, ROUNDS, (thread, round) -> {
            if (thread == 0) {
                try {
                    ChunkManager.claimChunk(10, chunk);
                } catch (ChunkException ignored) {
                }
            } else LandManager.deleteLand(10);
        }, () -> {
            assertTrue(ChunkManager.getAll().isEmpty());
            assertNull(ChunkManager.findChunk(chunk));
            land(10);
        });
    }

    @Test
    void aChunkThatWasRemovedStaysRemoved() throws Exception {
        final org.bukkit.Chunk chunk = chunk(1);
        final AtomicReference<Chunk> row = new AtomicReference<>();
        land(20);
        ChunkManager.claimChunk(10, chunk);
        row.set(ChunkManager.findChunk(chunk));
        together(3, ROUNDS, (thread, round) -> {
            switch (thread) {
                case 0 -> row.get().setForceLoaded(round % 2 == 0);
                case 1 -> row.get().setLandId(20);
                default -> {
                    try {
                        ChunkManager.forceUnclaimChunk(10, chunk);
                    } catch (ChunkException ignored) {
                    }
                }
            }
        }, () -> {
            for (Chunk left : ChunkManager.getAll()) {
                ChunkManager.forceUnclaimChunk(left.getLandId(), chunk);
            }
            assertNull(ChunkManager.findChunk(chunk));
            assertTrue(ChunkManager.getChunksOfLand(10).isEmpty());
            assertTrue(ChunkManager.getChunksOfLand(20).isEmpty());
            ChunkManager.claimChunk(10, chunk);
            row.set(ChunkManager.findChunk(chunk));
        });
    }

    @Test
    void changesOfARemovedChunkDoNotBringItBack() {
        ChunkManager.claimChunk(10, chunk(1));
        final Chunk old = ChunkManager.findChunk(chunk(1));
        ChunkManager.forceUnclaimChunk(10, chunk(1));
        old.setForceLoaded(true);
        old.setClaimedAt(3);
        old.setLandId(20);
        assertTrue(ChunkManager.getAll().isEmpty());
        assertNull(ChunkManager.findChunk(chunk(1)));
        assertTrue(ChunkManager.getChunksOfLand(20).isEmpty());

        // Nor do they take the place of the chunk that is there now.
        ChunkManager.claimChunk(10, chunk(1));
        final Chunk now = ChunkManager.findChunk(chunk(1));
        old.setLandId(10);
        old.setForceLoaded(false);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.remove(old);
        Homestead.LAND_INDEXED_CHUNK_CACHE.remove(old);
        Homestead.LAND_INDEXED_CHUNK_CACHE.removeFromLand(old, 10);
        assertOneRow(now);
        assertSame(now, ChunkManager.getChunksOfLand(10).getFirst());
    }

    @Test
    void aMovedChunkIsInItsNewLandOnly() {
        ChunkManager.claimChunk(10, chunk(1));
        final Chunk row = ChunkManager.findChunk(chunk(1));
        row.setLandId(20);
        assertTrue(ChunkManager.getChunksOfLand(10).isEmpty());
        assertOneRow(row);
    }

    @Test
    void autoClaimRefusesAChunkWithoutLand() {
        ChunkManager.claimChunk(10, chunk(1));
        Homestead.LAND_CACHE.remove(10L);
        land(20);
        final org.bukkit.Chunk chunk = chunk(1);
        final Location location = Mockito.mock(Location.class);
        Mockito.when(location.getChunk()).thenReturn(chunk);
        Mockito.when(owner.getLocation()).thenReturn(location);
        final PlayerMoveEvent event = Mockito.mock(PlayerMoveEvent.class);
        Mockito.when(event.getPlayer()).thenReturn(owner);
        AutoClaimSession.newSession(owner);
        try (MockedStatic<SelectedLandSession> target = Mockito.mockStatic(SelectedLandSession.class);
             MockedStatic<Messages> messages = Mockito.mockStatic(Messages.class)) {
            target.when(() -> SelectedLandSession.get(owner)).thenReturn(Homestead.LAND_CACHE.get(20L));
            new PlayerAutoClaimListener().onPlayerMove(event);
            messages.verify(() -> Messages.send(owner, "commands.claim.chunks_already_claimed"));
        }
        AutoClaimSession.removeSession(owner);
        assertOneRow(Objects.requireNonNull(ChunkManager.findChunk(chunk)));
    }

    private final Map<UUID, Double> balances = new ConcurrentHashMap<>();
    /** Runs once, right after the next change of a balance. */
    private Runnable afterPayment;

    private EconomyProvider economy() {
        final EconomyProvider economy = Mockito.mock(EconomyProvider.class);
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
        final Runnable then = afterPayment;
        afterPayment = null;
        if (then != null) then.run();
        return true;
    }

    private double balance() {
        return balances.getOrDefault(owner.getUniqueId(), 0d);
    }

    /** Run a command of the owner whose target is the land, and return the messages he got. */
    private List<String> command(SubCommandBuilder command, Player player, String... args) {
        final List<String> sent = new ArrayList<>();
        try (MockedStatic<SelectedLandSession> target = Mockito.mockStatic(SelectedLandSession.class);
             MockedStatic<Limits> limits = Mockito.mockStatic(Limits.class);
             MockedStatic<Formatter> ignored = Mockito.mockStatic(Formatter.class);
             MockedStatic<Messages> ignored2 = Mockito.mockStatic(Messages.class, call -> {
                 if (call.getMethod().getName().equals("send")) sent.add(call.getArgument(1).toString());
                 return null;
             })) {
            target.when(() -> SelectedLandSession.get(player)).thenReturn(land);
            limits.when(() -> Limits.getLandLimit(land, Limits.LimitType.MAX_BANK_DEPOSIT)).thenReturn(1000);
            command.onExecution(player, args);
        }
        return sent;
    }

    @Test
    void theMoneyLeavesTheBankBeforeThePlayerGetsIt() {
        economy();
        for (String amount : new String[]{"all", "100"}) {
            balances.clear();
            land.setBank(100);
            final double[] seen = {-1};
            afterPayment = () -> seen[0] = land.getBank();
            assertEquals(List.of("commands.withdraw.withdraw_success"), command(new WithdrawBankSubCmd(), owner, amount));
            assertEquals(0, seen[0]);
            assertEquals(100, balance());
            assertEquals(List.of(amount.equals("all") ? "commands.withdraw.cannot_withdraw_nothing" : "commands.withdraw.insufficient_funds"), command(new WithdrawBankSubCmd(), owner, amount));
            assertEquals(100, balance());
        }
        land.setBank(100);
        assertEquals(List.of("commands.withdraw.insufficient_funds"), command(new WithdrawBankSubCmd(), owner, "101"));
        assertEquals(100, land.getBank());
        for (String bad : new String[]{"0", "-5", "NaN", "Infinity", "x"}) {
            command(new WithdrawBankSubCmd(), owner, bad);
            assertEquals(100, land.getBank());
        }
    }

    @Test
    void moneyOfTheBankIsTakenOnce() throws Exception {
        final double[] taken = new double[THREADS];
        together(THREADS, ROUNDS, (thread, round) -> {
            for (int i = 0; i < 50; i++) {
                switch (round % 3) {
                    case 0 -> taken[thread] += land.payFromBank(3) ? 3 : 0;
                    case 1 -> taken[thread] += land.takeFromBank(3);
                    default -> taken[thread] -= land.addToBank(1, 100) ? 1 : 0;
                }
            }
            if (thread == 0 && round % 3 == 1) taken[0] += land.takeFromBank(Double.POSITIVE_INFINITY);
        }, () -> {
            assertEquals(0, land.getBank() + Arrays.stream(taken).sum(), 0.001);
            assertTrue(land.getBank() >= 0 && land.getBank() < 100, "bank " + land.getBank());
            land.depositBank(31);
            taken[0] -= 31;
            if (land.getBank() >= 100) taken[0] += land.takeFromBank(Double.POSITIVE_INFINITY);
        });
    }

    @Test
    void depositsAndWithdrawalsOfOtherThreadsAreNotLost() throws Exception {
        land.setBank(1000);
        together(THREADS, ROUNDS, (thread, round) -> {
            for (int i = 0; i < 50; i++) {
                if (thread % 2 == 0) land.depositBank(1);
                else land.withdrawBank(1);
            }
        }, () -> assertEquals(1000, land.getBank()));
    }

    @Test
    void aBankThatWasFilledMeanwhileGivesTheMoneyBack() {
        economy();
        balances.put(owner.getUniqueId(), 500d);
        afterPayment = () -> land.depositBank(600);
        assertEquals(List.of("commands.deposit.bank_full"), command(new DepositBankSubCmd(), owner, "400"));
        assertEquals(500, balance());
        assertEquals(600, land.getBank());
        assertEquals(List.of("commands.deposit.deposit_success"), command(new DepositBankSubCmd(), owner, "399"));
        assertEquals(101, balance());
        assertEquals(999, land.getBank());
    }

    @Test
    void aDepositIntoALandThatIsDeletedComesBack() {
        economy();
        balances.put(owner.getUniqueId(), 500d);
        afterPayment = () -> LandManager.deleteLand(10);
        assertEquals(List.of("commands.deposit.bank_full"), command(new DepositBankSubCmd(), owner, "all"));
        assertEquals(500, balance());
        assertEquals(0, land.getBank());
    }

    @Test
    void theBankOfADeletedLandIsPaidOnce() {
        economy();
        land.setBank(100);
        final double[] seen = {-1};
        afterPayment = () -> {
            seen[0] = land.getBank();
            // Two more at the same moment.
            LandManager.payBankToOwner(land, land.getOwnerId());
            land.depositBank(7);
        };
        command(new DeleteLandSubCmd(), owner, "confirm");
        assertEquals(0, seen[0]);
        assertEquals(100, balance());
        assertNull(LandManager.findLand(10));
        assertEquals(0, land.getBank());
        command(new DeleteLandSubCmd(), owner, "confirm");
        assertEquals(List.of(), command(new WithdrawBankSubCmd(), owner, "all"));
        assertEquals(100, balance());
    }

    @Test
    void theBankOfAMergedLandIsMovedOnce() throws Exception {
        economy();
        final Land to = land(20);
        land.setBank(100);
        LandManager.mergeLands(land, to);
        assertEquals(100, to.getBank());
        assertEquals(0, land.getBank());
        assertEquals(0, land.takeFromBank(100));

        // The other one is being deleted.
        land = land(10);
        land.setBank(30);
        to.closeBank();
        assertEquals("commands.mergeaccept.requesting_land_not_found", LandManager.tryToMerge(land, to, land.getOwnerId()));
        assertEquals(30, land.getBank());
        assertSame(land, LandManager.findLand(10));
        // Or is deleted after that was asked.
        final Land late = Mockito.spy(land(20));
        Mockito.doReturn(false).when(late).addToBank(Mockito.anyDouble(), Mockito.anyDouble());
        Homestead.LAND_CACHE.putOrUpdate(late);
        LandManager.mergeLands(land, late);
        assertEquals(30, balance());

        final AtomicReference<Land> from = new AtomicReference<>(land(10));
        final AtomicReference<Land> into = new AtomicReference<>(land(20));
        from.get().setBank(100);
        balances.clear();
        together(2, 1000, (thread, round) -> {
            if (thread == 0) LandManager.mergeLands(from.get(), into.get());
            else if (round % 2 == 0) pay(owner.getUniqueId(), from.get().takeFromBank(40));
            else from.get().depositBank(5);
        }, () -> {
            final double sum = balance() + into.get().getBank();
            // A late deposit is refused as a whole.
            assertTrue(sum == 100 || sum == 105, "sum " + sum);
            balances.clear();
            from.set(land(10));
            into.set(land(20));
            from.get().setBank(100);
        });
    }

    @Test
    void upkeepIsPaidExactlyOrNotAtAll() {
        final LandsFile lands = Resources.get(ResourceType.Lands);
        Mockito.when(lands.isUpkeepEnabled()).thenReturn(true);
        economy();
        land = Mockito.spy(land);
        Homestead.LAND_CACHE.putOrUpdate(land);
        land.setBank(100);
        try (MockedStatic<UpkeepUtility> upkeep = Mockito.mockStatic(UpkeepUtility.class)) {
            upkeep.when(() -> UpkeepUtility.getAmountToPay(land)).thenReturn(60d);
            upkeep.when(UpkeepUtility::getNewUpkeepAt).thenReturn(5L);
            // The owner withdraws between the check and the payment.
            Mockito.when(land.getBank()).thenAnswer(call -> {
                final double seen = (double) call.callRealMethod();
                land.takeFromBank(90);
                return seen;
            });
            LandUpkeep.trigger();
        }
        Mockito.doCallRealMethod().when(land).getBank();
        assertEquals(40, land.getBank());
    }

    @Test
    void taxesForADeletedLandComeBack() {
        economy();
        land.setTaxes(10);
        final Player member = player(2);
        Mockito.when(Homestead.getInstance().getOfflinePlayerSync(Mockito.any(UUID.class))).thenReturn(member);
        balances.put(member.getUniqueId(), 50d);
        final Member row = new Member(11, member.getUniqueId(), Member.LinkageType.LAND, 10, -1L, 1, 1);
        Homestead.MEMBER_CACHE.putOrUpdate(row);
        afterPayment = land::closeBank;
        MemberTaxes.trigger();
        assertEquals(50, balances.get(member.getUniqueId()));
        assertEquals(1, row.getTaxesAt());

        land = land(10);
        land.setTaxes(10);
        MemberTaxes.trigger();
        assertEquals(40, balances.get(member.getUniqueId()));
        assertEquals(10, land.getBank());
    }

    @Test
    void aSurrenderPaysNoMoreThanTheBankHas() {
        Mockito.when(Resources.<LandsFile>get(ResourceType.Lands).isWarsEnabled()).thenReturn(true);
        final Land winner = land(20);
        for (int bank : new int[]{30, 300}) {
            land.setBank(bank);
            winner.setBank(0);
            final War war = new War(50, "w", "w", "", List.of(10L, 20L), 100, 1, null, 0, 0, 0, 0);
            Homestead.WAR_CACHE.putOrUpdate(war);
            assertEquals("commands.war.surrendered", command(new WarSubCmd(), owner, "surrender").getLast());
            assertEquals(Math.min(bank, 100), winner.getBank());
            assertEquals(Math.max(0, bank - 100), land.getBank());
            Homestead.WAR_CACHE.clear();
        }

        // The winner is being deleted.
        land.setBank(300);
        winner.closeBank();
        Homestead.WAR_CACHE.putOrUpdate(new War(50, "w", "w", "", List.of(10L, 20L), 100, 1, null, 0, 0, 0, 0));
        assertEquals("commands.war.surrendered", command(new WarSubCmd(), owner, "surrender").getLast());
        assertEquals(300, land.getBank());
        Homestead.WAR_CACHE.clear();
    }

    @Test
    void aLandHasOneLevel() throws Exception {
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
        final List<java.util.function.Consumer<Long>> changes = List.of(id -> LevelManager.addXp(id, 1), id -> LevelManager.addXpPercentage(id, 100),
                id -> LevelManager.multiplyXp(id, 2), id -> LevelManager.removeXp(id, 1), id -> LevelManager.setXp(id, 1),
                id -> LevelManager.setLevel(id, 1), id -> LevelManager.grantLevels(id, 1), id -> LevelManager.resetLevel(id), id -> LevelManager.delevel(id, 1), id -> LevelManager.resetAllLevels());
        for (java.util.function.Consumer<Long> change : changes) {
            Homestead.LEVEL_CACHE.clear();
            final Level level = Mockito.spy(LevelManager.createLevel(10));
            Homestead.LEVEL_CACHE.putOrUpdate(level);
            // Deleted by another thread while it is changed.
            final org.mockito.stubbing.Answer<Object> gone = call -> {
                LevelManager.deleteLevelByLand(10);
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

    private static Chunk row(long id, UUID world, int x) {
        final Chunk row = new Chunk(id, 10, world, x, 0, 1, true);
        Homestead.CHUNK_CACHE.putOrUpdate(row);
        Homestead.LAND_INDEXED_CHUNK_CACHE.add(row);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(row);
        return row;
    }

    @Test
    void aDeletedLandLeavesNoRowInAWorldThatIsNotLoaded() {
        row(30, AWAY, 1);
        row(31, WORLD, 2);
        // An older row at the same place, which no index knows.
        row(33, AWAY, 1);
        LandManager.deleteLand(10);
        assertNull(LandManager.findLand(10));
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
        Homestead.LAND_CACHE.clear();
        ChunkManager.removeRandomChunk(10);
    }

    @Test
    void anUnclaimedChunkTakesItsHomeAndItsSubsetAreasWithIt() {
        Mockito.when(world.getChunkAt(Mockito.anyInt(), Mockito.anyInt())).thenAnswer(call -> chunk(call.getArgument(0)));
        for (int x : new int[]{-1, 0, 1}) {
            row(30, WORLD, 0);
            land.setLocation(new SeLocation(WORLD, x * 16 + 15.5, 64, 0.5, 0, 0));
            Homestead.SUBSET_AREA_CACHE.clear();
            Homestead.SUBSET_AREA_CACHE.putOrUpdate(new SubsetArea(40, 10, "in", WORLD, new SeBlock(WORLD, x * 16 + 15, 0, 3), new SeBlock(WORLD, x * 16, 9, 3), 0, new SeRent(), 1));
            Homestead.SUBSET_AREA_CACHE.putOrUpdate(new SubsetArea(41, 10, "away", AWAY, new SeBlock(AWAY, 0, 0, 0), new SeBlock(AWAY, 5, 9, 5), 0, new SeRent(), 1));
            Homestead.SUBSET_AREA_CACHE.putOrUpdate(new SubsetArea(42, 10, "z", WORLD, new SeBlock(WORLD, 0, 0, -1), new SeBlock(WORLD, 5, 9, -5), 0, new SeRent(), 1));
            Homestead.SUBSET_AREA_CACHE.putOrUpdate(new SubsetArea(44, 10, "z2", WORLD, new SeBlock(WORLD, 0, 0, 16), new SeBlock(WORLD, 5, 9, 20), 0, new SeRent(), 1));
            Homestead.SUBSET_AREA_CACHE.putOrUpdate(new SubsetArea(43, 10, "over", WORLD, new SeBlock(WORLD, -40, 0, -40), new SeBlock(WORLD, 40, 9, 40), 0, new SeRent(), 1));
            ChunkManager.forceUnclaimChunk(10, chunk(0));
            assertEquals(x == 0, land.getLocation() == null, "home " + x);
            assertEquals(x != 0, Homestead.SUBSET_AREA_CACHE.containsKey(40L), "area " + x);
            assertEquals(Set.of(41L, 42L, 44L), new HashSet<>(Homestead.SUBSET_AREA_CACHE.keySet()).stream().filter(id -> id != 40).collect(java.util.stream.Collectors.toSet()));
        }
    }

    @Test
    void theHomeInAnotherChunkStays() {
        for (SeLocation home : List.of(new SeLocation(AWAY, 1, 64, 1, 0, 0), new SeLocation(WORLD, 1, 64, 16.5, 0, 0), new SeLocation(WORLD, 1, 64, -0.5, 0, 0))) {
            row(30, WORLD, 0);
            land.setLocation(home);
            ChunkManager.forceUnclaimChunk(10, chunk(0));
            assertSame(home, land.getStoredLocation());
        }
    }

    @Test
    void aChunkOfAnotherLandIsNotUnclaimed() {
        land(20);
        final Chunk row = row(30, WORLD, 1);
        land.setLocation(new SeLocation(WORLD, 16, 64, 0, 0, 0));
        assertChunkError(ChunkException.Reason.CHUNK_NOT_FOUND, () -> ChunkManager.forceUnclaimChunk(20, chunk(1)));
        assertChunkError(ChunkException.Reason.CHUNK_NOT_FOUND, () -> ChunkManager.unclaimChunk(20, chunk(1)));
        assertChunkError(ChunkException.Reason.CHUNK_NOT_FOUND, () -> ChunkManager.forceUnclaimChunk(10, chunk(2)));
        assertOneRow(row);
        assertNotNull(land.getLocation());
        Mockito.verify(world, Mockito.never()).removePluginChunkTicket(Mockito.anyInt(), Mockito.anyInt(), Mockito.any());
    }

    @Test
    void nothingIsAddedToALandThatIsDeleted() {
        final Land to = land(20);
        final Chunk row = row(30, WORLD, 1);
        to.closeBank();
        row.setLandId(20);
        assertOneRow(row);
        assertEquals(10, row.getLandId());
        assertFalse(ChunkManager.transferChunk(chunk(1), 10, 20));
        assertEquals(0, ChunkManager.mergeLands(10, 20));
        assertChunkError(ChunkException.Reason.LAND_NOT_FOUND, () -> ChunkManager.claimChunk(20, chunk(2)));
        assertOneRow(row);
        to.reopenBank(0);
        ChunkManager.claimChunk(20, chunk(2));
        assertTrue(ChunkManager.transferChunk(chunk(1), 10, 20));
        assertEquals(2, ChunkManager.mergeLands(20, 10));
    }

    @Test
    void aMergeIsOneStep() throws Exception {
        final Land to = land(20);
        row(30, WORLD, 1);
        row(31, WORLD, 2);
        waitsFor(Homestead.CHUNK_CACHE, () -> LandManager.mergeLands(land, to), () -> {
            assertEquals(2, ChunkManager.getChunksOfLand(10).size());
            assertFalse(land.isBankClosed());
        });
        assertEquals(2, ChunkManager.getChunksOfLand(20).size());
        assertNull(LandManager.findLand(10));

        final Land again = land(10);
        final Chunk row = row(32, WORLD, 3);
        MemberManager.addMemberToLand(player(2), again);
        // Between the rows nobody claims, unclaims or deletes.
        final Chunk spy = Mockito.spy(row);
        Homestead.CHUNK_CACHE.putOrUpdate(spy);
        Homestead.LAND_INDEXED_CHUNK_CACHE.removeFromLand(row, 10);
        Homestead.LAND_INDEXED_CHUNK_CACHE.add(spy);
        Mockito.doAnswer(call -> {
            assertTrue(Thread.holdsLock(Homestead.CHUNK_CACHE));
            assertTrue(again.isBankClosed());
            return call.callRealMethod();
        }).when(spy).setLandId(Mockito.anyLong());
        assertNull(LandManager.tryToMerge(again, to, owner.getUniqueId()));
        Mockito.verify(spy).setLandId(20);
        assertEquals(1, MemberManager.getMembersOfLand(20).size());
    }

    @Test
    void aMergeThatIsRefusedChangesNothing() throws Exception {
        storages();
        final Land to = land(20);
        final Chunk row = row(30, WORLD, 1);
        land.setBank(9);
        final UUID id = owner.getUniqueId();
        final List<java.util.concurrent.Callable<String>> refused = List.of(
                () -> LandManager.tryToMerge(land, to, new UUID(9, 9)),
                () -> LandManager.tryToMerge(land, land, id),
                () -> LandManager.tryToMerge(land, new Land(99, "x", id, 1), id),
                () -> LandManager.tryToMerge(new Land(99, "x", id, 1), to, id),
                () -> {
                    to.closeBank();
                    final String answer = LandManager.tryToMerge(land, to, id);
                    to.reopenBank(0);
                    return answer;
                },
                () -> {
                    land.closeBank();
                    final String answer = LandManager.tryToMerge(land, to, id);
                    land.reopenBank(9);
                    return answer;
                });
        for (java.util.concurrent.Callable<String> each : refused) {
            StorageManager.createStorage(10, 9);
            assertEquals("commands.mergeaccept.requesting_land_not_found", each.call());
            assertSame(land, LandManager.findLand(10));
            assertOneRow(row);
            assertEquals(10, row.getLandId());
            assertEquals(9, land.getBank());
            assertFalse(land.isBankClosed());
            assertTrue(StorageManager.hasStorage(10));
        }
        // Something is in the storage.
        final me.tayebyassine.homestead.storage.SharedStorage storage = StorageManager.getStorage(10);
        final org.bukkit.inventory.ItemStack item = Mockito.mock(org.bukkit.inventory.ItemStack.class);
        Mockito.when(item.getType()).thenReturn(org.bukkit.Material.STONE);
        Mockito.when(item.clone()).thenReturn(item);
        storage.setItem(1, item);
        assertEquals("commands.mergeaccept.other_storage_not_empty", LandManager.tryToMerge(land, to, id));
        assertEquals(9, land.getBank());
        assertFalse(land.isBankClosed());
        assertOneRow(row);
        assertSame(storage, StorageManager.getStorage(10));
        storage.setItem(1, null);
        assertNull(LandManager.tryToMerge(land, to, id));
        assertFalse(StorageManager.hasStorage(10));
        assertEquals(20, row.getLandId());
        assertEquals(9, to.getBank());
    }

    @Test
    void theAnswerOfAMergeIsTold() {
        MergeLandRequest.newMergeRequest(land(20), land);
        try (MockedStatic<LandManager> lands = Mockito.mockStatic(LandManager.class, Mockito.CALLS_REAL_METHODS)) {
            lands.when(() -> LandManager.tryToMerge(Mockito.any(), Mockito.any(), Mockito.any())).thenReturn("commands.mergeaccept.other_storage_not_empty");
            assertEquals(List.of("commands.mergeaccept.other_storage_not_empty"), command(new MergeAcceptLandSubCmd(), owner));
        }
    }

    @Test
    void aMergeAndADeletionLeaveNoChunkWithoutALand() throws Exception {
        for (boolean source : new boolean[]{true, false}) {
            final AtomicReference<Land> from = new AtomicReference<>();
            final AtomicReference<Land> to = new AtomicReference<>();
            final Runnable fill = () -> {
                from.set(land(10));
                to.set(land(20));
                for (int i = 0; i < 10; i++) row(30 + i, WORLD, i);
            };
            fill.run();
            together(3, 700, (thread, round) -> {
                if (thread == 0) LandManager.mergeLands(from.get(), to.get());
                else if (thread == 1) LandManager.deleteLand(source ? 10 : 20);
                else {
                    try {
                        ChunkManager.claimChunk(source ? 10 : 20, chunk(50));
                    } catch (ChunkException ignored) {
                    }
                }
            }, () -> {
                for (Chunk row : ChunkManager.getAll()) assertNotNull(LandManager.findLand(row.getLandId()), "row of no land");
                ChunkManager.getAll().forEach(row -> ChunkManager.forceUnclaimChunk(row.getLandId(), chunk(row.getX())));
                Homestead.LAND_CACHE.clear();
                assertTrue(ChunkManager.getAll().isEmpty());
                fill.run();
            });
            ChunkManager.getAll().forEach(row -> ChunkManager.undoClaim(row.getLandId(), chunk(row.getX())));
        }
    }

    /** Runs a chunk operation and checks why it failed. */
    private static ChunkException assertChunkError(ChunkException.Reason reason, org.junit.jupiter.api.function.Executable operation) {
        final ChunkException error = assertThrows(ChunkException.class, operation);
        assertEquals(reason, error.getReason());
        return error;
    }

    /** The way of the upkeep and of a deletion. */
    private static void forceUnclaim(Land land, Chunk row) {
        try {
            final java.lang.reflect.Method method = ChunkManager.class.getDeclaredMethod("forceUnclaimChunk", Land.class, Chunk.class);
            method.setAccessible(true);
            method.invoke(null, land, row);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void onlyTheOneWhoRemovedTheRowReleasesTheChunk() throws Exception {
        final ConfigFile config = Resources.get(ResourceType.Config);
        Mockito.when(config.regenerateChunksWithFAWE()).thenReturn(true);
        final List<Runnable> later = new ArrayList<>();
        Mockito.doAnswer(call -> {
            later.add(call.getArgument(0));
            return null;
        }).when(Homestead.getInstance()).runAsyncTask(Mockito.any());
        land.setLocation(new SeLocation(WORLD, 16.5, 64, 0.5, 0, 0));
        try (MockedStatic<FastAsyncWorldEditAPI> fawe = Mockito.mockStatic(FastAsyncWorldEditAPI.class)) {
            // Somebody removed the row before, and somebody else claimed the chunk.
            final Chunk row = row(30, WORLD, 1);
            assertTrue(ChunkManager.undoClaim(10, chunk(1)));
            land(20);
            ChunkManager.claimChunk(20, chunk(1));
            forceUnclaim(land, row);
            assertChunkError(ChunkException.Reason.CHUNK_NOT_FOUND, () -> ChunkManager.forceUnclaimChunk(land, chunk(1)));
            assertChunkError(ChunkException.Reason.CHUNK_NOT_FOUND, () -> ChunkManager.unclaimChunk(land, chunk(1)));

            // Moved into another land at the same moment.
            final Chunk moved = row(31, WORLD, 2);
            waitsFor(Homestead.CHUNK_CACHE, () -> forceUnclaim(land, moved), () -> moved.setLandId(20));
            assertSame(moved, ChunkManager.findChunk(WORLD, 2, 0));
            assertEquals(20, moved.getLandId());

            Mockito.verify(world, Mockito.never()).removePluginChunkTicket(Mockito.anyInt(), Mockito.anyInt(), Mockito.any());
            assertNotNull(land.getLocation());
            assertTrue(later.isEmpty());

            // Really unclaimed. Claimed again before the regeneration: not regenerated.
            forceUnclaim(LandManager.findLand(20), moved);
            Mockito.verify(world).removePluginChunkTicket(2, 0, Homestead.getInstance());
            ChunkManager.claimChunk(20, chunk(2));
            later.forEach(Runnable::run);
            fawe.verifyNoInteractions();
            assertTrue(ChunkManager.undoClaim(20, chunk(2)));
            later.forEach(Runnable::run);
            fawe.verify(() -> FastAsyncWorldEditAPI.regenerateChunk(world, 2, 0));
            LandManager.deleteLand(20);
            later.clear();
            row(33, WORLD, 5);
            LandManager.deleteLand(10);
            later.forEach(Runnable::run);
            fawe.verify(() -> FastAsyncWorldEditAPI.regenerateChunk(world, 5, 0));
        }
        Mockito.verify(world, Mockito.never()).getChunkAt(Mockito.anyInt(), Mockito.anyInt());
    }

    @Test
    void ticketsAreReleasedOnTheServerThread() {
        Mockito.when(org.bukkit.Bukkit.getServer().isPrimaryThread()).thenReturn(false);
        final List<Runnable> later = new ArrayList<>();
        final List<org.bukkit.Location> where = new ArrayList<>();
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
        ChunkManager.claimChunk(10, chunk(3));
        later.forEach(Runnable::run);
        Mockito.verify(world).removePluginChunkTicket(4, 0, Homestead.getInstance());
        Mockito.verify(world, Mockito.never()).removePluginChunkTicket(Mockito.eq(3), Mockito.anyInt(), Mockito.any());
        Mockito.verify(world, Mockito.never()).getChunkAt(Mockito.anyInt(), Mockito.anyInt());
    }

    @Test
    void theDepositsOfADeletedLandComeBack() {
        economy();
        final Player renter = player(2);
        final UUID id = renter.getUniqueId();
        final UUID unknown = new UUID(5, 5);
        Mockito.when(Homestead.getInstance().getOfflinePlayerSync(id)).thenReturn(renter);
        Mockito.when(Homestead.getInstance().getOfflinePlayerSync(unknown)).thenReturn(null);
        land.setRent(new SeRent(id, 1000, 1, 2, 30, 5));
        Homestead.SUBSET_AREA_CACHE.putOrUpdate(new SubsetArea(40, 10, "a", WORLD, new SeBlock(WORLD, 0, 0, 0), new SeBlock(WORLD, 5, 9, 5), 0, new SeRent(id, 1000, 1, 2, 4, 5), 1));
        Homestead.SUBSET_AREA_CACHE.putOrUpdate(new SubsetArea(41, 10, "b", WORLD, new SeBlock(WORLD, 0, 0, 0), new SeBlock(WORLD, 5, 9, 5), 0, new SeRent(unknown, 1000, 1, 2, 7, 5), 1));
        LandManager.deleteLand(10);
        LandManager.deleteLand(10);
        assertEquals(34, balances.get(id));
        assertEquals(7, OwedMoney.get(unknown));
        assertTrue(Homestead.SUBSET_AREA_CACHE.isEmpty());
    }

    @Test
    void aStorageIsMadeOnceWhenTwoAskAtTheSameTime() throws Exception {
        storages();
        final me.tayebyassine.homestead.storage.SharedStorage[] second = new me.tayebyassine.homestead.storage.SharedStorage[1];
        final Thread[] other = new Thread[1];
        final me.tayebyassine.homestead.storage.SharedStorage first;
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
        try (MockedStatic<SelectedLandSession> target = Mockito.mockStatic(SelectedLandSession.class)) {
            target.when(() -> SelectedLandSession.has(owner)).thenAnswer(call -> {
                assertFalse(StorageManager.hasStorage(10));
                StorageManager.createStorage(10, 9);
                return false;
            });
            LandManager.deleteLand(10);
        }
        assertFalse(StorageManager.hasStorage(10));
    }

    @Test
    void theDeletionEndsWhenATargetIsLostMeanwhile() {
        Mockito.doReturn(List.of(owner)).when(org.bukkit.Bukkit.getServer()).getOnlinePlayers();
        try (MockedStatic<SelectedLandSession> target = Mockito.mockStatic(SelectedLandSession.class)) {
            target.when(() -> SelectedLandSession.has(owner)).thenReturn(true);
            LandManager.deleteLand(10);
            assertNull(LandManager.findLand(10));
            land(10);
            target.when(() -> SelectedLandSession.get(owner)).thenReturn(Homestead.LAND_CACHE.get(10L));
            LandManager.deleteLand(10);
            target.verify(() -> SelectedLandSession.randomize(owner));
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
        final java.lang.reflect.Field all = StorageManager.class.getDeclaredField("STORAGES");
        all.setAccessible(true);
        ((Map<?, ?>) all.get(null)).clear();
        StorageManager.init();
        return folder.resolve("storages.yml");
    }

    @AfterEach
    void closeStorages() throws Exception {
        final java.lang.reflect.Field config = StorageManager.class.getDeclaredField("storageConfig");
        config.setAccessible(true);
        config.set(null, null);
    }

    private static Set<String> stored(Path file) {
        final org.bukkit.configuration.ConfigurationSection section = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(file.toFile()).getConfigurationSection("storages");
        return section == null ? Set.of() : section.getKeys(false);
    }

    @Test
    void storagesAreSavedByOneThreadAtATime() throws Exception {
        final Path file = storages();
        final List<String> errors = Collections.synchronizedList(new ArrayList<>());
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
        final Path file = storages();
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
        final Path file = storages();
        together(2, 60, (thread, round) -> {
            StorageManager.createStorage(5000 + thread, 9);
            if (thread == 0) StorageManager.saveStorage(5001);
            else StorageManager.deleteStorage(5001);
        }, () -> assertEquals(Set.of("5000"), stored(file)));

        // Asked for during the deletion: a new one, without the old items.
        for (int i = 0; i < 60; i++) {
            StorageManager.createStorage(5001, 18);
            StorageManager.saveStorage(5001);
            final Thread thread = new Thread(() -> StorageManager.deleteStorage(5001));
            thread.start();
            final long until = System.nanoTime() + 5_000_000_000L;
            while (StorageManager.getStorage(5001).getSize() == 18 && System.nanoTime() < until) Thread.onSpinWait();
            thread.join(10_000);
            assertEquals(StorageManager.getExistingStorage(5001).getSize(), StorageManager.getStorage(5001).getSize());
            assertNotEquals(18, StorageManager.getStorage(5001).getSize());
            StorageManager.deleteStorage(5001);
        }
    }

    @Test
    void storagesWaitForASave() throws Exception {
        final Path file = storages();
        final Object lock = field(null, StorageManager.class, "SAVE_LOCK");
        StorageManager.createStorage(1, 9);
        waitsFor(lock, () -> StorageManager.getStorage(2), () -> { });
        waitsFor(lock, () -> StorageManager.hasStorage(3), () -> { });
        // The contents are put together under the lock, too.
        final me.tayebyassine.homestead.storage.SharedStorage storage = Mockito.mock(me.tayebyassine.homestead.storage.SharedStorage.class);
        Mockito.when(storage.serialize()).thenReturn("x");
        final @SuppressWarnings("unchecked") Map<Long, Object> all = (Map<Long, Object>) field(null, StorageManager.class, "STORAGES");
        all.put(4L, storage);
        waitsFor(lock, StorageManager::saveAll, () -> Mockito.verify(storage, Mockito.never()).serialize());
        all.clear();
        assertTrue(stored(file).contains("4"));
    }

    private static Object field(Object of, Class<?> type, String name) throws Exception {
        final java.lang.reflect.Field field = type.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(of);
    }

    @Test
    void whatSeveralThreadsUseIsConcurrent() throws Exception {
        final PlayerAutoClaimListener listener = new PlayerAutoClaimListener();
        final Map<String, Object> all = new LinkedHashMap<>();
        all.put("auto claim", AutoClaimSession.SESSIONS);
        all.put("chat", PrivateChatSession.SESSIONS);
        all.put("target", SelectedLandSession.SESSIONS);
        for (String name : List.of("PLAYER_MENUS", "CLICK_COOLDOWNS", "CLICK_TIMESTAMPS", "BAN_EXPIRY")) {
            all.put(name, field(null, InventoryManager.class, name));
        }
        for (String name : List.of("lastChunks", "lastClaimAttempt")) all.put(name, field(listener, PlayerAutoClaimListener.class, name));
        for (String name : List.of("DELETE_CONFIRM_LAND", "DELETE_CONFIRM_TIME")) all.put(name, field(null, MiscellaneousSettingsMenu.class, name));
        all.put("icons", field(null, MapIcon.class, "ICONS"));
        all.put("command cooldown", field(null, CommandsCooldownListener.class, "COOLDOWN"));
        all.put("kill cooldown", field(null, EntityDeathListener.class, "COOLDOWN"));
        all.put("claim fly", ClaimFlySession.SESSIONS);
        all.put("war", field(new War("w", List.of()), War.class, "landIds"));
        all.forEach((name, value) -> assertTrue(value.getClass().getName().startsWith("java.util.concurrent."), name + " " + value.getClass()));
        assertTrue(java.lang.reflect.Modifier.isVolatile(MapIcon.class.getDeclaredField("DEFAULT_ICON").getModifiers()));
        assertTrue(java.lang.reflect.Modifier.isVolatile(War.class.getDeclaredField("landIds").getModifiers()));
    }

    @Test
    void aPlayerWhoLeftIsForgotten() throws Exception {
        final Player other = player(2);
        final org.bukkit.persistence.PersistentDataContainer data = Mockito.mock(org.bukkit.persistence.PersistentDataContainer.class);
        Mockito.when(owner.getPersistentDataContainer()).thenReturn(data);
        final PlayerAutoClaimListener listener = new PlayerAutoClaimListener();
        final Location location = Mockito.mock(Location.class);
        final org.bukkit.Chunk chunk = chunk(1);
        Mockito.when(location.getChunk()).thenReturn(chunk);
        final Map<?, ?>[] maps = {(Map<?, ?>) field(listener, PlayerAutoClaimListener.class, "lastChunks"),
                (Map<?, ?>) field(listener, PlayerAutoClaimListener.class, "lastClaimAttempt"),
                SelectedLandSession.SESSIONS, (Map<?, ?>) field(null, InventoryManager.class, "PLAYER_MENUS"),
                (Map<?, ?>) field(null, InventoryManager.class, "CLICK_COOLDOWNS"),
                (Map<?, ?>) field(null, InventoryManager.class, "CLICK_TIMESTAMPS"),
                (Map<?, ?>) field(null, MiscellaneousSettingsMenu.class, "DELETE_CONFIRM_LAND"),
                (Map<?, ?>) field(null, MiscellaneousSettingsMenu.class, "DELETE_CONFIRM_TIME")};
        for (Map<?, ?> map : maps) map.clear();
        for (Player player : List.of(owner, other)) {
            AutoClaimSession.newSession(player);
            PrivateChatSession.newSession(player);
            final PlayerMoveEvent move = Mockito.mock(PlayerMoveEvent.class);
            Mockito.when(move.getPlayer()).thenReturn(player);
            Mockito.when(player.getLocation()).thenReturn(location);
            Database.setExportFailing(true);
            listener.onPlayerMove(move);
            Database.setExportFailing(false);
            SelectedLandSession.SESSIONS.put(player.getUniqueId(), 10L);
            InventoryManager.register(player, Mockito.mock(me.tayebyassine.homestead.gui.Menu.class));
            InventoryManager.updateCooldown(player);
            InventoryManager.recordAndCheckClick(player);
            for (Object map : new Object[]{maps[6], maps[7]}) {
                final @SuppressWarnings("unchecked") Map<UUID, Long> longs = (Map<UUID, Long>) map;
                longs.put(player.getUniqueId(), 1L);
            }
        }
        final PlayerQuitEvent quit = Mockito.mock(PlayerQuitEvent.class);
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
        final var listener = new me.tayebyassine.homestead.listeners.selection.SelectionToolListener();
        final Map sessions = (Map) field(null, listener.getClass(), "SESSIONS");
        final Map tasks = (Map) field(null, listener.getClass(), "TASKS");
        final Set<UUID> cooldown = (Set<UUID>) field(null, listener.getClass(), "COOLDOWN");
        final var selection = Mockito.mock(me.tayebyassine.homestead.listeners.selection.SelectionToolListener.Selection.class);
        final var task = Mockito.mock(me.tayebyassine.homestead.utility.thread.TaskHandle.class);
        final UUID id = owner.getUniqueId(), other = new UUID(0, 99);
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
        final org.bukkit.plugin.PluginManager plugins = Mockito.mock(org.bukkit.plugin.PluginManager.class);
        Mockito.when(org.bukkit.Bukkit.getServer().getPluginManager()).thenReturn(plugins);
        final org.bukkit.Server server = org.bukkit.Bukkit.getServer();
        Mockito.when(Homestead.getInstance().getServer()).thenReturn(server);
        final java.lang.reflect.Method register = Homestead.class.getDeclaredMethod("registerEvents");
        register.setAccessible(true);
        register.invoke(Homestead.getInstance());
        Mockito.verify(plugins).registerEvents(Mockito.any(SessionQuitListener.class), Mockito.any());
        Mockito.verify(plugins).registerEvents(Mockito.any(PlayerAutoClaimListener.class), Mockito.any());
    }

    @Test
    void aTargetCanBeTakenAway() {
        Homestead.LAND_CACHE.clear();
        SelectedLandSession.SESSIONS.put(owner.getUniqueId(), 10L);
        SelectedLandSession.randomize(owner);
        assertFalse(SelectedLandSession.SESSIONS.containsKey(owner.getUniqueId()));
        assertNull(SelectedLandSession.get(owner));
    }

    @Test
    @SuppressWarnings("unchecked")
    void clicksOfSeveralThreadsAreAllCounted() throws Exception {
        final Map<Player, List<Long>> clicks = (Map<Player, List<Long>>) field(null, InventoryManager.class, "CLICK_TIMESTAMPS");
        clicks.clear();
        final AtomicReference<Player> player = new AtomicReference<>(player(3));
        final java.util.concurrent.atomic.AtomicLong started = new java.util.concurrent.atomic.AtomicLong(System.currentTimeMillis());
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
        final Map<Player, Long> bans = (Map<Player, Long>) field(null, InventoryManager.class, "BAN_EXPIRY");
        final Player past = player(4);
        bans.put(past, 1L);
        bans.put(owner, Long.MAX_VALUE);
        InventoryManager.forget(owner);
        assertFalse(bans.containsKey(past));
        assertTrue(InventoryManager.isBanned(owner));
        bans.clear();
    }

    @Test
    void theLandsOfAWarAreOneList() throws Exception {
        final War war = new War("w", List.of(1L, 2L));
        together(THREADS, ROUNDS, (thread, round) -> {
            war.addLandId(100 + round);
            if (thread == 0) war.setLandIds(List.of(1L, 2L));
            else assertTrue(war.getLandIds().containsAll(List.of(1L, 2L)));
        }, () -> {
            assertEquals(war.getLandIds().size(), new HashSet<>(war.getLandIds()).size());
            war.setLandIds(List.of(1L, 2L));
        });
        together(2, ROUNDS, (thread, round) -> {
            if (thread == 0) war.removeLandId(1);
            else if (thread == 1) war.getWinner();
        }, () -> war.setLandIds(List.of(1L)));
    }

    @Test
    void anIconThatCannotBeLoadedIsNotStored() throws Exception {
        final ConfigFile config = Resources.get(ResourceType.Config);
        Mockito.when(config.getDynamicMapsIconKeys()).thenReturn(List.of("home"));
        // No address at all.
        Mockito.when(config.getDynamicMapsIconValue("home")).thenReturn("none");
        MapIcon.downloadAllIcons();
        assertTrue(((Map<?, ?>) field(null, MapIcon.class, "ICONS")).isEmpty());
        assertNull(MapIcon.getIconBufferedImage("home"));
    }
}
