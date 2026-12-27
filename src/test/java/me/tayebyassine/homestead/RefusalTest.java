package me.tayebyassine.homestead;

import me.tayebyassine.homestead.borders.ChunkBorder;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.gui.PaginationMenu;
import me.tayebyassine.homestead.gui.menus.land.ClaimedChunksMenu;
import me.tayebyassine.homestead.listeners.player.EntityDeathListener;
import me.tayebyassine.homestead.listeners.player.PlayerAutoClaimListener;
import me.tayebyassine.homestead.listeners.player.PlayerDeathListener;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LevelManager;
import me.tayebyassine.homestead.managers.WarManager;
import me.tayebyassine.homestead.database.models.Chunk;
import me.tayebyassine.homestead.database.models.War;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LevelsFile;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.AutoClaimSession;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.chunk.PersistentChunkTicket;
import me.tayebyassine.homestead.utility.reward.LevelRewards;
import me.tayebyassine.homestead.utility.limit.Limits;
import me.tayebyassine.homestead.utility.player.PlayerSound;
import org.bukkit.entity.Player;
import org.bukkit.entity.Zombie;
import org.bukkit.event.entity.EntityDeathEvent;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.lang.reflect.Method;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** What players do in the world while nothing can be stored: no data changes, and they are told. */
class RefusalTest extends LandFixture {

    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private LandsFile config;
    private MockedStatic<LevelManager> levels;

    @BeforeEach
    void start() {
        config = Resources.get(ResourceType.Lands);
        fake(Cooldown.class);
        fake(PlayerSound.class);
        fake(ChunkBorder.class);
        levels = fake(LevelManager.class);
        for (Player player : List.of(owner, stranger)) {
            final UUID id = player.getUniqueId();
            Mockito.when(Homestead.getInstance().getOfflinePlayerSync(id)).thenReturn(player);
            Mockito.when(player.getKiller()).thenReturn(null);
            Mockito.when(player.hasPermission(Mockito.anyString())).thenReturn(true);
        }
        Mockito.when(config.isWarsEnabled()).thenReturn(true);
        Mockito.when(config.isWarKeepInventory()).thenReturn(true);
        SelectedLandSession.SESSIONS.clear();
        SelectedLandSession.set(owner, land);
        Database.setExportFailing(true);
    }

    @AfterEach
    void stop() {
        Database.setExportFailing(false);
        AutoClaimSession.SESSIONS.clear();
        SelectedLandSession.SESSIONS.clear();
        statics.forEach(MockedStatic::close);
    }

    private <T> MockedStatic<T> fake(Class<T> type) {
        final MockedStatic<T> mock = Mockito.mockStatic(type);
        statics.add(mock);
        return mock;
    }

    /** The player was told once, with the sentence for this state. */
    private static void told(Player player) {
        Mockito.verify(player).sendMessage(Database.getRefusalMessage());
        Mockito.clearInvocations(player);
    }

    private static void notTold(Player player) {
        Mockito.verify(player, Mockito.never()).sendMessage(Mockito.anyString());
    }

    @Test
    void theOneWhoChangesIsTold() {
        assertTrue(Database.refusesChanges(owner));
        told(owner);
        Fixture.imported(false);
        assertTrue(Database.refusesChanges(owner));
        told(owner);
        Fixture.imported(true);
        Database.setExportFailing(false);
        assertFalse(Database.refusesChanges(owner));
        notTold(owner);
    }

    private PlayerDeathEvent die(Player killer) {
        Mockito.when(owner.getKiller()).thenReturn(killer);
        final PlayerDeathEvent event = Mockito.mock(PlayerDeathEvent.class);
        Mockito.when(event.getEntity()).thenReturn(owner);
        new PlayerDeathListener().onPlayerDeath(event);
        return event;
    }

    @Test
    void aDeathEndsNoWar() {
        final War war = new War(50, "w", "w", "", List.of(10L, 12L), 100, 1, null, 0, 0, 0, 0);
        Homestead.WAR_CACHE.putOrUpdate(war);
        land.setBank(300);
        PlayerDeathEvent event = die(null);
        told(owner);
        assertEquals(List.of(10L, 12L), war.getLandIds());
        assertNotNull(WarManager.findWar(50));
        assertEquals(300, land.getBank());
        Mockito.verify(event).setKeepInventory(true);

        Database.setExportFailing(false);
        event = die(null);
        notTold(owner);
        assertNull(WarManager.findWar(50));
        assertEquals(200, land.getBank());
        assertEquals(100, neighbour.getBank());
        Mockito.verify(event).setKeepInventory(true);
    }

    @Test
    void aDeathIsNoKill() {
        Homestead.LAND_CACHE.remove(11L);
        final War war = new War(50, "w", "w", "", List.of(10L, 12L), 0, 1, War.WagerType.OWNERSHIP, 5, 0, 0, 0);
        Homestead.WAR_CACHE.putOrUpdate(war);
        final PlayerDeathEvent event = die(stranger);
        told(owner);
        assertEquals(0, war.getAttackerKills() + war.getDefenderKills());
        Mockito.verify(event).setKeepInventory(true);

        Database.setExportFailing(false);
        die(stranger);
        notTold(owner);
        assertEquals(1, war.getDefenderKills());
    }

