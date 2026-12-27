package me.tayebyassine.homestead;

import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.commands.standard.subcommands.*;
import me.tayebyassine.homestead.database.models.*;
import me.tayebyassine.homestead.database.models.serialize.SeBlock;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.gui.InventoryManager;
import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.listeners.util.LandProtection;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.LandManager;
import me.tayebyassine.homestead.database.models.Member.LinkageType;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.*;
import me.tayebyassine.homestead.sessions.*;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.player.AsyncPlayerChatEvent;
import org.bukkit.inventory.Inventory;
import org.junit.jupiter.api.*;
import me.tayebyassine.homestead.managers.WarManager;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;
import me.tayebyassine.homestead.utility.player.PlayerPermissions;

class AccessTest {

    private static final UUID WORLD = new UUID(0, 99);
    private MockedStatic<Messages> messages;
    private final Map<String, Player> players = new HashMap<>();
    private Land land;
    private Land other;

    private Player player(String name, int id, boolean op) {
        final Player player = Mockito.mock(Player.class, Mockito.RETURNS_DEEP_STUBS);
        Mockito.when(player.getUniqueId()).thenReturn(new UUID(1, id));
        Mockito.when(player.getName()).thenReturn(name);
        Mockito.when(player.isOp()).thenReturn(op);
        Mockito.when(player.isOnline()).thenReturn(true);
        Mockito.when(player.getPlayer()).thenReturn(player);
        Mockito.when(player.getPersistentDataContainer().get(Mockito.any(), Mockito.any())).thenReturn(null);
        Mockito.when(org.bukkit.Bukkit.getServer().getPlayer(new UUID(1, id))).thenReturn(player);
        Mockito.when(org.bukkit.Bukkit.getServer().getOfflinePlayer(new UUID(1, id))).thenReturn(player);
        players.put(name, player);
        return player;
    }

    private Member member(Player player, long landId, long controlFlags) {
        final Group group = new Group(landId, "g" + player.getName(), 0, 0, controlFlags);
        Homestead.GROUP_CACHE.putOrUpdate(group);
        final Member member = new Member(Homestead.getSnowflake().nextId(), player.getUniqueId(), LinkageType.LAND, landId, group.getUniqueId(), 0, 1);
        Homestead.MEMBER_CACHE.putOrUpdate(member);
        return member;
    }

    private Player p(String name) {
        return players.get(name);
    }

    @BeforeEach
    void setUp() {
        Fixture.reset();
        messages = Mockito.mockStatic(Messages.class);
        SelectedLandSession.SESSIONS.clear();
        MergeLandRequest.REQUESTS.clear();
        player("owner", 1, false);
        player("with", 2, false);
        player("without", 3, false);
        player("former", 4, false);
        player("stranger", 5, false);
        player("op", 6, true);
        land = new Land(10, "a", p("owner").getUniqueId(), 1);
        other = new Land(20, "b", p("stranger").getUniqueId(), 1);
        Homestead.LAND_CACHE.putOrUpdate(land);
        Homestead.LAND_CACHE.putOrUpdate(other);
        long all = 0;
        for (ControlFlag flag : ControlFlag.values()) all |= flag.getBitmask();
        member(p("with"), 10, all);
        member(p("without"), 10, 0);
        MemberManager.removeMemberFromLand(p("former"), 10);
    }

    @AfterEach
    void tearDown() {
        messages.close();
    }

    // ---- default deny ----

    @Test
    void controlFlagsAreDeniedByDefault() {
        for (ControlFlag flag : ControlFlag.values()) {
            assertTrue(PlayerPermissions.hasControlFlagPermission(land, p("owner"), flag), flag.name());
            assertTrue(PlayerPermissions.hasControlFlagPermission(land, p("op"), flag), flag.name());
            assertTrue(PlayerPermissions.hasControlFlagPermission(land, p("with"), flag), flag.name());
            assertFalse(PlayerPermissions.hasControlFlagPermission(land, p("without"), flag), flag.name());
            assertFalse(PlayerPermissions.hasControlFlagPermission(land, p("stranger"), flag), flag.name());
        }
    }

