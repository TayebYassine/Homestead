package me.tayebyassine.homestead;

import io.papermc.paper.event.entity.EntityKnockbackEvent;
import io.papermc.paper.event.entity.EntityPushedByEntityAttackEvent;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.listeners.protection.BlockProtectionHandler;
import me.tayebyassine.homestead.listeners.protection.EntityProtectionHandler;
import me.tayebyassine.homestead.listeners.protection.EntityPushListener;
import org.bukkit.Location;
import org.bukkit.block.Block;
import org.bukkit.entity.*;
import org.bukkit.entity.minecart.ExplosiveMinecart;
import org.bukkit.event.block.TNTPrimeEvent;
import org.bukkit.event.block.TNTPrimeEvent.PrimeCause;
import org.bukkit.event.entity.ProjectileHitEvent;
import org.bukkit.event.weather.LightningStrikeEvent;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.util.Vector;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** TNT, lightning and pushes that come from outside a claim or from someone who has no right to them. */
class PrimeTest extends LandFixture {

    private final BlockProtectionHandler blocks = new BlockProtectionHandler();

    private boolean primes(PrimeCause cause, Entity entity, Block source, Block tnt) {
        final TNTPrimeEvent event = new TNTPrimeEvent(tnt, cause, entity, source);
        blocks.onTntPrime(event);
        return !event.isCancelled();
    }

    private Arrow arrow(Entity shooter) {
        final Arrow arrow = entity(Arrow.class, FREE);
        Mockito.when(arrow.getShooter()).thenReturn((ProjectileSource) shooter);
        return arrow;
    }

    @Test
    void tntByRedstone() {
        assertTrue(primes(PrimeCause.REDSTONE, null, block(OWN), block(OWN)));
        assertTrue(primes(PrimeCause.REDSTONE, null, block(OWN), block(SECOND)), "the same owner");
        assertFalse(primes(PrimeCause.REDSTONE, null, block(FREE), block(OWN)));
        assertFalse(primes(PrimeCause.REDSTONE, null, block(NEIGHBOUR), block(OWN)));
        assertTrue(primes(PrimeCause.REDSTONE, null, block(OWN), block(FREE)));
        assertTrue(primes(PrimeCause.REDSTONE, null, block(LOST), block(LOST)));
        assertTrue(primes(PrimeCause.REDSTONE, null, null, block(OWN)), "nobody knows from where");
        assertTrue(primes(PrimeCause.EXPLOSION, null, block(FREE), block(OWN)), "other causes have their own events");
    }

    @Test
    void tntByPlayers() {
        for (Player player : List.of(owner, friend, op)) {
            assertTrue(primes(PrimeCause.PLAYER, player, null, block(OWN)));
            assertTrue(primes(PrimeCause.PROJECTILE, arrow(player), null, block(OWN)));
        }
        for (Player player : List.of(visitor, stranger)) {
            assertFalse(primes(PrimeCause.PLAYER, player, null, block(OWN)));
            assertFalse(primes(PrimeCause.PROJECTILE, arrow(player), null, block(OWN)));
            assertTrue(primes(PrimeCause.PLAYER, player, null, block(FREE)));
            assertTrue(primes(PrimeCause.EXPLOSION, player, null, block(OWN)));
        }
        flags(visitor, PlayerFlag.IGNITE);
        assertTrue(primes(PrimeCause.PLAYER, visitor, null, block(OWN)));
        assertTrue(primes(PrimeCause.PROJECTILE, arrow(visitor), null, block(OWN)));
        assertTrue(primes(PrimeCause.PROJECTILE, arrow(entity(Skeleton.class, OWN)), null, block(OWN)));
        assertTrue(primes(PrimeCause.PLAYER, null, null, block(OWN)));
    }

    private boolean strikes(Player player, LightningStrikeEvent.Cause cause, int x, int z) {
        final LightningStrike lightning = entity(LightningStrike.class, OWN);
        Mockito.when(lightning.getLocation()).thenAnswer(call -> new Location(world, x, Y, z));
        Mockito.when(lightning.getCausingPlayer()).thenReturn(player);
        final LightningStrikeEvent event = new LightningStrikeEvent(world, lightning, cause);
        blocks.onTridentLightning(event);
        return !event.isCancelled();
    }

