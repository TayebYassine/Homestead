package me.tayebyassine.homestead;

import me.tayebyassine.homestead.borders.ChunkBorder;
import me.tayebyassine.homestead.commands.standard.ClaimCommand;
import me.tayebyassine.homestead.cooldown.Cooldown;
import me.tayebyassine.homestead.flags.ControlFlag;
import me.tayebyassine.homestead.integrations.WorldGuardAPI;
import me.tayebyassine.homestead.listeners.selection.SelectionToolListener;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.managers.LogManager;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import me.tayebyassine.homestead.resources.files.LandsFile;
import me.tayebyassine.homestead.sessions.SelectedLandSession;
import me.tayebyassine.homestead.utility.java.Formatter;
import me.tayebyassine.homestead.utility.chat.Messages;
import me.tayebyassine.homestead.utility.chunk.ChunkUtility;
import me.tayebyassine.homestead.utility.limit.Limits;
import me.tayebyassine.homestead.utility.player.PlayerBank;
import org.bukkit.Chunk;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Claiming by selection and by radius: what is checked, in which order, and what is loaded for it. */
class ClaimTest extends LandFixture {

    private final ClaimCommand command = new ClaimCommand();
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private MockedStatic<SelectionToolListener> selections;
    private MockedStatic<Cooldown> cooldowns;
    private MockedStatic<WorldGuardAPI> guard;
    private MockedStatic<PlayerBank> bank;
    private int limit = 5;
    private int named;
    private final List<String> said = new ArrayList<>();
    private final Set<Player> cooldownStarts = new HashSet<>();

    @BeforeEach
    void start() {
        selections = fake(SelectionToolListener.class);
        cooldowns = fake(Cooldown.class);
        guard = fake(WorldGuardAPI.class);
        fake(ChunkBorder.class);
        fake(LogManager.class);
        fake(Formatter.class);
        bank = fake(PlayerBank.class);
        final MockedStatic<Limits> limits = fake(Limits.class);
        limits.when(() -> Limits.getLandLimit(Mockito.any(), Mockito.any())).thenAnswer(call -> limit);
        final Map<List<Integer>, Chunk> handles = new HashMap<>();
        Mockito.when(world.getChunkAt(Mockito.anyInt(), Mockito.anyInt(), Mockito.eq(false))).thenAnswer(call -> {
            if (++named > 1000) throw new AssertionError("chunk by chunk over a far area");
            final int x = call.getArgument(0), z = call.getArgument(1);
            return handles.computeIfAbsent(List.of(x, z), key -> {
                final Chunk chunk = Mockito.mock(Chunk.class);
                Mockito.when(chunk.getWorld()).thenReturn(world);
                Mockito.when(chunk.getX()).thenReturn(x);
                Mockito.when(chunk.getZ()).thenReturn(z);
                return chunk;
            });
        });
        SelectedLandSession.SESSIONS.clear();
        SelectedLandSession.set(owner, land);
        SelectedLandSession.set(friend, land);
        SelectedLandSession.set(stranger, neighbour);
        cooldowns.when(() -> Cooldown.startCooldown(Mockito.any(), Mockito.any())).thenAnswer(call ->
                cooldownStarts.add(call.getArgument(0)));
        messages.when(() -> Messages.send(Mockito.any(Player.class), Mockito.anyString())).thenAnswer(call ->
                said.add(call.getArgument(1)));
        messages.when(() -> Messages.send(Mockito.any(Player.class), Mockito.anyString(), Mockito.any(Object[].class)))
                .thenAnswer(call -> said.add(call.getArgument(1)));
    }

    @AfterEach
    void stop() {
        statics.forEach(MockedStatic::close);
    }

    private <T> MockedStatic<T> fake(Class<T> type) {
        final MockedStatic<T> mock = Mockito.mockStatic(type);
        statics.add(mock);
        return mock;
    }

    /** Claims from one chunk to another and returns how many chunks were claimed. */
    private int select(Player player, Block first, Block second) {
        final SelectionToolListener.Selection selection = new SelectionToolListener.Selection();
        selection.setFirstPosition(first);
        selection.setSecondPosition(second);
        selections.when(() -> SelectionToolListener.getPlayerSession(Mockito.any())).thenReturn(selection);
        return run(player);
    }

    private int radius(Player player, int land, int radius) {
        selections.when(() -> SelectionToolListener.getPlayerSession(Mockito.any())).thenReturn(null);
        Mockito.when(player.getLocation()).thenAnswer(call -> at(land));
        return run(player, "radius", String.valueOf(radius));
    }

    private int run(Player player, String... args) {
        Mockito.clearInvocations(world);
        cooldowns.clearInvocations();
        said.clear();
        named = 0;
        final int before = Homestead.CHUNK_CACHE.size();
        command.onDefaultExecution(player, args);
        Mockito.verify(world, Mockito.never().description("nothing is loaded")).getChunkAt(Mockito.anyInt(), Mockito.anyInt());
        return Homestead.CHUNK_CACHE.size() - before;
    }

    private boolean cooldown(Player player) {
        return cooldownStarts.remove(player);
    }

