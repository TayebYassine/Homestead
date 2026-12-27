package me.tayebyassine.homestead;

import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.listeners.protection.EntityProtectionHandler;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** What a projectile does to a block is judged by the player who shot it. */
class ProjectileTest extends LandFixture {

    private final EntityProtectionHandler entities = new EntityProtectionHandler();

    private Arrow arrow(Entity shooter, boolean burning) {
        final Arrow arrow = entity(Arrow.class, FREE);
        Mockito.when(arrow.getShooter()).thenReturn((org.bukkit.projectiles.ProjectileSource) shooter);
        Mockito.when(arrow.getFireTicks()).thenReturn(burning ? 100 : 0);
        return arrow;
    }

    private Block block(Material type, int land, boolean byHand) {
        final Block block = block(land);
        Mockito.when(block.getType()).thenReturn(type);
        Mockito.when(block.isPreferredTool(Mockito.any(ItemStack.class))).thenReturn(byHand);
        return block;
    }

    private boolean hits(Entity shooter, Material type, int land, boolean burning) {
        return hits(shooter, type, land, burning, true);
    }

    private boolean hits(Entity shooter, Material type, int land, boolean burning, boolean byHand) {
        final Block block = block(type, land, byHand);
        final Arrow arrow = arrow(shooter, burning);
        final ProjectileHitEvent event = event(ProjectileHitEvent.class);
        Mockito.when(event.getEntity()).thenReturn(arrow);
        Mockito.when(event.getHitBlock()).thenReturn(block);
        entities.onProjectileHitBreakableBlock(event);
        return !event.isCancelled();
    }

    private boolean changes(Entity entity, Material type, int land) {
        final Block block = block(type, land, true);
        final EntityChangeBlockEvent event = event(EntityChangeBlockEvent.class);
        Mockito.when(event.getEntity()).thenReturn(entity);
        Mockito.when(event.getBlock()).thenReturn(block);
        entities.onEntityChangeBlock(event);
        return !event.isCancelled();
    }

    private final Map<Material, PlayerFlag> cold = Map.of(Material.TARGET, PlayerFlag.REDSTONE,
            Material.DECORATED_POT, PlayerFlag.BREAK_BLOCKS, Material.CHORUS_FLOWER, PlayerFlag.BREAK_BLOCKS,
            Material.POINTED_DRIPSTONE, PlayerFlag.BREAK_BLOCKS);
    private final Map<Material, PlayerFlag> hot = Map.of(Material.TNT, PlayerFlag.IGNITE,
            Material.CAMPFIRE, PlayerFlag.IGNITE, Material.SOUL_CAMPFIRE, PlayerFlag.IGNITE,
            Material.RED_CANDLE, PlayerFlag.IGNITE, Material.CANDLE_CAKE, PlayerFlag.IGNITE);

    private void check(Material type, PlayerFlag flag, boolean burning) {
        for (Player player : List.of(owner, friend, op)) assertTrue(hits(player, type, OWN, burning), type.name());
        for (Player player : List.of(visitor, stranger)) assertFalse(hits(player, type, OWN, burning), type.name());
        assertTrue(hits(stranger, type, FREE, burning));
        assertFalse(hits(stranger, type, LOST, burning));
        flags(visitor, flag);
        assertTrue(hits(visitor, type, OWN, burning));
        flags(visitor);
        // the change of the block gets the same answer
        for (Player player : List.of(owner, friend, op)) assertTrue(changes(arrow(player, burning), type, OWN), type.name());
        for (Player player : List.of(visitor, stranger)) {
            assertFalse(changes(arrow(player, burning), type, OWN), type.name());
            allow(land, WorldFlag.ENTITY_GRIEFING);
            assertFalse(changes(arrow(player, burning), type, OWN), type.name());
            allow(land);
        }
        flags(visitor, flag);
        assertTrue(changes(arrow(visitor, burning), type, OWN));
        flags(visitor);
        assertTrue(changes(arrow(stranger, burning), type, FREE));
    }

    @Test
    void blocksThatReact() {
        cold.forEach((type, flag) -> {
            check(type, flag, false);
            check(type, flag, true);
        });
        hot.forEach((type, flag) -> {
            check(type, flag, true);
            assertTrue(hits(stranger, type, OWN, false), type + " and a cold arrow");
        });
        assertTrue(hits(stranger, Material.DIRT, OWN, true), "nothing happens to it");
        assertTrue(hits(entity(Skeleton.class, OWN), Material.TARGET, OWN, false), "nobody's arrow");
    }

    @Test
    void blocksThatNeedATool() {
        assertFalse(hits(stranger, Material.STONE, OWN, false, false));
        assertTrue(hits(owner, Material.STONE, OWN, false, false));
        assertFalse(hits(entity(Skeleton.class, OWN), Material.STONE, OWN, false, false));
    }

    @Test
    void otherChanges() {
        assertFalse(changes(arrow(visitor, true), Material.OAK_PLANKS, OWN), "any other block");
        flags(visitor, PlayerFlag.BREAK_BLOCKS);
        assertTrue(changes(arrow(visitor, true), Material.OAK_PLANKS, OWN));
        final Map<Entity, WorldFlag> changers = Map.of(entity(Enderman.class, OWN), WorldFlag.ENTITY_GRIEFING,
                arrow(entity(Skeleton.class, OWN), true), WorldFlag.PROJECTILES);
        changers.forEach((entity, flag) -> {
            assertFalse(changes(entity, Material.TNT, OWN));
            allow(land, flag);
            assertTrue(changes(entity, Material.TNT, OWN));
            allow(land);
        });
    }
}
