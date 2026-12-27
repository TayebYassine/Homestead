package me.tayebyassine.homestead;

import me.tayebyassine.homestead.borders.ChunkBorder;
import me.tayebyassine.homestead.commands.standard.ClaimCommand;
import me.tayebyassine.homestead.commands.standard.UnclaimCommand;
import me.tayebyassine.homestead.commands.standard.subcommands.DeleteLandSubCmd;
import me.tayebyassine.homestead.commands.standard.subcommands.DepositBankSubCmd;
import me.tayebyassine.homestead.commands.standard.subcommands.WithdrawBankSubCmd;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.exceptions.ChunkException;
import me.tayebyassine.homestead.events.MemberTaxes;
import me.tayebyassine.homestead.events.LandRent;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.menus.land.AllLandsMenu;
import me.tayebyassine.homestead.gui.menus.land.ClaimedChunksMenu;
import me.tayebyassine.homestead.gui.menus.land.MiscellaneousSettingsMenu;
import me.tayebyassine.homestead.gui.menus.rent.RentConfigMenu;
import me.tayebyassine.homestead.gui.menus.rent.RentConfirmationMenu;
import me.tayebyassine.homestead.integrations.vault.EconomyProvider;
import me.tayebyassine.homestead.listeners.player.PlayerAutoClaimListener;
import me.tayebyassine.homestead.listeners.player.PlayerDeathListener;
import me.tayebyassine.homestead.listeners.signs.CustomSignsListener;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Chunk;
import me.tayebyassine.homestead.database.models.Member;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.database.models.War;
import me.tayebyassine.homestead.database.models.serialize.SeBlock;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.AutoClaimSession;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.chunk.PersistentChunkTicket;
import me.tayebyassine.homestead.utility.limit.Limits;
import me.tayebyassine.homestead.utility.player.DelayedTeleport;
import me.tayebyassine.homestead.utility.player.OwedMoney;
import me.tayebyassine.homestead.utility.player.PlayerBank;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import me.tayebyassine.homestead.utility.thread.TaskHandle;
import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.OfflinePlayer;
import org.bukkit.block.Block;
import org.bukkit.block.Sign;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.persistence.PersistentDataContainer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedConstruction;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.io.File;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.*;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.*;

/** Money is neither made nor lost, whatever happens between the question and the payment. */
class MoneyTest extends LandFixture {

    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private final List<String> said = new ArrayList<>();
    private final Map<UUID, Double> balances = new HashMap<>();
    /** Runs once, after the next question for a balance. */
    private Runnable afterQuestion;
    /** The land must not change hands or renters during a payment. */
    private Object held;
    /** What the economy does with deposits: it pays, refuses or throws. */
    private String economyDoes;
    private LandsFile config;
    private EconomyProvider economy;

    @BeforeEach
    void start() {
        config = Resources.get(ResourceType.Lands);
        fake(Cooldown.class);
        fake(PlayerSound.class);
        fake(ChunkBorder.class);
        fake(PersistentChunkTicket.class);
        fake(me.tayebyassine.homestead.managers.LogManager.class);
        fake(Formatter.class);
        final MockedStatic<Limits> limits = fake(Limits.class);
        limits.when(() -> Limits.getLandLimit(Mockito.any(), Mockito.any())).thenReturn(1000);
        for (Player player : List.of(owner, friend, stranger, visitor)) {
            final UUID id = player.getUniqueId();
            Mockito.when(Homestead.getInstance().getOfflinePlayerSync(id)).thenReturn(player);
            Mockito.when(player.getKiller()).thenReturn(null);
            Mockito.when(player.hasPermission(Mockito.anyString())).thenAnswer(call -> !call.getArgument(0).equals("homestead.operator"));
        }
        messages.when(() -> Messages.send(Mockito.any(Player.class), Mockito.anyString())).thenAnswer(call -> said.add(call.getArgument(1)));
        messages.when(() -> Messages.send(Mockito.any(Player.class), Mockito.anyString(), Mockito.any(Object[].class)))
                .thenAnswer(call -> said.add(call.getArgument(1)));
        economy = Mockito.mock(EconomyProvider.class);
        Mockito.when(Homestead.VAULT.getEconomy()).thenReturn(economy);
        Mockito.when(economy.getBalance(Mockito.any())).thenAnswer(call -> {
            final double seen = balance(call.getArgument(0));
            final Runnable then = afterQuestion;
            afterQuestion = null;
            if (then != null) then.run();
            return seen;
        });
        Mockito.when(economy.deposit(Mockito.any(), Mockito.anyDouble())).thenAnswer(call -> pay(call.getArgument(0), call.getArgument(1)));
        Mockito.when(economy.withdraw(Mockito.any(), Mockito.anyDouble())).thenAnswer(call -> pay(call.getArgument(0), -call.getArgument(1, Double.class)));
        SelectedLandSession.SESSIONS.clear();
        SelectedLandSession.set(owner, land);
    }

    @AfterEach
    void stop() {
        AutoClaimSession.SESSIONS.clear();
        SelectedLandSession.SESSIONS.clear();
        DelayedTeleport.tasks.clear();
        DelayedTeleport.initialLocations.clear();
        statics.forEach(MockedStatic::close);
    }

    private <T> MockedStatic<T> fake(Class<T> type) {
        final MockedStatic<T> mock = Mockito.mockStatic(type);
        statics.add(mock);
        return mock;
    }

    private double balance(OfflinePlayer player) {
        return balances.getOrDefault(player.getUniqueId(), 0d);
    }

    private boolean pay(OfflinePlayer player, double amount) {
        if (amount > 0 && "refuse".equals(economyDoes)) return false;
        if (amount > 0 && "throw".equals(economyDoes)) throw new IllegalStateException("test");
        if (held != null && amount < 0) assertTrue(Thread.holdsLock(held), "paid without the land");
        if (balance(player) + amount < 0) return false;
        balances.merge(player.getUniqueId(), amount, Double::sum);
        return true;
    }

    private void has(Player player, double amount) {
        balances.put(player.getUniqueId(), amount);
    }

    /** The player spends everything elsewhere, right after he was asked. */
    private void spends(Player player) {
        afterQuestion = () -> balances.remove(player.getUniqueId());
    }

