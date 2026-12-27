package me.tayebyassine.homestead;

import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.listeners.protection.EntityProtectionHandler;
import org.bukkit.damage.DamageSource;
import org.bukkit.entity.*;
import org.bukkit.event.entity.*;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.junit.jupiter.api.*;
import org.mockito.Mockito;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** Whoever or whatever damages an entity is judged by the land the entity stands in. */
class DamageTest extends LandFixture {

    private final EntityProtectionHandler entities = new EntityProtectionHandler();

    private boolean hit(Entity damager, Entity cause, Entity victim) {
        final EntityDamageByEntityEvent event = event(EntityDamageByEntityEvent.class);
        final DamageSource source = Mockito.mock(DamageSource.class);
        Mockito.when(source.getCausingEntity()).thenReturn(cause);
        Mockito.when(event.getDamager()).thenReturn(damager);
        Mockito.when(event.getEntity()).thenReturn(victim);
        Mockito.when(event.getDamageSource()).thenReturn(source);
        Mockito.when(event.getCause()).thenReturn(DamageCause.BLOCK_EXPLOSION);
        entities.onEntityDamageByEntity(event);
        entities.onExplosionDamageWithoutEntity(event);
        return !event.isCancelled();
    }

    private boolean explosion(Class<? extends EntityDamageEvent> type, DamageCause cause, int chunk) {
        final Entity victim = entity(Player.class, chunk);
        final EntityDamageEvent event = event(type);
        Mockito.when(event.getEntity()).thenReturn(victim);
        Mockito.when(event.getCause()).thenReturn(cause);
        entities.onExplosionDamageWithoutEntity(event);
        return !event.isCancelled();
    }

    @Test
    void explosionsWithoutAnEntity() {
        for (Class<? extends EntityDamageEvent> type : List.of(EntityDamageByBlockEvent.class, EntityDamageEvent.class)) {
            allow(land);
            for (int land : new int[]{OWN, NEIGHBOUR, LOST}) assertFalse(explosion(type, DamageCause.BLOCK_EXPLOSION, land));
            assertTrue(explosion(type, DamageCause.BLOCK_EXPLOSION, FREE));
            assertTrue(explosion(type, DamageCause.LAVA, OWN), "other causes");
            allow(land, WorldFlag.EXPLOSION_DAMAGE);
            assertTrue(explosion(type, DamageCause.BLOCK_EXPLOSION, OWN));
        }
    }

    @Test
    void hitsOnCrystalsAndOthers() {
        final Entity crystal = entity(EnderCrystal.class, OWN);
        final LivingEntity living = entity(LivingEntity.class, OWN);
        for (Entity victim : List.of(crystal, living)) {
            assertTrue(hit(owner, owner, victim));
            assertTrue(hit(friend, friend, victim));
            assertTrue(hit(op, op, victim));
            assertFalse(hit(visitor, visitor, victim));
            assertFalse(hit(stranger, stranger, victim));
            final Arrow arrow = Mockito.mock(Arrow.class);
            Mockito.when(arrow.getShooter()).thenReturn(stranger);
            assertFalse(hit(arrow, stranger, victim));
            Mockito.when(arrow.getShooter()).thenReturn(owner);
            assertTrue(hit(arrow, owner, victim));
        }
        flags(visitor, PlayerFlag.BREAK_BLOCKS);
        assertTrue(hit(visitor, visitor, crystal));
        assertFalse(hit(visitor, visitor, living));
        flags(visitor, PlayerFlag.DAMAGE_PASSIVE_ENTITIES);
        assertFalse(hit(visitor, visitor, crystal));
        assertTrue(hit(visitor, visitor, living));
        assertTrue(hit(stranger, stranger, entity(EnderCrystal.class, FREE)), "unclaimed");
        assertTrue(hit(stranger, stranger, entity(EnderCrystal.class, NEIGHBOUR)), "own land");
        assertFalse(hit(stranger, stranger, entity(EnderCrystal.class, LOST)), "no land");
        assertTrue(hit(owner, owner, entity(EnderCrystal.class, SECOND)));
        for (Class<? extends Entity> type : List.of(Painting.class, Minecart.class, LargeFireball.class, Interaction.class)) {
            assertTrue(hit(stranger, stranger, entity(type, OWN)), type.getSimpleName() + " is judged elsewhere or harmless");
        }
    }

