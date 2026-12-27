package me.tayebyassine.homestead;

import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.listeners.protection.EntityProtectionHandler;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.*;
import org.bukkit.event.hanging.*;
import org.bukkit.event.hanging.HangingBreakEvent.RemoveCause;
import org.junit.jupiter.api.*;
import org.bukkit.util.BoundingBox;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Paintings, item frames and leash knots. */
class HangingTest extends LandFixture {

    private final EntityProtectionHandler entities = new EntityProtectionHandler();

    private boolean remove(Class<? extends Hanging> type, int land, Entity remover) {
        final Hanging hanging = entity(type, land);
        final HangingBreakByEntityEvent event = event(HangingBreakByEntityEvent.class);
        Mockito.when(event.getEntity()).thenReturn(hanging);
        Mockito.when(event.getRemover()).thenReturn(remover);
        Mockito.when(event.getCause()).thenReturn(RemoveCause.ENTITY);
        entities.onHangingEntityBreakByEntity(event);
        entities.onHangingBreakWithoutEntity(event);
        return !event.isCancelled();
    }

    private boolean remove(RemoveCause cause, int land) {
        return remove(cause, land, land * 16 + 8, land * 16 + 9, BlockFace.NORTH);
    }

    /** A painting that fills the blocks from..to-1 of the row and hangs on their side. */
    private boolean remove(RemoveCause cause, int land, int from, int to, BlockFace face) {
        final Hanging hanging = entity(Painting.class, land);
        Mockito.when(hanging.getAttachedFace()).thenReturn(face);
        Mockito.when(hanging.getBoundingBox()).thenAnswer(call -> new BoundingBox(from, Y, 8, to, Y + 1, 8.0625));
        final HangingBreakEvent event = event(HangingBreakEvent.class);
        Mockito.when(event.getEntity()).thenReturn(hanging);
        Mockito.when(event.getCause()).thenReturn(cause);
        entities.onHangingBreakWithoutEntity(event);
        return !event.isCancelled();
    }

    private boolean place(Class<? extends Hanging> type, Player player, Block clicked, BlockFace face) {
        final Hanging hanging = entity(type, OWN);
        final HangingPlaceEvent event = event(HangingPlaceEvent.class);
        Mockito.when(event.getEntity()).thenReturn(hanging);
        Mockito.when(event.getPlayer()).thenReturn(player);
        Mockito.when(event.getBlock()).thenReturn(clicked);
        Mockito.when(event.getBlockFace()).thenReturn(face);
        entities.onHangingPlace(event);
        return !event.isCancelled();
    }

    private Arrow arrow(Player shooter) {
        final Arrow arrow = entity(Arrow.class, FREE);
        Mockito.when(arrow.getShooter()).thenReturn(shooter);
        return arrow;
    }

    @Test
    void decorAndPlayers() {
        for (Class<? extends Hanging> type : List.of(Painting.class, ItemFrame.class, GlowItemFrame.class)) {
            for (Player player : List.of(owner, friend, op)) {
                assertTrue(remove(type, OWN, player));
                assertTrue(remove(type, OWN, arrow(player)));
            }
            for (Player player : List.of(visitor, stranger)) {
                assertFalse(remove(type, OWN, player));
                assertFalse(remove(type, OWN, arrow(player)));
                assertFalse(remove(type, LOST, arrow(player)));
                assertTrue(remove(type, FREE, arrow(player)));
            }
            assertTrue(remove(type, SECOND, arrow(owner)));
            assertTrue(remove(type, NEIGHBOUR, arrow(stranger)));
        }
        flags(visitor, PlayerFlag.BREAK_BLOCKS);
        assertTrue(remove(Painting.class, OWN, arrow(visitor)));
    }

    @Test
    void decorAndOthers() {
        final Skeleton skeleton = entity(Skeleton.class, FREE);
        final Arrow arrow = entity(Arrow.class, FREE);
        Mockito.when(arrow.getShooter()).thenReturn(skeleton);
        for (Entity remover : List.of(skeleton, arrow)) {
            for (int land : new int[]{OWN, NEIGHBOUR, LOST}) assertFalse(remove(Painting.class, land, remover));
            assertTrue(remove(Painting.class, FREE, remover));
            allow(land, WorldFlag.ENTITY_GRIEFING);
            assertTrue(remove(Painting.class, OWN, remover));
            allow(land);
        }
        final TNTPrimed tnt = entity(TNTPrimed.class, FREE);
        assertFalse(remove(Painting.class, OWN, tnt));
        allow(land, WorldFlag.EXPLOSION_DAMAGE);
        assertTrue(remove(Painting.class, OWN, tnt));
    }