    private void onEvent(Consumer<Event> listener) {
        final org.bukkit.plugin.PluginManager events = Bukkit.getServer().getPluginManager();
        Mockito.doAnswer(call -> {
            listener.accept(call.getArgument(0));
            return null;
        }).when(events).callEvent(Mockito.any());
    }

    @Test
    void aWithdrawalSaysWhetherItWasPaid() {
        has(owner, 10);
        assertTrue(PlayerBank.withdraw(owner, 4));
        assertFalse(PlayerBank.withdraw(owner, 7));
        Mockito.clearInvocations(economy);
        for (double free : new double[]{0, -1, Double.NEGATIVE_INFINITY}) assertTrue(PlayerBank.withdraw(owner, free));
        for (double bad : new double[]{Double.NaN, Double.POSITIVE_INFINITY}) assertFalse(PlayerBank.withdraw(owner, bad));
        Mockito.when(Homestead.VAULT.isEconomyReady()).thenReturn(false);
        assertFalse(PlayerBank.withdraw(owner, 1));
        assertTrue(PlayerBank.withdraw(owner, 0));
        Mockito.verifyNoInteractions(economy);
        assertEquals(6, balance(owner));
    }

    @Test
    void aDepositThatWasNotPaidIsNone() {
        has(owner, 100);
        spends(owner);
        new DepositBankSubCmd().onExecution(owner, new String[]{"40"});
        assertEquals(List.of("commands.deposit.insufficient_funds"), said);
        assertEquals(0, land.getBank());
        has(owner, 100);
        new DepositBankSubCmd().onExecution(owner, new String[]{"40"});
        assertEquals(40, land.getBank());
        assertEquals(60, balance(owner));
    }

    @Test
    void taxesThatWereNotPaidAreNone() {
        Homestead.MEMBER_CACHE.remove(10000L + visitor.getUniqueId().getLeastSignificantBits());
        final Member row = MemberManager.getMemberOfLand(10, friend);
        row.setTaxesAt(1);
        land.setTaxes(10);
        has(friend, 50);
        MemberTaxes.trigger();
        assertEquals(10, land.getBank());
        assertEquals(40, balance(friend));
        row.setTaxesAt(1);
        spends(friend);
        MemberTaxes.trigger();
        assertEquals(10, land.getBank());
        assertFalse(MemberManager.isMemberOfLand(land, friend), "as one who cannot pay");
    }

    @Test
    void aTeleportThatWasNotPaidIsNone() {
        Mockito.when(config.isDelayedTeleportEnabled()).thenReturn(true);
        Mockito.when(config.getDelayedTeleportPrice()).thenReturn(5.0);
        final TaskHandle task = Mockito.mock(TaskHandle.class);
        Mockito.doAnswer(call -> {
            call.getArgument(1, Runnable.class).run();
            return task;
        }).when(Homestead.getInstance()).runPlayerTaskLater(Mockito.any(), Mockito.any(), Mockito.anyInt());
        Mockito.when(owner.getLocation()).thenAnswer(call -> at(OWN));
        has(owner, 10);
        spends(owner);
        new DelayedTeleport(owner, at(SECOND));
        assertTrue(said.contains("common.teleport_error_cannot_pay"));
        assertFalse(said.contains("common.teleport_success"));
        DelayedTeleport.tasks.clear();
        has(owner, 10);
        new DelayedTeleport(owner, at(SECOND));
        assertTrue(said.contains("common.teleport_success"));
        assertEquals(5, balance(owner));
        said.clear();
        DelayedTeleport.tasks.clear();
        Mockito.when(config.getDelayedTeleportPrice()).thenReturn(0.0);
        has(owner, -1);
        new DelayedTeleport(owner, at(SECOND));
        assertTrue(said.contains("common.teleport_success"), "nothing to pay");
    }

    private void claims() {
        said.clear();
        Mockito.when(owner.getLocation()).thenAnswer(call -> at(FREE));
        Mockito.when(world.getChunkAt(Mockito.anyInt(), Mockito.anyInt(), Mockito.anyBoolean())).thenAnswer(call -> chunk(call.getArgument(0)));
        new ClaimCommand().onDefaultExecution(owner, new String[0]);
    }

    private void autoClaims() {
        said.clear();
        AutoClaimSession.newSession(owner);
        Mockito.when(owner.getLocation()).thenAnswer(call -> at(FREE));
        final PlayerMoveEvent move = Mockito.mock(PlayerMoveEvent.class);
        Mockito.when(move.getPlayer()).thenReturn(owner);
        new PlayerAutoClaimListener().onPlayerMove(move);
    }

    @Test
    void aClaimThatWasNotPaidIsNone() {
        Mockito.when(config.getChunkPrice()).thenReturn(5.0);
        Mockito.when(Resources.<ConfigFile>get(ResourceType.Config).regenerateChunksWithFAWE()).thenReturn(true);
        for (Runnable claim : List.<Runnable>of(this::claims, this::autoClaims)) {
            has(owner, 8);
            spends(owner);
            claim.run();
            assertEquals(List.of("commands.claim.cannot_afford"), said);
            assertFalse(ChunkManager.isChunkClaimed(chunk(FREE)));
            Mockito.verify(Homestead.getInstance(), Mockito.never().description("what stands there stays")).runAsyncTask(Mockito.any());
            has(owner, 8);
            claim.run();
            assertTrue(ChunkManager.isChunkClaimedByLand(10, chunk(FREE)));
            assertEquals(3, balance(owner));
            assertTrue(ChunkManager.undoClaim(10, chunk(FREE)));
        }
    }

