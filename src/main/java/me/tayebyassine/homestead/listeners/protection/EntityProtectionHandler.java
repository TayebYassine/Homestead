package me.tayebyassine.homestead.listeners.protection;

import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WildernessFlags;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.listeners.util.CopperGolemTracker;
import me.tayebyassine.homestead.listeners.util.Explosives;
import me.tayebyassine.homestead.listeners.util.LandProtection;
import me.tayebyassine.homestead.managers.ChunkManager;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.database.models.Chunk;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import me.tayebyassine.homestead.resources.files.LandsFile;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Raid;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.*;
import org.bukkit.entity.minecart.ExplosiveMinecart;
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
 * Handles land protection for entity-related events: damage, interactions, griefing, spawning,
 * deaths, explosions, projectiles, and creature spawns.
 */
public final class EntityProtectionHandler extends ProtectionHandler implements Listener {

    public static final Map<UUID, Location> LAST_ENTITY_LOCATIONS = new ConcurrentHashMap<>();

    /**
     * Called from a per-tick task on non-Paper servers to detect when an entity crosses a land border
     * and apply {@link WorldFlag#ENTITY_GRIEFING} rules for Copper Golems.
     *
     * @param entity Target entity.
     */
    public static void onEntityMove(Entity entity) {
        try {
            Location from = LAST_ENTITY_LOCATIONS.get(entity.getUniqueId());
            final Location to = entity.getLocation();

            if (from == null) {
                from = entity.getLocation();
            }

            final org.bukkit.Chunk fromChunk = from.getChunk();
            final org.bukkit.Chunk toChunk = to.getChunk();

            LAST_ENTITY_LOCATIONS.put(entity.getUniqueId(), to.clone());

            if (fromChunk.equals(toChunk)) {
                return;
            }

            if (entity instanceof CopperGolem golem) {
                final Long spawnLandId = CopperGolemTracker.getSpawnLandId(golem);

                if (ChunkManager.isChunkClaimed(toChunk)) {
                    final Land toLand = ChunkManager.getLandOwnsTheChunk(toChunk);

                    if (toLand == null) {
                        return;
                    }

                    final Long toLandId = toLand.getUniqueId();

                    if (spawnLandId != null && spawnLandId.equals(toLandId)) {
                        return;
                    }

                    if (!toLand.isWorldFlagSet(WorldFlag.ENTITY_GRIEFING)) {
                        entity.remove();
                    }
                } else {
                    if (spawnLandId == null && !WildernessFlags.isWorldFlagAllowed(toChunk.getWorld(), WorldFlag.ENTITY_GRIEFING)) {
                        entity.remove();
                    }
                }
            }
        } catch (Exception ignored) {
        }
    }

    /**
     * Returns whether everything a hanging entity of a claim hangs on is the same land, and, when something
     * took its place, the place as well. Blocks of other land must not decide about it.
     *
     * @param hanging Hanging entity involved in the event.
     * @param cause Cause of the exception.
     * @return Whether everything a hanging entity of a claim hangs on is the same land, and, when something took its place, the place as well. Blocks of other land must not decide about it.
     */
    private static boolean holdsInItsLand(Hanging hanging, HangingBreakEvent.RemoveCause cause) {
        final Chunk land = land(hanging.getLocation());
        if (land == null) return true;

        final BlockFace face = hanging.getAttachedFace();
        // A little less than the box: it ends exactly where the next block begins.
        final BoundingBox box = hanging.getBoundingBox().expand(-0.01);

        for (int x = (int) Math.floor(box.getMinX()); x <= (int) Math.floor(box.getMaxX()); x++) {
            for (int z = (int) Math.floor(box.getMinZ()); z <= (int) Math.floor(box.getMaxZ()); z++) {
                final Chunk behind = land(hanging.getWorld(), x + face.getModX(), z + face.getModZ());
                final Chunk place = cause == HangingBreakEvent.RemoveCause.OBSTRUCTION
                        ? land(hanging.getWorld(), x, z) : land;

                if (behind != land && !sameLand(behind, land) || place != land && !sameLand(place, land)) {
                    return false;
                }
            }
        }

        return true;
    }