    @Test
    void explosionsWithoutAnEntity() {
        for (int land : new int[]{OWN, NEIGHBOUR, LOST}) {
            assertFalse(remove(RemoveCause.EXPLOSION, land));
            assertTrue(remove(RemoveCause.OBSTRUCTION, land), "other causes");
        }
        assertTrue(remove(RemoveCause.EXPLOSION, FREE));
        allow(land, WorldFlag.EXPLOSION_DAMAGE);
        assertTrue(remove(RemoveCause.EXPLOSION, OWN));
        // the event with a remover belongs to the other listener
        allow(land, WorldFlag.ENTITY_GRIEFING);
        final HangingBreakByEntityEvent event = event(HangingBreakByEntityEvent.class);
        final Painting painting = entity(Painting.class, OWN);
        Mockito.when(event.getEntity()).thenReturn(painting);
        Mockito.when(event.getCause()).thenReturn(RemoveCause.EXPLOSION);
        entities.onHangingBreakWithoutEntity(event);
        assertFalse(event.isCancelled());
    }

    @Test
    void theBlocksOfOthersDoNotDropIt() {
        final int west = SECOND * 16, east = NEIGHBOUR * 16;
        for (RemoveCause cause : List.of(RemoveCause.PHYSICS, RemoveCause.OBSTRUCTION)) {
            for (int land : new int[]{OWN, NEIGHBOUR, LOST, FREE}) assertTrue(remove(cause, land), "its own land");
            assertTrue(remove(cause, OWN, OWN * 16, OWN * 16 + 1, BlockFace.UP));
            assertTrue(remove(cause, OWN, west - 1, west, BlockFace.EAST), "hangs on the land of the same owner");
            assertFalse(remove(cause, SECOND, east - 1, east, BlockFace.EAST), "hangs on the neighbour");
            assertTrue(remove(cause, SECOND, east - 2, east - 1, BlockFace.EAST));
            assertFalse(remove(cause, LOST, FREE * 16 - 1, FREE * 16, BlockFace.EAST), "hangs outside");
            assertFalse(remove(cause, NEIGHBOUR, east, east + 1, BlockFace.WEST));
            assertTrue(remove(cause, SECOND, east - 4, east, BlockFace.SOUTH), "ends at the border");
            assertFalse(remove(cause, SECOND, east - 2, east + 2, BlockFace.SOUTH), "half of it hangs on the neighbour");
            assertFalse(remove(cause, SECOND, east - 2, east + 1, BlockFace.NORTH));
            assertTrue(remove(cause, FREE, FREE * 16 - 1, FREE * 16 + 1, BlockFace.NORTH), "stands in no claim");
        }
        // only the place, not the wall, is the neighbour's
        assertFalse(remove(RemoveCause.OBSTRUCTION, SECOND, east, east + 1, BlockFace.WEST));
        assertTrue(remove(RemoveCause.PHYSICS, SECOND, east, east + 1, BlockFace.WEST));
    }

    @Test
    void knots() {
        for (Player player : List.of(owner, friend, op)) assertTrue(remove(LeashHitch.class, OWN, player));
        for (Player player : List.of(visitor, stranger)) assertFalse(remove(LeashHitch.class, OWN, player));
        assertFalse(remove(LeashHitch.class, LOST, owner));
        assertTrue(remove(LeashHitch.class, SECOND, owner));
        assertTrue(remove(LeashHitch.class, FREE, stranger));
        flags(visitor, PlayerFlag.INTERACT_ENTITIES);
        assertTrue(remove(LeashHitch.class, OWN, visitor));
        assertFalse(remove(LeashHitch.class, OWN, entity(Skeleton.class, OWN)), "the world flag stays for others");
        final FlagsFile flags = Resources.get(ResourceType.Flags);
        Mockito.when(flags.isWildernessFlagsEnabled()).thenReturn(true);
        Mockito.when(flags.getWorldWorldFlags("world")).thenReturn(0L);
        assertFalse(remove(LeashHitch.class, FREE, stranger), "the rule of unclaimed land stays");
    }

    @Test
    void placing() {
        for (Player player : List.of(owner, friend, op)) assertTrue(place(Painting.class, player, block(OWN), BlockFace.UP));
        for (Player player : List.of(visitor, stranger)) assertFalse(place(Painting.class, player, block(OWN), BlockFace.UP));
        assertTrue(place(Painting.class, null, block(OWN), BlockFace.UP), "no player");
        assertTrue(place(Painting.class, owner, edge(OWN), BlockFace.EAST), "second land");
        assertFalse(place(Painting.class, owner, edge(SECOND), BlockFace.EAST), "the hanging's own block is the neighbour's");
        assertTrue(place(Painting.class, stranger, edge(SECOND), BlockFace.EAST), "its own block is his");
        assertFalse(place(Painting.class, stranger, block(LOST), BlockFace.UP));
        assertTrue(place(Painting.class, stranger, block(FREE), BlockFace.UP));
        flags(visitor, PlayerFlag.PLACE_BLOCKS);
        assertTrue(place(Painting.class, visitor, block(OWN), BlockFace.UP));
        assertFalse(place(LeashHitch.class, visitor, block(OWN), BlockFace.SELF));
        flags(visitor, PlayerFlag.INTERACT_ENTITIES);
        assertFalse(place(Painting.class, visitor, block(OWN), BlockFace.UP));
        assertTrue(place(LeashHitch.class, visitor, block(OWN), BlockFace.SELF));
        assertTrue(place(LeashHitch.class, owner, block(OWN), BlockFace.SELF));
    }
}