    @Test
    void ownersClaimWhatIsFree() {
        assertEquals(2, select(owner, block(FREE), block(FREE2)));
        assertTrue(said.contains("commands.claim.chunks_claimed"));
        assertTrue(cooldown(owner));
        assertEquals(10, ChunkManager.findChunk(WORLD, FREE, 0).getLandId());
        assertEquals(10, ChunkManager.findChunk(WORLD, FREE2, 0).getLandId());
        selections.verify(() -> SelectionToolListener.cancelPlayerSession(owner));
        assertEquals(1, select(owner, block(9), block(9)));
        assertEquals(1, radius(owner, 12, 1));
        limit = 100;
        assertEquals(9, radius(owner, 20, 2));
        for (int x = 19; x <= 21; x++) {
            for (int z = -1; z <= 1; z++) assertNotNull(ChunkManager.findChunk(WORLD, x, z), x + "," + z);
        }
    }

    @Test
    void theOrderOfTheCornersDoesNotMatter() {
        final Block[] corners = {block(9 * 16, Y, 0), block(10 * 16, Y, 47), block(9 * 16, Y, 47), block(10 * 16, Y, 0)};
        for (int i = 0; i < 4; i++) {
            assertEquals(6, ChunkUtility.countChunksInArea(corners[i], corners[i ^ 1]));
            final List<List<Integer>> found = new ArrayList<>();
            for (Chunk chunk : ChunkUtility.getChunksInArea(corners[i], corners[i ^ 1])) {
                found.add(List.of(chunk.getX(), chunk.getZ()));
            }
            assertEquals(List.of(List.of(9, 0), List.of(9, 1), List.of(9, 2), List.of(10, 0), List.of(10, 1), List.of(10, 2)), found);
        }
        assertEquals(1, ChunkUtility.countChunksInArea(block(-1, Y, -1), block(-16, Y, -16)));
        assertEquals(4, ChunkUtility.countChunksInArea(block(-1, Y, -1), block(0, Y, 0)));
    }

    @Test
    void farCornersAreCountedBeforeAnythingElse() {
        final int far = 29_999_984;
        for (Block second : List.of(block(10 * 16, Y, far), block(far, Y, far), block(-far, Y, -far))) {
            for (int most : new int[]{5, Integer.MAX_VALUE}) {
                limit = most;
                if (most != 5 && second.getX() == 160) continue;
                final Block first = second.getX() == 160 ? block(10 * 16, Y, 0) : block(-second.getX(), Y, -second.getZ());
                assertEquals(0, select(owner, first, second));
                assertEquals(List.of("commands.claim.chunk_limit_reached"), said);
                assertEquals(0, named, "no chunk was even named");
                assertFalse(cooldown(owner), "nothing was done");
            }
        }
    }

    @Test
    void theLimitIsWhatTheLandMayStillTake() {
        limit = 2;
        assertEquals(2, select(owner, block(9), block(10)));
        limit = 3;
        assertEquals(0, select(owner, block(11), block(12)));
        assertEquals(List.of("commands.claim.chunk_limit_reached"), said);
        assertEquals(1, select(owner, block(11), block(11)));
        limit = 11;
        assertEquals(0, radius(owner, 20, 2));
        assertEquals(List.of("commands.claim.chunk_limit_reached"), said);
        limit = 12;
        assertEquals(9, radius(owner, 20, 2));
    }

    @Test
    void whatIsClaimedIsNotClaimable() {
        limit = 100;
        for (int land : new int[]{OWN, SECOND, NEIGHBOUR, LOST}) {
            assertEquals(0, select(owner, block(land), block(land)));
            assertEquals(List.of("commands.claim.chunks_already_claimed"), said);
            assertTrue(cooldown(owner), "refused, but it did work");
            assertEquals(0, radius(owner, land, 1));
            assertEquals(List.of("commands.claim.single_chunk_already_claimed"), said);
            assertTrue(cooldown(owner), "refused, but it did work");
            cooldowns.verify(() -> Cooldown.removePlayerCooldown(owner.getUniqueId()), Mockito.never().description("refused before anything is claimed"));
        }
        assertEquals(0, select(owner, block(LOST), block(FREE)));
        assertEquals(0, radius(owner, FREE, 2));
        assertEquals(List.of("commands.claim.chunks_already_claimed"), said);
        assertEquals(13, ChunkManager.findChunk(WORLD, LOST, 0).getLandId());
    }

