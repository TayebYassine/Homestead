package me.tayebyassine.homestead;

import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.listeners.protection.EntityProtectionHandler;
import org.bukkit.entity.*;
import org.bukkit.event.entity.AreaEffectCloudApplyEvent;
import org.bukkit.event.entity.PotionSplashEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionEffectTypeCategory;
import org.bukkit.potion.PotionType;
import org.bukkit.projectiles.ProjectileSource;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

/** A harmful potion reaches only what its thrower may hurt by hand where it stands. */
class PotionTest extends LandFixture {

    private final EntityProtectionHandler entities = new EntityProtectionHandler();

    private static List<PotionEffect> effects(PotionEffectTypeCategory... categories) {
        final List<PotionEffect> effects = new ArrayList<>();
        for (PotionEffectTypeCategory category : categories) {
            final PotionEffectType type = Mockito.mock(PotionEffectType.class);
            Mockito.when(type.getCategory()).thenReturn(category);
            final PotionEffect effect = Mockito.mock(PotionEffect.class);
            Mockito.when(effect.getType()).thenReturn(type);
            effects.add(effect);
        }
        return effects;
    }

    private static final PotionEffectTypeCategory HARM = PotionEffectTypeCategory.HARMFUL;
    private static final PotionEffectTypeCategory GOOD = PotionEffectTypeCategory.BENEFICIAL;

    /** Whether the potion reaches the victim; splashes and clouds must give the same answer. */
    private boolean reaches(Object source, int burst, LivingEntity victim, PotionEffectTypeCategory... categories) {
        final List<PotionEffect> effects = effects(categories);
        final ThrownPotion potion = entity(ThrownPotion.class, burst);
        Mockito.when(potion.getShooter()).thenReturn((ProjectileSource) source);
        Mockito.when(potion.getEffects()).thenReturn(effects);
        final LivingEntity bystander = entity(Cow.class, FREE);
        final Map<LivingEntity, Double> hit = new HashMap<>(Map.of(victim, 1.0, bystander, 0.5));
        final PotionSplashEvent splash = new PotionSplashEvent(potion, null, null, null, hit);
        entities.onPotionSplash(splash);
        assertFalse(splash.isCancelled());
        assertEquals(0.5, splash.getIntensity(bystander));

        final PotionType base = Mockito.mock(PotionType.class);
        Mockito.when(base.getPotionEffects()).thenReturn(effects);
        final boolean first = cloud(source, burst, victim, base, List.of());
        assertEquals(first, cloud(source, burst, victim, null, effects), "its own effects");
        assertEquals(first, splash.getIntensity(victim) > 0, "splash and cloud");
        return first;
    }

    private boolean cloud(Object source, int burst, LivingEntity victim, PotionType base, List<PotionEffect> own) {
        final AreaEffectCloud cloud = entity(AreaEffectCloud.class, burst);
        Mockito.when(cloud.getSource()).thenReturn((ProjectileSource) source);
        Mockito.when(cloud.getBasePotionType()).thenReturn(base);
        Mockito.when(cloud.getCustomEffects()).thenReturn(own);
        final LivingEntity bystander = entity(Cow.class, FREE);
        final List<LivingEntity> hit = new ArrayList<>(List.of(victim, bystander));
        entities.onCloudApply(new AreaEffectCloudApplyEvent(cloud, hit));
        assertTrue(hit.contains(bystander));
        return hit.contains(victim);
    }

    @Test
    void playersHurtOnlyWhatTheyMayHitByHand() {
        final Map<LivingEntity, PlayerFlag> victims = Map.of(
                entity(Cow.class, OWN), PlayerFlag.DAMAGE_PASSIVE_ENTITIES,
                entity(Villager.class, OWN), PlayerFlag.DAMAGE_PASSIVE_ENTITIES,
                entity(Zombie.class, OWN), PlayerFlag.DAMAGE_HOSTILE_ENTITIES,
                entity(IronGolem.class, OWN), PlayerFlag.DAMAGE_HOSTILE_ENTITIES,
                entity(Player.class, OWN), PlayerFlag.PVP,
                entity(ArmorStand.class, OWN), PlayerFlag.BREAK_BLOCKS);
        victims.forEach((victim, flag) -> {
            for (Player player : List.of(owner, friend, op)) assertTrue(reaches(player, FREE, victim, HARM), "" + flag);
            for (Player player : List.of(visitor, stranger)) {
                assertFalse(reaches(player, FREE, victim, HARM), "" + flag);
                assertFalse(reaches(player, FREE, victim, GOOD, HARM), "one harmful effect is enough");
                assertTrue(reaches(player, FREE, victim, GOOD), "beneficial");
                assertTrue(reaches(player, FREE, victim));
            }
            flags(visitor, flag);
            assertTrue(reaches(visitor, FREE, victim, HARM));
            flags(visitor);
        });
        assertTrue(reaches(stranger, FREE, entity(Cow.class, NEIGHBOUR), HARM), "his own land");
        assertFalse(reaches(stranger, FREE, entity(Cow.class, LOST), HARM));
        assertTrue(reaches(stranger, FREE, entity(Cow.class, FREE2), HARM));
    }

    @Test
    void othersReachOnlyTheirOwnLand() {
        final Witch witch = entity(Witch.class, FREE);
        for (ProjectileSource source : new ProjectileSource[]{witch, null}) {
            assertFalse(reaches(source, FREE, entity(Cow.class, OWN), HARM));
            assertFalse(reaches(source, FREE, entity(Cow.class, LOST), HARM));
            assertTrue(reaches(source, FREE, entity(Cow.class, OWN), GOOD));
            assertTrue(reaches(source, FREE, entity(Cow.class, FREE2), HARM));
            allow(land, WorldFlag.PROJECTILES);
            assertTrue(reaches(source, FREE, entity(Cow.class, OWN), HARM));
            assertTrue(reaches(source, OWN, entity(Cow.class, SECOND), HARM), "the same owner");
            allow(land);
        }
    }
}
