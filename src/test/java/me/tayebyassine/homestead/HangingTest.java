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
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Paintings, item frames and leash knots. */
class HangingTest extends LandFixture {

    private final EntityProtectionHandler entities = new EntityProtectionHandler();

    private boolean remove(Class<? extends Hanging> type, int land, Entity remover) {
        Hanging hanging = entity(type, land);
        HangingBreakByEntityEvent event = event(HangingBreakByEntityEvent.class);
        Mockito.when(event.getEntity()).thenReturn(hanging);
        Mockito.when(event.getRemover()).thenReturn(remover);
        Mockito.when(event.getCause()).thenReturn(RemoveCause.ENTITY);
        entities.onHangingEntityBreakByEntity(event);
        entities.onHangingBreakWithoutEntity(event);
        return !event.isCancelled();
    }

    private boolean remove(RemoveCause cause, int land) {
        Hanging hanging = entity(Painting.class, land);
        HangingBreakEvent event = event(HangingBreakEvent.class);
        Mockito.when(event.getEntity()).thenReturn(hanging);
        Mockito.when(event.getCause()).thenReturn(cause);
        entities.onHangingBreakWithoutEntity(event);
        return !event.isCancelled();
    }

    private boolean place(Class<? extends Hanging> type, Player player, Block clicked, BlockFace face) {
        Hanging hanging = entity(type, OWN);
        HangingPlaceEvent event = event(HangingPlaceEvent.class);
        Mockito.when(event.getEntity()).thenReturn(hanging);
        Mockito.when(event.getPlayer()).thenReturn(player);
        Mockito.when(event.getBlock()).thenReturn(clicked);
        Mockito.when(event.getBlockFace()).thenReturn(face);
        entities.onHangingPlace(event);
        return !event.isCancelled();
    }

    private Arrow arrow(Player shooter) {
        Arrow arrow = entity(Arrow.class, FREE);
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
        Skeleton skeleton = entity(Skeleton.class, FREE);
        Arrow arrow = entity(Arrow.class, FREE);
        Mockito.when(arrow.getShooter()).thenReturn(skeleton);
        for (Entity remover : List.of(skeleton, arrow)) {
            for (int land : new int[]{OWN, NEIGHBOUR, LOST}) assertFalse(remove(Painting.class, land, remover));
            assertTrue(remove(Painting.class, FREE, remover));
            allow(region, WorldFlag.ENTITY_GRIEFING);
            assertTrue(remove(Painting.class, OWN, remover));
            allow(region);
        }
        TNTPrimed tnt = entity(TNTPrimed.class, FREE);
        assertFalse(remove(Painting.class, OWN, tnt));
        allow(region, WorldFlag.EXPLOSION_DAMAGE);
        assertTrue(remove(Painting.class, OWN, tnt));
    }

    @Test
    void explosionsWithoutAnEntity() {
        for (int land : new int[]{OWN, NEIGHBOUR, LOST}) {
            assertFalse(remove(RemoveCause.EXPLOSION, land));
            assertTrue(remove(RemoveCause.OBSTRUCTION, land), "other causes");
        }
        assertTrue(remove(RemoveCause.EXPLOSION, FREE));
        allow(region, WorldFlag.EXPLOSION_DAMAGE);
        assertTrue(remove(RemoveCause.EXPLOSION, OWN));
        // the event with a remover belongs to the other listener
        allow(region, WorldFlag.ENTITY_GRIEFING);
        HangingBreakByEntityEvent event = event(HangingBreakByEntityEvent.class);
        Painting painting = entity(Painting.class, OWN);
        Mockito.when(event.getEntity()).thenReturn(painting);
        Mockito.when(event.getCause()).thenReturn(RemoveCause.EXPLOSION);
        entities.onHangingBreakWithoutEntity(event);
        assertFalse(event.isCancelled());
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
        FlagsFile flags = Resources.get(ResourceType.Flags);
        Mockito.when(flags.isWorldRulesEnabled()).thenReturn(true);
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
