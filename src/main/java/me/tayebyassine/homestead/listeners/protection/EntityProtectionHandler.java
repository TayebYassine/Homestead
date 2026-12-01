package me.tayebyassine.homestead.listeners.protection;

import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.flags.WorldRules;
import me.tayebyassine.homestead.listeners.util.CopperGolemTracker;
import me.tayebyassine.homestead.listeners.util.Explosives;
import me.tayebyassine.homestead.listeners.util.RegionProtection;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.models.Region;
import me.tayebyassine.homestead.models.RegionChunk;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import me.tayebyassine.homestead.resources.files.RegionsFile;
import org.bukkit.Chunk;
import org.bukkit.Location;
import org.bukkit.Raid;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.*;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.*;
import org.bukkit.event.hanging.HangingBreakByEntityEvent;
import org.bukkit.event.hanging.HangingBreakEvent;
import org.bukkit.event.hanging.HangingPlaceEvent;
import org.bukkit.event.player.PlayerInteractAtEntityEvent;
import org.bukkit.event.player.PlayerInteractEntityEvent;
import org.bukkit.event.player.PlayerShearEntityEvent;
import org.bukkit.event.raid.RaidTriggerEvent;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.potion.PotionEffectTypeCategory;
import org.bukkit.potion.PotionType;
import org.bukkit.projectiles.ProjectileSource;
import org.bukkit.util.BoundingBox;

import java.util.Collection;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Handles region protection for entity-related events: damage, interactions,
 * griefing, spawning, deaths, explosions, projectiles, and creature spawns.
 */
public final class EntityProtectionHandler extends ProtectionHandler implements Listener {

    public static final Map<UUID, Location> LAST_ENTITY_LOCATIONS = new ConcurrentHashMap<>();

