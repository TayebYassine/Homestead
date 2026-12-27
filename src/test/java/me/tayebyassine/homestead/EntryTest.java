package me.tayebyassine.homestead;

import me.tayebyassine.homestead.commands.standard.subcommands.FlySubCmd;
import me.tayebyassine.homestead.database.models.Chunk;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.listeners.player.PlayerLandEnterAndExitListener;
import me.tayebyassine.homestead.managers.BanManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.database.models.War;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.ClaimFlySession;
import org.bukkit.Bukkit;
import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.entity.Player;
import org.bukkit.event.player.*;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.junit.jupiter.api.*;
import org.mockito.Mockito;

import me.tayebyassine.homestead.listeners.protection.PlayerActionHandler;
import me.tayebyassine.homestead.database.models.Member;
import me.tayebyassine.homestead.database.models.SubsetArea;
import me.tayebyassine.homestead.database.models.serialize.SeRent;
import org.bukkit.entity.Boat;
import org.bukkit.entity.Cow;
import org.bukkit.entity.Entity;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.entity.EntityMountEvent;
import org.bukkit.event.vehicle.VehicleMoveEvent;
import java.util.concurrent.CompletableFuture;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Who may be in a land, and how long claim-fly lasts. */
class EntryTest extends LandFixture {

    private final PlayerLandEnterAndExitListener entry = new PlayerLandEnterAndExitListener();
    private Location sentTo;

    @BeforeEach
    void start() {
        ClaimFlySession.SESSIONS.clear();
        for (Player player : List.of(owner, friend, visitor, stranger, op)) {
            Mockito.when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
            entry.onPlayerQuit(new PlayerQuitEvent(player, ""));
        }
        loading = null;
        Mockito.when(world.getSpawnLocation()).thenAnswer(call -> at(FREE));
        Mockito.when(world.getChunkAtAsync(Mockito.any(Location.class))).thenAnswer(call -> loading != null ? loading
                : CompletableFuture.completedFuture(chunk(call.getArgument(0, Location.class).getBlockX() >> 4)));
        Mockito.doAnswer(call -> {
            call.getArgument(1, Runnable.class).run();
            return null;
        }).when(Homestead.getInstance()).runLocationTask(Mockito.any(), Mockito.any());
        Mockito.when(Bukkit.getServer().getWorlds()).thenReturn(List.of(world));
    }

    /** Takes a step in a land; false when the player is sent out. */
    private boolean step(Player player, int land) {
        Mockito.when(player.getLocation()).thenAnswer(call -> at(land));
        return walk(player, land, true);
    }

    private boolean walk(Player player, int land, boolean arrives) {
        sentTo = null;
        teleport = new CompletableFuture<>();
        if (arrives) teleport.complete(true);
        Mockito.when(player.teleportAsync(Mockito.any(Location.class), Mockito.any(TeleportCause.class))).thenAnswer(call -> {
            sentTo = call.getArgument(0);
            return teleport;
        });
        final PlayerMoveEvent event = new PlayerMoveEvent(player, at(land), at(land).add(1, 0, 0));
        entry.onPlayerMove(event);
        Mockito.verify(player, Mockito.never()).teleport(Mockito.any(Location.class), Mockito.any(TeleportCause.class));
        moved = !event.isCancelled();
        return sentTo == null;
    }

    private CompletableFuture<Boolean> teleport;
    private CompletableFuture<org.bukkit.Chunk> loading;
    private boolean moved;

    // ---- bans and trust ----

    @Test
    void enteringStays() {
        assertTrue(step(owner, OWN));
        assertTrue(step(op, OWN));
        assertTrue(step(friend, OWN));
        assertFalse(step(stranger, OWN));
        assertFalse(step(visitor, OWN), "a friend without passthrough");
        flags(visitor, PlayerFlag.PASSTHROUGH);
        assertTrue(step(visitor, OWN));
        assertTrue(step(stranger, NEIGHBOUR));
        assertTrue(step(stranger, FREE));
        assertTrue(step(owner, SECOND));
    }

