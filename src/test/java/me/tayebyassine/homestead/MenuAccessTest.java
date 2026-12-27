package me.tayebyassine.homestead;

import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.database.models.*;
import me.tayebyassine.homestead.gui.InventoryManager;
import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.helpers.ButtonData;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.menus.flag.*;
import me.tayebyassine.homestead.gui.menus.member.*;
import me.tayebyassine.homestead.gui.menus.land.*;
import me.tayebyassine.homestead.gui.menus.rent.RentConfigMenu;
import me.tayebyassine.homestead.gui.menus.subsetarea.*;
import me.tayebyassine.homestead.managers.*;
import me.tayebyassine.homestead.database.models.serialize.SeBlock;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.*;
import me.tayebyassine.homestead.sessions.PlayerInputSession;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.chunk.PersistentChunkTicket;
import me.tayebyassine.homestead.utility.limit.Limits;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.Bukkit;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;
import org.mockito.Mockito;
import org.mockito.stubbing.Answer;

import java.util.*;
import java.util.function.BiConsumer;

import static org.junit.jupiter.api.Assertions.*;

/** Every land menu and every question in the chat, with the real menu classes. */
class MenuAccessTest {

    private static final UUID WORLD = new UUID(0, 99);
    private static final long ALL = -1L;

    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private org.mockito.MockedConstruction<ItemStack> items;
    private Player owner;
    private Player member;
    private Land land;
    private Member row;
    private Member areaRow;
    private SubsetArea subsetArea;
    private Inventory inventory;

    private Player player(int id) {
        final Player player = Mockito.mock(Player.class, Mockito.RETURNS_DEEP_STUBS);
        final UUID uuid = new UUID(1, id);
        Mockito.when(player.getUniqueId()).thenReturn(uuid);
        Mockito.when(player.getName()).thenReturn("player" + id);
        Mockito.when(player.isOnline()).thenReturn(true);
        Mockito.when(player.getPlayer()).thenReturn(player);
        Mockito.when(player.hasPermission(Mockito.anyString())).thenAnswer(call -> !call.getArgument(0).equals("homestead.operator"));
        Mockito.when(Bukkit.getServer().getPlayer(uuid)).thenReturn(player);
        Mockito.when(Bukkit.getServer().getOfflinePlayer(uuid)).thenReturn(player);
        Mockito.when(Homestead.getInstance().getOfflinePlayerSync(uuid)).thenReturn(player);
        Mockito.when(Homestead.getInstance().getOfflinePlayerSync("player" + id)).thenReturn(player);
        return player;
    }

    private final Map<Class<?>, MockedStatic<?>> byType = new HashMap<>();

    @SuppressWarnings("unchecked")
    private <T> MockedStatic<T> fake(Class<T> type) {
        return (MockedStatic<T>) byType.get(type);
    }

    private void fake(Class<?> type, Answer<?> answer) {
        final MockedStatic<?> mock = Mockito.mockStatic(type, answer);
        statics.add(mock);
        byType.put(type, mock);
    }