    @Test
    void aWarWaitsForItsEnd() {
        final List<Runnable> tasks = new ArrayList<>();
        final List<Integer> seconds = new ArrayList<>();
        Mockito.doAnswer(call -> {
            tasks.add(call.getArgument(0));
            seconds.add(call.getArgument(1));
            return null;
        }).when(Homestead.getInstance()).runSyncTaskLater(Mockito.any(), Mockito.anyInt());
        final War war = new War(50, "w", "w", "", List.of(10L, 12L), 0, 1, War.WagerType.OWNERSHIP, 5, 1, 0, System.currentTimeMillis() + 60_000);
        Homestead.WAR_CACHE.putOrUpdate(war);
        WarManager.scheduleTimeout(war);
        war.setTimeout(1);
        for (int i = 0; i < 2; i++) {
            assertEquals(1, tasks.size());
            tasks.removeFirst().run();
            assertNotNull(WarManager.findWar(50));
            assertEquals(stranger.getUniqueId(), neighbour.getOwnerId());
        }
        Database.setExportFailing(false);
        tasks.removeFirst().run();
        assertNull(WarManager.findWar(50));
        assertTrue(tasks.isEmpty());

        // A war that ended meanwhile.
        war.setTimeout(System.currentTimeMillis() + 60_000);
        WarManager.scheduleTimeout(war);
        assertDoesNotThrow(() -> tasks.removeFirst().run());
        Database.setExportFailing(true);
        WarManager.scheduleTimeout(war);
        tasks.removeFirst().run();
        assertTrue(tasks.isEmpty(), "nobody waits for it");
        for (int i : new int[]{0, 3, 4}) assertTrue(seconds.get(i) > 50 && seconds.get(i) <= 60, seconds.toString());
        assertEquals(List.of(10, 10), seconds.subList(1, 3));
    }

    @Test
    void aKilledMobBringsNoExperience() {
        Mockito.when(Resources.<LevelsFile>get(ResourceType.Levels).isEnabled()).thenReturn(true);
        final MockedStatic<LevelRewards> rewards = fake(LevelRewards.class);
        rewards.when(() -> LevelRewards.hasEntityKillReward(Mockito.any())).thenReturn(true);
        rewards.when(() -> LevelRewards.getEntityKillReward(Mockito.any())).thenReturn(new int[]{1, 1});
        final Zombie zombie = entity(Zombie.class, OWN);
        Mockito.when(zombie.getKiller()).thenReturn(owner);
        final EntityDeathEvent event = Mockito.mock(EntityDeathEvent.class);
        Mockito.when(event.getEntity()).thenReturn(zombie);
        new EntityDeathListener().onEntityDeath(event);
        told(owner);
        levels.verifyNoInteractions();

        // Where there is nothing to gain, there is nothing to say.
        Mockito.when(zombie.getLocation()).thenAnswer(call -> at(NEIGHBOUR));
        new EntityDeathListener().onEntityDeath(event);
        notTold(owner);

        Database.setExportFailing(false);
        Mockito.when(zombie.getLocation()).thenAnswer(call -> at(OWN));
        new EntityDeathListener().onEntityDeath(event);
        notTold(owner);
        levels.verify(() -> LevelManager.addRandomXp(10, 1, 1));
    }

    @Test
    void autoClaimClaimsNothing() {
        fake(Limits.class);
        fake(Formatter.class);
        AutoClaimSession.newSession(owner);
        Mockito.when(owner.getLocation()).thenAnswer(call -> at(FREE));
        final PlayerMoveEvent move = Mockito.mock(PlayerMoveEvent.class);
        Mockito.when(move.getPlayer()).thenReturn(owner);
        new PlayerAutoClaimListener().onPlayerMove(move);
        told(owner);
        assertFalse(ChunkManager.isChunkClaimed(chunk(FREE)));

        Database.setExportFailing(false);
        new PlayerAutoClaimListener().onPlayerMove(move);
        notTold(owner);
        assertTrue(ChunkManager.isChunkClaimedByLand(10, chunk(FREE)));
    }

    /** Clicks in the menu of claimed chunks; the change is made later, in a task of the chunk. */
    private void click(String handler, Chunk row, boolean failingLater) throws Exception {
        Mockito.doReturn(null).when(Homestead.getInstance()).runPlayerTask(Mockito.any(), Mockito.any());
        Mockito.doAnswer(call -> {
            Database.setExportFailing(failingLater);
            call.getArgument(1, Runnable.class).run();
            return null;
        }).when(Homestead.getInstance()).runLocationTask(Mockito.any(), Mockito.any());
        final Method method = ClaimedChunksMenu.class.getDeclaredMethod(handler, Player.class,
                Land.class, Chunk.class, PaginationMenu.ClickContext.class);
        method.setAccessible(true);
        method.invoke(Mockito.mock(ClaimedChunksMenu.class, Mockito.CALLS_REAL_METHODS), owner, land, row, Mockito.mock(PaginationMenu.ClickContext.class));
    }

    @Test
    void theMenuOfChunksAsksAgainInItsTask() throws Exception {
        fake(PersistentChunkTicket.class);
        final MockedStatic<Limits> limits = fake(Limits.class);
        limits.when(() -> Limits.getLandLimit(Mockito.any(), Mockito.any())).thenReturn(5);
        final Chunk row = ChunkManager.findChunk(WORLD, OWN, 0);

        click("handleToggleForceLoad", row, true);
        told(owner);
        assertFalse(row.isForceLoaded());
        click("handleToggleForceLoad", row, false);
        notTold(owner);
        assertTrue(row.isForceLoaded());

        click("handleUnclaim", row, true);
        told(owner);
        assertNotNull(ChunkManager.findChunk(WORLD, OWN, 0));
        click("handleUnclaim", row, false);
        notTold(owner);
        assertNull(ChunkManager.findChunk(WORLD, OWN, 0));
    }
}