    @Test
    void aBanEndsTheVisit() {
        assertTrue(step(friend, OWN));
        BanManager.banPlayer(10, friend, "reason");
        assertFalse(step(friend, OWN));
        land.setPlayerFlags(PlayerFlag.PASSTHROUGH.getBitmask());
        assertFalse(step(friend, OWN), "open to everyone else");
        assertTrue(step(stranger, OWN));
        BanManager.banPlayer(10, stranger, "reason");
        assertFalse(step(stranger, OWN), "never a member");
    }

    @Test
    void theEndOfTheMembershipEndsTheVisit() {
        assertTrue(step(friend, OWN));
        MemberManager.removeMemberFromLand(friend, 10);
        assertFalse(step(friend, OWN));
    }

    @Test
    void whatTheLandGaveIsTakenBack() {
        assertTrue(step(friend, OWN));
        MemberManager.removeMemberFromLand(friend, 10);
        Mockito.when(friend.getPlayerTimeOffset()).thenReturn(5L);
        Mockito.clearInvocations(friend);
        step(friend, FREE);
        Mockito.verify(friend).resetPlayerTime();
    }

    @Test
    void otherLandsAreNotForgotten() {
        group(member(friend, 12), PlayerFlag.PASSTHROUGH.getBitmask(), 0);
        assertTrue(step(friend, NEIGHBOUR));
        ClaimFlySession.newSession(friend);
        MemberManager.removeMemberFromLand(friend, 10);
        assertTrue(step(friend, NEIGHBOUR));
        assertTrue(ClaimFlySession.hasSession(friend));
    }

    @Test
    void ownersOperatorsAndWarsAreLetIn() {
        BanManager.banPlayer(10, owner, "reason");
        BanManager.banPlayer(10, op, "reason");
        BanManager.banPlayer(10, stranger, "reason");
        assertTrue(step(owner, OWN));
        assertTrue(step(op, OWN));
        assertFalse(step(stranger, OWN));
        Mockito.when(Resources.<LandsFile>get(ResourceType.Lands).isWarsEnabled()).thenReturn(true);
        final UUID fighter = stranger.getUniqueId();
        Mockito.when(Homestead.getInstance().getOfflinePlayerSync(fighter)).thenReturn(stranger);
        final War war = new War("war");
        war.addLandId(10);
        war.addLandId(12);
        Homestead.WAR_CACHE.putOrUpdate(war);
        assertTrue(step(stranger, OWN), "he fights in this war");
        BanManager.banPlayer(10, visitor, "reason");
        assertFalse(step(visitor, OWN), "he does not");
    }

    @Test
    void nobodyStaysForWantOfAFreeChunk() {
        assertFalse(step(stranger, OWN));
        assertNotEquals(at(FREE), sentTo, "the nearest unclaimed chunk");
        Mockito.when(world.getEnvironment()).thenReturn(World.Environment.NETHER);
        assertFalse(step(stranger, OWN), "no place to stand there");
        assertEquals(at(FREE), sentTo, "the spawn of this world");
        Mockito.when(world.getSpawnLocation()).thenReturn(at(OWN));
        final World first = Fixture.world(new UUID(0, 98));
        final Location spawn = new Location(first, 1, 2, 3);
        Mockito.when(first.getSpawnLocation()).thenReturn(spawn);
        Mockito.when(Bukkit.getServer().getWorlds()).thenReturn(List.of(first, world));
        assertFalse(step(stranger, OWN));
        assertEquals(spawn, sentTo, "the spawn of this world is in the same land");
    }

    @Test
    void whoHasNoFreeChunkNearIsSentToASpawn() {
        long id = 50_000;
        for (int x = -30; x <= 30; x++) {
            for (int z = -30; z <= 30; z++) {
                if (me.tayebyassine.homestead.managers.ChunkManager.findChunk(WORLD, x, z) != null) continue;
                final Chunk row = new Chunk(id++, 10, WORLD, x, z, 1, false);
                Homestead.CHUNK_CACHE.putOrUpdate(row);
                Homestead.POSITION_INDEXED_CHUNK_CACHE.add(row);
            }
        }
        Mockito.when(stranger.getLocation()).thenAnswer(call -> at(OWN));
        assertNull(me.tayebyassine.homestead.managers.ChunkManager.findNearbyUnclaimedPlace(stranger));
        assertFalse(step(stranger, OWN));
        assertNotNull(sentTo);
        // also not with null: a server would throw
        Mockito.verify(world, Mockito.never()).getChunkAtAsync(Mockito.<Location>any());
    }