    @Test
    void oldTargetsStay() {
        flags(visitor, PlayerFlag.DAMAGE_PASSIVE_ENTITIES);
        assertTrue(hit(visitor, visitor, entity(Cow.class, OWN)));
        assertFalse(hit(visitor, visitor, entity(Zombie.class, OWN)));
        assertFalse(hit(visitor, visitor, entity(Player.class, OWN)));
        assertFalse(hit(visitor, visitor, entity(ArmorStand.class, OWN)));
        assertTrue(hit(owner, owner, entity(ArmorStand.class, OWN)));
        assertTrue(hit(stranger, stranger, entity(Cow.class, FREE)));
    }

    @Test
    void thePlayerBehindIt() {
        final TNTPrimed tnt = entity(TNTPrimed.class, OWN);
        final AreaEffectCloud cloud = entity(AreaEffectCloud.class, OWN);
        final LightningStrike lightning = entity(LightningStrike.class, OWN);
        allow(land, WorldFlag.EXPLOSION_DAMAGE, WorldFlag.ENTITY_DAMAGE);
        for (Entity damager : List.of(tnt, cloud, lightning)) {
            for (Class<? extends Entity> type : List.of(Cow.class, Zombie.class, Player.class, ArmorStand.class, EnderCrystal.class)) {
                final Entity victim = entity(type, OWN);
                for (Player player : List.of(owner, friend, op)) {
                    Mockito.when(lightning.getCausingPlayer()).thenReturn(player);
                    assertTrue(hit(damager, player, victim), type.getSimpleName());
                }
                for (Player player : List.of(visitor, stranger)) {
                    Mockito.when(lightning.getCausingPlayer()).thenReturn(player);
                    assertFalse(hit(damager, player, victim), type.getSimpleName());
                }
                Mockito.when(lightning.getCausingPlayer()).thenReturn(null);
                assertTrue(hit(damager, null, victim), "nobody");
            }
            Mockito.when(lightning.getCausingPlayer()).thenReturn(stranger);
            assertTrue(hit(damager, stranger, entity(Cow.class, FREE)), "unclaimed");
        }
        allow(land);
        assertFalse(hit(tnt, owner, entity(Cow.class, OWN)), "the world flag stays");
        assertFalse(hit(entity(Wolf.class, OWN), null, entity(Cow.class, OWN)), "animals stay under the world flag");
        allow(land, WorldFlag.ENTITY_DAMAGE);
        assertTrue(hit(entity(Wolf.class, OWN), null, entity(Cow.class, OWN)));
    }

    @Test
    void thePlayerBehindItNeedsTheFlagOfTheVictim() {
        allow(land, WorldFlag.EXPLOSION_DAMAGE);
        final TNTPrimed tnt = entity(TNTPrimed.class, OWN);
        final Map<Class<? extends Entity>, PlayerFlag> needs = Map.of(Player.class, PlayerFlag.PVP,
                Zombie.class, PlayerFlag.DAMAGE_HOSTILE_ENTITIES, IronGolem.class, PlayerFlag.DAMAGE_HOSTILE_ENTITIES,
                Cow.class, PlayerFlag.DAMAGE_PASSIVE_ENTITIES, ArmorStand.class, PlayerFlag.BREAK_BLOCKS,
                EnderCrystal.class, PlayerFlag.BREAK_BLOCKS);
        needs.forEach((type, flag) -> {
            flags(visitor, flag);
            assertTrue(hit(tnt, visitor, entity(type, OWN)), type.getSimpleName());
            flags(visitor, Arrays.stream(PlayerFlag.values()).filter(other -> other != flag).toArray(PlayerFlag[]::new));
            assertFalse(hit(tnt, visitor, entity(type, OWN)), type.getSimpleName());
        });
    }

    @Test
    void lightningNamesItsPlayerItself() {
        allow(land, WorldFlag.ENTITY_DAMAGE);
        final LightningStrike lightning = entity(LightningStrike.class, OWN);
        assertTrue(hit(lightning, null, entity(Cow.class, OWN)), "a storm");
        Mockito.when(lightning.getCausingPlayer()).thenReturn(stranger);
        assertFalse(hit(lightning, null, entity(Cow.class, OWN)));
        Mockito.when(lightning.getCausingPlayer()).thenReturn(owner);
        assertTrue(hit(lightning, null, entity(Cow.class, OWN)));
    }
}