    /**
     * Returns the flag a player needs to hit a block that needs no tool, or {@code null} when nothing happens to it.
     *
     * @param projectile Projectile involved in the event.
     * @param block Target block.
     * @return Flag a player needs to hit a block that needs no tool, or {@code null} when nothing happens to it.
     */
    private static PlayerFlag flagToHit(Entity projectile, Block block) {
        final String type = block.getType().name();

        return switch (type) {
            case "TARGET" -> PlayerFlag.REDSTONE;
            case "DECORATED_POT", "CHORUS_FLOWER", "POINTED_DRIPSTONE" -> PlayerFlag.BREAK_BLOCKS;
            default -> projectile.getFireTicks() > 0 && (type.equals("TNT") || type.endsWith("CAMPFIRE")
                    || type.endsWith("CANDLE") || type.endsWith("CANDLE_CAKE")) ? PlayerFlag.IGNITE : null;
        };
    }

    /* Checks whether the potion effects are harmful. */
    private static boolean isHarmful(Collection<PotionEffect> effects) {
        return effects.stream().anyMatch(effect -> effect.getType().getCategory() == PotionEffectTypeCategory.HARMFUL);
    }

    /* Handles the entity spawn event. */
    @EventHandler
    public void onEntitySpawn(EntitySpawnEvent event) {
        if (event.getEntity() instanceof CopperGolem golem) {
            CopperGolemTracker.recordSpawnLand(golem);
        }
    }

    /* Handles the entity death event. */
    @EventHandler
    public void onEntityDeath(EntityDeathEvent event) {
        final Entity entity = event.getEntity();
        LAST_ENTITY_LOCATIONS.remove(entity.getUniqueId());

        if (entity instanceof CopperGolem golem) {
            CopperGolemTracker.forgetGolem(golem);
        }
    }

    /* Handles the entity damage by entity event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityDamageByEntity(EntityDamageByEntityEvent event) {
        final Entity entity = event.getEntity();
        final EntityType entityType = entity.getType();
        final Entity damager = event.getDamager();
        final Location location = entity.getLocation();
        final org.bukkit.Chunk chunk = location.getChunk();
        final Runnable cancel = () -> event.setCancelled(true);

        final Player effectiveDamager = (damager instanceof Player player) ? player : shooter(damager);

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
        final Entity cause = damager instanceof LightningStrike lightning
                ? lightning.getCausingPlayer() : event.getDamageSource().getCausingEntity();

        if (cause instanceof Player player && !event.isCancelled()) {
            checkClaimedDamage(player, entity, cancel);
        }
    }

    /* Handles the explosion damage without entity event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onExplosionDamageWithoutEntity(EntityDamageEvent event) {
        if (event.getCause() == EntityDamageEvent.DamageCause.BLOCK_EXPLOSION
                && !(event instanceof EntityDamageByEntityEvent)) {
            checkClaimedWorldFlag(event.getEntity().getLocation(), WorldFlag.EXPLOSION_DAMAGE,
                    () -> event.setCancelled(true));
        }
    }

    /* Handles the entity change block event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityChangeBlock(EntityChangeBlockEvent event) {
        final Entity entity = event.getEntity();
        final Block block = event.getBlock();
        final Location location = block.getLocation();
        final org.bukkit.Chunk chunk = location.getChunk();

        if (entity instanceof Sheep || entity instanceof Goat || entity instanceof Cow || entity instanceof Villager
                || entity instanceof Bee || entity instanceof FallingBlock
                || (entity instanceof Frog && event.getTo() == Material.FROGSPAWN)
                || (entity instanceof Turtle && event.getTo() == Material.TURTLE_EGG)) {
            return;
        }

        final Runnable cancel = () -> event.setCancelled(true);

        if (entity instanceof Player player) {
            checkPlayerFlag(player, chunk, location, PlayerFlag.BREAK_BLOCKS, cancel);
        } else if (shooter(entity) != null && land(block) != null) {
            final PlayerFlag flag = flagToHit(entity, block);

            checkClaimedPlayerFlag(shooter(entity), location, flag == null ? PlayerFlag.BREAK_BLOCKS : flag, cancel);
        } else if (entity instanceof Wither || entity instanceof WitherSkull) {
            checkWorldFlag(chunk, WorldFlag.WITHER_DAMAGE, cancel);
        } else if (entity instanceof Projectile projectile) {
            // Projectiles break chorus flowers, decorated pots, etc. Check the shooter,
            // the same way onProjectileHitBreakableBlock does.
            if (projectile.getShooter() instanceof Player shooter) {
                checkPlayerFlag(shooter, chunk, location, PlayerFlag.BREAK_BLOCKS, cancel);
            } else {
                checkWorldFlag(chunk, WorldFlag.PROJECTILES, cancel);
            }
        } else {
            checkWorldFlag(chunk, WorldFlag.ENTITY_GRIEFING, cancel);
        }
    }

    /* Handles the entity explode event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        final Entity entity = event.getEntity();

        final Chunk source = land(event.getLocation());

        if (entity instanceof AbstractWindCharge) {
            final Runnable deny = () -> {
                entity.remove();
                event.setCancelled(true);
            };

            checkWorldFlag(event.getLocation().getChunk(), WorldFlag.WINDCHARGE_BURST, deny);
            keepClaimedBlocks(event.blockList(), source, WorldFlag.WINDCHARGE_BURST);
        } else if (entity instanceof Wither || entity instanceof WitherSkull) {
            keepClaimedBlocks(event.blockList(), source, WorldFlag.WITHER_DAMAGE);
            event.blockList().removeIf(block -> land(block) == null
                    && !WildernessFlags.isWorldFlagAllowed(block.getWorld(), WorldFlag.WITHER_DAMAGE));
        } else if (entity instanceof Player player) {
            event.blockList().removeIf(block -> land(block) != null && !LandProtection.hasPermission(
                    player, block.getChunk(), block.getLocation(), PlayerFlag.BREAK_BLOCKS));
        } else {
            checkClaimedWorldFlag(event.getLocation(), WorldFlag.EXPLOSION_DAMAGE, () -> event.setCancelled(true));
            keepClaimedBlocks(event.blockList(), source, WorldFlag.EXPLOSION_DAMAGE);

            if (entity instanceof TNTPrimed && Resources.<LandsFile>get(ResourceType.Lands)
                    .isTntRestrictedToBelowSeaLevel()) {
                event.blockList().removeIf(block -> block.getY() > block.getWorld().getSeaLevel()
                        && land(block) == null);
            }
        }
    }

    /* Handles the hanging entity break by entity event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHangingEntityBreakByEntity(HangingBreakByEntityEvent event) {
        final Entity entity = event.getEntity();
        final Entity remover = event.getRemover();
        final Location location = entity.getLocation();
        final org.bukkit.Chunk chunk = location.getChunk();
        final Runnable cancel = () -> event.setCancelled(true);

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

    /* Handles the hanging break without entity event. */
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