    @BeforeEach
    void setUp() {
        Fixture.reset();
        final Answer<Object> plain = call -> {
            final Class<?> type = call.getMethod().getReturnType();
            if (type == String.class) return "";
            if (type == ItemStack.class) return Mockito.mock(ItemStack.class);
            if (type == ButtonData.class) {
                final ButtonData data = Mockito.mock(ButtonData.class);
                Mockito.when(data.getOriginalType()).thenReturn("STONE");
                return data;
            }
            if (type == int.class) return 100;
            return Mockito.RETURNS_DEFAULTS.answer(call);
        };
        for (Class<?> type : List.of(MenuButtons.class, Formatter.class, ColorTranslator.class, Messages.class,
                PlayerSound.class, Limits.class, PersistentChunkTicket.class, Cooldown.class)) {
            fake(type, plain);
        }
        fake(LogManager.class, plain);
        fake(ColorTranslator.class).when(() -> ColorTranslator.lengthWithoutColorCodes(Mockito.anyString()))
                .thenCallRealMethod();
        items = Mockito.mockConstruction(ItemStack.class);
        Mockito.when(Resources.<MenusFile>get(ResourceType.Menus).getMenuTitle(Mockito.anyString())).thenReturn("title");
        final ConfigFile config = Resources.get(ResourceType.Config);
        Mockito.when(config.getPlayerInputType()).thenReturn("none");
        Mockito.when(config.isDynamicMapsEnabled()).thenReturn(true);
        Mockito.when(config.isDynamicMapsIconsEnabled()).thenReturn(true);
        inventory = Mockito.mock(Inventory.class);
        Mockito.when(Bukkit.getServer().createInventory(Mockito.any(), Mockito.anyInt(), Mockito.anyString())).thenAnswer(call -> {
            Mockito.when(inventory.getSize()).thenReturn(call.getArgument(1));
            return inventory;
        });
        Mockito.doAnswer(call -> {
            call.getArgument(1, Runnable.class).run();
            return null;
        }).when(Homestead.getInstance()).runLocationTask(Mockito.any(), Mockito.any());

        owner = player(1);
        member = player(2);
        land = new Land(10, "a", owner.getUniqueId(), 1);
        land.setRent(new SeRent());
        Homestead.LAND_CACHE.putOrUpdate(land);
        final Group group = new Group(10, "members", 0, 0, ALL);
        Homestead.GROUP_CACHE.putOrUpdate(group);
        row = new Member(11, member.getUniqueId(), Member.LinkageType.LAND, 10, group.getUniqueId(), 0, 1);
        Homestead.MEMBER_CACHE.putOrUpdate(row);
        subsetArea = new SubsetArea(12, 10, "s", WORLD, Mockito.mock(SeBlock.class), Mockito.mock(SeBlock.class), 0, new SeRent(), 1);
        Homestead.SUBSET_AREA_CACHE.putOrUpdate(subsetArea);
        areaRow = new Member(13, member.getUniqueId(), Member.LinkageType.SUBSET_AREA, 12, -1L, 0, 1);
        Homestead.MEMBER_CACHE.putOrUpdate(areaRow);
        SelectedLandSession.SESSIONS.clear();
        PlayerInputSession.SESSIONS.clear();
    }

    @AfterEach
    void tearDown() {
        statics.forEach(MockedStatic::close);
        items.close();
    }

    private Map<String, BiConsumer<Player, Land>> menus() {
        final Map<String, BiConsumer<Player, Land>> menus = new LinkedHashMap<>();
        menus.put("GlobalPlayerFlags", GlobalPlayerFlagsMenu::new);
        menus.put("LandWorldFlags", LandWorldFlagsMenu::new);
        menus.put("BannedPlayers", BannedPlayersMenu::new);
        menus.put("InvitedPlayers", InvitedPlayersMenu::new);
        menus.put("PlayersManagement", PlayersManagementMenu::new);
        menus.put("TrustedPlayers", TrustedPlayersMenu::new);
        menus.put("ClaimedChunks", ClaimedChunksMenu::new);
        menus.put("MapColor", MapColorMenu::new);
        menus.put("MapIcon", MapIconMenu::new);
        menus.put("MiscellaneousSettings", MiscellaneousSettingsMenu::new);
        menus.put("LandLogs", LandLogsMenu::new);
        menus.put("SelectedLandMain", SelectedLandMainMenu::new);
        menus.put("SubsetAreas", SubsetAreasMenu::new);
        menus.put("RentConfig", (p, r) -> new RentConfigMenu(p, r, null));
        menus.put("SubsetArea", (p, r) -> new SubsetAreaMenu(p, r, subsetArea));
        menus.put("SubsetAreaFlags", (p, r) -> new SubsetAreaFlagsMenu(p, r, subsetArea));
        menus.put("SubsetAreaMembers", (p, r) -> new SubsetAreaMembers(p, r, subsetArea));
        return menus;
    }

    private boolean opens(BiConsumer<Player, Land> menu, Player player) {
        InventoryManager.unregister(player);
        menu.accept(player, land);
        return InventoryManager.getMenu(player) != null;
    }

    @TestFactory
    List<DynamicTest> everyMenuNeedsAccess() {
        final List<DynamicTest> tests = new ArrayList<>();
        menus().forEach((name, menu) -> tests.add(DynamicTest.dynamicTest(name, () -> {
            Homestead.MEMBER_CACHE.putOrUpdate(row);
            assertTrue(opens(menu, owner), "owner");
            assertTrue(opens(menu, member), "member");
            Homestead.MEMBER_CACHE.remove(11L);
            assertFalse(opens(menu, member), "former member");
            assertFalse(opens(menu, player(3)), "stranger");
            final Player staff = player(4);
            Mockito.when(staff.hasPermission("homestead.operator")).thenReturn(true);
            assertTrue(opens(menu, staff), "operator by permission");
            final Player op = player(5);
            Mockito.when(op.isOp()).thenReturn(true);
            assertTrue(opens(menu, op), "operator");
        })));
        return tests;
    }