    @Test
    void aClaimWithoutALandIsEntered() {
        assertTrue(step(stranger, LOST));
        assertTrue(step(owner, OWN));
        assertTrue(step(owner, LOST));
    }

    // ---- the way out ----

    @Test
    void nothingIsLoadedInTheMove() {
        assertFalse(step(stranger, OWN));
        assertFalse(moved);
        assertEquals(-8, sentTo.getBlockX(), "the nearest unclaimed chunk");
        Mockito.verify(world, Mockito.never()).getChunkAt(Mockito.anyInt(), Mockito.anyInt());
        Mockito.verify(world, Mockito.never()).getChunkAt(Mockito.anyInt(), Mockito.anyInt(), Mockito.anyBoolean());
        Mockito.verify(world, Mockito.never()).getChunkAt(Mockito.any(Location.class));
        Mockito.verify(stranger).leaveVehicle();
    }

    @Test
    void hisEyesKeepTheirDirection() {
        Mockito.when(stranger.getLocation()).thenAnswer(call -> new Location(world, 8, Y, 8, 40, 20));
        walk(stranger, OWN, true);
        assertEquals(40, sentTo.getYaw());
        assertEquals(20, sentTo.getPitch());
    }

    @Test
    void nobodyGetsFurtherWhileHeWaits() {
        loading = new CompletableFuture<>();
        assertTrue(step(stranger, OWN), "not yet");
        assertFalse(moved);
        for (int i = 0; i < 3; i++) {
            assertTrue(step(stranger, OWN));
            assertFalse(moved, "waits for the chunk");
        }
        assertTrue(step(owner, OWN));
        assertTrue(moved, "others walk on");
        teleport = new CompletableFuture<>();
        loading.complete(chunk(FREE));
        assertNotNull(sentTo);
        assertFalse(walk(stranger, OWN, true) && moved, "waits for the teleport");
        Mockito.verify(world, Mockito.times(1)).getChunkAtAsync(Mockito.any(Location.class));
        teleport.complete(true);
    }

    @Test
    void whoIsStillThereIsSentOutAgain() {
        Mockito.when(stranger.getLocation()).thenAnswer(call -> at(OWN));
        assertFalse(walk(stranger, OWN, false));
        final CompletableFuture<Boolean> first = teleport;
        assertTrue(walk(stranger, OWN, true), "already on his way");
        assertFalse(moved);
        first.completeExceptionally(new IllegalStateException());
        assertFalse(walk(stranger, OWN, true));
    }

    @Test
    void aChunkThatDoesNotLoad() {
        loading = CompletableFuture.failedFuture(new IllegalStateException());
        assertFalse(step(stranger, OWN));
        assertEquals(at(FREE), sentTo, "the spawn");
        loading = CompletableFuture.completedFuture(null);
        assertFalse(step(stranger, OWN), "no chunk");
        assertEquals(at(FREE), sentTo, "the spawn again");
    }

    @Test
    void quittingForgetsTheWayOut() {
        loading = new CompletableFuture<>();
        step(stranger, OWN);
        entry.onPlayerQuit(new PlayerQuitEvent(stranger, ""));
        loading = null;
        assertFalse(step(stranger, OWN));
    }

    private void banTold(int times) {
        messages.verify(() -> me.tayebyassine.homestead.utility.chat.Messages.send(Mockito.any(Player.class),
                Mockito.eq("common.land_ban"), Mockito.any(Object[].class)), Mockito.times(times));
    }

    @Test
    void theBanIsToldOnceInThreeSeconds() throws Exception {
        BanManager.banPlayer(10, stranger, "reason");
        for (int i = 0; i < 5; i++) step(stranger, OWN);
        banTold(1);
        BanManager.banPlayer(10, visitor, "reason");
        step(visitor, OWN);
        banTold(2);
        final java.lang.reflect.Field told = PlayerLandEnterAndExitListener.class.getDeclaredField("BAN_TOLD");
        told.setAccessible(true);
        ((java.util.Map<UUID, Long>) told.get(null)).replaceAll((id, at) -> at - 3000);
        step(stranger, OWN);
        banTold(3);
        entry.onPlayerQuit(new PlayerQuitEvent(stranger, ""));
        step(stranger, OWN);
        banTold(4);
    }

    // ---- passengers ----