    /**
     * Called from a per-tick task on non-Paper servers to detect when an entity
     * crosses a region border and apply {@link WorldFlag#ENTITY_GRIEFING} rules
     * for Copper Golems.
     *
     * @param entity the entity whose movement is being evaluated
     */
    public static void onEntityMove(Entity entity) {
        try {
            Location from = LAST_ENTITY_LOCATIONS.get(entity.getUniqueId());
            Location to = entity.getLocation();

            if (from == null) {
                from = entity.getLocation();
            }

            Chunk fromChunk = from.getChunk();
            Chunk toChunk = to.getChunk();

            LAST_ENTITY_LOCATIONS.put(entity.getUniqueId(), to.clone());

            if (fromChunk.equals(toChunk)) {
                return;
            }

            if (entity instanceof CopperGolem golem) {
                Long spawnRegionId = CopperGolemTracker.getSpawnRegionId(golem);

                if (ChunkManager.isChunkClaimed(toChunk)) {
                    Region toRegion = ChunkManager.getRegionOwnsTheChunk(toChunk);

                    if (toRegion == null) {
                        return;
                    }

                    Long toRegionId = toRegion.getUniqueId();

                    if (spawnRegionId != null && spawnRegionId.equals(toRegionId)) {
                        return;
                    }

                    if (!toRegion.isWorldFlagSet(WorldFlag.ENTITY_GRIEFING)) {
                        entity.remove();
                    }
                } else {
                    if (spawnRegionId == null && !WorldRules.isWorldFlagAllowed(toChunk.getWorld(), WorldFlag.ENTITY_GRIEFING)) {
                        entity.remove();
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    @EventHandler
    public void onEntitySpawn(EntitySpawnEvent event) {
        if (event.getEntity() instanceof CopperGolem golem) {
            CopperGolemTracker.recordSpawnRegion(golem);
        }
    }

    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        Entity entity = event.getEntity();
        LAST_ENTITY_LOCATIONS.remove(entity.getUniqueId());

        if (entity instanceof CopperGolem golem) {
            CopperGolemTracker.forgetGolem(golem);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        Entity entity = event.getEntity();
        EntityType entityType = entity.getType();
        Entity damager = event.getDamager();
        Location location = entity.getLocation();
        Chunk chunk = location.getChunk();
        Runnable cancel = () -> event.setCancelled(true);

        Player effectiveDamager = (damager instanceof Player player) ? player : shooter(damager);

        if (effectiveDamager != null) {
            if (isCommonVictim(entity)) {
                checkPlayerFlag(effectiveDamager, chunk, location, flagToHurt(entity), cancel);
            } else {
                checkClaimedDamage(effectiveDamager, entity, cancel);
            }
            return;
        }

        if (damager instanceof Projectile) {
            checkWorldFlag(chunk, WorldFlag.PROJECTILES, cancel);
        } else if (Explosives.isExplosive(damager)) {
            checkWorldFlag(chunk, WorldFlag.EXPLOSION_DAMAGE, cancel);
        } else {
            checkWorldFlag(chunk, WorldFlag.ENTITY_DAMAGE, cancel);
        }

        // TNT, crystals, clouds and lightning name the player who caused them.
        Entity cause = damager instanceof LightningStrike lightning
                ? lightning.getCausingPlayer() : event.getDamageSource().getCausingEntity();

        if (cause instanceof Player player && !event.isCancelled()) {
            checkClaimedDamage(player, entity, cancel);
        }
    }

    /**
     * Checks in claims whether a player may damage an entity of any kind. Hanging entities and vehicles have
     * their own events; projectiles and interaction entities have nothing to lose.
     */
    private void checkClaimedDamage(Player player, Entity entity, Runnable cancel) {
        PlayerFlag flag = flagToHurt(entity);

        if (flag != null) checkClaimedPlayerFlag(player, entity.getLocation(), flag, cancel);
    }

    /** Entities that are also judged in unclaimed land. */
    private boolean isCommonVictim(Entity entity) {
        return entity instanceof Player || entity instanceof Mob || entity instanceof ArmorStand || isCushion(entity);
    }

    private PlayerFlag flagToHurt(Entity entity) {
        if (isCushion(entity)) return PlayerFlag.BREAK_BLOCKS;
        if (entity instanceof Player) return PlayerFlag.PVP;
        if (entity instanceof Monster || entity instanceof IronGolem) return PlayerFlag.DAMAGE_HOSTILE_ENTITIES;
        if (entity instanceof LivingEntity && !(entity instanceof ArmorStand)) return PlayerFlag.DAMAGE_PASSIVE_ENTITIES;

        return entity instanceof Hanging || entity instanceof Vehicle
                || entity instanceof Projectile || entity instanceof Interaction ? null : PlayerFlag.BREAK_BLOCKS;
    }

    /**
     * Returns whether a player may hurt an entity where it stands. In claims only.
     */
    private boolean mayHurt(Player player, Entity entity) {
        boolean[] may = {true};
        checkClaimedDamage(player, entity, () -> may[0] = false);
        return may[0];
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onExplosionDamageWithoutEntity(EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION
                && !(event instanceof EntityDamageByEntityEvent)) {
            checkClaimedWorldFlag(event.getEntity().getLocation(), WorldFlag.EXPLOSION_DAMAGE,
                    () -> event.setCancelled(true));
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        Entity entity = event.getEntity();
        Block block = event.getBlock();
        Location location = block.getLocation();
        Chunk chunk = location.getChunk();

        if (entity instanceof Sheep || entity instanceof Goat || entity instanceof Cow || entity instanceof Villager
                || entity instanceof Bee || entity instanceof FallingBlock) {
            return;
        }

        Runnable cancel = () -> event.setCancelled(true);

        if (entity instanceof Player player) {
            checkPlayerFlag(player, chunk, location, PlayerFlag.BREAK_BLOCKS, cancel);
        } else if (shooter(entity) != null && land(block) != null) {
            PlayerFlag flag = flagToHit(entity, block);

            checkClaimedPlayerFlag(shooter(entity), location, flag == null ? PlayerFlag.BREAK_BLOCKS : flag, cancel);
        } else if (entity instanceof Wither || entity instanceof WitherSkull) {
            checkWorldFlag(chunk, WorldFlag.WITHER_DAMAGE, cancel);
        } else {
            checkWorldFlag(chunk, WorldFlag.ENTITY_GRIEFING, cancel);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        Entity entity = event.getEntity();

        RegionChunk source = land(event.getLocation());

        if (entity instanceof AbstractWindCharge) {
            Runnable deny = () -> {
                entity.remove();
                event.setCancelled(true);
            };

            checkWorldFlag(event.getLocation().getChunk(), WorldFlag.WINDCHARGE_BURST, deny);
            keepClaimedBlocks(event.blockList(), source, WorldFlag.WINDCHARGE_BURST);
        } else if (entity instanceof Wither || entity instanceof WitherSkull) {
            keepClaimedBlocks(event.blockList(), source, WorldFlag.WITHER_DAMAGE);
            event.blockList().removeIf(block -> land(block) == null
                    && !WorldRules.isWorldFlagAllowed(block.getWorld(), WorldFlag.WITHER_DAMAGE));
        } else if (entity instanceof Player player) {
            event.blockList().removeIf(block -> land(block) != null && !RegionProtection.hasPermission(
                    player, block.getChunk(), block.getLocation(), PlayerFlag.BREAK_BLOCKS));
        } else {
            checkClaimedWorldFlag(event.getLocation(), WorldFlag.EXPLOSION_DAMAGE, () -> event.setCancelled(true));
            keepClaimedBlocks(event.blockList(), source, WorldFlag.EXPLOSION_DAMAGE);

            if (entity instanceof TNTPrimed && Resources.<RegionsFile>get(ResourceType.Regions)
                    .isTntRestrictedToBelowSeaLevel()) {
                event.blockList().removeIf(block -> block.getY() > block.getWorld().getSeaLevel()
                        && land(block) == null);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHangingEntityBreakByEntity(HangingBreakByEntityEvent event) {
        Entity entity = event.getEntity();
        Entity remover = event.getRemover();
        Location location = entity.getLocation();
        Chunk chunk = location.getChunk();
        Runnable cancel = () -> event.setCancelled(true);

        if (isHangingDecor(entity)) {
            if (remover instanceof Player player) {
                checkPlayerFlag(player, chunk, location, PlayerFlag.BREAK_BLOCKS, cancel);
            } else if (shooter(remover) != null) {
                checkClaimedPlayerFlag(shooter(remover), location, PlayerFlag.BREAK_BLOCKS, cancel);
            } else if (Explosives.isExplosive(remover)) {
                checkWorldFlag(chunk, WorldFlag.EXPLOSION_DAMAGE, cancel);
            } else {
                checkClaimedWorldFlag(location, WorldFlag.ENTITY_GRIEFING, cancel);
            }
        } else if (remover instanceof Player player && land(location) != null) {
            checkPlayerFlag(player, chunk, location, PlayerFlag.INTERACT_ENTITIES, cancel);
        } else {
            checkWorldFlag(chunk, WorldFlag.ENTITY_GRIEFING, cancel);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHangingBreakWithoutEntity(HangingBreakEvent event) {
        if (event.getCause() == HangingBreakEvent.RemoveCause.EXPLOSION
                && !(event instanceof HangingBreakByEntityEvent)) {
            checkClaimedWorldFlag(event.getEntity().getLocation(), WorldFlag.EXPLOSION_DAMAGE,
                    () -> event.setCancelled(true));
        }

        if (event.getCause() == HangingBreakEvent.RemoveCause.PHYSICS
                || event.getCause() == HangingBreakEvent.RemoveCause.OBSTRUCTION) {
            if (!holdsInItsLand(event.getEntity(), event.getCause())) event.setCancelled(true);
        }
    }

    /**
     * Returns whether everything a hanging entity of a claim hangs on is the same land, and, when something
     * took its place, the place as well. Blocks of other land must not decide about it.
     */
    private static boolean holdsInItsLand(Hanging hanging, HangingBreakEvent.RemoveCause cause) {
        RegionChunk land = land(hanging.getLocation());
        if (land == null) return true;

        BlockFace face = hanging.getAttachedFace();
        // A little less than the box: it ends exactly where the next block begins.
        BoundingBox box = hanging.getBoundingBox().expand(-0.01);

        for (int x = (int) Math.floor(box.getMinX()); x <= (int) Math.floor(box.getMaxX()); x++) {
            for (int z = (int) Math.floor(box.getMinZ()); z <= (int) Math.floor(box.getMaxZ()); z++) {
                RegionChunk behind = land(hanging.getWorld(), x + face.getModX(), z + face.getModZ());
                RegionChunk place = cause == HangingBreakEvent.RemoveCause.OBSTRUCTION
                        ? land(hanging.getWorld(), x, z) : land;

                if (behind != land && !sameLand(behind, land) || place != land && !sameLand(place, land)) {
                    return false;
                }
            }
        }

        return true;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHangingPlace(HangingPlaceEvent event) {
        if (event.getPlayer() == null) {
            return;
        }

        // Tying a lead to a fence arrives here too, and is an interaction with the animal.
        PlayerFlag flag = event.getEntity() instanceof LeashHitch
                ? PlayerFlag.INTERACT_ENTITIES : PlayerFlag.PLACE_BLOCKS;
        Location location = event.getBlock().getRelative(event.getBlockFace()).getLocation();

        checkClaimedPlayerFlag(event.getPlayer(), location, flag, () -> event.setCancelled(true));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onProjectileHitBreakableBlock(ProjectileHitEvent event) {
        Block hit = event.getHitBlock();
        if (hit == null) {
            return;
        }

        Projectile projectile = event.getEntity();
        ProjectileSource source = projectile.getShooter();
        Location location = hit.getLocation();

        if (!canBeBrokenByProjectile(hit)) {
            PlayerFlag flag = flagToHit(projectile, hit);

            if (flag != null && source instanceof Player player) {
                checkClaimedPlayerFlag(player, location, flag, () -> event.setCancelled(true));
            }
            return;
        }

        Chunk chunk = location.getChunk();

        if (source instanceof Player player) {
            Runnable cancel = () -> event.setCancelled(true);
            checkPlayerFlag(player, chunk, location, PlayerFlag.BREAK_BLOCKS, cancel);
        } else if (projectile instanceof WitherSkull) {
            Runnable deny = () -> {
                event.getEntity().remove();
                event.setCancelled(true);
            };

            checkWorldFlag(chunk, WorldFlag.WITHER_DAMAGE, deny);
        } else {
            Runnable cancel = () -> event.setCancelled(true);

            checkWorldFlag(chunk, WorldFlag.PROJECTILES, cancel);
        }
    }

    /**
     * Returns the flag a player needs to hit a block that needs no tool, or {@code null} when nothing happens to it.
     */
    private static PlayerFlag flagToHit(Entity projectile, Block block) {
        String type = block.getType().name();

        return switch (type) {
            case "TARGET" -> PlayerFlag.REDSTONE;
            case "DECORATED_POT", "CHORUS_FLOWER", "POINTED_DRIPSTONE" -> PlayerFlag.BREAK_BLOCKS;
            default -> projectile.getFireTicks() > 0 && (type.equals("TNT") || type.endsWith("CAMPFIRE")
                    || type.endsWith("CANDLE") || type.endsWith("CANDLE_CAKE")) ? PlayerFlag.IGNITE : null;
        };
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onProjectileHitEntity(ProjectileHitEvent event) {
        Entity entityHit = event.getHitEntity();
        if (entityHit == null || event.getEntity() instanceof ThrownPotion) {
            return;
        }

        Location location = entityHit.getLocation();
        Chunk chunk = location.getChunk();
        Runnable cancel = () -> event.setCancelled(true);

        if (event.getEntity().getShooter() instanceof Player player) {
            if (isCommonVictim(entityHit)) {
                checkPlayerFlag(player, chunk, location, flagToHurt(entityHit), cancel);
            } else if (entityHit instanceof ItemFrame || entityHit instanceof Painting) {
                checkPlayerFlag(player, chunk, location, PlayerFlag.BREAK_BLOCKS, cancel);
            }
        } else {
            checkWorldFlag(chunk, WorldFlag.PROJECTILES, cancel);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEggProjectileHit(ProjectileHitEvent event) {
        Entity entity = event.getEntity();

        if (!(entity instanceof Egg egg)) {
            return;
        }

        ProjectileSource source = egg.getShooter();
        if (!(source instanceof Player player)) {
            return;
        }

        Location location;
        Block hitBlock = event.getHitBlock();
        Entity hitEntity = event.getHitEntity();

        if (hitBlock != null) {
            location = hitBlock.getLocation();
        } else if (hitEntity != null) {
            location = hitEntity.getLocation();
        } else {
            location = egg.getLocation();
        }

        Chunk chunk = location.getChunk();
        Runnable cancel = () -> {
            egg.remove();
            event.setCancelled(true);
        };

        checkPlayerFlag(player, chunk, location, PlayerFlag.THROW_EGGS, cancel);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPotionSplash(PotionSplashEvent event) {
        applyProjectileWorldOrPlayerFlag(event.getEntity(), PlayerFlag.THROW_POTIONS, () -> event.setCancelled(true));

        ThrownPotion potion = event.getPotion();

        if (isHarmful(potion.getEffects())) {
            for (LivingEntity victim : event.getAffectedEntities()) {
                if (!mayAffect(potion.getShooter(), potion.getLocation(), victim)) event.setIntensity(victim, 0);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCloudApply(AreaEffectCloudApplyEvent event) {
        AreaEffectCloud cloud = event.getEntity();
        PotionType base = cloud.getBasePotionType();

        if (isHarmful(cloud.getCustomEffects()) || base != null && isHarmful(base.getPotionEffects())) {
            event.getAffectedEntities().removeIf(victim -> !mayAffect(cloud.getSource(), cloud.getLocation(), victim));
        }
    }

    private static boolean isHarmful(Collection<PotionEffect> effects) {
        return effects.stream().anyMatch(effect -> effect.getType().getCategory() == PotionEffectTypeCategory.HARMFUL);
    }

    /**
     * Returns whether a harmful potion may reach an entity: a player's as if he hit it by hand,
     * any other in its own land, or where the claim allows projectiles.
     */
    private boolean mayAffect(ProjectileSource source, Location burst, Entity victim) {
        return source instanceof Player player
                ? mayHurt(player, victim)
                : mayReach(land(burst), land(victim.getLocation()), WorldFlag.PROJECTILES);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLingeringPotionSplash(LingeringPotionSplashEvent event) {
        applyProjectileWorldOrPlayerFlag(event.getEntity(), PlayerFlag.THROW_POTIONS, () -> event.setCancelled(true));
    }

    private void applyProjectileWorldOrPlayerFlag(Projectile entity, PlayerFlag flag, Runnable cancel) {
        Location location = entity.getLocation();
        Chunk chunk = location.getChunk();

        if (entity.getShooter() instanceof Player player) {
            checkPlayerFlag(player, chunk, location, flag, cancel);
        } else {
            checkWorldFlag(chunk, WorldFlag.PROJECTILES, cancel);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerShearEntity(PlayerShearEntityEvent event) {
        Entity entity = event.getEntity();
        Location location = entity.getLocation();
        Runnable cancel = () -> event.setCancelled(true);

        checkPlayerFlag(event.getPlayer(), location.getChunk(), location,
                PlayerFlag.INTERACT_ENTITIES, cancel);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityBreakDoor(EntityBreakDoorEvent event) {
        Chunk chunk = event.getEntity().getLocation().getChunk();

        if (ChunkManager.isChunkClaimed(chunk)) {
            Region region = ChunkManager.getRegionOwnsTheChunk(chunk);

            if (!(event.getEntity() instanceof Player) && (region == null || !region.isWorldFlagSet(WorldFlag.ENTITY_GRIEFING))) {
                event.setCancelled(true);
            }
        } else {
            if (!WorldRules.isWorldFlagAllowed(chunk.getWorld(), WorldFlag.ENTITY_GRIEFING)) {
                event.setCancelled(true);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        Location location = event.getLocation();
        Chunk chunk = location.getChunk();
        Entity entity = event.getEntity();
        CreatureSpawnEvent.SpawnReason spawnReason = event.getSpawnReason();

        boolean ignoreSpawners = Resources.<FlagsFile>get(ResourceType.Flags).doSpawnersIgnoreSpawnFlags();

        if (ignoreSpawners && spawnReason == CreatureSpawnEvent.SpawnReason.SPAWNER) {
            return;
        }

        Runnable cancel = () -> event.setCancelled(true);

        if (entity instanceof Monster || entity instanceof IronGolem) {
            checkWorldFlag(chunk, WorldFlag.HOSTILE_ENTITY_SPAWN, cancel);
        } else if (entity instanceof Mob) {
            checkWorldFlag(chunk, WorldFlag.PASSIVE_ENTITY_SPAWN, cancel);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onRaidTrigger(RaidTriggerEvent event) {
        Player player = event.getPlayer();
        Raid raid = event.getRaid();
        Location location = raid.getLocation();
        Chunk chunk = location.getChunk();
        Runnable cancel = () -> {
            event.setCancelled(true);
            PotionEffect effect = player.getPotionEffect(PotionEffectType.RAID_OMEN);
            if (effect != null) {
                player.removePotionEffect(PotionEffectType.RAID_OMEN);
            }
        };

        if (!ChunkManager.isChunkClaimed(chunk)) {
            if (!WorldRules.isPlayerFlagAllowed(chunk.getWorld(), PlayerFlag.TRIGGER_RAID)) {
                cancel.run();
                return;
            }
        }

        checkPlayerFlag(player, chunk, location, PlayerFlag.TRIGGER_RAID, cancel);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
        applyEntityInteraction(event.getPlayer(), event.getRightClicked(), () -> event.setCancelled(true));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerInteractAtEntity(PlayerInteractAtEntityEvent event) {
        applyEntityInteraction(event.getPlayer(), event.getRightClicked(), () -> event.setCancelled(true));
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityToggleGlide(EntityToggleGlideEvent event) {
        if (event.getEntity() instanceof Player player
                && event.isGliding() && isWearingElytra(player)) {
            Location location = player.getLocation();
            Runnable cancel = () -> event.setCancelled(true);

            checkPlayerFlag(player, location.getChunk(), location,
                    PlayerFlag.ELYTRA, cancel);
        }
    }

    /**
     * Shared entity-interaction permission logic for villagers, armor stands,
     * item frames, and other entities.
     */
    void applyEntityInteraction(Player player, Entity entity, Runnable cancel) {
        Location location = entity.getLocation();
        Chunk chunk = location.getChunk();

        if (entity instanceof Villager) {
            checkPlayerFlag(player, chunk, location, PlayerFlag.TRADE_VILLAGERS, cancel);
        } else if (entity instanceof ArmorStand) {
            checkPlayerFlag(player, chunk, location, PlayerFlag.ARMOR_STANDS, cancel);
        } else if (entity instanceof ItemFrame) {
            checkPlayerFlag(player, chunk, location, PlayerFlag.ITEM_FRAME_INTERACTION, cancel);
        } else if (entity instanceof Vehicle || isCushion(entity)) {
            checkPlayerFlag(player, chunk, location, PlayerFlag.VEHICLES, cancel);
        } else if (!(entity instanceof Player)) {
            checkPlayerFlag(player, chunk, location, PlayerFlag.INTERACT_ENTITIES, cancel);
        }
    }
}