    /* Handles the hanging place event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onHangingPlace(HangingPlaceEvent event) {
        if (event.getPlayer() == null) {
            return;
        }

        // Tying a lead to a fence arrives here too, and is an interaction with the animal.
        final PlayerFlag flag = event.getEntity() instanceof LeashHitch
                ? PlayerFlag.INTERACT_ENTITIES : PlayerFlag.PLACE_BLOCKS;
        final Location location = event.getBlock().getRelative(event.getBlockFace()).getLocation();

        checkClaimedPlayerFlag(event.getPlayer(), location, flag, () -> event.setCancelled(true));
    }

    /* Handles the projectile hit breakable block event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onProjectileHitBreakableBlock(ProjectileHitEvent event) {
        final Block hit = event.getHitBlock();
        if (hit == null) {
            return;
        }

        final Projectile projectile = event.getEntity();
        final ProjectileSource source = projectile.getShooter();
        final Location location = hit.getLocation();

        if (!canBeBrokenByProjectile(hit)) {
            final PlayerFlag flag = flagToHit(projectile, hit);

            if (flag != null && source instanceof Player player) {
                checkClaimedPlayerFlag(player, location, flag, () -> event.setCancelled(true));
            }
            return;
        }

        final org.bukkit.Chunk chunk = location.getChunk();

        if (source instanceof Player player) {
            final Runnable cancel = () -> event.setCancelled(true);
            checkPlayerFlag(player, chunk, location, PlayerFlag.BREAK_BLOCKS, cancel);
        } else if (projectile instanceof WitherSkull) {
            final Runnable deny = () -> {
                event.getEntity().remove();
                event.setCancelled(true);
            };

            checkWorldFlag(chunk, WorldFlag.WITHER_DAMAGE, deny);
        } else {
            final Runnable cancel = () -> event.setCancelled(true);

            checkWorldFlag(chunk, WorldFlag.PROJECTILES, cancel);
        }
    }

    /* Handles the projectile hit entity event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onProjectileHitEntity(ProjectileHitEvent event) {
        final Entity entityHit = event.getHitEntity();
        if (entityHit == null || event.getEntity() instanceof ThrownPotion) {
            return;
        }

        final Location location = entityHit.getLocation();
        final org.bukkit.Chunk chunk = location.getChunk();
        final Runnable cancel = () -> event.setCancelled(true);

        if (event.getEntity().getShooter() instanceof Player player) {
            if (isCommonVictim(entityHit)) {
                checkPlayerFlag(player, chunk, location, flagToHurt(entityHit), cancel);
            } else if (entityHit instanceof ExplosiveMinecart && event.getEntity().getFireTicks() > 0) {
                // It explodes at once, without being damaged.
                checkClaimedPlayerFlag(player, location, PlayerFlag.VEHICLES, cancel);
            } else if (entityHit instanceof ItemFrame || entityHit instanceof Painting) {
                checkPlayerFlag(player, chunk, location, PlayerFlag.BREAK_BLOCKS, cancel);
            }
        } else {
            checkWorldFlag(chunk, WorldFlag.PROJECTILES, cancel);
        }
    }

    /* Handles the egg projectile hit event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEggProjectileHit(ProjectileHitEvent event) {
        final Entity entity = event.getEntity();

        if (!(entity instanceof Egg egg)) {
            return;
        }

        final ProjectileSource source = egg.getShooter();
        if (!(source instanceof Player player)) {
            return;
        }

        final Location location;
        final Block hitBlock = event.getHitBlock();
        final Entity hitEntity = event.getHitEntity();

        if (hitBlock != null) {
            location = hitBlock.getLocation();
        } else if (hitEntity != null) {
            location = hitEntity.getLocation();
        } else {
            location = egg.getLocation();
        }

        final org.bukkit.Chunk chunk = location.getChunk();
        final Runnable cancel = () -> {
            egg.remove();
            event.setCancelled(true);
        };

        checkPlayerFlag(player, chunk, location, PlayerFlag.THROW_EGGS, cancel);
    }

    /* Handles the potion splash event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPotionSplash(PotionSplashEvent event) {
        applyProjectileWorldOrPlayerFlag(event.getEntity(), PlayerFlag.THROW_POTIONS, () -> event.setCancelled(true));

        final ThrownPotion potion = event.getPotion();

        if (isHarmful(potion.getEffects())) {
            for (LivingEntity victim : event.getAffectedEntities()) {
                if (!mayAffect(potion.getShooter(), potion.getLocation(), victim)) event.setIntensity(victim, 0);
            }
        }
    }

    /* Handles the cloud apply event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCloudApply(AreaEffectCloudApplyEvent event) {
        final AreaEffectCloud cloud = event.getEntity();
        final PotionType base = cloud.getBasePotionType();

        if (isHarmful(cloud.getCustomEffects()) || base != null && isHarmful(base.getPotionEffects())) {
            event.getAffectedEntities().removeIf(victim -> !mayAffect(cloud.getSource(), cloud.getLocation(), victim));
        }
    }

    /**
     * Returns whether a harmful potion may reach an entity: a player's as if he hit it by hand,
     * any other in its own land, or where the claim allows projectiles.
     *
     * @param source Source of the projectile.
     * @param burst Location where the effect bursts.
     * @param victim Entity that was hit.
     * @return Whether a harmful potion may reach an entity: a player's as if he hit it by hand, any other in its own land, or where the claim allows projectiles.
     */
    private boolean mayAffect(ProjectileSource source, Location burst, Entity victim) {
        return source instanceof Player player
                ? mayHurt(player, victim)
                : mayReach(land(burst), land(victim.getLocation()), WorldFlag.PROJECTILES);
    }