    @Test
    void lightningOfATrident() {
        final LightningStrikeEvent.Cause trident = LightningStrikeEvent.Cause.TRIDENT;
        for (Player player : List.of(owner, friend, op)) assertTrue(strikes(player, trident, 8, 8));
        for (Player player : List.of(visitor, stranger)) {
            assertFalse(strikes(player, trident, 8, 8));
            assertTrue(strikes(player, LightningStrikeEvent.Cause.WEATHER, 8, 8));
            assertTrue(strikes(player, trident, FREE * 16 + 8, 8));
            assertFalse(strikes(player, trident, -4, 8), "four blocks west of the claim");
            assertTrue(strikes(player, trident, -5, 8));
        }
        assertFalse(strikes(owner, trident, NEIGHBOUR * 16 - 4, 8), "four blocks west of the neighbour");
        assertFalse(strikes(stranger, trident, NEIGHBOUR * 16 + 3, 8), "the land behind him");
        // the claims are one chunk deep: both sides in the other direction
        assertFalse(strikes(stranger, trident, 8, -4));
        assertFalse(strikes(stranger, trident, 8, 16 + 3));
        assertTrue(strikes(stranger, trident, 8, -5));
        assertTrue(strikes(null, trident, 8, 8), "nobody threw it");
        // each corner alone: north-west of the claim, south-west of it, and east of the second land
        assertFalse(strikes(stranger, trident, -4, 0));
        assertFalse(strikes(stranger, trident, -4, 19));
        assertFalse(strikes(stranger, trident, NEIGHBOUR * 16 + 3, -4));
        assertFalse(strikes(stranger, trident, NEIGHBOUR * 16 + 3, 19));
        me.tayebyassine.homestead.utility.chunk.ProtectionMode.enableAutomatic();
        try {
            assertTrue(strikes(null, trident, 8, 8), "the trident of a drowned while everything is refused");
        } finally {
            me.tayebyassine.homestead.utility.chunk.ProtectionMode.end();
        }
        flags(visitor, PlayerFlag.DAMAGE_PASSIVE_ENTITIES);
        assertTrue(strikes(visitor, trident, 4, 4));
    }

    private boolean pushes(Entity pusher, Entity pushed) {
        final EntityPushedByEntityAttackEvent event = new EntityPushedByEntityAttackEvent(pushed,
                EntityKnockbackEvent.Cause.ENTITY_ATTACK, pusher, new Vector());
        new EntityPushListener().onEntityPushed(event);
        return !event.isCancelled();
    }

    @Test
    void pushing() {
        assertTrue(EntityPushListener.isClassFound());
        for (Player player : List.of(owner, friend, op, visitor, stranger)) {
            final boolean may = player == owner || player == friend || player == op;
            final TNTPrimed tnt = entity(TNTPrimed.class, FREE);
            Mockito.when(tnt.getSource()).thenReturn(player);
            final WindCharge charge = entity(WindCharge.class, FREE);
            Mockito.when(charge.getShooter()).thenReturn(player);
            for (Entity pusher : List.of(player, tnt, charge)) {
                assertEquals(may, pushes(pusher, entity(Cow.class, OWN)));
                assertTrue(pushes(pusher, entity(Cow.class, FREE)));
                Mockito.when(player.getLocation()).thenAnswer(call -> at(OWN));
                assertTrue(pushes(pusher, player), "himself");
            }
        }
        flags(visitor, PlayerFlag.DAMAGE_PASSIVE_ENTITIES);
        assertTrue(pushes(visitor, entity(Cow.class, OWN)));
        assertFalse(pushes(visitor, entity(Zombie.class, OWN)));
        assertTrue(pushes(entity(Zombie.class, OWN), entity(Cow.class, OWN)), "no player");
        final TNTPrimed tnt = entity(TNTPrimed.class, OWN);
        assertTrue(pushes(tnt, entity(Cow.class, OWN)), "nobody lit it");
    }

    private boolean hitsCart(Entity shooter, int land, boolean burning) {
        final ExplosiveMinecart cart = entity(ExplosiveMinecart.class, land);
        final Arrow arrow = arrow(shooter);
        Mockito.when(arrow.getFireTicks()).thenReturn(burning ? 100 : 0);
        final ProjectileHitEvent event = event(ProjectileHitEvent.class);
        Mockito.when(event.getEntity()).thenReturn(arrow);
        Mockito.when(event.getHitEntity()).thenReturn(cart);
        new EntityProtectionHandler().onProjectileHitEntity(event);
        return !event.isCancelled();
    }

    @Test
    void burningArrowsOnTntMinecarts() {
        for (Player player : List.of(owner, friend, op)) assertTrue(hitsCart(player, OWN, true));
        for (Player player : List.of(visitor, stranger)) {
            assertFalse(hitsCart(player, OWN, true));
            assertTrue(hitsCart(player, OWN, false), "a cold arrow");
            assertTrue(hitsCart(player, FREE, true));
        }
        flags(visitor, PlayerFlag.VEHICLES);
        assertTrue(hitsCart(visitor, OWN, true));
        allow(land, WorldFlag.PROJECTILES);
        assertTrue(hitsCart(entity(Skeleton.class, OWN), OWN, true));
    }
}