    @Test
    void aClaimIsUndoneOnceAndByItsLand() {
        Mockito.when(Resources.<ConfigFile>get(ResourceType.Config).regenerateChunksWithFAWE()).thenReturn(true);
        assertFalse(ChunkManager.undoClaim(12, chunk(OWN)));
        assertFalse(ChunkManager.undoClaim(10, chunk(FREE)));
        assertChunkError(ChunkException.Reason.CHUNK_NOT_FOUND, () -> ChunkManager.forceUnclaimChunk(neighbour, chunk(OWN)));
        Mockito.verify(Homestead.getInstance(), Mockito.never().description("the land of another land")).runAsyncTask(Mockito.any());
        assertTrue(ChunkManager.isChunkClaimedByLand(10, chunk(OWN)));
        ChunkManager.forceUnclaimChunk(land, chunk(OWN));
        Mockito.verify(Homestead.getInstance()).runAsyncTask(Mockito.any());
        assertChunkError(ChunkException.Reason.CHUNK_NOT_FOUND, () -> ChunkManager.forceUnclaimChunk(land, chunk(OWN)));
        assertFalse(ChunkManager.undoClaim(10, chunk(OWN)));

        // Two threads have found the row.
        ChunkManager.claimChunk(land, chunk(FREE));
        final Chunk row = ChunkManager.findChunk(chunk(FREE));
        assertTrue(ChunkManager.undoClaim(10, chunk(FREE)));
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(row);
        assertFalse(ChunkManager.undoClaim(10, chunk(FREE)));
        Homestead.POSITION_INDEXED_CHUNK_CACHE.remove(row);
    }

    private void unclaims() {
        Mockito.when(owner.getLocation()).thenAnswer(call -> at(OWN));
        new UnclaimCommand().onDefaultExecution(owner, new String[0]);
    }