    @Test
    void menusOfAMemberNeedTheSameMembership() {
        final Map<String, Runnable> menus = new LinkedHashMap<>();
        menus.put("control", () -> new MemberControlFlagsMenu(owner, land, row));
        menus.put("player", () -> new MemberPlayerFlagsMenu(owner, land, row));
        menus.put("area", () -> new SubsetAreaMemberFlags(owner, land, subsetArea, areaRow));
        for (boolean present : new boolean[]{true, false}) {
            if (!present) {
                Homestead.MEMBER_CACHE.clear();
                // Trusted again: a new row of the same player.
                Homestead.MEMBER_CACHE.putOrUpdate(new Member(21, member.getUniqueId(), Member.LinkageType.LAND, 10, -1L, 0, 1));
                Homestead.MEMBER_CACHE.putOrUpdate(new Member(23, member.getUniqueId(), Member.LinkageType.SUBSET_AREA, 12, -1L, 0, 1));
            }
            menus.forEach((name, menu) -> {
                InventoryManager.unregister(owner);
                menu.run();
                assertEquals(Homestead.MEMBER_CACHE.containsKey(11L), InventoryManager.getMenu(owner) != null, name);
            });
        }
    }

    @Test
    void menusOfAMemberNeedAccess() {
        final Player stranger = player(3);
        new MemberControlFlagsMenu(stranger, land, row);
        assertNull(InventoryManager.getMenu(stranger));
        new MemberPlayerFlagsMenu(stranger, land, row);
        assertNull(InventoryManager.getMenu(stranger));
        new SubsetAreaMemberFlags(stranger, land, subsetArea, areaRow);
        assertNull(InventoryManager.getMenu(stranger));
    }

    private void click(Player player, int slot, ClickType type) {
        final Object menu = InventoryManager.getMenu(player);
        assertNotNull(menu);
        InventoryManager.unregister(player);
        if (menu instanceof Menu each) InventoryManager.register(player, each);
        else InventoryManager.register(player, (PaginationMenu) menu);
        final InventoryView view = Mockito.mock(InventoryView.class);
        Mockito.when(view.getTopInventory()).thenReturn(inventory);
        final InventoryClickEvent event = Mockito.mock(InventoryClickEvent.class);
        Mockito.when(event.getWhoClicked()).thenReturn(player);
        Mockito.when(event.getInventory()).thenReturn(inventory);
        Mockito.when(event.getView()).thenReturn(view);
        Mockito.when(event.getClick()).thenReturn(type);
        Mockito.when(event.isLeftClick()).thenReturn(type.isLeftClick());
        Mockito.when(event.isShiftClick()).thenReturn(type.isShiftClick());
        Mockito.when(event.isRightClick()).thenReturn(type.isRightClick());
        Mockito.when(event.getSlot()).thenReturn(slot);
        Mockito.when(event.getRawSlot()).thenReturn(slot);
        if (menu instanceof Menu each) each.onInventoryClick(event);
        else ((PaginationMenu) menu).onInventoryClick(event);
    }

    @Test
    void everyClickInAListIsCheckedAgain() {
        final Invite invite = new Invite(40, 10, new UUID(1, 1), 1);
        Homestead.INVITE_CACHE.putOrUpdate(invite);
        new InvitedPlayersMenu(member, land);
        Homestead.MEMBER_CACHE.remove(11L);
        Mockito.clearInvocations(member);
        // An empty slot: without the check nothing at all would happen.
        click(member, 12, ClickType.LEFT);
        Mockito.verify(member).closeInventory();
    }

