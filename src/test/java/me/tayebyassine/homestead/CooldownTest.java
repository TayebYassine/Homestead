package me.tayebyassine.homestead;

import me.tayebyassine.homestead.commands.operator.subcommands.ClaimSubCmd;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.exceptions.ChunkException;
import me.tayebyassine.homestead.listeners.player.CommandsCooldownListener;
import me.tayebyassine.homestead.listeners.player.EntityDeathListener;
import me.tayebyassine.homestead.listeners.player.PlayerAutoClaimListener;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.AutoClaimSession;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.limit.Limits;
import org.bukkit.entity.Player;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerQuitEvent;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** How long cooldowns last, and what does not use them up. */
class CooldownTest extends LandFixture {

    private final List<Runnable> tasks = new ArrayList<>();
    private final List<String> said = new ArrayList<>();
    private LandsFile config;

    @BeforeEach
    void start() {
        config = Resources.get(ResourceType.Lands);
        Mockito.when(config.getCooldownValue(Mockito.anyString())).thenReturn(60);
        Mockito.doAnswer(call -> {
            tasks.add(call.getArgument(0));
            return null;
        }).when(Homestead.getInstance()).runSyncTaskLater(Mockito.any(), Mockito.anyInt());
        Mockito.doAnswer(call -> {
            tasks.add(call.getArgument(0));
            return null;
        }).when(Homestead.getInstance()).runAsyncTaskLater(Mockito.any(), Mockito.anyInt());
        messages.when(() -> Messages.send(Mockito.any(Player.class), Mockito.anyString())).thenAnswer(call -> said.add(call.getArgument(1)));
        Cooldown.removePlayerCooldown(owner.getUniqueId());
        SelectedLandSession.SESSIONS.clear();
        SelectedLandSession.set(owner, land);
    }

    @AfterEach
    void stop() {
        Cooldown.removePlayerCooldown(owner.getUniqueId());
        AutoClaimSession.SESSIONS.clear();
        SelectedLandSession.SESSIONS.clear();
    }

    private static Set<?> cooldowns(Class<?> listener) throws Exception {
        final Field field = listener.getDeclaredField("COOLDOWN");
        field.setAccessible(true);
        return (Set<?>) field.get(null);
    }

    @Test
    void aCommandCooldownEndsWithItsTimeOnly() throws Exception {
        final Set<?> cooldowns = cooldowns(CommandsCooldownListener.class);
        cooldowns.clear();
        final CommandsCooldownListener listener = new CommandsCooldownListener();
        final org.bukkit.command.PluginCommand command = Mockito.mock(org.bukkit.command.PluginCommand.class);
        Mockito.when(command.getPlugin()).thenReturn(Homestead.getInstance());
        Mockito.when(Homestead.getInstance().getServer()).thenReturn(org.bukkit.Bukkit.getServer());
        Mockito.when(org.bukkit.Bukkit.getServer().getPluginCommand(Mockito.anyString())).thenReturn(command);
        try (MockedStatic<Limits> limits = Mockito.mockStatic(Limits.class)) {
            limits.when(() -> Limits.getPlayerLimit(owner, Limits.LimitType.COMMANDS_COOLDOWN)).thenReturn(5);
            final PlayerCommandPreprocessEvent event = event(PlayerCommandPreprocessEvent.class);
            Mockito.when(event.getMessage()).thenReturn("/hs");
            Mockito.when(event.getPlayer()).thenReturn(owner);
            listener.onPlayerCommand(event);
            assertFalse(event.isCancelled());
            quit(listener);
            listener.onPlayerCommand(event);
            assertTrue(event.isCancelled(), "joining again ends nothing");
            assertEquals(1, tasks.size());
            tasks.removeFirst().run();
            assertTrue(cooldowns.isEmpty(), "nothing is left of a player who does not come back");
        }
    }

