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
            RegionManager.payBankToOwner(region);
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
        RegionManager.mergeRegions(region, to);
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
                id -> LevelManager.setLevel(id, 1), id -> LevelManager.grantLevels(id, 1), id -> LevelManager.resetLevel(id));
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
}
