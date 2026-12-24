package me.tayebyassine.homestead;

import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.LandChunk;
import me.tayebyassine.homestead.database.models.LandMember;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.database.models.LandMember.LinkageType;
import me.tayebyassine.homestead.util.minecraft.chat.Messages;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.entity.Entity;
import org.bukkit.entity.EntityType;
import org.bukkit.entity.Player;
import org.bukkit.event.Cancellable;
import org.junit.jupiter.api.*;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.util.*;

/**
 * A row of chunks, west to east: the owner's land, his second land, the neighbour's land, a claim
 * whose region is missing, and two unclaimed chunks. Blocks are found by their coordinates.
 */
abstract class LandFixture {

    static final UUID WORLD = new UUID(0, 99);
    static final int OWN = 0, SECOND = 1, NEIGHBOUR = 2, LOST = 3, FREE = 4, FREE2 = 5;
    static final int Y = 70;

    World world;
    Land region;
    Land second;
    Land neighbour;
    Player owner;
    Player friend;
    Player visitor;
    Player stranger;
    Player op;
    private final Map<Integer, Chunk> chunks = new HashMap<>();
    private final Map<List<Integer>, Block> blocks = new HashMap<>();
    MockedStatic<Messages> messages;

    @BeforeEach
    void land() {
        Fixture.reset();
        messages = Mockito.mockStatic(Messages.class);
        world = Fixture.world(WORLD);
        Mockito.when(world.getName()).thenReturn("world");
        Mockito.when(world.getSeaLevel()).thenReturn(63);
        Mockito.when(world.getBlockAt(Mockito.anyInt(), Mockito.anyInt(), Mockito.anyInt()))
                .thenAnswer(call -> block(call.getArgument(0), call.getArgument(1), call.getArgument(2)));
        Mockito.when(world.getBlockAt(Mockito.any(Location.class))).thenAnswer(call -> {
            Location at = call.getArgument(0);
            return block(at.getBlockX(), at.getBlockY(), at.getBlockZ());
        });
        Mockito.when(world.getChunkAt(Mockito.any(Location.class))).thenAnswer(call ->
                chunk(call.getArgument(0, Location.class).getBlockX() >> 4));
        Mockito.when(world.getChunkAt(Mockito.anyInt(), Mockito.anyInt()))
                .thenAnswer(call -> chunk(call.getArgument(0)));
        owner = player("owner", 1);
        friend = player("friend", 2);
        visitor = player("visitor", 3);
        stranger = player("stranger", 4);
        op = player("op", 5);
        Mockito.when(op.isOp()).thenReturn(true);
        region = region(10, owner, OWN);
        second = region(11, owner, SECOND);
        neighbour = region(12, stranger, NEIGHBOUR);
        claim(13, LOST);
        member(friend, 10);
        member(visitor, 10);
        allow(region);
        allow(second);
        allow(neighbour);
        flags(friend, PlayerFlag.values());
        flags(visitor);
    }

    @AfterEach
    void close() {
        messages.close();
    }

    private Land region(long id, Player owner, int chunk) {
        Land region = new Land(id, "land" + id, owner.getUniqueId(), 1);
        region.setPlayerFlags(0);
        Homestead.LAND_CACHE.putOrUpdate(region);
        claim(id, chunk);
        return region;
    }

    private void claim(long id, int chunk) {
        LandChunk data = new LandChunk(id + 100, id, WORLD, chunk, 0, 1, false);
        Homestead.LAND_CHUNK_CACHE.putOrUpdate(data);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(data);
    }

    LandMember member(Player player, long landId) {
        LandMember member = new LandMember(landId * 1000 + player.getUniqueId().getLeastSignificantBits(),
                player.getUniqueId(), LinkageType.LAND, landId, 0, 0, 0, 1);
        Homestead.LAND_MEMBER_CACHE.putOrUpdate(member);
        return member;
    }

    /** The flags a member has in the owner's land, and nothing else. */
    void flags(Player player, PlayerFlag... flags) {
        long mask = 0;
        for (PlayerFlag flag : flags) mask |= flag.getBitmask();
        me.tayebyassine.homestead.managers.MemberManager.getMemberOfRegion(10, player).setPlayerFlags(mask);
    }

