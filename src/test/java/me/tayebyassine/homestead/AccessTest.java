package me.tayebyassine.homestead;

import me.tayebyassine.homestead.commands.SubCommandBuilder;
import me.tayebyassine.homestead.commands.standard.subcommands.*;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.gui.InventoryManager;
import me.tayebyassine.homestead.gui.Menu;
import me.tayebyassine.homestead.listeners.util.RegionProtection;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.managers.RegionManager;
import me.tayebyassine.homestead.models.*;
import me.tayebyassine.homestead.models.RegionMember.LinkageType;
import me.tayebyassine.homestead.models.serialize.SeRent;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.*;
import me.tayebyassine.homestead.sessions.*;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import me.tayebyassine.homestead.util.minecraft.players.PlayerUtility;
import org.bukkit.Chunk;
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

class AccessTest {

    private static final UUID WORLD = new UUID(0, 99);
    private MockedStatic<Messages> messages;
    private final Map<String, Player> players = new HashMap<>();
    private Region region;
    private Region other;

    private Player player(String name, int id, boolean op) {
        Player player = Mockito.mock(Player.class, Mockito.RETURNS_DEEP_STUBS);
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

    private RegionMember member(Player player, long regionId, long controlFlags) {
        RegionMember member = new RegionMember(Homestead.getSnowflake().nextId(), player.getUniqueId(), LinkageType.REGION, regionId, 0, controlFlags, 0, 1);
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
        TargetRegionSession.SESSIONS.clear();
        MergeRegionRequest.REQUESTS.clear();
        player("owner", 1, false);
        player("with", 2, false);
        player("without", 3, false);
        player("former", 4, false);
        player("stranger", 5, false);
        player("op", 6, true);
        region = new Region(10, "a", p("owner").getUniqueId(), 1);
        other = new Region(20, "b", p("stranger").getUniqueId(), 1);
        Homestead.REGION_CACHE.putOrUpdate(region);
        Homestead.REGION_CACHE.putOrUpdate(other);
        long all = 0;
        for (ControlFlag flag : ControlFlag.values()) all |= flag.getBitmask();
        member(p("with"), 10, all);
        member(p("without"), 10, 0);
        MemberManager.removeMemberFromRegion(p("former"), 10);
    }

    @AfterEach
    void tearDown() {
        messages.close();
    }

    // ---- default deny ----

    @Test
    void controlFlagsAreDeniedByDefault() {
        for (ControlFlag flag : ControlFlag.values()) {
            assertTrue(PlayerUtility.hasControlPermissionFlag(region, p("owner"), flag, true), flag.name());
            assertTrue(PlayerUtility.hasControlPermissionFlag(region, p("op"), flag, true), flag.name());
            assertTrue(PlayerUtility.hasControlPermissionFlag(region, p("with"), flag, true), flag.name());
            assertFalse(PlayerUtility.hasControlPermissionFlag(region, p("without"), flag, true), flag.name());
            assertFalse(PlayerUtility.hasControlPermissionFlag(region, p("stranger"), flag, true), flag.name());
        }
    }

    @Test
    void controlFlagsEndWithTheMembership() {
        Player former = p("former");
        member(former, 10, ~0L);
        assertTrue(PlayerUtility.hasControlPermissionFlag(region, former, ControlFlag.CLAIM_CHUNKS, true));
        MemberManager.removeMemberFromRegion(former, 10);
        assertFalse(PlayerUtility.hasControlPermissionFlag(region, former, ControlFlag.CLAIM_CHUNKS, true));
    }

    @Test
    void controlFlagsEndWithTheOwnership() {
        region.setOwner(p("stranger"));
        assertFalse(PlayerUtility.hasControlPermissionFlag(region, p("owner"), ControlFlag.CLAIM_CHUNKS, true));
        assertTrue(PlayerUtility.hasControlPermissionFlag(region, p("stranger"), ControlFlag.CLAIM_CHUNKS, true));
    }

    @Test
    void controlFlagsOfAMissingRegionAreDenied() {
        for (String name : List.of("owner", "with", "stranger")) {
            assertFalse(PlayerUtility.hasControlPermissionFlag(404L, p(name), ControlFlag.CLAIM_CHUNKS, true), name);
        }
    }

    @Test
    void playerFlagsOfAMissingRegionAreForOperators() {
        assertFalse(PlayerUtility.hasPermissionFlag(404L, p("stranger"), PlayerFlag.BREAK_BLOCKS, false));
        assertTrue(PlayerUtility.hasPermissionFlag(404L, p("op"), PlayerFlag.BREAK_BLOCKS, false));
        assertFalse(PlayerUtility.hasPermissionFlag(404L, 1L, p("stranger"), PlayerFlag.BREAK_BLOCKS, false));
        assertTrue(PlayerUtility.hasPermissionFlag(404L, 1L, p("op"), PlayerFlag.BREAK_BLOCKS, false));
    }

    @Test
    void rentersAndMembersOfASubAreaKeepTheirRights() {
        PlayerFlag flag = PlayerFlag.BREAK_BLOCKS;
        Player renter = p("stranger");
        SubArea area = new SubArea(12, 10, "s", WORLD, Mockito.mock(me.tayebyassine.homestead.models.serialize.SeBlock.class),
                Mockito.mock(me.tayebyassine.homestead.models.serialize.SeBlock.class), 0, new SeRent(), 1);
        Homestead.SUBAREA_CACHE.putOrUpdate(area);
        region.setPlayerFlags(0);
        assertFalse(PlayerUtility.hasPermissionFlag(region, renter, flag, false));
        assertFalse(PlayerUtility.hasPermissionFlag(region, area, renter, flag, false));
        area.setRent(new SeRent(renter.getUniqueId(), 1, 1, Long.MAX_VALUE, 0, 0));
        assertTrue(PlayerUtility.hasPermissionFlag(region, area, renter, flag, false));
        area.setRent(new SeRent());
        region.setRent(new SeRent(renter.getUniqueId(), 1, 1, Long.MAX_VALUE, 0, 0));
        assertTrue(PlayerUtility.hasPermissionFlag(region, renter, flag, false));
        region.setRent(new SeRent());
        Homestead.MEMBER_CACHE.putOrUpdate(new RegionMember(13, renter.getUniqueId(), LinkageType.SUBAREA, 12, flag.getBitmask(), 0, 0, 1));
        assertTrue(PlayerUtility.hasPermissionFlag(region, area, renter, flag, false));
        assertFalse(PlayerUtility.hasPermissionFlag(region, renter, flag, false));
        assertFalse(PlayerUtility.belongsToRegion(region, renter));
    }

    @Test
    void nobodyBelongsToARemovedRegion() {
        for (String name : List.of("owner", "op", "with")) {
            assertTrue(PlayerUtility.belongsToRegion(region, p(name)), name);
        }
        Homestead.REGION_CACHE.remove(10L);
        for (String name : List.of("owner", "op", "with")) {
            assertFalse(PlayerUtility.belongsToRegion(region, p(name)), name);
        }
    }

    @Test
    void chunkOfAMissingRegionIsClosed() {
        World world = Fixture.world(WORLD);
        Chunk chunk = Mockito.mock(Chunk.class);
        Mockito.when(chunk.getWorld()).thenReturn(world);
        Location location = new Location(world, 0, 64, 0);
        assertTrue(RegionProtection.hasPermission(p("stranger"), chunk, location, PlayerFlag.BREAK_BLOCKS));
        RegionChunk lost = new RegionChunk(30, 404, WORLD, 0, 0, 1, false);
        Homestead.CHUNK_CACHE.putOrUpdate(lost);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(lost);
        assertFalse(RegionProtection.hasPermission(p("stranger"), chunk, location, PlayerFlag.BREAK_BLOCKS));
        assertTrue(RegionProtection.hasPermission(p("op"), chunk, location, PlayerFlag.BREAK_BLOCKS));
    }

    private void run(SubCommandBuilder command, String player, String... args) {
        TargetRegionSession.SESSIONS.put(p(player).getUniqueId(), 10L);
        command.onExecution(p(player), args);
    }

    @Test
    void timeNeedsItsFlag() {
        for (String name : List.of("without", "stranger", "former")) {
            run(new SetTimeSubCmd(), name, "Noon");
            assertEquals(0, region.getTime(), name);
        }
        for (String name : List.of("with", "owner", "op")) {
            region.setTime(0);
            run(new SetTimeSubCmd(), name, "Noon");
            assertNotEquals(0, region.getTime(), name);
        }
    }

    @Test
    void weatherNeedsItsFlag() {
        for (String name : List.of("without", "stranger", "former")) {
            run(new SetWeatherSubCmd(), name, "Rain");
            assertEquals(0, region.getWeather(), name);
        }
        for (String name : List.of("with", "owner", "op")) {
            region.setWeather(0);
            run(new SetWeatherSubCmd(), name, "Rain");
            assertNotEquals(0, region.getWeather(), name);
        }
    }

    @Test
    void mapColorIsForTheOwner() {
        ConfigFile config = Resources.get(ResourceType.Config);
        Mockito.when(config.isDynamicMapsEnabled()).thenReturn(true);
        for (String name : List.of("without", "with", "stranger")) {
            run(new SetMapColorSubCmd(), name, "red");
            assertEquals(0, region.getMapColor(), name);
        }
        run(new SetMapColorSubCmd(), "owner", "red");
        assertNotEquals(0, region.getMapColor());
    }

    @Test
    void mapIconIsForTheOwner() {
        ConfigFile config = Resources.get(ResourceType.Config);
        Mockito.when(config.isDynamicMapsEnabled()).thenReturn(true);
        Mockito.when(config.isDynamicMapsIconsEnabled()).thenReturn(true);
        for (String name : List.of("without", "with", "stranger")) {
            run(new SetMapIconSubCmd(), name, "Default");
            assertNull(region.getMapIcon(), name);
        }
        run(new SetMapIconSubCmd(), "owner", "Default");
        assertEquals("Default", region.getMapIcon());
    }

    @Test
    void memberTaxIsForTheOwner() {
        RegionsFile config = Resources.get(ResourceType.Regions);
        Mockito.when(config.isTaxesEnabled()).thenReturn(true);
        Mockito.when(config.getMaxTax()).thenReturn(100.0);
        for (String name : List.of("without", "with", "stranger")) {
            run(new SetMemberTaxSubCmd(), name, "5");
            assertEquals(0.0, region.getTaxes(), name);
        }
        run(new SetMemberTaxSubCmd(), "owner", "5");
        assertEquals(5.0, region.getTaxes());
    }

    @Test
    void surrenderIsForTheOwner() {
        RegionsFile config = Resources.get(ResourceType.Regions);
        Mockito.when(config.isWarsEnabled()).thenReturn(true);
        War war = new War(50, "w", "w", "", List.of(10L, 20L), 0, 1, War.WagerType.MONEY, 0, 0, 0, 0);
        Homestead.WAR_CACHE.putOrUpdate(war);
        for (String name : List.of("without", "with", "former")) {
            run(new WarSubCmd(), name, "surrender");
            assertEquals(2, war.getRegionIds().size(), name);
        }
        run(new WarSubCmd(), "owner", "surrender");
        assertTrue(war.getRegionIds().size() < 2 || Homestead.WAR_CACHE.isEmpty());
    }

    @Test
    void aWarMayEndAtTheSameMoment() {
        RegionsFile config = Resources.get(ResourceType.Regions);
        Mockito.when(config.isWarsEnabled()).thenReturn(true);
        try (MockedStatic<WarManager> wars = Mockito.mockStatic(WarManager.class)) {
            // It was there when somebody asked a moment before.
            wars.when(() -> WarManager.isRegionInWar(Mockito.anyLong())).thenReturn(true);
            run(new WarSubCmd(), "owner", "surrender");
            messages.verify(() -> Messages.send(p("owner"), "commands.war.15"));

            org.bukkit.event.entity.PlayerDeathEvent death = Mockito.mock(org.bukkit.event.entity.PlayerDeathEvent.class);
            Player dead = p("owner");
            Mockito.when(death.getEntity()).thenReturn(dead);
            assertDoesNotThrow(() -> new me.tayebyassine.homestead.listeners.player.PlayerDeathListener().onPlayerDeath(death));
            wars.verify(() -> WarManager.isOwnershipWar(Mockito.any()), Mockito.never());
        }
    }

    // ---- target ----

    @Test
    void targetNeedsAccess() {
        for (Player player : players.values()) {
            TargetRegionSession.SESSIONS.put(player.getUniqueId(), 10L);
        }
        for (String name : List.of("owner", "with", "without", "op")) {
            assertSame(region, TargetRegionSession.getRegion(p(name)), name);
        }
        assertNull(TargetRegionSession.getRegion(p("former")));
        assertNull(TargetRegionSession.getRegion(p("stranger")));
    }

    @Test
    void targetEndsWithTheMembershipAndIsNotForgotten() {
        Player player = p("with");
        TargetRegionSession.SESSIONS.put(player.getUniqueId(), 10L);
        MemberManager.removeMemberFromRegion(player, 10);
        assertNull(TargetRegionSession.getRegion(player));
        assertEquals(10L, TargetRegionSession.SESSIONS.get(player.getUniqueId()));
        member(player, 10, 0);
        assertSame(region, TargetRegionSession.getRegion(player));
    }

    @Test
    void targetEndsWithTheOwnership() {
        Player owner = p("owner");
        TargetRegionSession.SESSIONS.put(owner.getUniqueId(), 10L);
        region.setOwner(p("stranger"));
        assertNull(TargetRegionSession.getRegion(owner));
    }

    @Test
    void targetOfAnOperatorByPermissionStays() {
        Player staff = p("former");
        Mockito.when(staff.hasPermission("homestead.operator")).thenReturn(true);
        TargetRegionSession.SESSIONS.put(staff.getUniqueId(), 10L);
        assertSame(region, TargetRegionSession.getRegion(staff));
    }

    @Test
    void noTargetIsChosenBeforeTheImport() {
        RegionsFile config = Resources.get(ResourceType.Regions);
        Mockito.when(config.isAutoSetTargetRegion()).thenReturn(true);
        TargetRegionSession.SESSIONS.put(p("stranger").getUniqueId(), 30L);
        Fixture.imported(false);
        assertNull(TargetRegionSession.getRegion(p("stranger")));
        assertEquals(30L, TargetRegionSession.SESSIONS.get(p("stranger").getUniqueId()));
        Fixture.imported(true);
        assertSame(other, TargetRegionSession.getRegion(p("stranger")));
    }

    @Test
    void storedTargetNeedsAccess() {
        Player stranger = p("stranger");
        Mockito.when(stranger.getPersistentDataContainer().get(Mockito.any(), Mockito.any())).thenReturn(10L);
        assertNull(TargetRegionSession.getRegion(stranger));
    }

    @Test
    void targetOfAFormerOperatorEnds() {
        Player op = p("op");
        TargetRegionSession.SESSIONS.put(op.getUniqueId(), 10L);
        Mockito.when(op.isOp()).thenReturn(false);
        assertNull(TargetRegionSession.getRegion(op));
    }

    @Test
    void invalidTargetFallsBackToAnOwnRegion() {
        RegionsFile config = Resources.get(ResourceType.Regions);
        Mockito.when(config.isAutoSetTargetRegion()).thenReturn(true);
        TargetRegionSession.SESSIONS.put(p("stranger").getUniqueId(), 10L);
        assertSame(other, TargetRegionSession.getRegion(p("stranger")));
    }

    // ---- removed objects ----

    @Test
    void removedObjectsStayRemoved() {
        RegionMember member = member(p("former"), 10, 0);
        Homestead.MEMBER_CACHE.remove(member.getUniqueId());
        member.setControlFlags(~0L);
        assertFalse(Homestead.MEMBER_CACHE.containsKey(member.getUniqueId()));
        Homestead.REGION_CACHE.remove(10L);
        region.setName("back");
        assertFalse(Homestead.REGION_CACHE.containsKey(10L));
        War war = new War(50, "w", "w", "", List.of(10L, 20L), 0, 1, War.WagerType.MONEY, 0, 0, 0, 0);
        war.setPrize(1);
        assertTrue(Homestead.WAR_CACHE.isEmpty());
        RegionInvite invite = new RegionInvite(51, 10, new UUID(1, 5), 1);
        invite.setPlayerId(new UUID(1, 6));
        assertTrue(Homestead.INVITE_CACHE.isEmpty());
        Level level = new Level(52, 10, 0, 0, 0, 1);
        level.setLevel(3);
        assertTrue(Homestead.LEVEL_CACHE.isEmpty());
        RegionBan ban = new RegionBan(53, 10, new UUID(1, 5), "reason", 1);
        ban.setReason("other");
        assertTrue(Homestead.BAN_CACHE.isEmpty());
        RegionLog log = new RegionLog(54, 10, "a", "m", 1, false);
        log.setRead(true);
        assertTrue(Homestead.LOG_CACHE.isEmpty());
        RegionRate rate = new RegionRate(55, 10, new UUID(1, 5), 1, 1);
        rate.setRate(2);
        assertTrue(Homestead.RATE_CACHE.isEmpty());
        SubArea area = new SubArea(56, 10, "s", WORLD, Mockito.mock(me.tayebyassine.homestead.models.serialize.SeBlock.class),
                Mockito.mock(me.tayebyassine.homestead.models.serialize.SeBlock.class), 0, new SeRent(), 1);
        area.setName("other");
        assertTrue(Homestead.SUBAREA_CACHE.isEmpty());
    }

    @Test
    void aReplacedObjectDoesNotOverwriteTheNewOne() {
        Region copy = new Region(10, "copy", p("owner").getUniqueId(), 1);
        Homestead.REGION_CACHE.putOrUpdate(copy);
        region.setName("old");
        assertSame(copy, Homestead.REGION_CACHE.get(10L));
    }

    @Test
    void removedChunkDoesNotTakeThePlaceOfAnother() {
        RegionChunk old = new RegionChunk(30, 10, WORLD, 0, 0, 1, false);
        RegionChunk now = new RegionChunk(31, 20, WORLD, 0, 0, 1, false);
        Homestead.CHUNK_CACHE.putOrUpdate(now);
        Homestead.REGION_INDEXED_CHUNK_CACHE.add(now);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(now);
        old.setForceLoaded(true);
        assertFalse(Homestead.CHUNK_CACHE.containsKey(30L));
        assertSame(now, me.tayebyassine.homestead.managers.ChunkManager.findChunk(WORLD, 0, 0));
        now.setRegionId(10);
        assertEquals(10, me.tayebyassine.homestead.managers.ChunkManager.findChunk(WORLD, 0, 0).getRegionId());
        assertTrue(me.tayebyassine.homestead.managers.ChunkManager.getChunksOfRegion(20L).isEmpty());
        assertEquals(1, me.tayebyassine.homestead.managers.ChunkManager.getChunksOfRegion(10L).size());
    }

    // ---- repeated checks ----

    @Test
    void menuChecksAgainOnOpenAndOnEveryClick() {
        MenusFile menus = Resources.get(ResourceType.Menus);
        Mockito.when(menus.getMenuTitle(Mockito.anyString())).thenReturn("title");
        Inventory inventory = Mockito.mock(Inventory.class);
        Mockito.when(inventory.getSize()).thenReturn(9);
        Mockito.when(org.bukkit.Bukkit.getServer().createInventory(Mockito.any(), Mockito.anyInt(), Mockito.anyString())).thenReturn(inventory);
        boolean[] allowed = {true};
        AtomicInteger clicks = new AtomicInteger();
        Player player = p("with");
        Menu menu = Menu.builder("k", 9).requires(() -> allowed[0])
                .button(0, null, (p, e) -> clicks.incrementAndGet()).build();
        menu.open(player);
        assertSame(menu, InventoryManager.getMenu(player));
        InventoryClickEvent event = Mockito.mock(InventoryClickEvent.class);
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
        ConfigFile config = Resources.get(ResourceType.Config);
        Mockito.when(config.getPlayerInputType()).thenReturn("none");
        for (boolean allowed : new boolean[]{true, false}) {
            AtomicInteger answers = new AtomicInteger();
            PlayerInputSession session = PlayerInputSession.builder(Homestead.getInstance(), p("with"))
                    .validator(message -> true).requires(() -> allowed)
                    .callback((player, message) -> answers.incrementAndGet()).build();
            session.onChat(new AsyncPlayerChatEvent(false, p("with"), "text", new HashSet<>()));
            assertEquals(allowed ? 1 : 0, answers.get());
        }
    }

    private void acceptMerge() {
        TargetRegionSession.SESSIONS.put(p("owner").getUniqueId(), 10L);
        new MergeAcceptRegionSubCmd().onExecution(p("owner"), new String[0]);
    }

    @Test
    void mergeNeedsTheOwnerWhoAsked() {
        MergeRegionRequest.newMergeRequest(other, region);
        other.setOwner(p("former"));
        try (MockedStatic<RegionManager> regions = Mockito.mockStatic(RegionManager.class, Mockito.CALLS_REAL_METHODS)) {
            regions.when(() -> RegionManager.tryToMerge(Mockito.any(), Mockito.any(), Mockito.any())).thenAnswer(call -> null);
            acceptMerge();
            regions.verify(() -> RegionManager.tryToMerge(Mockito.any(), Mockito.any(), Mockito.any()), Mockito.never());
            other.setOwner(p("stranger"));
            acceptMerge();
            regions.verify(() -> RegionManager.tryToMerge(other, region, p("stranger").getUniqueId()));
        }
    }

    @Test
    void mergeDoesNotDuplicateMembers() {
        RegionMember double1;
        RegionMember owner;
        RegionMember fresh;
        try (MockedStatic<RegionManager> regions = Mockito.mockStatic(RegionManager.class, Mockito.CALLS_REAL_METHODS)) {
            // Stubbing runs the real method once, so the region is filled afterwards.
            regions.when(() -> RegionManager.deleteRegion(20L)).thenAnswer(call -> null);
            Homestead.REGION_CACHE.putOrUpdate(other);
            other.reopenBank(0);
            double1 = member(p("with"), 20, ~0L);
            owner = member(p("owner"), 20, ~0L);
            fresh = member(p("former"), 20, 0);
            RegionManager.mergeRegions(other, region);
        }
        assertEquals(20, double1.getRegionId());
        assertEquals(20, owner.getRegionId());
        assertEquals(10, fresh.getRegionId());
    }
}