    @Test
    void controlFlagsEndWithTheMembership() {
        final Player former = p("former");
        member(former, 10, ~0L);
        assertTrue(PlayerPermissions.hasControlFlagPermission(land, former, ControlFlag.CLAIM_CHUNKS));
        MemberManager.removeMemberFromLand(former, 10);
        assertFalse(PlayerPermissions.hasControlFlagPermission(land, former, ControlFlag.CLAIM_CHUNKS));
    }

    @Test
    void controlFlagsEndWithTheOwnership() {
        land.setOwner(p("stranger"));
        assertFalse(PlayerPermissions.hasControlFlagPermission(land, p("owner"), ControlFlag.CLAIM_CHUNKS));
        assertTrue(PlayerPermissions.hasControlFlagPermission(land, p("stranger"), ControlFlag.CLAIM_CHUNKS));
    }

    @Test
    void controlFlagsOfAMissingLandAreDenied() {
        for (String name : List.of("owner", "with", "stranger")) {
            assertFalse(PlayerPermissions.hasControlFlagPermission(404L, p(name), ControlFlag.CLAIM_CHUNKS), name);
        }
    }

    @Test
    void playerFlagsOfAMissingLandAreForOperators() {
        assertFalse(PlayerPermissions.hasPlayerFlagPermission(404L, p("stranger"), PlayerFlag.BREAK_BLOCKS));
        assertTrue(PlayerPermissions.hasPlayerFlagPermission(404L, p("op"), PlayerFlag.BREAK_BLOCKS));
        assertFalse(PlayerPermissions.hasPlayerFlagPermission(404L, 1L, p("stranger"), PlayerFlag.BREAK_BLOCKS));
        assertTrue(PlayerPermissions.hasPlayerFlagPermission(404L, 1L, p("op"), PlayerFlag.BREAK_BLOCKS));
    }

    @Test
    void rentersAndMembersOfASubsetAreaKeepTheirRights() {
        final PlayerFlag flag = PlayerFlag.BREAK_BLOCKS;
        final Player renter = p("stranger");
        final SubsetArea area = new SubsetArea(12, 10, "s", WORLD, Mockito.mock(SeBlock.class),
                Mockito.mock(SeBlock.class), 0, new SeRent(), 1);
        Homestead.SUBSET_AREA_CACHE.putOrUpdate(area);
        land.setPlayerFlags(0);
        assertFalse(PlayerPermissions.hasPlayerFlagPermission(land, renter, flag));
        assertFalse(PlayerPermissions.hasPlayerFlagPermission(land, area, renter, flag));
        area.setRent(new SeRent(renter.getUniqueId(), 1, 1, Long.MAX_VALUE, 0, 0));
        assertTrue(PlayerPermissions.hasPlayerFlagPermission(land, area, renter, flag));
        area.setRent(new SeRent());
        land.setRent(new SeRent(renter.getUniqueId(), 1, 1, Long.MAX_VALUE, 0, 0));
        assertTrue(PlayerPermissions.hasPlayerFlagPermission(land, renter, flag));
        land.setRent(new SeRent());
        final Group group = new Group(12, "renter", 0, flag.getBitmask(), 0);
        Homestead.GROUP_CACHE.putOrUpdate(group);
        Homestead.MEMBER_CACHE.putOrUpdate(new Member(13, renter.getUniqueId(), LinkageType.SUBSET_AREA, 12, group.getUniqueId(), 0, 1));
        assertTrue(PlayerPermissions.hasPlayerFlagPermission(land, area, renter, flag));
        assertFalse(PlayerPermissions.hasPlayerFlagPermission(land, renter, flag));
        assertFalse(PlayerPermissions.hasPermissionToManageLand(land, renter));
    }

    @Test
    void nobodyBelongsToARemovedLand() {
        for (String name : List.of("owner", "op", "with")) {
            assertTrue(PlayerPermissions.hasPermissionToManageLand(land, p(name)), name);
        }
        Homestead.LAND_CACHE.remove(10L);
        for (String name : List.of("owner", "op", "with")) {
            assertFalse(PlayerPermissions.hasPermissionToManageLand(land, p(name)), name);
        }
    }

