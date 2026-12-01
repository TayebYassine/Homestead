package me.tayebyassine.homestead;

import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.listeners.protection.PlayerActionHandler;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.Player;
import org.bukkit.event.player.*;
import org.junit.jupiter.api.*;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** What a player does is judged by the land of the block or entity he does it to. */
class PlayerActionTest extends LandFixture {

    private final PlayerActionHandler actions = new PlayerActionHandler();

    private boolean bucket(Player player, boolean empty, Block changed) {
        // clicked from the next land: the block next to the clicked one is never the one that changes here
        Block clicked = changed.getRelative(BlockFace.WEST).getRelative(BlockFace.WEST);
        Class<? extends PlayerBucketEvent> type = empty ? PlayerBucketEmptyEvent.class : PlayerBucketFillEvent.class;
        PlayerBucketEvent event = event(type);
        Mockito.when(event.getPlayer()).thenReturn(player);
        Mockito.when(event.getBlock()).thenReturn(changed);
        Mockito.when(event.getBlockClicked()).thenReturn(clicked);
        Mockito.when(event.getBlockFace()).thenReturn(BlockFace.WEST);
        if (empty) actions.onPlayerBucketEmpty((PlayerBucketEmptyEvent) event);
        else actions.onPlayerBucketFill((PlayerBucketFillEvent) event);
        return !event.isCancelled();
    }

    @Test
    void buckets() {
        for (boolean empty : new boolean[]{true, false}) {
            for (Player player : List.of(owner, friend, op)) assertTrue(bucket(player, empty, block(OWN)));
            for (Player player : List.of(visitor, stranger)) assertFalse(bucket(player, empty, block(OWN)));
            assertTrue(bucket(owner, empty, block(16, Y, 8)), "second land, clicked from the first");
            assertTrue(bucket(stranger, empty, block(32, Y, 8)), "his own land, clicked from outside");
            assertFalse(bucket(owner, empty, block(32, Y, 8)), "the neighbour's land, clicked from his own");
            assertFalse(bucket(stranger, empty, block(LOST)));
            assertTrue(bucket(stranger, empty, block(FREE2)));
            flags(visitor, empty ? PlayerFlag.PLACE_BLOCKS : PlayerFlag.BREAK_BLOCKS);
            assertTrue(bucket(visitor, empty, block(OWN)));
            flags(visitor);
        }
    }
}