    /** Whatever the listener does when a player leaves. */
    private void quit(Listener listener) throws Exception {
        final PlayerQuitEvent event = Mockito.mock(PlayerQuitEvent.class);
        Mockito.when(event.getPlayer()).thenReturn(owner);
        for (Method method : listener.getClass().getDeclaredMethods()) {
            if (Arrays.equals(method.getParameterTypes(), new Class<?>[]{PlayerQuitEvent.class})) method.invoke(listener, event);
        }
    }

    @Test
    void whatLandsAndTasksUseTogetherIsConcurrent() throws Exception {
        for (Class<?> listener : List.of(CommandsCooldownListener.class, EntityDeathListener.class)) {
            final Set<?> cooldowns = cooldowns(listener);
            assertTrue(cooldowns.getClass().getName().startsWith("java.util.concurrent."), listener + " " + cooldowns.getClass());
            assertTrue(Arrays.stream(listener.getDeclaredMethods()).noneMatch(method -> Arrays.asList(method.getParameterTypes()).contains(PlayerQuitEvent.class)));
        }
    }

    @Test
    void aCooldownIsOfItsKind() {
        final Player player = Mockito.mock(Player.class);
        Mockito.when(player.getUniqueId()).thenReturn(new UUID(7, 7));
        assertFalse(Cooldown.hasCooldown(player));
        assertFalse(Cooldown.hasCooldown(player, Cooldown.Type.LAND_CLAIM));
        Cooldown.startCooldown(player, Cooldown.Type.LAND_CLAIM);
        assertTrue(Cooldown.hasCooldown(player));
        assertTrue(Cooldown.hasCooldown(player, Cooldown.Type.LAND_CLAIM));
        assertFalse(Cooldown.hasCooldown(player, Cooldown.Type.LAND_TELEPORT));
        tasks.removeFirst().run();
        assertFalse(Cooldown.hasCooldown(player));
    }

    @Test
    void aLaterCooldownEndsWithItsOwnTime() throws Exception {
        Cooldown.startCooldown(owner, Cooldown.Type.LAND_CLAIM);
        Cooldown.removePlayerCooldown(owner.getUniqueId());
        Mockito.when(config.getCooldownValue(Mockito.anyString())).thenReturn(90);
        Cooldown.startCooldown(owner, Cooldown.Type.LAND_CLAIM);
        tasks.removeFirst().run();
        assertTrue(Cooldown.hasCooldown(owner, Cooldown.Type.LAND_CLAIM));
        tasks.removeFirst().run();
        assertFalse(Cooldown.hasCooldown(owner, Cooldown.Type.LAND_CLAIM));
    }

    /** Another player claims the chunk between the check and the claim. */
    private void claimedMeanwhile(int land) {
        final boolean[] done = {false};
        Mockito.when(config.isAdjacentChunksRuleEnabled()).thenAnswer(call -> {
            if (!done[0]) {
                done[0] = true;
                ChunkManager.claimChunk(neighbour, chunk(land));
            }
            return false;
        });
    }

    @Test
    void aCooldownThatEndsWhileItIsReadIsReadOnce() {
        final Player player = Mockito.mock(Player.class);
        final UUID id = new UUID(7, 8);
        for (boolean kind : new boolean[]{false, true}) {
            Mockito.when(player.getUniqueId()).thenReturn(id);
            Cooldown.startCooldown(player, Cooldown.Type.LAND_CLAIM);
            // Whoever looks a second time finds nothing.
            final int[] reads = {0};
            Mockito.when(player.getUniqueId()).thenAnswer(call -> {
                if (++reads[0] == 2) Cooldown.removePlayerCooldown(id);
                return id;
            });
            assertTrue(kind ? Cooldown.hasCooldown(player, Cooldown.Type.LAND_CLAIM) : Cooldown.hasCooldown(player));
            Cooldown.removePlayerCooldown(id);
        }
    }