    private boolean carried(Player player, int from, int to) {
        sentTo = null;
        Mockito.when(player.teleportAsync(Mockito.any(Location.class), Mockito.any(TeleportCause.class))).thenAnswer(call -> {
            sentTo = call.getArgument(0);
            return CompletableFuture.completedFuture(true);
        });
        Mockito.when(player.getLocation()).thenAnswer(call -> at(from));
        final Boat boat = entity(Boat.class, to);
        final Cow cow = entity(Cow.class, to);
        Mockito.when(boat.getPassengers()).thenReturn(List.of(cow, player));
        entry.onVehicleMove(new VehicleMoveEvent(boat, at(from), at(to)));
        return sentTo == null;
    }

    @Test
    void passengersAreJudgedLikeEveryoneElse() {
        BanManager.banPlayer(10, stranger, "reason");
        assertFalse(carried(stranger, FREE, OWN));
        Mockito.verify(stranger).leaveVehicle();
        assertTrue(carried(stranger, FREE, FREE2));
        assertTrue(carried(stranger, OWN, OWN), "the same chunk");
        assertTrue(carried(owner, FREE, OWN));
        ClaimFlySession.newSession(owner);
        assertTrue(carried(owner, OWN, FREE));
        assertFalse(flies(owner));
    }

    @Test
    @SuppressWarnings("unchecked")
    void aPassengerOnHisWayOutIsNotJudgedAgain() throws Exception {
        BanManager.banPlayer(10, stranger, "reason");
        final CompletableFuture<Boolean> away = new CompletableFuture<>();
        Mockito.when(stranger.teleportAsync(Mockito.any(Location.class), Mockito.any(TeleportCause.class))).thenReturn(away);
        Mockito.when(stranger.getLocation()).thenAnswer(call -> at(FREE));
        final Boat boat = entity(Boat.class, OWN);
        Mockito.when(boat.getPassengers()).thenReturn(List.of(stranger));
        entry.onVehicleMove(new VehicleMoveEvent(boat, at(FREE), at(OWN)));
        banTold(1);
        final java.lang.reflect.Field told = PlayerLandEnterAndExitListener.class.getDeclaredField("BAN_TOLD");
        told.setAccessible(true);
        ((java.util.Map<UUID, Long>) told.get(null)).replaceAll((id, at) -> at - 3000);
        entry.onVehicleMove(new VehicleMoveEvent(boat, at(FREE), at(OWN)));
        banTold(1);
        away.complete(true);
    }

    private boolean mounts(Entity rider, int land) {
        final Boat boat = entity(Boat.class, land);
        final EntityMountEvent event = new EntityMountEvent(rider, boat);
        entry.onEntityMount(event);
        return !event.isCancelled();
    }

    @Test
    void theBannedDoNotMount() {
        for (Player player : List.of(stranger, owner, op)) BanManager.banPlayer(10, player, "reason");
        assertFalse(mounts(stranger, OWN));
        banTold(1);
        assertTrue(mounts(stranger, SECOND));
        assertTrue(mounts(stranger, LOST));
        assertTrue(mounts(stranger, FREE));
        for (Player player : List.of(owner, op, visitor)) assertTrue(mounts(player, OWN));
        assertTrue(mounts(entity(Cow.class, OWN), OWN));
    }

    // ---- what makes the next step be judged again ----

    @Test
    void theOwnerOfYesterdayIsJudgedAgain() {
        for (boolean byId : new boolean[]{true, false}) {
            land.setOwner(owner);
            assertTrue(step(owner, OWN));
            ClaimFlySession.newSession(owner);
            if (byId) land.setOwnerId(friend.getUniqueId());
            else land.setOwner(friend);
            assertFalse(step(owner, OWN));
            assertFalse(flies(owner));
        }
    }

    private void judgedAgain(Runnable change) {
        assertTrue(step(stranger, OWN));
        ClaimFlySession.newSession(stranger);
        assertTrue(step(stranger, OWN));
        assertTrue(flies(stranger));
        change.run();
        step(stranger, OWN);
        assertFalse(flies(stranger));
    }

