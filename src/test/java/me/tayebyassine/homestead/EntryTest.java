package me.tayebyassine.homestead;

import me.tayebyassine.homestead.commands.standard.subcommands.FlySubCmd;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.listeners.player.PlayerRegionEnterAndExitListener;
import me.tayebyassine.homestead.managers.BanManager;
import me.tayebyassine.homestead.managers.MemberManager;
import me.tayebyassine.homestead.models.War;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.RegionsFile;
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

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** Who may be in a land, and how long claim-fly lasts. */
class EntryTest extends LandFixture {

    private final PlayerRegionEnterAndExitListener entry = new PlayerRegionEnterAndExitListener();
    private Location sentTo;

    @BeforeEach
    void start() {
        ClaimFlySession.SESSIONS.clear();
        for (Player player : List.of(owner, friend, visitor, stranger, op)) {
            Mockito.when(player.getGameMode()).thenReturn(GameMode.SURVIVAL);
            entry.onPlayerQuit(new PlayerQuitEvent(player, ""));
        }
        Mockito.when(world.getSpawnLocation()).thenReturn(at(FREE));
        Mockito.when(Bukkit.getServer().getWorlds()).thenReturn(List.of(world));
    }

    /** Takes a step in a land; false when the player is sent out. */
    private boolean step(Player player, int land) {
        sentTo = null;
        Mockito.when(player.getLocation()).thenAnswer(call -> at(land));
        Mockito.when(player.teleport(Mockito.any(Location.class), Mockito.any(TeleportCause.class))).thenAnswer(call -> {
            sentTo = call.getArgument(0);
            return true;
        });
        entry.onPlayerMove(new PlayerMoveEvent(player, at(land), at(land).add(1, 0, 0)));
        return sentTo == null;
    }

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
        region.setPlayerFlags(PlayerFlag.PASSTHROUGH.getBitmask());
        assertFalse(step(friend, OWN), "open to everyone else");
        assertTrue(step(stranger, OWN));
        BanManager.banPlayer(10, stranger, "reason");
        assertFalse(step(stranger, OWN), "never a member");
    }

    @Test
    void theEndOfTheMembershipEndsTheVisit() {
        assertTrue(step(friend, OWN));
        MemberManager.removeMemberFromRegion(friend, 10);
        assertFalse(step(friend, OWN));
    }

    @Test
    void whatTheRegionGaveIsTakenBack() {
        assertTrue(step(friend, OWN));
        MemberManager.removeMemberFromRegion(friend, 10);
        Mockito.when(friend.getPlayerTimeOffset()).thenReturn(5L);
        Mockito.clearInvocations(friend);
        step(friend, FREE);
        Mockito.verify(friend).resetPlayerTime();
    }

    @Test
    void otherLandsAreNotForgotten() {
        member(friend, 12).setPlayerFlags(PlayerFlag.PASSTHROUGH.getBitmask());
        assertTrue(step(friend, NEIGHBOUR));
        ClaimFlySession.newSession(friend);
        MemberManager.removeMemberFromRegion(friend, 10);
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
        Mockito.when(Resources.<RegionsFile>get(ResourceType.Regions).isWarsEnabled()).thenReturn(true);
        UUID fighter = stranger.getUniqueId();
        Mockito.when(Homestead.getInstance().getOfflinePlayerSync(fighter)).thenReturn(stranger);
        War war = new War("war");
        war.addRegionId(10);
        war.addRegionId(12);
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
        World first = Fixture.world(new UUID(0, 98));
        Location spawn = new Location(first, 1, 2, 3);
        Mockito.when(first.getSpawnLocation()).thenReturn(spawn);
        Mockito.when(Bukkit.getServer().getWorlds()).thenReturn(List.of(first, world));
        assertFalse(step(stranger, OWN));
        assertEquals(spawn, sentTo, "the spawn of this world is in the same region");
    }

    @Test
    void aClaimWithoutARegionIsEntered() {
        assertTrue(step(stranger, LOST));
        assertTrue(step(owner, OWN));
        assertTrue(step(owner, LOST));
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
        assertFalse(flies(friend), "no region");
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
            boolean survival = mode == GameMode.SURVIVAL || mode == GameMode.ADVENTURE;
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
        Set<UUID> sessions = ClaimFlySession.SESSIONS;
        for (int i = 0; i < 10; i++) sessions.add(new UUID(9, i));
        assertDoesNotThrow(() -> sessions.forEach(id -> sessions.add(new UUID(8, id.getLeastSignificantBits()))));
        sessions.clear();
    }

    @Test
    void theSpawnOfAnotherLandWillDo() {
        Mockito.when(world.getEnvironment()).thenReturn(World.Environment.NETHER);
        Mockito.when(world.getSpawnLocation()).thenReturn(at(NEIGHBOUR));
        World first = Fixture.world(new UUID(0, 98));
        Location spawn = new Location(first, 1, 2, 3);
        Mockito.when(first.getSpawnLocation()).thenReturn(spawn);
        Mockito.when(Bukkit.getServer().getWorlds()).thenReturn(List.of(first, world));
        assertFalse(step(stranger, OWN));
        assertEquals(at(NEIGHBOUR), sentTo);
    }

    @Test
    void flyEndsInTheNextRegion() {
        step(owner, OWN);
        ClaimFlySession.newSession(owner);
        step(owner, SECOND);
        assertFalse(flies(owner));
    }
}