    @Test
    void nothingIsChangedInAMenuWhileExportsFail() {
        for (boolean failing : new boolean[]{true, false}) {
            Database.setExportFailing(failing);
            InventoryManager.unregister(owner);
            Mockito.clearInvocations(owner);
            final int[] runs = new int[3];
            Menu.builder("menu", 9).button(0, Mockito.mock(ItemStack.class), (p, e) -> runs[0]++).build().open(owner);
            click(owner, 0, ClickType.LEFT);
            Mockito.verify(owner, Mockito.times(failing ? 1 : 0)).closeInventory();
            Mockito.verify(owner, Mockito.times(failing ? 1 : 0)).sendMessage(Database.NOT_STORED_MESSAGE);
            InventoryManager.unregister(owner);
            PaginationMenu.builder("list", 36).items(List.of())
                    .nextPageItem(Mockito.mock(ItemStack.class)).prevPageItem(Mockito.mock(ItemStack.class)).actionButton(0, Mockito.mock(ItemStack.class), (p, e) -> runs[1]++).build().open(owner);
            Mockito.clearInvocations(owner);
            for (int slot = 30; slot < 33; slot++) click(owner, slot, ClickType.LEFT);
            Mockito.verify(owner, failing ? Mockito.atLeastOnce() : Mockito.never()).sendMessage(Database.NOT_STORED_MESSAGE);
            final int expected = failing ? 0 : 1;
            assertEquals(expected, runs[0]);
            assertEquals(expected, runs[1]);
        }
    }

    @Test
    void answersAreRefusedWhileExportsFail() {
        for (boolean failing : new boolean[]{true, false}) {
            Database.setExportFailing(false);
            final int[] runs = new int[1];
            final PlayerInputSession session = PlayerInputSession.builder(Homestead.getInstance(), owner)
                    .validator(text -> true).callback((p, text) -> runs[0]++).build();
            Database.setExportFailing(failing);
            Mockito.clearInvocations(owner);
            session.onChat(new AsyncPlayerChatEvent(false, owner, "text", new HashSet<>()));
            assertEquals(failing ? 0 : 1, runs[0]);
            Mockito.verify(owner, Mockito.times(failing ? 1 : 0)).sendMessage(Database.NOT_STORED_MESSAGE);
        }
    }

    private Chunk chunk(long id, long landId) {
        final World world = Fixture.world(WORLD);
        Mockito.when(world.getChunkAt(Mockito.anyInt(), Mockito.anyInt())).thenReturn(Mockito.mock(org.bukkit.Chunk.class));
        final Chunk chunk = new Chunk(id, landId, WORLD, 0, 0, 1, false);
        Homestead.CHUNK_CACHE.putOrUpdate(chunk);
        Homestead.LAND_INDEXED_CHUNK_CACHE.add(chunk);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(chunk);
        return chunk;
    }

    private static void unclaimed(Chunk chunk) {
        Homestead.CHUNK_CACHE.remove(chunk.getUniqueId());
        Homestead.LAND_INDEXED_CHUNK_CACHE.remove(chunk);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.remove(chunk);
    }

    @Test
    void forceLoadTogglesAChunkOfTheLand() {
        final Chunk chunk = chunk(30, 10);
        new ClaimedChunksMenu(owner, land);
        click(owner, 9, ClickType.SHIFT_LEFT);
        assertTrue(chunk.isForceLoaded());
    }

    @Test
    void forceLoadIgnoresAChunkTheLandNoLongerHas() {
        final Chunk chunk = chunk(30, 10);
        new ClaimedChunksMenu(owner, land);
        unclaimed(chunk);
        final Chunk now = chunk(31, 20);
        click(owner, 9, ClickType.SHIFT_LEFT);
        Mockito.verify(Homestead.getInstance(), Mockito.never()).runLocationTask(Mockito.any(), Mockito.any());
        assertFalse(chunk.isForceLoaded());
        assertFalse(now.isForceLoaded());
        assertSame(now, ChunkManager.findChunk(WORLD, 0, 0));
        assertFalse(Homestead.CHUNK_CACHE.containsKey(30L));
    }

    @Test
    void forceLoadChecksAgainWhenItsTaskRuns() {
        final Chunk chunk = chunk(30, 10);
        final List<Runnable> tasks = new ArrayList<>();
        Mockito.doAnswer(call -> {
            tasks.add(call.getArgument(1));
            return null;
        }).when(Homestead.getInstance()).runLocationTask(Mockito.any(), Mockito.any());
        new ClaimedChunksMenu(owner, land);
        click(owner, 9, ClickType.SHIFT_LEFT);
        assertEquals(1, tasks.size());
        unclaimed(chunk);
        tasks.getFirst().run();
        assertFalse(chunk.isForceLoaded());
    }