    @Test
    void theRentIsJudgedAgain() {
        land.setPlayerFlags(PlayerFlag.PASSTHROUGH.getBitmask());
        final SeRent rent = new SeRent(stranger.getUniqueId(), 1000, 0, -1, 5, 5);
        judgedAgain(() -> land.setRent(rent));
        judgedAgain(() -> assertTrue(land.endRent()));
        assertFalse(land.endRent(), "ended already");
        land.setRent(new SeRent(stranger.getUniqueId(), 1000, 0, -1, 5, 5));
        judgedAgain(() -> land.setRent(null));
        final SubsetArea area = new SubsetArea(50, 10, "area", WORLD, block(OWN), block(OWN), 0, null, 0);
        Homestead.SUBSET_AREA_CACHE.putOrUpdate(area);
        judgedAgain(() -> area.setRent(new SeRent(stranger.getUniqueId(), 1000, 0, -1, 5, 5)));
        judgedAgain(() -> assertTrue(area.endRent()));
        assertFalse(area.endRent());
        area.setRent(new SeRent(stranger.getUniqueId(), 1000, 0, -1, 5, 5));
        judgedAgain(() -> area.setRent(null));
    }

    @Test
    void everyEndOfAMembershipIsJudgedAgain() {
        land.setPlayerFlags(PlayerFlag.PASSTHROUGH.getBitmask());
        judgedAgain(() -> MemberManager.removeMember(member(stranger, 10).getUniqueId()));
        group(member(stranger, 10), PlayerFlag.PASSTHROUGH.getBitmask(), 0);
        judgedAgain(() -> MemberManager.removeAllMembersOfLand(10));
        group(member(stranger, 10), PlayerFlag.PASSTHROUGH.getBitmask(), 0);
        judgedAgain(() -> MemberManager.removeAllMembersOfPlayer(stranger));
        final SubsetArea area = new SubsetArea(50, 10, "area", WORLD, block(OWN), block(OWN), 0, null, 0);
        Homestead.SUBSET_AREA_CACHE.putOrUpdate(area);
        judgedAgain(() -> {
            Homestead.MEMBER_CACHE.putOrUpdate(new Member(77, stranger.getUniqueId(),
                    Member.LinkageType.SUBSET_AREA, 50, -1L, 0, 1));
            MemberManager.removeAllMembersOfSubsetArea(50);
        });
        judgedAgain(() -> BanManager.banPlayer(10, stranger, "reason"));
        MemberManager.removeMember(999);
    }

    // ---- the fall after a flight ----

    private final PlayerActionHandler actions = new PlayerActionHandler();

    private boolean hurtByFall(Player player, EntityDamageEvent.DamageCause cause) {
        final EntityDamageEvent event = event(EntityDamageEvent.class);
        Mockito.when(event.getEntity()).thenReturn(player);
        Mockito.when(event.getCause()).thenReturn(cause);
        Mockito.when(player.getLocation()).thenAnswer(call -> at(FREE));
        actions.onPlayerFallDamage(event);
        return !event.isCancelled();
    }

    private boolean hurtByFall(Player player) {
        return hurtByFall(player, EntityDamageEvent.DamageCause.FALL);
    }

    @SuppressWarnings("unchecked")
    private static java.util.Map<UUID, Long> falling() throws Exception {
        final java.lang.reflect.Field field = ClaimFlySession.class.getDeclaredField("FALLING");
        field.setAccessible(true);
        return (java.util.Map<UUID, Long>) field.get(null);
    }

    @Test
    void theEndOfAFlightDoesNotHurt() throws Exception {
        ClaimFlySession.newSession(owner);
        step(owner, FREE);
        assertTrue(hurtByFall(owner, EntityDamageEvent.DamageCause.FLY_INTO_WALL));
        assertFalse(hurtByFall(owner), "once");
        assertTrue(hurtByFall(owner), "only once");
        ClaimFlySession.newSession(owner);
        ClaimFlySession.removeSession(owner);
        assertTrue(hurtByFall(stranger), "never flew");
        falling().replaceAll((id, until) -> until - 15_000);
        assertTrue(hurtByFall(owner), "15 s later");
        Mockito.when(owner.isOnGround()).thenReturn(true);
        ClaimFlySession.newSession(owner);
        ClaimFlySession.removeSession(owner);
        assertTrue(hurtByFall(owner), "he stood");
    }