    @Test
    void chunkOfAMissingLandIsClosed() {
        final World world = Fixture.world(WORLD);
        final org.bukkit.Chunk chunk = Mockito.mock(org.bukkit.Chunk.class);
        Mockito.when(chunk.getWorld()).thenReturn(world);
        final Location location = new Location(world, 0, 64, 0);
        assertTrue(LandProtection.hasPermission(p("stranger"), chunk, location, PlayerFlag.BREAK_BLOCKS));
        final Chunk lost = new Chunk(30, 404, WORLD, 0, 0, 1, false);
        Homestead.CHUNK_CACHE.putOrUpdate(lost);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(lost);
        assertFalse(LandProtection.hasPermission(p("stranger"), chunk, location, PlayerFlag.BREAK_BLOCKS));
        assertTrue(LandProtection.hasPermission(p("op"), chunk, location, PlayerFlag.BREAK_BLOCKS));
    }

    private void run(SubCommandBuilder command, String player, String... args) {
        SelectedLandSession.SESSIONS.put(p(player).getUniqueId(), 10L);
        command.onExecution(p(player), args);
    }

    @Test
    void timeNeedsItsFlag() {
        for (String name : List.of("without", "stranger", "former")) {
            run(new SetTimeSubCmd(), name, "Noon");
            assertEquals(0, land.getTime(), name);
        }
        for (String name : List.of("with", "owner", "op")) {
            land.setTime(0);
            run(new SetTimeSubCmd(), name, "Noon");
            assertNotEquals(0, land.getTime(), name);
        }
    }

    @Test
    void weatherNeedsItsFlag() {
        for (String name : List.of("without", "stranger", "former")) {
            run(new SetWeatherSubCmd(), name, "Rain");
            assertEquals(0, land.getWeather(), name);
        }
        for (String name : List.of("with", "owner", "op")) {
            land.setWeather(0);
            run(new SetWeatherSubCmd(), name, "Rain");
            assertNotEquals(0, land.getWeather(), name);
        }
    }

    @Test
    void mapColorIsForTheOwner() {
        final ConfigFile config = Resources.get(ResourceType.Config);
        Mockito.when(config.isDynamicMapsEnabled()).thenReturn(true);
        for (String name : List.of("without", "with", "stranger")) {
            run(new SetMapColorSubCmd(), name, "red");
            assertEquals(0, land.getMapColor(), name);
        }
        run(new SetMapColorSubCmd(), "owner", "red");
        assertNotEquals(0, land.getMapColor());
    }

    @Test
    void mapIconIsForTheOwner() {
        final ConfigFile config = Resources.get(ResourceType.Config);
        Mockito.when(config.isDynamicMapsEnabled()).thenReturn(true);
        Mockito.when(config.isDynamicMapsIconsEnabled()).thenReturn(true);
        for (String name : List.of("without", "with", "stranger")) {
            run(new SetMapIconSubCmd(), name, "Default");
            assertNull(land.getMapIcon(), name);
        }
        run(new SetMapIconSubCmd(), "owner", "Default");
        assertEquals("Default", land.getMapIcon());
    }

    @Test
    void memberTaxIsForTheOwner() {
        final LandsFile config = Resources.get(ResourceType.Lands);
        Mockito.when(config.isTaxesEnabled()).thenReturn(true);
        Mockito.when(config.getMaxTax()).thenReturn(100.0);
        for (String name : List.of("without", "with", "stranger")) {
            run(new SetMemberTaxSubCmd(), name, "5");
            assertEquals(0.0, land.getTaxes(), name);
        }
        run(new SetMemberTaxSubCmd(), "owner", "5");
        assertEquals(5.0, land.getTaxes());
    }

    @Test
    void surrenderIsForTheOwner() {
        final LandsFile config = Resources.get(ResourceType.Lands);
        Mockito.when(config.isWarsEnabled()).thenReturn(true);
        final War war = new War(50, "w", "w", "", List.of(10L, 20L), 0, 1, War.WagerType.MONEY, 0, 0, 0, 0);
        Homestead.WAR_CACHE.putOrUpdate(war);
        for (String name : List.of("without", "with", "former")) {
            run(new WarSubCmd(), name, "surrender");
            assertEquals(2, war.getLandIds().size(), name);
        }
        run(new WarSubCmd(), "owner", "surrender");
        assertTrue(war.getLandIds().size() < 2 || Homestead.WAR_CACHE.isEmpty());
    }