    @Test
    void theOtherChecksStay() {
        Mockito.when(Resources.<LandsFile>get(ResourceType.Lands).isPerWorldToggleAllowMode()).thenReturn(false);
        Mockito.when(Resources.<LandsFile>get(ResourceType.Lands).getPerWorldToggleWorlds()).thenReturn(List.of("world"));
        assertEquals(0, select(owner, block(9), block(9)));
        assertEquals(List.of("commands.claim.world_disabled"), said);
        assertEquals(0, radius(owner, 9, 1));
        assertEquals(List.of("commands.claim.single_chunk_world_disabled"), said);
        Mockito.when(Resources.<LandsFile>get(ResourceType.Lands).getPerWorldToggleWorlds()).thenReturn(List.of());
        Mockito.when(Resources.<ConfigFile>get(ResourceType.Config).protectWorldGuardLands()).thenReturn(true);
        guard.when(() -> WorldGuardAPI.isChunkInLand(Mockito.any())).thenReturn(true);
        assertEquals(0, select(owner, block(9), block(9)));
        assertEquals(List.of("commands.claim.protected_by_worldguard"), said);
        assertEquals(0, radius(owner, 9, 1));
        assertEquals(List.of("commands.claim.single_chunk_protected_by_worldguard"), said);
        guard.when(() -> WorldGuardAPI.isChunkInLand(Mockito.any())).thenReturn(false);
        Mockito.when(Resources.<LandsFile>get(ResourceType.Lands).getChunkPrice()).thenReturn(5.0);
        assertEquals(0, select(owner, block(9), block(9)));
        assertEquals(List.of("commands.claim.cannot_afford"), said);
        Mockito.when(Resources.<LandsFile>get(ResourceType.Lands).getChunkPrice()).thenReturn(0.0);
        final World other = Fixture.world(new UUID(0, 98));
        final Block elsewhere = Mockito.mock(Block.class);
        Mockito.when(elsewhere.getWorld()).thenReturn(other);
        cooldown(owner);
        assertEquals(0, select(owner, block(9), elsewhere));
        assertEquals(List.of("commands.claim.no_create_permission"), said);
        assertFalse(cooldown(owner), "nothing was done");
        assertEquals(1, select(owner, block(9), block(9)));
    }

    @Test
    void friendsClaimWithTheirFlag() {
        assertEquals(0, select(friend, block(9), block(9)));
        assertEquals(0, radius(friend, 9, 1));
        group(Homestead.MEMBER_CACHE.get(10002L), 0, ControlFlag.CLAIM_CHUNKS.getBitmask());
        assertEquals(1, select(friend, block(9), block(9)));
        assertEquals(1, radius(friend, 10, 1));
        assertEquals(10, ChunkManager.findChunk(WORLD, 9, 0).getLandId());
        assertEquals(1, select(stranger, block(11), block(11)), "into his own land");
        assertEquals(12, ChunkManager.findChunk(WORLD, 11, 0).getLandId());
    }

    /** Another player claims a chunk between the check and the claim. */
    private void claimedMeanwhile(int land) {
        final boolean[] done = {false};
        final LandsFile config = Resources.get(ResourceType.Lands);
        Mockito.when(config.isAdjacentChunksRuleEnabled()).thenAnswer(call -> {
            if (!done[0] && (land == FREE || ChunkManager.findChunk(WORLD, FREE, 0) != null)) {
                done[0] = true;
                ChunkManager.claimChunk(neighbour, chunk(land));
            }
            return false;
        });
    }

    @Test
    void whoIsTooLateIsToldAndMayClaimAtOnce() {
        claimedMeanwhile(FREE);
        assertEquals(1, select(owner, block(FREE), block(FREE)), "the neighbour's");
        assertEquals(List.of("commands.claim.single_chunk_already_claimed"), said);
        cooldowns.verify(() -> Cooldown.removePlayerCooldown(owner.getUniqueId()));
        assertEquals(12, ChunkManager.findChunk(WORLD, FREE, 0).getLandId());
    }

    @Test
    void whoIsTooLateForOneChunkGetsNone() {
        claimedMeanwhile(FREE2);
        assertEquals(1, select(owner, block(FREE), block(FREE2)), "the neighbour's");
        assertEquals(List.of("commands.claim.chunks_already_claimed"), said);
        cooldowns.verify(() -> Cooldown.removePlayerCooldown(owner.getUniqueId()));
        assertNull(ChunkManager.findChunk(WORLD, FREE, 0));
        assertEquals(12, ChunkManager.findChunk(WORLD, FREE2, 0).getLandId());
    }

    @Test
    void whatFailsOtherwiseUsesTheCooldownUp() {
        Homestead.LAND_INDEXED_CHUNK_CACHE.add(ChunkManager.findChunk(WORLD, OWN, 0));
        final LandsFile config = Resources.get(ResourceType.Lands);
        Mockito.when(config.isAdjacentChunksRuleEnabled()).thenReturn(true);
        assertEquals(0, select(owner, block(FREE2), block(FREE2)));
        assertEquals(List.of("commands.claim.chunk_not_adjacent"), said);
        cooldowns.verify(() -> Cooldown.removePlayerCooldown(owner.getUniqueId()), Mockito.never());
    }

    @Test
    void theSelectionOfAClaimThatWasNotPaidStays() {
        Mockito.when(Resources.<LandsFile>get(ResourceType.Lands).getChunkPrice()).thenReturn(5.0);
        bank.when(() -> PlayerBank.get(Mockito.any())).thenReturn(100.0);
        assertEquals(0, select(owner, block(FREE), block(FREE2)));
        assertEquals(List.of("commands.claim.cannot_afford"), said);
        selections.verify(() -> SelectionToolListener.cancelPlayerSession(owner), Mockito.never());
    }
}
