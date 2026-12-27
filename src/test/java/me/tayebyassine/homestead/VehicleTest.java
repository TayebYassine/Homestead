package me.tayebyassine.homestead;

import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.listeners.protection.PlayerActionHandler;
import org.bukkit.NamespacedKey;
import org.bukkit.damage.DamageSource;
import org.bukkit.damage.DamageType;
import org.bukkit.entity.*;
import org.bukkit.entity.minecart.StorageMinecart;
import org.bukkit.event.vehicle.*;
import org.junit.jupiter.api.*;
import org.mockito.Mockito;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** Boats and minecarts are judged by the land they stand in, the animals they pick up by the animal's. */
class VehicleTest extends LandFixture {

    private final PlayerActionHandler actions = new PlayerActionHandler();

    private static DamageSource source(String type) {
        final DamageSource source = Mockito.mock(DamageSource.class, Mockito.RETURNS_DEEP_STUBS);
        final DamageType damage = Mockito.mock(DamageType.class);
        Mockito.when(damage.getKey()).thenReturn(NamespacedKey.minecraft(type));
        Mockito.when(source.getDamageType()).thenReturn(damage);
        return source;
    }

    /** Whether the vehicle may be damaged; its destruction must get the same answer. */
    private boolean damage(int land, Entity attacker, String type) {
        final Vehicle vehicle = entity(StorageMinecart.class, land);
        final DamageSource source = source(type);
        final VehicleDamageEvent damage = event(VehicleDamageEvent.class);
        Mockito.when(damage.getVehicle()).thenReturn(vehicle);
        Mockito.when(damage.getAttacker()).thenReturn(attacker);
        Mockito.when(damage.getDamageSource()).thenReturn(source);
        actions.onVehicleDamage(damage);
        final VehicleDestroyEvent destroy = event(VehicleDestroyEvent.class);
        Mockito.when(destroy.getVehicle()).thenReturn(vehicle);
        Mockito.when(destroy.getAttacker()).thenReturn(attacker);
        Mockito.when(destroy.getDamageSource()).thenReturn(source);
        actions.onVehicleDestroy(destroy);
        assertEquals(damage.isCancelled(), destroy.isCancelled());
        return !damage.isCancelled();
    }

    private Arrow arrow(Entity shooter) {
        final Arrow arrow = entity(Arrow.class, FREE);
        Mockito.when(arrow.getShooter()).thenReturn((org.bukkit.projectiles.ProjectileSource) shooter);
        return arrow;
    }

    @Test
    void damageByPlayers() {
        for (Player player : List.of(owner, friend, op)) {
            assertTrue(damage(OWN, player, "player_attack"));
            assertTrue(damage(OWN, arrow(player), "arrow"));
        }
        for (Player player : List.of(visitor, stranger)) {
            assertFalse(damage(OWN, player, "player_attack"));
            assertFalse(damage(OWN, arrow(player), "arrow"));
            assertFalse(damage(LOST, arrow(player), "arrow"));
            assertTrue(damage(FREE, player, "player_attack"));
            assertTrue(damage(FREE, arrow(player), "arrow"));
        }
        assertTrue(damage(SECOND, arrow(owner), "arrow"));
        flags(visitor, PlayerFlag.VEHICLES);
        assertTrue(damage(OWN, visitor, "player_attack"));
        assertTrue(damage(OWN, arrow(visitor), "arrow"));
    }

    @Test
    void damageByExplosions() {
        final TNTPrimed tnt = entity(TNTPrimed.class, FREE);
        for (int land : new int[]{OWN, NEIGHBOUR, LOST}) {
            assertFalse(damage(land, tnt, "explosion"));
            for (String type : List.of("explosion", "player_explosion", "bad_respawn_point")) {
                assertFalse(damage(land, null, type), type);
            }
        }
        assertTrue(damage(FREE, tnt, "explosion"));
        assertTrue(damage(FREE, null, "explosion"));
        for (String type : List.of("cactus", "lava", "generic")) assertTrue(damage(OWN, null, type), type);
        allow(land, WorldFlag.EXPLOSION_DAMAGE);
        assertTrue(damage(OWN, tnt, "explosion"));
        assertTrue(damage(OWN, null, "bad_respawn_point"));
        assertFalse(damage(OWN, entity(Zombie.class, OWN), "mob_attack"));
    }

    @Test
    void serversThatDoNotNameTheSource() {
        final VehicleDestroyEvent destroy = event(VehicleDestroyEvent.class);
        final Vehicle vehicle = entity(Boat.class, OWN);
        Mockito.when(destroy.getVehicle()).thenReturn(vehicle);
        Mockito.when(destroy.getDamageSource()).thenThrow(new NoSuchMethodError());
        actions.onVehicleDestroy(destroy);
        assertTrue(destroy.isCancelled());
    }

    @Test
    void damageByOthers() {
        for (Entity attacker : List.of(entity(Zombie.class, OWN), arrow(entity(Skeleton.class, OWN)))) {
            allow(land);
            assertFalse(damage(OWN, attacker, "mob_attack"));
            assertFalse(damage(LOST, attacker, "mob_attack"));
            assertTrue(damage(FREE, attacker, "mob_attack"));
            allow(land, WorldFlag.ENTITY_DAMAGE);
            assertTrue(damage(OWN, attacker, "mob_attack"));
        }
    }