    @Test
    void aWarMayEndAtTheSameMoment() {
        final LandsFile config = Resources.get(ResourceType.Lands);
        Mockito.when(config.isWarsEnabled()).thenReturn(true);
        try (MockedStatic<WarManager> wars = Mockito.mockStatic(WarManager.class)) {
            // It was there when somebody asked a moment before.
            wars.when(() -> WarManager.isLandInWar(Mockito.anyLong())).thenReturn(true);
            run(new WarSubCmd(), "owner", "surrender");
            messages.verify(() -> Messages.send(p("owner"), "commands.war.not_in_war"));

            final org.bukkit.event.entity.PlayerDeathEvent death = Mockito.mock(org.bukkit.event.entity.PlayerDeathEvent.class);
            final Player dead = p("owner");
            Mockito.when(death.getEntity()).thenReturn(dead);
            assertDoesNotThrow(() -> new me.tayebyassine.homestead.listeners.player.PlayerDeathListener().onPlayerDeath(death));
            wars.verify(() -> WarManager.isOwnershipWar(Mockito.any()), Mockito.never());
        }
    }

    // ---- target ----

    @Test
    void targetNeedsAccess() {
        for (Player player : players.values()) {
            SelectedLandSession.SESSIONS.put(player.getUniqueId(), 10L);
        }
        for (String name : List.of("owner", "with", "without", "op")) {
            assertSame(land, SelectedLandSession.get(p(name)), name);
        }
        assertNull(SelectedLandSession.get(p("former")));
        assertNull(SelectedLandSession.get(p("stranger")));
    }

    @Test
    void targetEndsWithTheMembershipAndIsNotForgotten() {
        final Player player = p("with");
        SelectedLandSession.SESSIONS.put(player.getUniqueId(), 10L);
        MemberManager.removeMemberFromLand(player, 10);
        assertNull(SelectedLandSession.get(player));
        assertEquals(10L, SelectedLandSession.SESSIONS.get(player.getUniqueId()));
        member(player, 10, 0);
        assertSame(land, SelectedLandSession.get(player));
    }

    @Test
    void targetEndsWithTheOwnership() {
        final Player owner = p("owner");
        SelectedLandSession.SESSIONS.put(owner.getUniqueId(), 10L);
        land.setOwner(p("stranger"));
        assertNull(SelectedLandSession.get(owner));
    }

    @Test
    void targetOfAnOperatorByPermissionStays() {
        final Player staff = p("former");
        Mockito.when(staff.hasPermission("homestead.operator")).thenReturn(true);
        SelectedLandSession.SESSIONS.put(staff.getUniqueId(), 10L);
        assertSame(land, SelectedLandSession.get(staff));
    }

    @Test
    void noTargetIsChosenBeforeTheImport() {
        final LandsFile config = Resources.get(ResourceType.Lands);
        Mockito.when(config.isAutomaticTargetEnabled()).thenReturn(true);
        SelectedLandSession.SESSIONS.put(p("stranger").getUniqueId(), 30L);
        Fixture.imported(false);
        assertNull(SelectedLandSession.get(p("stranger")));
        assertEquals(30L, SelectedLandSession.SESSIONS.get(p("stranger").getUniqueId()));
        Fixture.imported(true);
        assertSame(other, SelectedLandSession.get(p("stranger")));
    }

    @Test
    void storedTargetNeedsAccess() {
        final Player stranger = p("stranger");
        Mockito.when(stranger.getPersistentDataContainer().get(Mockito.any(), Mockito.any())).thenReturn(10L);
        assertNull(SelectedLandSession.get(stranger));
    }

    @Test
    void targetOfAFormerOperatorEnds() {
        final Player op = p("op");
        SelectedLandSession.SESSIONS.put(op.getUniqueId(), 10L);
        Mockito.when(op.isOp()).thenReturn(false);
        assertNull(SelectedLandSession.get(op));
    }