    /* Handles the lingering potion splash event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLingeringPotionSplash(LingeringPotionSplashEvent event) {
        applyProjectileWorldOrPlayerFlag(event.getEntity(), PlayerFlag.THROW_POTIONS, () -> event.setCancelled(true));
    }

    /* Applies the projectile world or player flag. */
    private void applyProjectileWorldOrPlayerFlag(Projectile entity, PlayerFlag flag, Runnable cancel) {
        final Location location = entity.getLocation();
        final org.bukkit.Chunk chunk = location.getChunk();

        if (entity.getShooter() instanceof Player player) {
            checkPlayerFlag(player, chunk, location, flag, cancel);
        } else {
            checkWorldFlag(chunk, WorldFlag.PROJECTILES, cancel);
        }
    }

    /* Handles the player shear entity event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerShearEntity(PlayerShearEntityEvent event) {
        final Entity entity = event.getEntity();
        final Location location = entity.getLocation();
        final Runnable cancel = () -> event.setCancelled(true);

        checkPlayerFlag(event.getPlayer(), location.getChunk(), location,
                PlayerFlag.INTERACT_ENTITIES, cancel);
    }

    /* Handles the entity break door event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityBreakDoor(EntityBreakDoorEvent event) {
        final org.bukkit.Chunk chunk = event.getEntity().getLocation().getChunk();

        if (ChunkManager.isChunkClaimed(chunk)) {
            final Land land = ChunkManager.getLandOwnsTheChunk(chunk);

            if (!(event.getEntity() instanceof Player) && (land == null || !land.isWorldFlagSet(WorldFlag.ENTITY_GRIEFING))) {
                event.setCancelled(true);
            }
        } else {
            if (!WildernessFlags.isWorldFlagAllowed(chunk.getWorld(), WorldFlag.ENTITY_GRIEFING)) {
                event.setCancelled(true);
            }
        }
    }

    /* Handles the creature spawn event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onCreatureSpawn(CreatureSpawnEvent event) {
        final Location location = event.getLocation();
        final org.bukkit.Chunk chunk = location.getChunk();
        final Entity entity = event.getEntity();
        final CreatureSpawnEvent.SpawnReason spawnReason = event.getSpawnReason();

        final boolean ignoreSpawners = Resources.<FlagsFile>get(ResourceType.Flags).doSpawnersIgnoreSpawnFlags();

        if (ignoreSpawners && spawnReason == CreatureSpawnEvent.SpawnReason.SPAWNER) {
            return;
        }

        final Runnable cancel = () -> event.setCancelled(true);

        if (entity instanceof Monster || entity instanceof IronGolem) {
            checkWorldFlag(chunk, WorldFlag.HOSTILE_ENTITY_SPAWN, cancel);
        } else if (entity instanceof Mob) {
            checkWorldFlag(chunk, WorldFlag.PASSIVE_ENTITY_SPAWN, cancel);
        }
    }

    /* Handles the raid trigger event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onRaidTrigger(RaidTriggerEvent event) {
        final Player player = event.getPlayer();
        final Raid raid = event.getRaid();
        final Location location = raid.getLocation();
        final org.bukkit.Chunk chunk = location.getChunk();
        final Runnable cancel = () -> {
            event.setCancelled(true);
            final PotionEffect effect = player.getPotionEffect(PotionEffectType.RAID_OMEN);
            if (effect != null) {
                player.removePotionEffect(PotionEffectType.RAID_OMEN);
            }
        };

        if (!ChunkManager.isChunkClaimed(chunk)) {
            if (!WildernessFlags.isPlayerFlagAllowed(chunk.getWorld(), PlayerFlag.TRIGGER_RAID)) {
                cancel.run();
                return;
            }
        }

        checkPlayerFlag(player, chunk, location, PlayerFlag.TRIGGER_RAID, cancel);
    }

    /* Handles the player interact entity event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerInteractEntity(PlayerInteractEntityEvent event) {
        applyEntityInteraction(event.getPlayer(), event.getRightClicked(), () -> event.setCancelled(true));
    }

    /* Handles the player interact at entity event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerInteractAtEntity(PlayerInteractAtEntityEvent event) {
        applyEntityInteraction(event.getPlayer(), event.getRightClicked(), () -> event.setCancelled(true));
    }

    /* Handles the entity toggle glide event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityToggleGlide(EntityToggleGlideEvent event) {
        if (event.getEntity() instanceof Player player
                && event.isGliding() && isWearingElytra(player)) {
            final Location location = player.getLocation();
            final Runnable cancel = () -> event.setCancelled(true);

            checkPlayerFlag(player, location.getChunk(), location,
                    PlayerFlag.ELYTRA, cancel);
        }
    }

    /**
     * Shared entity-interaction permission logic for villagers, armor stands, item frames, and other
     * entities.
     *
     * @param player Target player.
     * @param entity Target entity.
     * @param cancel Callback to run when the action is cancelled.
     */
    void applyEntityInteraction(Player player, Entity entity, Runnable cancel) {
        final Location location = entity.getLocation();
        final org.bukkit.Chunk chunk = location.getChunk();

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
