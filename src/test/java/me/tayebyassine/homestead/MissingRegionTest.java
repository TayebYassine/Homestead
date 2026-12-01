package me.tayebyassine.homestead;

import me.tayebyassine.homestead.database.Database;
import me.tayebyassine.homestead.database.Driver;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.listeners.player.PlayerRegionEnterAndExitListener;
import me.tayebyassine.homestead.listeners.protection.BlockProtectionHandler;
import me.tayebyassine.homestead.listeners.util.RegionProtection;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.RegionChunk;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.ConfigFile;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockPlaceEvent;
import org.bukkit.event.player.PlayerMoveEvent;
import org.bukkit.event.player.PlayerTeleportEvent.TeleportCause;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * What a player may do in a chunk whose row is in the database and whose region is not: enter it, and nothing else.
 */
class MissingRegionTest extends LandFixture {

    @TempDir(cleanup = CleanupMode.NEVER)
    Path folder;

    @BeforeEach
    void start() {
        ConfigFile config = Resources.get(ResourceType.Config);
        Mockito.when(config.getString("database.sqlite")).thenReturn(folder.resolve("a.db").toString());
        for (Player player : List.of(owner, friend, visitor, stranger, op)) {
            Mockito.when(player.getGameMode()).thenReturn(org.bukkit.GameMode.SURVIVAL);
            Mockito.when(player.getLocation()).thenAnswer(call -> at(LOST));
        }
    }

    private static int count(Path file, String where) throws Exception {
        try (Connection c = DriverManager.getConnection("jdbc:sqlite:" + file); Statement s = c.createStatement();
             ResultSet r = s.executeQuery("SELECT COUNT(*) FROM " + where)) {
            return r.getInt(1);
        }
    }

    private void closed() {
        PlayerRegionEnterAndExitListener entry = new PlayerRegionEnterAndExitListener();
        BlockProtectionHandler blocks = new BlockProtectionHandler();
        for (Player player : List.of(owner, friend, visitor, stranger)) {
            PlayerMoveEvent move = new PlayerMoveEvent(player, at(LOST), at(LOST).add(1, 0, 0));
            entry.onPlayerMove(move);
            assertFalse(move.isCancelled(), player.getName());
            Mockito.verify(player, Mockito.never()).teleport(Mockito.any(Location.class), Mockito.any(TeleportCause.class));
            for (PlayerFlag flag : PlayerFlag.values()) {
                assertFalse(RegionProtection.hasPermission(player, chunk(LOST), at(LOST), flag), player.getName() + " " + flag);
            }
            BlockBreakEvent broken = event(BlockBreakEvent.class);
            Mockito.when(broken.getPlayer()).thenReturn(player);
            Block block = block(LOST);
            Mockito.when(broken.getBlock()).thenReturn(block);
            blocks.onBlockBreak(broken);
            assertTrue(broken.isCancelled(), player.getName());
            BlockPlaceEvent placed = event(BlockPlaceEvent.class);
            Mockito.when(placed.getPlayer()).thenReturn(player);
            Mockito.when(placed.getBlock()).thenReturn(block);
            Mockito.when(placed.getBlockPlaced()).thenReturn(block);
            Mockito.when(placed.getBlockAgainst()).thenReturn(block);
            blocks.onBlockPlace(placed);
            assertTrue(placed.isCancelled(), player.getName());
        }
        assertTrue(RegionProtection.hasPermission(op, chunk(LOST), at(LOST), PlayerFlag.BREAK_BLOCKS), "an operator may");
    }

    @Test
    void aPlayerMayEnterAndNothingElse() {
        closed();
    }

    @Test
    void nobodyGetsTheLand() {
        assertEquals(ChunkManager.Error.CHUNK_ALREADY_CLAIMED, ChunkManager.claimChunk(neighbour.getUniqueId(), chunk(LOST)));
        assertEquals(ChunkManager.Error.CHUNK_ALREADY_CLAIMED, ChunkManager.claimChunk(region.getUniqueId(), chunk(LOST)));
        assertTrue(ChunkManager.isChunkClaimed(chunk(LOST)));
        assertNull(ChunkManager.getRegionOwnsTheChunk(chunk(LOST)));
    }

    @Test
    void theRowIsReadAndStaysInTheDatabase() throws Exception {
        Fixture.imported(false);
        Database.clearCaches();
        Database first = Database.open(Driver.SQLITE, null);
        Homestead.database = first;
        store();
        first.exportFromCache();
        Path file = folder.resolve("a.db");
        assertEquals(1, count(file, "region_chunks WHERE regionId = 13"));
        assertEquals(0, count(file, "regions WHERE id = 13"));
        first.closeConnection();

        // The next start.
        Database.clearCaches();
        assertFalse(ChunkManager.isChunkClaimed(chunk(LOST)));
        Homestead.database = Database.open(Driver.SQLITE, null);
        assertTrue(ChunkManager.isChunkClaimed(chunk(LOST)));
        assertNull(ChunkManager.getRegionOwnsTheChunk(chunk(LOST)));
        closed();

        // Whatever is stored later.
        Homestead.REGION_CACHE.get(10L).setBank(5);
        Homestead.database.exportFromCache();
        assertEquals(1, count(file, "region_chunks WHERE regionId = 13"));
        assertTrue(ChunkManager.isChunkClaimed(chunk(LOST)));
    }

    private void store() {
        Homestead.REGION_CACHE.putOrUpdate(new Region(10, "land10", owner.getUniqueId(), 1));
        RegionChunk lost = new RegionChunk(113, 13, WORLD, LOST, 0, 1, false);
        Homestead.CHUNK_CACHE.putOrUpdate(lost);
        Homestead.POSITION_INDEXED_CHUNK_CACHE.add(lost);
        Homestead.REGION_INDEXED_CHUNK_CACHE.add(lost);
    }
}