    @Test
    void invalidTargetFallsBackToAnOwnLand() {
        final LandsFile config = Resources.get(ResourceType.Lands);
        Mockito.when(config.isAutomaticTargetEnabled()).thenReturn(true);
        SelectedLandSession.SESSIONS.put(p("stranger").getUniqueId(), 10L);
        assertSame(other, SelectedLandSession.get(p("stranger")));
    }

    // ---- removed objects ----

    @Test
    void removedObjectsStayRemoved() {
        final Member member = member(p("former"), 10, 0);
        Homestead.MEMBER_CACHE.remove(member.getUniqueId());
        member.getGroup().setControlFlags(~0L);
        assertFalse(Homestead.MEMBER_CACHE.containsKey(member.getUniqueId()));
        Homestead.LAND_CACHE.remove(10L);
        land.setName("back");
        assertFalse(Homestead.LAND_CACHE.containsKey(10L));
        final War war = new War(50, "w", "w", "", List.of(10L, 20L), 0, 1, War.WagerType.MONEY, 0, 0, 0, 0);
        war.setPrize(1);
        assertTrue(Homestead.WAR_CACHE.isEmpty());
        final Invite invite = new Invite(51, 10, new UUID(1, 5), 1);
        invite.setPlayerId(new UUID(1, 6));
        assertTrue(Homestead.INVITE_CACHE.isEmpty());
        final Level level = new Level(52, 10, 0, 0, 0, 1);
        level.setLevel(3);
        assertTrue(Homestead.LEVEL_CACHE.isEmpty());
        final Ban ban = new Ban(53, 10, new UUID(1, 5), "reason", 1);
        ban.setReason("other");
        assertTrue(Homestead.BAN_CACHE.isEmpty());
        final AuditLog log = new AuditLog(54, 10, "a", "m", 1, false);
        log.setRead(true);
        assertTrue(Homestead.AUDIT_LOG_CACHE.isEmpty());
        final Rate rate = new Rate(55, 10, new UUID(1, 5), 1, 1);
        rate.setRate(2);
        assertTrue(Homestead.RATE_CACHE.isEmpty());
        final SubsetArea area = new SubsetArea(56, 10, "s", WORLD, Mockito.mock(SeBlock.class),
                Mockito.mock(SeBlock.class), 0, new SeRent(), 1);
        area.setName("other");
        assertTrue(Homestead.SUBSET_AREA_CACHE.isEmpty());
    }

    @Test
    void aReplacedObjectDoesNotOverwriteTheNewOne() {
        final Land copy = new Land(10, "copy", p("owner").getUniqueId(), 1);
        Homestead.LAND_CACHE.putOrUpdate(copy);
        land.setName("old");
        assertSame(copy, Homestead.LAND_CACHE.get(10L));
    }

    @Test
    void removedChunkDoesNotTakeThePlaceOfAnother() {
        final Chunk old = new Chunk(30, 10, WORLD, 0, 0, 1, false);
        final Chunk now = new Chunk(31, 20, WORLD, 0, 0, 1, false);
        Homestead.CHUNK_CACHE.putOrUpdate(now);
        Homestead.LAND_INDEXED_CHUNK_CACHE.add(now);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(now);
        old.setForceLoaded(true);
        assertFalse(Homestead.CHUNK_CACHE.containsKey(30L));
        assertSame(now, me.tayebyassine.homestead.managers.ChunkManager.findChunk(WORLD, 0, 0));
        now.setLandId(10);
        assertEquals(10, me.tayebyassine.homestead.managers.ChunkManager.findChunk(WORLD, 0, 0).getLandId());
        assertTrue(me.tayebyassine.homestead.managers.ChunkManager.getChunksOfLand(20L).isEmpty());
        assertEquals(1, me.tayebyassine.homestead.managers.ChunkManager.getChunksOfLand(10L).size());
    }

    // ---- repeated checks ----