    @Test
    void itEndsWhenHeStandsOrSwims() throws Exception {
        for (boolean ground : new boolean[]{true, false}) {
            Mockito.when(owner.isOnGround()).thenReturn(false);
            Mockito.when(owner.isInWater()).thenReturn(false);
            ClaimFlySession.newSession(owner);
            ClaimFlySession.removeSession(owner);
            step(owner, FREE);
            assertTrue(falling().get(owner.getUniqueId()) > System.currentTimeMillis() + 5_000, "still falls");
            if (ground) Mockito.when(owner.isOnGround()).thenReturn(true);
            else Mockito.when(owner.isInWater()).thenReturn(true);
            step(owner, FREE);
            assertTrue(falling().get(owner.getUniqueId()) <= System.currentTimeMillis() + 500);
            assertTrue(falling().get(owner.getUniqueId()) > System.currentTimeMillis(), "the damage of this fall comes next");
            falling().replaceAll((id, until) -> until - 1_000);
            step(owner, FREE);
            assertTrue(hurtByFall(owner), "standing on does not make it longer");
        }
    }

    @Test
    void quittingEndsTheSessionAndARejoinSaysSo() {
        ClaimFlySession.newSession(owner);
        entry.onPlayerQuit(new PlayerQuitEvent(owner, ""));
        assertFalse(flies(owner));
        Mockito.verify(owner).setAllowFlight(false);
        messages.verifyNoInteractions();
        entry.onPlayerJoin(new PlayerJoinEvent(owner, ""));
        messages.verify(() -> me.tayebyassine.homestead.utility.chat.Messages.send(owner, "commands.fly.flight_disabled"));
        assertFalse(hurtByFall(owner), "he joined in the air");
        messages.clearInvocations();
        entry.onPlayerJoin(new PlayerJoinEvent(owner, ""));
        entry.onPlayerQuit(new PlayerQuitEvent(stranger, ""));
        entry.onPlayerJoin(new PlayerJoinEvent(stranger, ""));
        messages.verifyNoInteractions();
    }

    @Test
    void theStopOfThePluginDoesNotHurt() throws Exception {
        ClaimFlySession.newSession(owner);
        ClaimFlySession.newSession(friend);
        Mockito.when(friend.isOnGround()).thenReturn(true);
        ClaimFlySession.cleanupAll();
        Mockito.verify(owner).setFallDistance(Mockito.floatThat(distance -> distance < -300));
        Mockito.verify(friend, Mockito.never()).setFallDistance(Mockito.anyFloat());
        assertTrue(falling().isEmpty());
    }

    // ---- claim-fly ----

    private boolean flies(Player player) {
        return ClaimFlySession.hasSession(player);
    }

    @Test
    void flyEndsOnLeaving() {
        step(owner, OWN);
        ClaimFlySession.newSession(owner);
        step(owner, OWN);
        assertTrue(flies(owner), "inside");
        step(owner, FREE);
        assertFalse(flies(owner));
        Mockito.verify(owner).setAllowFlight(false);
        ClaimFlySession.newSession(friend);
        step(friend, FREE);
        assertFalse(flies(friend), "nothing was remembered");
        ClaimFlySession.newSession(friend);
        step(friend, LOST);
        assertFalse(flies(friend), "no land");
        ClaimFlySession.newSession(op);
        step(op, FREE);
        assertTrue(flies(op), "operators");
    }

    private boolean fliesAfter(Player player, int from, int to) {
        ClaimFlySession.newSession(player);
        entry.onPlayerTeleport(new PlayerTeleportEvent(player, at(from), to < 0 ? null : at(to), TeleportCause.PLUGIN));
        return flies(player);
    }

    @Test
    void flyEndsOnTeleportOutOfTheLand() {
        assertTrue(fliesAfter(owner, OWN, OWN), "inside the land");
        assertFalse(fliesAfter(owner, OWN, FREE));
        assertFalse(fliesAfter(owner, OWN, SECOND), "as on foot");
        assertFalse(fliesAfter(owner, OWN, NEIGHBOUR));
        assertFalse(fliesAfter(owner, FREE, FREE2));
        assertTrue(fliesAfter(owner, OWN, -1));
        assertTrue(fliesAfter(op, OWN, FREE));
    }