    private void unclaimsInMenu() {
        Mockito.doReturn(null).when(Homestead.getInstance()).runPlayerTask(Mockito.any(), Mockito.any());
        Mockito.doAnswer(call -> {
            call.getArgument(1, Runnable.class).run();
            return null;
        }).when(Homestead.getInstance()).runLocationTask(Mockito.any(), Mockito.any());
        try {
            final Method method = ClaimedChunksMenu.class.getDeclaredMethod("handleUnclaim", Player.class, Land.class, Chunk.class, PaginationMenu.ClickContext.class);
            method.setAccessible(true);
            method.invoke(Mockito.mock(ClaimedChunksMenu.class, Mockito.CALLS_REAL_METHODS), owner, land,
                    new Chunk(110, 10, WORLD, OWN, 0, 1, false), Mockito.mock(PaginationMenu.ClickContext.class));
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void aChunkIsPaidBackOnce() {
        Mockito.when(config.getChunkPrice()).thenReturn(5.0);
        boolean told = false;
        for (Runnable unclaim : List.<Runnable>of(this::unclaims, this::unclaimsInMenu)) {
            balances.clear();
            said.clear();
            // Another member gives up the same chunk at the same moment, and one more of the land.
            onEvent(event -> {
                assertTrue(ChunkManager.undoClaim(10, chunk(OWN)));
                assertTrue(ChunkManager.undoClaim(10, chunk(FREE2)));
            });
            ChunkManager.claimChunk(land, chunk(FREE2));
            if (!ChunkManager.isChunkClaimed(chunk(OWN))) ChunkManager.claimChunk(land, chunk(OWN));
            unclaim.run();
            assertEquals(0, balance(owner));
            assertFalse(said.contains("commands.unclaim.chunk_unclaimed"));
            assertTrue(said.isEmpty() || said.equals(List.of("commands.unclaim.chunk_not_claimed")), said.toString());
            told |= !said.isEmpty();
            onEvent(event -> { });
            ChunkManager.claimChunk(land, chunk(OWN));
            unclaim.run();
            assertEquals(5, balance(owner));
            assertFalse(ChunkManager.isChunkClaimed(chunk(OWN)));
        }
        assertTrue(told, "the command says why");
    }

    @Test
    void whoIsSecondIsToldThatNobodyHasTheChunk() {
        Mockito.when(owner.getLocation()).thenAnswer(call -> at(OWN));
        try (MockedStatic<ChunkManager> chunks = Mockito.mockStatic(ChunkManager.class, Mockito.CALLS_REAL_METHODS)) {
            chunks.when(() -> ChunkManager.forceUnclaimChunk(Mockito.any(Land.class), Mockito.any()))
                    .thenThrow(new ChunkException(ChunkException.Reason.CHUNK_NOT_FOUND));
            new me.tayebyassine.homestead.commands.operator.ForceUnclaimCommand().onDefaultExecution(owner, new String[0]);
            assertEquals(List.of("commands.op_forceunclaim.chunk_not_claimed"), said);
        }
    }

    // ---- sale ----

    private Block sellSign() {
        Mockito.when(config.getBoolean("selling.enabled")).thenReturn(true);
        final Block block = block(OWN);
        final Sign sign = Mockito.mock(Sign.class);
        final PersistentDataContainer container = Mockito.mock(PersistentDataContainer.class);
        Mockito.when(sign.getBlock()).thenReturn(block);
        Mockito.when(sign.getLine(Mockito.anyInt())).thenAnswer(call -> List.of("[HSell]", "land10", "$100", "").get(call.getArgument(0)));
        Mockito.when(sign.getPersistentDataContainer()).thenReturn(container);
        final String id = owner.getUniqueId().toString();
        Mockito.when(container.get(Mockito.any(), Mockito.any())).thenReturn(id);
        Mockito.when(block.getType()).thenReturn(Material.OAK_SIGN);
        Mockito.when(block.getState()).thenReturn(sign);
        return block;
    }

    private void buys(Player player, Block block) {
        final PlayerInteractEvent event = event(PlayerInteractEvent.class);
        Mockito.when(event.getAction()).thenReturn(Action.RIGHT_CLICK_BLOCK);
        Mockito.when(event.getPlayer()).thenReturn(player);
        Mockito.when(event.getClickedBlock()).thenReturn(block);
        new CustomSignsListener().onPlayerRightClickSign(event);
    }

    @Test
    void aLandIsSoldOnce() {
        final Block sign = sellSign();
        held = land;
        has(stranger, 150);
        spends(stranger);
        buys(stranger, sign);
        assertEquals(List.of("signs.6"), said);
        assertTrue(land.isOwner(owner));
        assertEquals(0, balance(owner));
        Mockito.verify(sign, Mockito.never()).breakNaturally();

        said.clear();
        has(stranger, 150);
        final Player second = player("second", 6);
        final UUID id = second.getUniqueId();
        Mockito.when(Homestead.getInstance().getOfflinePlayerSync(id)).thenReturn(second);
        has(second, 170);
        afterQuestion = () -> buys(second, sign);
        buys(stranger, sign);
        assertEquals(List.of("signs.10", "signs.12"), said);
        assertTrue(land.isOwner(second));
        assertEquals(70, balance(second));
        assertEquals(150, balance(stranger));
        assertEquals(100, balance(owner));
        Mockito.verify(sign, Mockito.times(1)).breakNaturally();
    }

    // ---- rent ----

    private SubsetArea area() {
        final SubsetArea area = new SubsetArea(20, 10, "s", WORLD, Mockito.mock(SeBlock.class), Mockito.mock(SeBlock.class), 0, new SeRent(), 1);
        Homestead.SUBSET_AREA_CACHE.putOrUpdate(area);
        return area;
    }

    private static SeRent offer() {
        return new SeRent((UUID) null, 60_000, 0, -1, 20, 100);
    }

    private static SeRent rented(Player renter) {
        return new SeRent(renter.getUniqueId(), 60_000, 1, 2, 20, 100);
    }

    @SuppressWarnings("unchecked")
    private static void click(Class<?> menu, String handler, Object... arguments) {
        final InventoryClickEvent event = Mockito.mock(InventoryClickEvent.class);
        Mockito.when(event.isLeftClick()).thenReturn(true);
        try {
            for (Method method : menu.getDeclaredMethods()) {
                if (!method.getName().equals(handler)) continue;
                method.setAccessible(true);
                ((BiConsumer<Player, InventoryClickEvent>) method.invoke(null, arguments)).accept((Player) arguments[0], event);
                return;
            }
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
        fail(handler);
    }

    private List<String> rents(SubsetArea area, SeRent offer) {
        said.clear();
        click(RentConfirmationMenu.class, "handleAccept", stranger, land, area, offer);
        return said;
    }

    @Test
    void aRentIsPaidByTheOneWhoGetsIt() {
        final SubsetArea area = area();
        for (SubsetArea what : new SubsetArea[]{area, null}) {
            balances.clear();
            land.setRent(offer());
            area.setRent(offer());
            held = what != null ? what : land;

            has(stranger, 500);
            spends(stranger);
            assertEquals(List.of("signs.4"), rents(what, offer()));
            assertFalse(land.getRent().hasRenter() || area.getRent().hasRenter());
            assertEquals(0, balance(owner));

            // A refusal costs nothing.
            has(stranger, 500);
            onEvent(event -> ((org.bukkit.event.Cancellable) event).setCancelled(true));
            assertEquals(List.of(), rents(what, offer()));
            assertEquals(500, balance(stranger));
            assertEquals(0, balance(owner));
            assertFalse(land.getRent().hasRenter() || area.getRent().hasRenter());
            onEvent(event -> { });

            // Another player was faster.
            afterQuestion = () -> {
                if (what != null) area.setRent(rented(visitor));
                else land.setRent(rented(visitor));
            };
            assertEquals(List.of("commands.rent.already_rented"), rents(what, offer()));
            assertEquals(500, balance(stranger));
            assertEquals(visitor.getUniqueId(), (what != null ? area.getRent() : land.getRent()).getRenterId());
            land.setRent(offer());
            area.setRent(offer());

            // The owner changes the offer during the payment: what is paid is what is received.
            final SeRent offer = offer();
            afterQuestion = () -> {
                offer.setPrice(900);
                offer.setSecurityDeposit(700);
            };
            rents(what, offer);
            assertEquals(380, balance(stranger));
            assertEquals(100, balance(owner));
            final SeRent rent = what != null ? area.getRent() : land.getRent();
            assertEquals(stranger.getUniqueId(), rent.getRenterId());
            assertEquals(20, rent.getSecurityDeposit());
            assertEquals(100, rent.getPrice());
            land.setRent(offer());
            area.setRent(offer());

            // It is gone.
            if (what != null) {
                afterQuestion = () -> Homestead.SUBSET_AREA_CACHE.remove(20L);
                assertEquals(List.of("commands.rent.already_rented"), rents(what, offer()));
                Homestead.SUBSET_AREA_CACHE.putOrUpdate(area);
            }
            afterQuestion = () -> Homestead.LAND_CACHE.remove(10L);
            assertEquals(List.of("commands.rent.already_rented"), rents(what, offer()));
            assertEquals(380, balance(stranger));
            Homestead.LAND_CACHE.putOrUpdate(land);
            held = null;
        }
    }

    @Test
    void aRenterLeavesOnce() throws Exception {
        final SeRent rent = rented(stranger);
        assertEquals(stranger.getUniqueId(), rent.clearRenter());
        assertFalse(rent.hasRenter());
        assertNull(rent.clearRenter());
        assertTrue(Modifier.isSynchronized(SeRent.class.getMethod("clearRenter").getModifiers()));
    }

    /** A rent that another thread ends after the first question. */
    private SeRent endsMeanwhile() {
        final SeRent rent = Mockito.spy(rented(stranger));
        Mockito.when(rent.getSecurityDeposit()).thenAnswer(call -> {
            if (rent.clearRenter() != null) PlayerBank.deposit(stranger, 20);
            return 20.0;
        });
        Mockito.when(rent.hasRenter()).thenAnswer(call -> {
            final boolean seen = (boolean) call.callRealMethod();
            rent.getSecurityDeposit();
            return seen;
        });
        return rent;
    }

    @Test
    void theDepositComesBackOnce() {
        final SubsetArea area = area();
        for (boolean meanwhile : new boolean[]{true, false}) {
            for (SubsetArea what : new SubsetArea[]{area, null}) {
                for (String how : List.of("time", "handleCancelRent", "handleEndRent")) {
                    balances.clear();
                    land.setRent(offer());
                    area.setRent(offer());
                    final SeRent rent = meanwhile ? endsMeanwhile() : rented(stranger);
                    if (what != null) what.setRent(rent);
                    else land.setRent(rent);
                    try (MockedConstruction<RentConfigMenu> ignored = Mockito.mockConstruction(RentConfigMenu.class)) {
                        if (how.equals("time")) LandRent.trigger();
                        else click(RentConfigMenu.class, how, owner, land, what);
                    }
                    assertEquals(20, balance(stranger), how + " " + meanwhile + " " + what);
                    assertFalse(rent.hasRenter());
                }
            }
        }
    }

    // ---- wars ----

    @Test
    void aPrizeIsWhatTheLoserHas() {
        final War war = new War(50, "w", "w", "", List.of(12L), 100, 1, null, 0, 0, 0, 0);
        for (int bank : new int[]{30, 300}) {
            land.setBank(bank);
            neighbour.setBank(1);
            WarManager.payPrize(war, land, neighbour);
            assertEquals(1 + Math.min(bank, 100), neighbour.getBank());
            assertEquals(Math.max(0, bank - 100), land.getBank());
        }
        war.setPrize(0);
        WarManager.payPrize(war, land, neighbour);
        assertEquals(200, land.getBank());

        // The winner is being deleted.
        war.setPrize(100);
        neighbour.closeBank();
        WarManager.payPrize(war, land, neighbour);
        assertEquals(200, land.getBank());
        assertEquals(0, neighbour.getBank());
        assertEquals(0, balance(owner));
    }

    @Test
    void aPrizeOfTwoDeletedLandsGoesToTheOwner() {
        final War war = new War(50, "w", "w", "", List.of(12L), 100, 1, null, 0, 0, 0, 0);
        land.setBank(300);
        neighbour.closeBank();
        final Land loser = Mockito.spy(land);
        Mockito.doAnswer(call -> {
            final double taken = (double) call.callRealMethod();
            if (taken == 100) loser.closeBank();
            return taken;
        }).when(loser).takeFromBank(Mockito.anyDouble());
        WarManager.payPrize(war, loser, neighbour);
        assertEquals(100, balance(owner));
    }

    @Test
    void aDeathPaysThePrizeTheSameWay() {
        Mockito.when(config.isWarsEnabled()).thenReturn(true);
        land.setBank(300);
        neighbour.closeBank();
        Homestead.WAR_CACHE.putOrUpdate(new War(50, "w", "w", "", List.of(10L, 12L), 100, 1, null, 0, 0, 0, 0));
        final PlayerDeathEvent event = Mockito.mock(PlayerDeathEvent.class);
        Mockito.when(event.getEntity()).thenReturn(owner);
        new PlayerDeathListener().onPlayerDeath(event);
        assertNull(WarManager.findWar(50));
        assertTrue(said.contains("common.war_player_winner"));
        assertEquals(300, land.getBank());
        assertEquals(0, neighbour.getBank());
        assertTrue(LandManager.findLand(10) == land);
    }

    @Test
    void aLandLeavesAWarOnce() {
        final War war = Mockito.spy(new War(50, "w", "w", "", List.of(10L, 12L), 100, 1, null, 0, 0, 0, 0));
        Homestead.WAR_CACHE.putOrUpdate(war);
        Homestead.WAR_CACHE = Mockito.spy(Homestead.WAR_CACHE);
        assertSame(war, WarManager.removeLandFromWar(10));
        Mockito.verify(Homestead.WAR_CACHE, Mockito.description("stored")).update(war);
        assertEquals(List.of(12L), war.getLandIds());
        assertFalse(war.removeLandId(10));
        // Another thread still saw it there.
        Mockito.when(war.getLandIds()).thenReturn(List.of(10L, 12L));
        assertNull(WarManager.removeLandFromWar(10));
    }

    private PlayerDeathEvent die() {
        Mockito.when(config.isWarsEnabled()).thenReturn(true);
        final PlayerDeathEvent event = Mockito.mock(PlayerDeathEvent.class);
        Mockito.when(event.getEntity()).thenReturn(owner);
        new PlayerDeathListener().onPlayerDeath(event);
        return event;
    }

    @Test
    void aWarWithoutAPrizeHasNoneToWin() {
        Homestead.WAR_CACHE.putOrUpdate(new War(50, "w", "w", "", List.of(10L, 12L), 0, 1, null, 0, 0, 0, 0));
        die();
        assertNull(WarManager.findWar(50));
        assertFalse(said.contains("common.war_player_winner"));
    }

    @Test
    void aWarThatAnotherDeathEndedIsNotEndedAgain() {
        final War war = Mockito.spy(new War(50, "w", "w", "", List.of(10L, 12L), 100, 1, null, 0, 0, 0, 0));
        Homestead.WAR_CACHE.putOrUpdate(war);
        Mockito.doReturn(false).when(war).removeLandId(10);
        land.setBank(300);
        final PlayerDeathEvent event = die();
        Mockito.verify(event, Mockito.never()).setKeepInventory(Mockito.anyBoolean());
        assertEquals(300, land.getBank());
        assertFalse(said.contains("common.war_player_death"));
    }

    // ---- a payment that is refused ----

    private static double owed(Player player) {
        return OwedMoney.get(player.getUniqueId());
    }

    private static File owedFile() {
        return new File(Homestead.getInstance().getDataFolder(), "owed.yml");
    }

    /** As after a restart. */
    private static void forgetOwed() throws ReflectiveOperationException {
        final java.lang.reflect.Field field = OwedMoney.class.getDeclaredField("owed");
        field.setAccessible(true);
        field.set(null, null);
    }

    @Test
    void aDepositSaysWhetherItWasPaid() {
        assertTrue(PlayerBank.deposit(owner, 5));
        assertTrue(PlayerBank.deposit(owner, 0));
        assertFalse(PlayerBank.deposit(null, 5));
        assertFalse(PlayerBank.withdraw(null, 5));
        assertFalse(PlayerBank.deposit(owner, Double.NaN));
        assertFalse(PlayerBank.deposit(owner, Double.POSITIVE_INFINITY));
        for (String does : List.of("refuse", "throw")) {
            economyDoes = does;
            assertFalse(PlayerBank.deposit(owner, 5));
        }
        economyDoes = null;
        Mockito.doThrow(new IllegalStateException("test")).when(economy).withdraw(Mockito.any(), Mockito.anyDouble());
        assertFalse(PlayerBank.withdraw(owner, 5));
        Mockito.when(Homestead.VAULT.isEconomyReady()).thenReturn(false);
        assertFalse(PlayerBank.deposit(owner, 5));
        assertEquals(5, balance(owner));
    }

    @Test
    void whatCannotBePaidIsKeptAndPaidOnce() throws Exception {
        economyDoes = "throw";
        OwedMoney.pay(owner.getUniqueId(), 30);
        OwedMoney.pay(owner.getUniqueId(), 12.5);
        for (double nothing : new double[]{0, -4, Double.NaN, Double.POSITIVE_INFINITY}) OwedMoney.pay(owner.getUniqueId(), nothing);
        OwedMoney.pay(null, 30);
        final UUID unknown = new UUID(5, 5);
        OwedMoney.pay(unknown, 7);
        assertEquals(42.5, owed(owner));
        assertFalse(new File(owedFile().getPath() + ".new").exists());

        // After a restart.
        forgetOwed();
        assertEquals(42.5, owed(owner));
        OwedMoney.payAll();
        assertEquals(42.5, owed(owner), "still refused");
        economyDoes = null;
        Mockito.when(Homestead.VAULT.isEconomyReady()).thenReturn(false);
        OwedMoney.payAll();
        assertEquals(42.5, owed(owner));
        Mockito.when(Homestead.VAULT.isEconomyReady()).thenReturn(true);
        OwedMoney.payAll();
        OwedMoney.payAll();
        assertEquals(42.5, balance(owner));
        assertEquals(0, owed(owner));
        assertEquals(7, OwedMoney.get(unknown));
        forgetOwed();
        assertEquals(0, owed(owner));
        assertEquals(7, OwedMoney.get(unknown));

        // A payment must not be paid again when it was not written down that it was paid.
        economyDoes = "refuse";
        OwedMoney.pay(owner.getUniqueId(), 3);
        Mockito.doAnswer(call -> {
            final org.bukkit.configuration.file.YamlConfiguration file = org.bukkit.configuration.file.YamlConfiguration.loadConfiguration(owedFile());
            assertFalse(file.contains(owner.getUniqueId().toString()));
            return true;
        }).when(economy).deposit(Mockito.any(), Mockito.anyDouble());
        OwedMoney.payAll();

        // Nor when that cannot be written down.
        Mockito.doAnswer(call -> fail("paid")).when(economy).deposit(Mockito.any(), Mockito.anyDouble());
        final File folder = new File(owedFile().getPath() + ".new");
        assertTrue(folder.mkdir());
        final java.lang.reflect.Field kept = OwedMoney.class.getDeclaredField("owed");
        kept.setAccessible(true);
        ((org.bukkit.configuration.file.YamlConfiguration) kept.get(null)).set(owner.getUniqueId().toString(), 3.0);
        OwedMoney.payAll();
        assertEquals(3, owed(owner));
        assertTrue(folder.delete());

        // An unreadable file stays, also when it cannot be moved.
        java.nio.file.Files.writeString(owedFile().toPath(), "a: [");
        forgetOwed();
        assertTrue(owedFile().getParentFile().setWritable(false));
        try {
            for (int i = 0; i < 2; i++) assertThrows(IllegalStateException.class, () -> OwedMoney.pay(unknown, 4));
        } finally {
            assertTrue(owedFile().getParentFile().setWritable(true));
        }
        assertEquals("a: [", java.nio.file.Files.readString(owedFile().toPath()));
        forgetOwed();
        assertEquals(0, owed(owner));
        final File[] aside = owedFile().getParentFile().listFiles((parent, name) -> name.startsWith("owed.yml.unreadable-"));
        assertEquals(1, aside.length);
        assertEquals("a: [", java.nio.file.Files.readString(aside[0].toPath()));
        aside[0].deleteOnExit();
    }

    @Test
    void refundsAndPricesAreOwed() {
        for (String does : List.of("refuse", "throw")) {
            economyDoes = does;
            double before = owed(owner);
            Mockito.when(config.getChunkPrice()).thenReturn(5.0);
            for (Runnable unclaim : List.<Runnable>of(this::unclaims, this::unclaimsInMenu)) {
                if (!ChunkManager.isChunkClaimed(chunk(OWN))) ChunkManager.claimChunk(land, chunk(OWN));
                unclaim.run();
                before += 5;
                assertEquals(before, owed(owner));
            }
            ChunkManager.claimChunk(land, chunk(OWN));

            // A rent.
            final SubsetArea area = area();
            for (SubsetArea what : new SubsetArea[]{area, null}) {
                land.setRent(offer());
                has(stranger, 500);
                rents(what, offer());
                before += 100;
                assertEquals(before, owed(owner));
                assertEquals(380, balance(stranger));
            }

            // The deposit of a rent.
            final double renter = owed(stranger);
            assertTrue(area.endRent());
            assertTrue(land.endRent());
            assertFalse(area.endRent() || land.endRent());
            assertEquals(renter + 40, owed(stranger));

            // A sale.
            buys(stranger, sellSign());
            before += 100;
            assertEquals(before, owed(owner));
            assertTrue(land.isOwner(stranger));
            assertEquals(280, balance(stranger));
            land.setOwner(owner);

            // The land was deleted while the player paid.
            has(owner, 50);
            Mockito.doAnswer(call -> {
                land.closeBank();
                return pay(call.getArgument(0), -call.getArgument(1, Double.class));
            }).when(economy).withdraw(Mockito.any(), Mockito.anyDouble());
            new DepositBankSubCmd().onExecution(owner, new String[]{"40"});
            assertEquals(before + 40, owed(owner), said.toString());
            assertEquals(10, balance(owner));
            Mockito.doAnswer(call -> pay(call.getArgument(0), -call.getArgument(1, Double.class))).when(economy).withdraw(Mockito.any(), Mockito.anyDouble());
            land.reopenBank(0);
        }
    }

    @Test
    void aRefusedWithdrawalStaysInTheBank() {
        for (String does : List.of("refuse", "throw")) {
            economyDoes = does;
            said.clear();
            land.setBank(100);
            new WithdrawBankSubCmd().onExecution(owner, new String[]{"40"});
            assertEquals(List.of("commands.withdraw.payment_refused"), said);
            assertEquals(100, land.getBank());
            assertEquals(0, owed(owner));
        }
        // Deleted meanwhile.
        Mockito.doAnswer(call -> {
            land.closeBank();
            return false;
        }).when(economy).deposit(Mockito.any(), Mockito.anyDouble());
        new WithdrawBankSubCmd().onExecution(owner, new String[]{"40"});
        assertEquals(40, owed(owner));
        land.reopenBank(0);
        land.setBank(100);
        Mockito.doReturn(true).when(economy).deposit(Mockito.any(), Mockito.anyDouble());
        said.clear();
        new WithdrawBankSubCmd().onExecution(owner, new String[]{"40"});
        assertEquals(List.of("commands.withdraw.withdraw_success"), said);
        assertEquals(60, land.getBank());
    }

    @Test
    void aLandInAWarIsNotDeleted() {
        Mockito.when(config.isWarsEnabled()).thenReturn(true);
        final War war = new War(50, "w", "w", "", List.of(10L, 12L), 100, 1, null, 0, 0, 0, 0);
        Homestead.WAR_CACHE.putOrUpdate(war);
        land.setBank(300);
        for (boolean menu : new boolean[]{false, true}) {
            deletes(menu);
            assertTrue(said.contains("commands.delete.land_in_war"), said.toString());
            assertFalse(said.contains("commands.delete.land_deleted"));
            assertSame(land, LandManager.findLand(10));
            assertEquals(300, land.getBank());
            assertEquals(0, balance(owner));
            assertSame(war, WarManager.findWarByLand(10));
        }
    }

    @Test
    void aLandInAWarIsNotMerged() {
        Mockito.when(config.isWarsEnabled()).thenReturn(true);
        final War war = new War(50, "w", "w", "", List.of(10L, 12L), 100, 1, null, 0, 0, 0, 0);
        Homestead.WAR_CACHE.putOrUpdate(war);
        land.setBank(300);
        // Into another land of the same owner, and the other way round.
        assertEquals("commands.mergeaccept.land_in_war", LandManager.tryToMerge(land, second, owner.getUniqueId()));
        assertEquals("commands.mergeaccept.land_in_war", LandManager.tryToMerge(second, land, owner.getUniqueId()));
        assertSame(land, LandManager.findLand(10));
        assertSame(second, LandManager.findLand(11));
        assertEquals(300, land.getBank());
        assertFalse(land.isBankClosed());
        assertEquals(10, ChunkManager.findChunk(land.getUniqueId() + 100).getLandId());
        assertSame(war, WarManager.findWarByLand(10));
    }

    @Test
    void aMergeWithALandInAWarIsNotRequested() {
        Mockito.when(config.isWarsEnabled()).thenReturn(true);
        Homestead.WAR_CACHE.putOrUpdate(new War(50, "w", "w", "", List.of(10L, 12L), 100, 1, null, 0, 0, 0, 0));
        for (Player player : List.of(owner, stranger)) {
            Mockito.when(player.isOnline()).thenReturn(true);
            Mockito.when(player.getPlayer()).thenReturn(player);
        }
        try {
            // From the land in the war, and into it.
            for (List<Land> pair : List.of(List.of(land, second), List.of(second, neighbour))) {
                said.clear();
                SelectedLandSession.set(owner, pair.get(0));
                new me.tayebyassine.homestead.commands.standard.subcommands.MergeLandSubCmd()
                        .onExecution(owner, new String[]{pair.get(1).getName()});
                assertEquals(List.of("commands.mergeaccept.land_in_war"), said);
                assertFalse(me.tayebyassine.homestead.sessions.MergeLandRequest.isFromHaveRequest(pair.get(0)));
            }
        } finally {
            me.tayebyassine.homestead.sessions.MergeLandRequest.REQUESTS.clear();
        }
    }

    @Test
    void theUpkeepOfALandInAWarWaitsForTheEnd() {
        Mockito.when(config.isWarsEnabled()).thenReturn(true);
        final War war = new War(50, "w", "w", "", List.of(10L, 12L), 100, 1, null, 0, 0, 0, 0);
        Homestead.WAR_CACHE.putOrUpdate(war);
        second.setUpkeepAt(Long.MAX_VALUE);
        land.setUpkeepAt(1);
        try (MockedStatic<me.tayebyassine.homestead.utility.economy.UpkeepUtility> upkeep =
                     Mockito.mockStatic(me.tayebyassine.homestead.utility.economy.UpkeepUtility.class)) {
            upkeep.when(() -> me.tayebyassine.homestead.utility.economy.UpkeepUtility.getAmountToPay(Mockito.any()))
                    .thenReturn(60d);
            upkeep.when(() -> me.tayebyassine.homestead.utility.economy.UpkeepUtility.getChunksToRemove(Mockito.any()))
                    .thenReturn(1);
            upkeep.when(me.tayebyassine.homestead.utility.economy.UpkeepUtility::getNewUpkeepAt)
                    .thenReturn(Long.MAX_VALUE);
            // Too poor to pay: no land is taken during the war.
            try (MockedStatic<ChunkManager> chunks = Mockito.mockStatic(ChunkManager.class, Mockito.CALLS_REAL_METHODS)) {
                land.setBank(30);
                me.tayebyassine.homestead.events.LandUpkeep.trigger();
                assertEquals(30, land.getBank());
                chunks.verify(() -> ChunkManager.removeRandomChunk(Mockito.anyLong()), Mockito.never());
            }
            // Rich enough: nothing is taken either, the upkeep stays due.
            land.setBank(100);
            me.tayebyassine.homestead.events.LandUpkeep.trigger();
            assertEquals(100, land.getBank());
            assertEquals(1, land.getUpkeepAt());
            // After the war it is paid once.
            Homestead.WAR_CACHE.remove(war.getUniqueId());
            me.tayebyassine.homestead.events.LandUpkeep.trigger();
            me.tayebyassine.homestead.events.LandUpkeep.trigger();
            assertEquals(40, land.getBank());
            assertEquals(Long.MAX_VALUE, land.getUpkeepAt());
        }
    }

    private void deletes(boolean menu) {
        said.clear();
        SelectedLandSession.set(owner, land);
        if (!menu) {
            new DeleteLandSubCmd().onExecution(owner, new String[]{"confirm"});
            return;
        }
        final InventoryClickEvent event = Mockito.mock(InventoryClickEvent.class);
        Mockito.when(event.isRightClick()).thenReturn(true);
        Mockito.when(event.isShiftClick()).thenReturn(true);
        try (MockedConstruction<AllLandsMenu> ignored = Mockito.mockConstruction(AllLandsMenu.class)) {
            final Method method = MiscellaneousSettingsMenu.class.getDeclaredMethod("handleDeleteLand", Player.class, Land.class);
            method.setAccessible(true);
            final @SuppressWarnings("unchecked")
            BiConsumer<Player, InventoryClickEvent> click = (BiConsumer<Player, InventoryClickEvent>) method.invoke(null, owner, land);
            click.accept(owner, event);
            click.accept(owner, event);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @Test
    void aLandWhoseMoneyIsRefusedStays() {
        for (boolean menu : new boolean[]{false, true}) {
            Homestead.LAND_CACHE.putOrUpdate(land);
            land.reopenBank(0);
            land.setBank(300);
            balances.clear();
            final double before = owed(owner);
            for (String does : List.of("refuse", "throw")) {
                economyDoes = does;
                deletes(menu);
                assertEquals(List.of("commands.delete.bank_payout_failed"), said);
                assertSame(land, LandManager.findLand(10));
                assertEquals(300, land.getBank());
                assertFalse(land.isBankClosed());
                assertTrue(land.addToBank(1, 1000));
                assertTrue(land.payFromBank(1));
                assertEquals(before, owed(owner));
            }
            economyDoes = null;

            // Sold after the deletion was allowed.
            onEvent(event -> land.setOwner(friend));
            deletes(menu);
            assertEquals(List.of("commands.delete.bank_payout_failed"), said);
            assertSame(land, LandManager.findLand(10));
            assertEquals(300, land.getBank());
            onEvent(event -> { });
            land.setOwner(owner);

            // Without an economy the money waits.
            Mockito.when(Homestead.VAULT.isEconomyReady()).thenReturn(false);
            deletes(menu);
            assertFalse(said.contains("commands.delete.bank_payout_failed"));
            assertNull(LandManager.findLand(10));
            assertTrue(land.isBankClosed());
            assertEquals(before + 300, owed(owner));
            Mockito.when(Homestead.VAULT.isEconomyReady()).thenReturn(true);

            Homestead.LAND_CACHE.putOrUpdate(land);
            land.reopenBank(0);
            land.setBank(300);
            deletes(menu);
            assertNull(LandManager.findLand(10));
            assertEquals(300, balance(owner));
        }
    }

    @Test
    void theMoneyOfALandDeletedDuringTheRefusalIsOwed() {
        land.setBank(300);
        Mockito.doAnswer(call -> {
            // The second click, which finds the bank empty.
            assertTrue(LandManager.payBankToOwner(land, owner.getUniqueId()));
            LandManager.deleteLand(10);
            return false;
        }).when(economy).deposit(Mockito.any(), Mockito.anyDouble());
        LandManager.payBankToOwner(land, owner.getUniqueId());
        assertEquals(300, owed(owner));
        assertEquals(0, land.getBank());
    }

    @Test
    void theMoneyOfAnUnknownOwnerWaits() {
        land.setBank(300);
        final UUID id = owner.getUniqueId();
        Mockito.when(Homestead.getInstance().getOfflinePlayerSync(id)).thenReturn(null);
        assertTrue(LandManager.payBankToOwner(land, id));
        assertEquals(300, owed(owner));
        assertTrue(land.isBankClosed());
    }

    @Test
    void aLandThatIsDeletedIsNotSold() {
        final Block sign = sellSign();
        has(stranger, 150);
        land.closeBank();
        buys(stranger, sign);
        assertEquals(List.of("signs.12"), said);
        assertEquals(150, balance(stranger));
        assertTrue(land.isOwner(owner));
    }

    @Test
    void aRenterWhomNobodyKnowsKeepsTheRentAndGetsTheDepositLater() {
        final UUID unknown = new UUID(5, 5);
        final SeRent rent = new SeRent(unknown, 60_000, 1, 2, 20, 100);
        assertEquals(rent, SeRent.deserialize(rent.serialize()));
        for (String how : List.of("time", "handleCancelRent", "handleEndRent")) {
            final double before = OwedMoney.get(unknown);
            land.setRent(SeRent.deserialize(rent.serialize()));
            try (MockedConstruction<RentConfigMenu> ignored = Mockito.mockConstruction(RentConfigMenu.class)) {
                if (how.equals("time")) LandRent.trigger();
                else click(RentConfigMenu.class, how, owner, land, null);
            }
            assertFalse(land.getRent().hasRenter(), how);
            assertEquals(before + 20, OwedMoney.get(unknown));
        }
    }

    @Test
    void aRentStartsOnlyWhenThereIsNone() throws Exception {
        final SubsetArea area = area();
        for (SubsetArea what : new SubsetArea[]{area, null}) {
            land.setRent(offer());
            area.setRent(offer());
            held = what != null ? what : land;
            // Rented by another player between the question and the payment.
            afterQuestion = () -> assertTrue(what != null ? area.startRent(rented(visitor)) : land.startRent(rented(visitor)));
            has(stranger, 500);
            assertEquals(List.of("commands.rent.already_rented"), rents(what, offer()));
            assertEquals(500, balance(stranger));
            assertEquals(visitor.getUniqueId(), (what != null ? area.getRent() : land.getRent()).getRenterId());
            assertTrue(Modifier.isSynchronized((what != null ? SubsetArea.class : Land.class).getMethod("startRent", SeRent.class).getModifiers()));

            // Set before the money is taken.
            land.setRent(offer());
            area.setRent(offer());
            Mockito.doAnswer(call -> {
                assertEquals(stranger.getUniqueId(), (what != null ? area.getRent() : land.getRent()).getRenterId());
                return false;
            }).when(economy).withdraw(Mockito.any(), Mockito.anyDouble());
            final SeRent offer = offer();
            assertEquals(List.of("signs.4"), rents(what, offer));
            assertFalse(land.getRent().hasRenter() || area.getRent().hasRenter());
            Mockito.doAnswer(call -> pay(call.getArgument(0), -call.getArgument(1, Double.class))).when(economy).withdraw(Mockito.any(), Mockito.anyDouble());
        }
    }
}