    @Test
    void invitesNeedTheTrustFlag() {
        for (boolean allowed : new boolean[]{false, true}) {
            row.getGroup().setControlFlags(allowed ? ALL : 0);
            final Invite invite = new Invite(40, 10, new UUID(1, 1), 1);
            Homestead.INVITE_CACHE.putOrUpdate(invite);
            new InvitedPlayersMenu(member, land);
            click(member, 9, ClickType.LEFT);
            assertEquals(allowed, Homestead.INVITE_CACHE.isEmpty(), "one");
            InventoryManager.unregister(member);
            Homestead.INVITE_CACHE.putOrUpdate(invite);
            new InvitedPlayersMenu(member, land);
            click(member, 32, ClickType.LEFT);
            assertEquals(allowed, Homestead.INVITE_CACHE.isEmpty(), "all");
            PlayerInputSession.SESSIONS.clear();
        }
    }

    @Test
    void readingLogsNeedsItsFlag() {
        final AuditLog log = new AuditLog(41, 10, "a", "m", 1, false);
        final MockedStatic<LogManager> logs = fake(LogManager.class);
        logs.when(() -> LogManager.getLogs(land)).thenReturn(List.of(log));
        for (boolean allowed : new boolean[]{false, true}) {
            row.getGroup().setControlFlags(allowed ? ALL : 0);
            new LandLogsMenu(member, land);
            click(member, 39, ClickType.LEFT);
            logs.verify(() -> LogManager.markAllAsRead(land), Mockito.times(allowed ? 1 : 0));
        }
    }

    @Test
    void listOfLandsChecksAccessAtTheClick() {
        final Land second = new Land(20, "b", owner.getUniqueId(), 1);
        second.setRent(new SeRent());
        Homestead.LAND_CACHE.putOrUpdate(second);
        final Group otherGroup = new Group(20, "other", 0, 0, ALL);
        Homestead.GROUP_CACHE.putOrUpdate(otherGroup);
        final Member otherRow = new Member(51, member.getUniqueId(), Member.LinkageType.LAND, 20, otherGroup.getUniqueId(), 0, 1);
        for (ClickType type : List.of(ClickType.LEFT, ClickType.SHIFT_LEFT)) {
            for (boolean keeps : new boolean[]{false, true}) {
                Homestead.MEMBER_CACHE.putOrUpdate(row);
                Homestead.MEMBER_CACHE.putOrUpdate(otherRow);
                SelectedLandSession.SESSIONS.clear();
                InventoryManager.unregister(member);
                new AllLandsMenu(member);
                final Object list = InventoryManager.getMenu(member);
                assertNotNull(list);
                if (!keeps) {
                    Homestead.MEMBER_CACHE.remove(11L);
                    Homestead.MEMBER_CACHE.remove(51L);
                }
                Mockito.clearInvocations(member);
                click(member, 10, type);
                if (!keeps) Mockito.verify(member, Mockito.atLeastOnce()).closeInventory();
                if (type == ClickType.LEFT) {
                    assertEquals(keeps, InventoryManager.getMenu(member) instanceof Menu, "menu");
                } else {
                    assertEquals(keeps, SelectedLandSession.SESSIONS.containsKey(member.getUniqueId()), "target");
                }
            }
        }
    }

    /** Asks in the menu, removes the access, then answers: nothing may change. */
    private void question(String name, Runnable open, int slot, String text, java.util.function.Supplier<Object> value) {
        for (boolean keeps : new boolean[]{false, true}) {
            Homestead.MEMBER_CACHE.putOrUpdate(row);
            InventoryManager.unregister(member);
            open.run();
            click(member, slot, ClickType.LEFT);
            // The check of the text happened before the access ended.
            final PlayerInputSession session = PlayerInputSession.SESSIONS.get(member.getUniqueId());
            assertNotNull(session, name);
            final List<Runnable> tasks = new ArrayList<>();
            Mockito.doAnswer(call -> {
                tasks.add(call.getArgument(0));
                return null;
            }).when(Homestead.getInstance()).runSyncTask(Mockito.any());
            final Object before = value.get();
            session.onChat(new AsyncPlayerChatEvent(false, member, text, new HashSet<>()));
            assertEquals(1, tasks.size(), name + ": the text was refused");
            if (!keeps) MemberManager.removeMemberFromLand(member, 10);
            tasks.getFirst().run();
            if (keeps) assertNotEquals(before, value.get(), name);
            else assertEquals(before, value.get(), name);
            PlayerInputSession.SESSIONS.clear();
        }
    }