    @Test
    void flyEndsOnWorldChangeAndJoin() {
        ClaimFlySession.newSession(owner);
        ClaimFlySession.newSession(op);
        entry.onPlayerChangedWorld(new PlayerChangedWorldEvent(owner, world));
        entry.onPlayerChangedWorld(new PlayerChangedWorldEvent(op, world));
        assertFalse(flies(owner));
        assertTrue(flies(op));
        ClaimFlySession.newSession(owner);
        for (Player player : List.of(owner, op)) {
            entry.onPlayerJoin(new PlayerJoinEvent(player, ""));
            assertFalse(flies(player));
        }
        entry.onPlayerJoin(new PlayerJoinEvent(stranger, ""));
        Mockito.verify(stranger, Mockito.never()).setAllowFlight(Mockito.anyBoolean());
    }

    @Test
    void flyNeverTakesFlightFromCreativeOrSpectator() {
        for (GameMode mode : GameMode.values()) {
            final boolean survival = mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE;
            for (boolean all : new boolean[]{true, false}) {
                Mockito.clearInvocations(owner);
                Mockito.when(owner.getGameMode()).thenReturn(mode);
                ClaimFlySession.newSession(owner);
                if (all) ClaimFlySession.cleanupAll();
                else ClaimFlySession.removeSession(owner);
                assertFalse(flies(owner));
                Mockito.verify(owner, Mockito.times(survival ? 1 : 0)).setAllowFlight(false);
                Mockito.verify(owner, Mockito.times(survival ? 1 : 0)).setFlying(false);
            }
        }
    }

    @Test
    void flyCommand() {
        Mockito.when(owner.getLocation()).thenAnswer(call -> at(OWN));
        new FlySubCmd().onExecution(owner, new String[0]);
        assertTrue(flies(owner));
        Mockito.verify(owner).setAllowFlight(true);
        new FlySubCmd().onExecution(owner, new String[0]);
        assertFalse(flies(owner));
        Mockito.verify(owner).setAllowFlight(false);
        Mockito.when(owner.getGameMode()).thenReturn(GameMode.SPECTATOR);
        new FlySubCmd().onExecution(owner, new String[0]);
        Mockito.clearInvocations(owner);
        new FlySubCmd().onExecution(owner, new String[0]);
        Mockito.verify(owner, Mockito.never()).setFlying(false);
        Mockito.when(stranger.getLocation()).thenAnswer(call -> at(OWN));
        new FlySubCmd().onExecution(stranger, new String[0]);
        assertFalse(flies(stranger));
    }

    @Test
    void sessionsMayChangeWhileTheyAreRead() {
        final Set<UUID> sessions = ClaimFlySession.SESSIONS;
        for (int i = 0; i < 1000; i++) sessions.add(new UUID(9, i));
        final java.util.concurrent.atomic.AtomicBoolean stop = new java.util.concurrent.atomic.AtomicBoolean();
        final Thread writer = new Thread(() -> {
            for (int i = 0; !stop.get(); i = (i + 1) % 1000) {
                sessions.add(new UUID(8, i));
                sessions.remove(new UUID(8, i));
            }
        });
        writer.start();
        try {
            assertDoesNotThrow(() -> {
                for (int round = 0; round < 2000; round++) {
                    int seen = 0;
                    for (UUID id : sessions) if (id.getMostSignificantBits() == 9) seen++;
                    assertEquals(1000, seen);
                }
            });
        } finally {
            stop.set(true);
        }
        assertDoesNotThrow(() -> writer.join());
        sessions.clear();
    }

    @Test
    void theSpawnOfAnotherLandWillDo() {
        Mockito.when(world.getEnvironment()).thenReturn(World.Environment.NETHER);
        Mockito.when(world.getSpawnLocation()).thenReturn(at(NEIGHBOUR));
        final World first = Fixture.world(new UUID(0, 98));
        final Location spawn = new Location(first, 1, 2, 3);
        Mockito.when(first.getSpawnLocation()).thenReturn(spawn);
        Mockito.when(Bukkit.getServer().getWorlds()).thenReturn(List.of(first, world));
        assertFalse(step(stranger, OWN));
        assertEquals(at(NEIGHBOUR), sentTo);
    }

    @Test
    void flyEndsInTheNextLand() {
        step(owner, OWN);
        ClaimFlySession.newSession(owner);
        step(owner, SECOND);
        assertFalse(flies(owner));
    }
}