    @Test
    void everyErrorOfAClaimHasItsSentence() {
        final Map<ChunkException.Reason, List<String>> sentences = Map.of(
                ChunkException.Reason.LAND_NOT_FOUND, List.of("9", "9"),
                ChunkException.Reason.CHUNK_NOT_ADJACENT_TO_LAND, List.of("10", "10"),
                ChunkException.Reason.CHUNK_IN_DISABLED_WORLD, List.of("14", "1"),
                ChunkException.Reason.CHUNK_ALREADY_CLAIMED, List.of("16", "3"));
        sentences.forEach((error, keys) -> {
            assertEquals("commands.claim." + keys.getFirst(), error.getClaimMessage(true));
            assertEquals("commands.claim." + keys.getLast(), error.getClaimMessage(false));
        });
    }

    @Test
    void autoClaimSaysThatAnotherWasFaster() throws Exception {
        final PlayerAutoClaimListener listener = new PlayerAutoClaimListener();
        final Field attempts = PlayerAutoClaimListener.class.getDeclaredField("lastClaimAttempt");
        attempts.setAccessible(true);
        AutoClaimSession.newSession(owner);
        Mockito.when(owner.getLocation()).thenAnswer(call -> at(FREE));
        final PlayerMoveEvent move = Mockito.mock(PlayerMoveEvent.class);
        Mockito.when(move.getPlayer()).thenReturn(owner);
        try (MockedStatic<Limits> ignored = Mockito.mockStatic(Limits.class);
             MockedStatic<Formatter> ignored2 = Mockito.mockStatic(Formatter.class)) {
            claimedMeanwhile(FREE);
            listener.onPlayerMove(move);
            assertEquals(List.of("commands.claim.chunks_already_claimed"), said);
            assertTrue(((Map<?, ?>) attempts.get(listener)).isEmpty(), "he may try the next chunk at once");
            assertTrue(ChunkManager.isChunkClaimedByLand(12, chunk(FREE)));

            said.clear();
            Homestead.LAND_INDEXED_CHUNK_CACHE.add(ChunkManager.findChunk(chunk(OWN)));
            Mockito.when(owner.getLocation()).thenAnswer(call -> at(FREE2));
            Mockito.when(config.isAdjacentChunksRuleEnabled()).thenReturn(true);
            listener.onPlayerMove(move);
            assertEquals(List.of("commands.claim.chunk_not_adjacent"), said);
            assertEquals(1, ((Map<?, ?>) attempts.get(listener)).size());
        }
    }

    @Test
    void theOperatorIsToldWhatWasNotClaimed() {
        Mockito.when(world.isChunkLoaded(Mockito.anyInt(), Mockito.anyInt())).thenAnswer(call ->
                call.getArgument(0, Integer.class) == FREE && call.getArgument(1, Integer.class) == 0);
        Mockito.when(op.getLocation()).thenAnswer(call -> at(FREE));
        claimedMeanwhile(FREE);
        new ClaimSubCmd().onExecution(op, new String[]{"land10", "here"});
        assertEquals(List.of("commands.claim.single_chunk_already_claimed"), said);

        said.clear();
        assertTrue(ChunkManager.undoClaim(12, chunk(FREE)));
        new ClaimSubCmd().onExecution(op, new String[]{"land10", "here"});
        assertEquals(List.of("commands.op_claim.done"), said);

        // One of two.
        said.clear();
        Mockito.when(world.isChunkLoaded(Mockito.anyInt(), Mockito.anyInt())).thenAnswer(call ->
                call.getArgument(0, Integer.class) >= 9 && call.getArgument(1, Integer.class) == 0);
        Mockito.when(op.getLocation()).thenAnswer(call -> at(9));
        claimedMeanwhile(10);
        new ClaimSubCmd().onExecution(op, new String[]{"land10", "here", "2"});
        assertEquals(List.of("commands.claim.chunks_already_claimed", "commands.op_claim.done"), said);
    }
}