    private boolean enter(Entity entered, int vehicleLand, Player rider) {
        final Boat boat = entity(Boat.class, vehicleLand);
        Mockito.when(boat.getPassengers()).thenReturn(rider == null ? List.of() : List.of(cat, rider));
        final VehicleEnterEvent event = event(VehicleEnterEvent.class);
        Mockito.when(event.getVehicle()).thenReturn(boat);
        Mockito.when(event.getEntered()).thenReturn(entered);
        actions.onVehicleEnter(event);
        return !event.isCancelled();
    }

    private final Entity cat = Mockito.mock(Cat.class);


    @Test
    void animalsThatGetIn() {
        for (Player player : List.of(owner, friend, op)) assertTrue(enter(entity(Cow.class, OWN), OWN, player));
        for (int boat : new int[]{OWN, FREE, NEIGHBOUR}) {
            for (Player player : List.of(visitor, stranger)) assertFalse(enter(entity(Cow.class, OWN), boat, player));
        }
        flags(visitor, PlayerFlag.INTERACT_ENTITIES);
        assertTrue(enter(entity(Cow.class, OWN), OWN, visitor));
        assertTrue(enter(entity(Cow.class, SECOND), OWN, owner));
        assertTrue(enter(entity(Cow.class, FREE), OWN, stranger));
        assertTrue(enter(entity(Cow.class, FREE), FREE, stranger));
        assertFalse(enter(entity(Cow.class, LOST), FREE, stranger));
        // nobody rides
        assertTrue(enter(entity(Cow.class, OWN), OWN, null));
        assertTrue(enter(entity(Cow.class, OWN), SECOND, null));
        assertFalse(enter(entity(Cow.class, OWN), FREE, null));
        assertFalse(enter(entity(Cow.class, OWN), NEIGHBOUR, null));
        assertFalse(enter(entity(Cow.class, LOST), LOST, null));
        assertTrue(enter(entity(Cow.class, FREE), FREE2, null));
        assertTrue(enter(entity(Cow.class, FREE), OWN, null));
    }

    private boolean led(Player holder, int animal, int boat, boolean leashed) {
        final Boat led = entity(Boat.class, boat);
        Mockito.when(led.isLeashed()).thenReturn(leashed);
        Mockito.when(led.getLeashHolder()).thenReturn(holder);
        final VehicleEnterEvent event = event(VehicleEnterEvent.class);
        final Entity cow = entity(Cow.class, animal);
        Mockito.when(event.getVehicle()).thenReturn(led);
        Mockito.when(event.getEntered()).thenReturn(cow);
        actions.onVehicleEnter(event);
        return !event.isCancelled();
    }

    @Test
    void animalsThatGetIntoALedBoat() {
        for (Player player : List.of(owner, friend, op)) {
            assertTrue(led(player, OWN, OWN, true));
            assertTrue(led(player, OWN, FREE, true));
        }
        for (Player player : List.of(visitor, stranger)) {
            assertFalse(led(player, OWN, OWN, true), "his boat in this land");
            assertFalse(led(player, OWN, NEIGHBOUR, true));
            assertTrue(led(player, OWN, OWN, false), "let go of it");
            assertTrue(led(player, FREE, OWN, true));
            assertFalse(led(player, LOST, LOST, true));
        }
        assertFalse(led(stranger, OWN, FREE, false));
        flags(visitor, PlayerFlag.INTERACT_ENTITIES);
        assertTrue(led(visitor, OWN, OWN, true));
    }

    @Test
    void playersThatGetIn() {
        for (Player player : List.of(owner, friend, op)) assertTrue(enter(player, OWN, null));
        for (Player player : List.of(visitor, stranger)) assertFalse(enter(player, OWN, null));
        assertTrue(enter(stranger, FREE, null));
    }

    private boolean push(Class<? extends Vehicle> type, int land, Entity pusher) {
        final Vehicle vehicle = entity(type, land);
        final VehicleEntityCollisionEvent event = event(VehicleEntityCollisionEvent.class);
        Mockito.when(event.getVehicle()).thenReturn(vehicle);
        Mockito.when(event.getEntity()).thenReturn(pusher);
        actions.onVehicleCollision(event);
        return !event.isCancelled();
    }

    @Test
    void pushing() {
        for (Class<? extends Vehicle> type : List.of(Boat.class, ChestBoat.class, Minecart.class, StorageMinecart.class)) {
            for (Player player : List.of(owner, friend, op)) assertTrue(push(type, OWN, player));
            for (Player player : List.of(visitor, stranger)) assertFalse(push(type, OWN, player));
            assertTrue(push(type, SECOND, owner));
            assertTrue(push(type, FREE, stranger));
            assertFalse(push(type, LOST, stranger));
            assertTrue(push(type, OWN, entity(Cow.class, OWN)), "animals");
        }
        assertTrue(push(Horse.class, OWN, stranger), "animals are no boats");
        final Boat boat = entity(Boat.class, FREE);
        Mockito.when(boat.getPassengers()).thenReturn(List.of(stranger));
        assertFalse(push(Boat.class, OWN, boat), "with his own boat");
        flags(visitor, PlayerFlag.VEHICLES);
        assertTrue(push(Boat.class, OWN, visitor));
    }
}