    private Runnable settings() {
        return () -> new MiscellaneousSettingsMenu(member, land);
    }

    private Runnable rent() {
        final LandsFile config = Resources.get(ResourceType.Lands);
        Mockito.when(config.isRentingEnabled()).thenReturn(true);
        Mockito.when(config.getMaxRentPrice()).thenReturn(100.0);
        Mockito.when(config.getMaxRentDays()).thenReturn(100);
        Mockito.when(config.getMaxSecurityDeposit()).thenReturn(100.0);
        return () -> new RentConfigMenu(member, land, subsetArea);
    }

    @Test
    void renameIsCheckedAtTheAnswer() {
        question("rename", settings(), 10, "newname", () -> land.getName());
    }

    @Test
    void displayNameIsCheckedAtTheAnswer() {
        question("display name", settings(), 11, "newname", () -> land.getDisplayName());
    }

    @Test
    void descriptionIsCheckedAtTheAnswer() {
        question("description", settings(), 12, "long text", () -> land.getDescription());
    }

    @Test
    void rentPriceIsCheckedAtTheAnswer() {
        question("price", rent(), 10, "5", () -> subsetArea.getRent().getPrice());
    }

    @Test
    void rentDurationIsCheckedAtTheAnswer() {
        question("duration", rent(), 11, "5", () -> subsetArea.getRent().getDuration());
    }

    @Test
    void rentDepositIsCheckedAtTheAnswer() {
        question("deposit", rent(), 13, "5", () -> subsetArea.getRent().getSecurityDeposit());
    }

    @Test
    void rentNoticeIsCheckedAtTheAnswer() {
        subsetArea.setRent(new SeRent(new UUID(1, 9), 1000L, 1L, Long.MAX_VALUE, 0.0, 5.0));
        question("notice", rent(), 14, "5", () -> subsetArea.getRent().hasNoticeToVacate());
    }

    @Test
    void subsetAreaNameIsCheckedAtTheAnswer() {
        question("subset-area", () -> new SubsetAreaMenu(member, land, subsetArea), 11, "newname", () -> subsetArea.getName());
    }

    @Test
    void theBankOfALandDeletedInItsMenuIsPaid() {
        land.setBank(40);
        new MiscellaneousSettingsMenu(owner, land);
        final double[] paid = new double[1];
        try (MockedStatic<me.tayebyassine.homestead.utility.player.PlayerBank> bank = Mockito.mockStatic(me.tayebyassine.homestead.utility.player.PlayerBank.class, call -> {
            if (call.getMethod().getName().equals("deposit")) {
                paid[0] += call.getArgument(1, Double.class);
                return true;
            }
            return Mockito.RETURNS_DEFAULTS.answer(call);
        })) {
            click(owner, 16, ClickType.SHIFT_RIGHT);
            assertNotNull(Homestead.LAND_CACHE.get(10L));
            click(owner, 16, ClickType.SHIFT_RIGHT);
        }
        assertNull(Homestead.LAND_CACHE.get(10L));
        assertEquals(40, paid[0]);
    }

    @Test
    void transferIsCheckedAtTheAnswer() {
        final Player heir = player(6);
        for (boolean keeps : new boolean[]{false, true}) {
            land.setOwner(owner);
            InventoryManager.unregister(owner);
            new MiscellaneousSettingsMenu(owner, land);
            final List<Runnable> tasks = new ArrayList<>();
            click(owner, TRANSFER_SLOT, ClickType.LEFT);
            final PlayerInputSession session = PlayerInputSession.SESSIONS.get(owner.getUniqueId());
            assertNotNull(session);
            Mockito.doAnswer(call -> {
                tasks.add(call.getArgument(0));
                return null;
            }).when(Homestead.getInstance()).runSyncTask(Mockito.any());
            session.onChat(new AsyncPlayerChatEvent(false, owner, "player6", new HashSet<>()));
            assertEquals(1, tasks.size(), "the text was refused");
            if (!keeps) land.setOwner(member);
            tasks.getFirst().run();
            assertEquals(keeps ? heir.getUniqueId() : member.getUniqueId(), land.getOwnerId());
            PlayerInputSession.SESSIONS.clear();
        }
    }

    private static final int TRANSFER_SLOT = 14;
}
