package me.tayebyassine.homestead;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.*;

/** Every listener method of the plugin, with its event, its priority and whether it ignores cancelled events. */
class ListenerTest {

    private static final String PACKAGE = "me.tayebyassine.homestead.listeners";

    private static List<Class<?>> listeners() throws Exception {
        final Path root = Path.of(Homestead.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        try (Stream<Path> files = Files.walk(root.resolve(PACKAGE.replace('.', '/')))) {
            final List<Class<?>> classes = new java.util.ArrayList<>();
            for (Path file : files.filter(file -> file.toString().endsWith(".class")).toList()) {
                final String name = root.relativize(file).toString().replace('/', '.').replace('\\', '.');
                classes.add(Class.forName(name.substring(0, name.length() - 6), false, ListenerTest.class.getClassLoader()));
            }
            return classes;
        }
    }

    private static String line(Method method) {
        final EventHandler handler = method.getAnnotation(EventHandler.class);
        return method.getDeclaringClass().getName().substring(PACKAGE.length() + 1) + "." + method.getName()
                + " " + method.getParameterTypes()[0].getSimpleName() + " " + handler.priority()
                + (handler.ignoreCancelled() ? " ignoreCancelled" : "");
    }

    @Test
    void everyListenerMethodIsKnown() throws Exception {
        final TreeSet<String> found = new TreeSet<>();
        for (Class<?> type : listeners()) {
            for (Method method : type.getDeclaredMethods()) {
                if (!method.isAnnotationPresent(EventHandler.class)) continue;
                assertTrue(Listener.class.isAssignableFrom(type), type + " is no listener");
                assertTrue(found.add(line(method)), "twice: " + line(method));
            }
        }
        assertEquals(String.join("\n", new TreeSet<>(TABLE.lines().toList())), String.join("\n", found));
    }

    private static final String TABLE = """
            borders.BorderBreakListener.onBreak BlockBreakEvent LOWEST ignoreCancelled
            borders.BorderBreakListener.onBreakMonitor BlockBreakEvent MONITOR
            borders.BorderBreakListener.onChunkLoad ChunkLoadEvent MONITOR
            borders.BorderBreakListener.onDrop BlockDropItemEvent HIGHEST ignoreCancelled
            borders.BorderBreakListener.onPlayerJoin PlayerJoinEvent MONITOR
            borders.BorderBreakListener.onPlayerQuit PlayerQuitEvent HIGHEST
            borders.GlowEntityEntitiesLoadListener.onEntitiesLoad EntitiesLoadEvent MONITOR
            entities.ItemTransportingEntityValidateTargetListener.onItemTransportValidate ItemTransportingEntityValidateTargetEvent HIGHEST ignoreCancelled
            player.CommandsCooldownListener.onPlayerCommand PlayerCommandPreprocessEvent NORMAL
            player.DelayedTeleportListener.onPlayerMove PlayerMoveEvent MONITOR ignoreCancelled
            player.DelayedTeleportListener.onPlayerQuit PlayerQuitEvent NORMAL
            player.EntityDeathListener.onEntityDeath EntityDeathEvent NORMAL ignoreCancelled
            player.PlayerAutoClaimListener.onPlayerMove PlayerMoveEvent NORMAL
            player.PlayerAutoClaimListener.onPlayerQuit PlayerQuitEvent NORMAL
            player.PlayerDeathListener.onPlayerDeath PlayerDeathEvent NORMAL
            player.PlayerEnterEndExitPortalListener.onPlayerChangeWorld PlayerChangedWorldEvent HIGHEST ignoreCancelled
            player.PlayerEnterEndExitPortalListener.onPlayerMove PlayerMoveEvent MONITOR ignoreCancelled
            player.PlayerEnterEndExitPortalListener.onPlayerQuit PlayerQuitEvent NORMAL
            player.PlayerJoinListener.onPlayerJoin PlayerJoinEvent LOWEST
            player.PlayerLandEnterAndExitListener.onEntityMount EntityMountEvent HIGHEST ignoreCancelled
            player.PlayerLandEnterAndExitListener.onPlayerChangedWorld PlayerChangedWorldEvent NORMAL
            player.PlayerLandEnterAndExitListener.onPlayerJoin PlayerJoinEvent NORMAL
            player.PlayerLandEnterAndExitListener.onPlayerMove PlayerMoveEvent NORMAL
            player.PlayerLandEnterAndExitListener.onPlayerQuit PlayerQuitEvent NORMAL
            player.PlayerLandEnterAndExitListener.onPlayerTeleport PlayerTeleportEvent MONITOR ignoreCancelled
            player.PlayerLandEnterAndExitListener.onVehicleMove VehicleMoveEvent NORMAL
            player.PrivateLandChatListener.onChat AsyncPlayerChatEvent LOWEST
            protection.BlockProtectionHandler.onBlockBreak BlockBreakEvent HIGHEST ignoreCancelled
            protection.BlockProtectionHandler.onBlockBurn BlockBurnEvent HIGHEST ignoreCancelled
            protection.BlockProtectionHandler.onBlockExplode BlockExplodeEvent HIGHEST ignoreCancelled
            protection.BlockProtectionHandler.onBlockFade BlockFadeEvent HIGHEST ignoreCancelled
            protection.BlockProtectionHandler.onBlockGrow BlockGrowEvent HIGHEST ignoreCancelled
            protection.BlockProtectionHandler.onBlockIgnite BlockIgniteEvent HIGHEST ignoreCancelled
            protection.BlockProtectionHandler.onBlockPlace BlockPlaceEvent HIGHEST ignoreCancelled
            protection.BlockProtectionHandler.onBlockSpread BlockSpreadEvent HIGHEST ignoreCancelled
            protection.BlockProtectionHandler.onDispense BlockDispenseEvent HIGHEST ignoreCancelled
            protection.BlockProtectionHandler.onFallingBlockLand EntityChangeBlockEvent HIGHEST ignoreCancelled
            protection.BlockProtectionHandler.onFertilize BlockFertilizeEvent HIGHEST ignoreCancelled
            protection.BlockProtectionHandler.onLeavesDecay LeavesDecayEvent HIGHEST ignoreCancelled
            protection.BlockProtectionHandler.onLiquidFlow BlockFromToEvent HIGHEST ignoreCancelled
            protection.BlockProtectionHandler.onPistonExtend BlockPistonExtendEvent HIGHEST ignoreCancelled
            protection.BlockProtectionHandler.onPistonRetract BlockPistonRetractEvent HIGHEST ignoreCancelled
            protection.BlockProtectionHandler.onPortalPair PortalCreateEvent HIGHEST ignoreCancelled
            protection.BlockProtectionHandler.onSnowGolemTrail EntityBlockFormEvent HIGHEST ignoreCancelled
            protection.BlockProtectionHandler.onSpongeAbsorb SpongeAbsorbEvent HIGHEST ignoreCancelled
            protection.BlockProtectionHandler.onTntPrime TNTPrimeEvent HIGHEST ignoreCancelled
            protection.BlockProtectionHandler.onTreeGrow StructureGrowEvent HIGHEST ignoreCancelled
            protection.BlockProtectionHandler.onTridentLightning LightningStrikeEvent HIGHEST ignoreCancelled
            protection.BlockProtectionHandler.onWeatherSnowForm EntityBlockFormEvent HIGHEST ignoreCancelled
            protection.EntityProtectionHandler.onCloudApply AreaEffectCloudApplyEvent HIGHEST ignoreCancelled
            protection.EntityProtectionHandler.onCreatureSpawn CreatureSpawnEvent HIGHEST ignoreCancelled
            protection.EntityProtectionHandler.onEggProjectileHit ProjectileHitEvent HIGHEST ignoreCancelled
            protection.EntityProtectionHandler.onEntityBreakDoor EntityBreakDoorEvent HIGHEST ignoreCancelled
            protection.EntityProtectionHandler.onEntityChangeBlock EntityChangeBlockEvent HIGHEST ignoreCancelled
            protection.EntityProtectionHandler.onEntityDamageByEntity EntityDamageByEntityEvent HIGHEST ignoreCancelled
            protection.EntityProtectionHandler.onEntityDeath EntityDeathEvent NORMAL
            protection.EntityProtectionHandler.onEntityExplode EntityExplodeEvent HIGHEST ignoreCancelled
            protection.EntityProtectionHandler.onEntitySpawn EntitySpawnEvent NORMAL
            protection.EntityProtectionHandler.onEntityToggleGlide EntityToggleGlideEvent HIGHEST ignoreCancelled
            protection.EntityProtectionHandler.onExplosionDamageWithoutEntity EntityDamageEvent HIGHEST ignoreCancelled
            protection.EntityProtectionHandler.onHangingBreakWithoutEntity HangingBreakEvent HIGHEST ignoreCancelled
            protection.EntityProtectionHandler.onHangingEntityBreakByEntity HangingBreakByEntityEvent HIGHEST ignoreCancelled
            protection.EntityProtectionHandler.onHangingPlace HangingPlaceEvent HIGHEST ignoreCancelled
            protection.EntityProtectionHandler.onLingeringPotionSplash LingeringPotionSplashEvent HIGHEST ignoreCancelled
            protection.EntityProtectionHandler.onPlayerInteractAtEntity PlayerInteractAtEntityEvent HIGHEST ignoreCancelled
            protection.EntityProtectionHandler.onPlayerInteractEntity PlayerInteractEntityEvent HIGHEST ignoreCancelled
            protection.EntityProtectionHandler.onPlayerShearEntity PlayerShearEntityEvent HIGHEST ignoreCancelled
            protection.EntityProtectionHandler.onPotionSplash PotionSplashEvent HIGHEST ignoreCancelled
            protection.EntityProtectionHandler.onProjectileHitBreakableBlock ProjectileHitEvent HIGHEST ignoreCancelled
            protection.EntityProtectionHandler.onProjectileHitEntity ProjectileHitEvent HIGHEST ignoreCancelled
            protection.EntityProtectionHandler.onRaidTrigger RaidTriggerEvent HIGHEST ignoreCancelled
            protection.EntityPushListener.onEntityPushed EntityPushedByEntityAttackEvent HIGHEST ignoreCancelled
            protection.InventoryProtectionHandler.onInventoryInstanceOfEntityOpen InventoryOpenEvent HIGHEST ignoreCancelled
            protection.InventoryProtectionHandler.onPlayerTakeLecternBook PlayerTakeLecternBookEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onEntityPlace EntityPlaceEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onLeashEvent PlayerLeashEntityEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onPlayerBrushBlock BlockDropItemEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onPlayerBucketEmpty PlayerBucketEmptyEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onPlayerBucketFill PlayerBucketFillEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onPlayerCatchEntity PlayerFishEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onPlayerDropItem PlayerDropItemEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onPlayerEatChorusFruit PlayerItemConsumeEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onPlayerExtinguishFire PlayerInteractEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onPlayerFallDamage EntityDamageEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onPlayerFrostWalkerEnchantedBootsUsage EntityBlockFormEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onPlayerHarvestCrop PlayerInteractEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onPlayerInteract PlayerInteractEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onPlayerInteractThrowThrowable PlayerInteractEvent HIGHEST
            protection.PlayerActionHandler.onPlayerPickupItem EntityPickupItemEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onPlayerPlaceSpawnEgg PlayerInteractEvent HIGHEST
            protection.PlayerActionHandler.onPlayerPunchFrame EntityDamageByEntityEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onPlayerTeleportIntoClaim PlayerTeleportEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onPlayerTrampleBlock PlayerInteractEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onPlayerUnleashEntity PlayerUnleashEntityEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onProjectilePressesBlock EntityInteractEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onVehicleCollision VehicleEntityCollisionEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onVehicleDamage VehicleDamageEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onVehicleDestroy VehicleDestroyEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onVehicleEnter VehicleEnterEvent HIGHEST ignoreCancelled
            protection.PlayerActionHandler.onVehicleMove VehicleMoveEvent HIGHEST ignoreCancelled
            selection.SelectionToolListener.onPlayerInteract PlayerInteractEvent NORMAL
            selection.SelectionToolListener.onPlayerItemHeld PlayerItemHeldEvent NORMAL
            selection.SelectionToolListener.onPlayerQuit PlayerQuitEvent NORMAL
            signs.CustomSignsListener.beforeSignBreak BlockBreakEvent HIGH ignoreCancelled
            signs.CustomSignsListener.onOtherSignChange SignChangeEvent MONITOR ignoreCancelled
            signs.CustomSignsListener.onPlayerRightClickSign PlayerInteractEvent HIGH ignoreCancelled
            signs.CustomSignsListener.onSignBreak BlockBreakEvent MONITOR ignoreCancelled
            signs.CustomSignsListener.onSignChange SignChangeEvent HIGH ignoreCancelled
            """;
}