    /** The world flags of a region, and nothing else. */
    static void allow(Land region, WorldFlag... flags) {
        long mask = 0;
        for (WorldFlag flag : flags) mask |= flag.getBitmask();
        region.setWorldFlags(mask);
    }

    Player player(String name, int id) {
        Player player = Mockito.mock(Player.class, Mockito.RETURNS_DEEP_STUBS);
        Mockito.when(player.getUniqueId()).thenReturn(new UUID(1, id));
        Mockito.when(player.getName()).thenReturn(name);
        Mockito.when(player.isOnline()).thenReturn(true);
        Mockito.when(player.getPlayer()).thenReturn(player);
        Mockito.when(player.getWorld()).thenReturn(world);
        Mockito.when(player.getPersistentDataContainer().get(Mockito.any(), Mockito.any())).thenReturn(null);
        Mockito.when(Bukkit.getServer().getPlayer(new UUID(1, id))).thenReturn(player);
        Mockito.when(Bukkit.getServer().getOfflinePlayer(new UUID(1, id))).thenReturn(player);
        return player;
    }

    Chunk chunk(int x) {
        return chunks.computeIfAbsent(x, key -> {
            Chunk chunk = Mockito.mock(Chunk.class);
            Mockito.when(chunk.getWorld()).thenReturn(world);
            Mockito.when(chunk.getX()).thenReturn(x);
            return chunk;
        });
    }

    Location at(int chunk) {
        return new Location(world, chunk * 16 + 8, Y, 8);
    }

    /** A block in the middle of a chunk. */
    Block block(int chunk) {
        return block(chunk * 16 + 8, Y, 8);
    }

    /** The last block of a chunk towards the east; its eastern neighbour is in the next chunk. */
    Block edge(int chunk) {
        return block(chunk * 16 + 15, Y, 8);
    }

    Block block(int x, int y, int z) {
        Block known = blocks.get(List.of(x, y, z));
        if (known != null) return known;
        Block block = Mockito.mock(Block.class);
        blocks.put(List.of(x, y, z), block);
        BlockState state = Mockito.mock(BlockState.class);
        Location location = new Location(world, x, y, z);
        Mockito.when(block.getX()).thenReturn(x);
        Mockito.when(block.getY()).thenReturn(y);
        Mockito.when(block.getZ()).thenReturn(z);
        Mockito.when(block.getWorld()).thenReturn(world);
        Mockito.when(block.getType()).thenReturn(Material.STONE);
        Mockito.when(block.getLocation()).thenAnswer(call -> location.clone());
        Mockito.when(block.getChunk()).thenAnswer(call -> chunk(x >> 4));
        Mockito.when(block.getRelative(Mockito.any(BlockFace.class))).thenAnswer(call -> {
            BlockFace face = call.getArgument(0);
            return block(x + face.getModX(), y + face.getModY(), z + face.getModZ());
        });
        Mockito.when(block.getState()).thenReturn(state);
        Mockito.when(state.getBlock()).thenReturn(block);
        Mockito.when(state.getWorld()).thenReturn(world);
        Mockito.when(state.getX()).thenReturn(x);
        Mockito.when(state.getY()).thenReturn(y);
        Mockito.when(state.getZ()).thenReturn(z);
        Mockito.when(state.getLocation()).thenAnswer(call -> location.clone());
        Mockito.when(state.getChunk()).thenAnswer(call -> chunk(x >> 4));
        return block;
    }

    <T extends Entity> T entity(Class<T> type, int chunk) {
        T entity = Mockito.mock(type);
        Mockito.when(entity.getLocation()).thenAnswer(call -> at(chunk));
        Mockito.when(entity.getWorld()).thenReturn(world);
        Mockito.when(entity.getType()).thenReturn(EntityType.UNKNOWN);
        return entity;
    }

    static <T extends Cancellable> T event(Class<T> type) {
        T event = Mockito.mock(type);
        boolean[] cancelled = {false};
        Mockito.doAnswer(call -> {
            cancelled[0] = call.getArgument(0);
            return null;
        }).when(event).setCancelled(Mockito.anyBoolean());
        Mockito.when(event.isCancelled()).thenAnswer(call -> cancelled[0]);
        return event;
    }
}