    @Test
    void menuChecksAgainOnOpenAndOnEveryClick() {
        final MenusFile menus = Resources.get(ResourceType.Menus);
        Mockito.when(menus.getMenuTitle(Mockito.anyString())).thenReturn("title");
        final Inventory inventory = Mockito.mock(Inventory.class);
        Mockito.when(inventory.getSize()).thenReturn(9);
        Mockito.when(org.bukkit.Bukkit.getServer().createInventory(Mockito.any(), Mockito.anyInt(), Mockito.anyString())).thenReturn(inventory);
        final boolean[] allowed = {true};
        final AtomicInteger clicks = new AtomicInteger();
        final Player player = p("with");
        final Menu menu = Menu.builder("k", 9).requires(() -> allowed[0])
                .button(0, null, (p, e) -> clicks.incrementAndGet()).build();
        menu.open(player);
        assertSame(menu, InventoryManager.getMenu(player));
        final InventoryClickEvent event = Mockito.mock(InventoryClickEvent.class);
        Mockito.when(event.getWhoClicked()).thenReturn(player);
        Mockito.when(event.getInventory()).thenReturn(inventory);
        Mockito.when(event.getClick()).thenReturn(ClickType.LEFT);
        menu.onInventoryClick(event);
        assertEquals(1, clicks.get());
        allowed[0] = false;
        InventoryManager.unregister(player);
        InventoryManager.register(player, menu);
        menu.onInventoryClick(event);
        assertEquals(1, clicks.get());
        InventoryManager.unregister(player);
        menu.open(player);
        assertNull(InventoryManager.getMenu(player));
    }

    @Test
    void answerIsCheckedAgain() {
        final ConfigFile config = Resources.get(ResourceType.Config);
        Mockito.when(config.getPlayerInputType()).thenReturn("none");
        for (boolean allowed : new boolean[]{true, false}) {
            final AtomicInteger answers = new AtomicInteger();
            final PlayerInputSession session = PlayerInputSession.builder(Homestead.getInstance(), p("with"))
                    .validator(message -> true).requires(() -> allowed)
                    .callback((player, message) -> answers.incrementAndGet()).build();
            session.onChat(new AsyncPlayerChatEvent(false, p("with"), "text", new HashSet<>()));
            assertEquals(allowed ? 1 : 0, answers.get());
        }
    }

    private void acceptMerge() {
        SelectedLandSession.SESSIONS.put(p("owner").getUniqueId(), 10L);
        new MergeAcceptLandSubCmd().onExecution(p("owner"), new String[0]);
    }

    @Test
    void mergeNeedsTheOwnerWhoAsked() {
        MergeLandRequest.newMergeRequest(other, land);
        other.setOwner(p("former"));
        try (MockedStatic<LandManager> lands = Mockito.mockStatic(LandManager.class, Mockito.CALLS_REAL_METHODS)) {
            lands.when(() -> LandManager.tryToMerge(Mockito.any(), Mockito.any(), Mockito.any())).thenAnswer(call -> null);
            acceptMerge();
            lands.verify(() -> LandManager.tryToMerge(Mockito.any(), Mockito.any(), Mockito.any()), Mockito.never());
            other.setOwner(p("stranger"));
            acceptMerge();
            lands.verify(() -> LandManager.tryToMerge(other, land, p("stranger").getUniqueId()));
        }
    }

    @Test
    void mergeDoesNotDuplicateMembers() {
        final Member double1;
        final Member owner;
        final Member fresh;
        try (MockedStatic<LandManager> lands = Mockito.mockStatic(LandManager.class, Mockito.CALLS_REAL_METHODS)) {
            // Stubbing runs the real method once, so the land is filled afterwards.
            lands.when(() -> LandManager.deleteLand(20L)).thenAnswer(call -> null);
            Homestead.LAND_CACHE.putOrUpdate(other);
            other.reopenBank(0);
            double1 = member(p("with"), 20, ~0L);
            owner = member(p("owner"), 20, ~0L);
            fresh = member(p("former"), 20, 0);
            LandManager.mergeLands(other, land);
        }
        assertEquals(20, double1.getLandId());
        assertEquals(20, owner.getLandId());
        assertEquals(10, fresh.getLandId());
    }
}
