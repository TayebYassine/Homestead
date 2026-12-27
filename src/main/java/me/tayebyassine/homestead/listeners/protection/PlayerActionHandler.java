package me.tayebyassine.homestead.listeners.protection;

import io.papermc.paper.entity.TeleportFlag;
import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.flags.WorldFlag;
import me.tayebyassine.homestead.listeners.util.Explosives;
import me.tayebyassine.homestead.listeners.util.LandProtection;
import me.tayebyassine.homestead.sessions.ClaimFlySession;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.attribute.AttributeInstance;
import org.bukkit.block.Block;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.*;
import org.bukkit.damage.DamageSource;
import org.bukkit.enchantments.Enchantment;
import org.bukkit.entity.*;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockDropItemEvent;
import org.bukkit.event.block.EntityBlockFormEvent;
import org.bukkit.event.entity.*;
import org.bukkit.event.entity.EntityDamageEvent.DamageCause;
import org.bukkit.event.player.*;
import org.bukkit.event.vehicle.*;
import org.bukkit.inventory.EntityEquipment;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.RayTraceResult;
import org.bukkit.util.Vector;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

/**
 * Handles land protection for player-initiated actions: block interactions, item usage, bucket
 * operations, vehicles, elytra, fall damage, potions, and more.
 */
public final class PlayerActionHandler extends ProtectionHandler implements Listener {

    /**
     * Blocks that react to a click, but hold nothing of the land.
     */
    private static final Set<Material> HARMLESS_BLOCKS = EnumSet.of(Material.CRAFTING_TABLE, Material.FLETCHING_TABLE,
            Material.ENDER_CHEST, Material.ENCHANTING_TABLE, Material.STONECUTTER, Material.GRINDSTONE,
            Material.LOOM, Material.SMITHING_TABLE, Material.CARTOGRAPHY_TABLE);

    /* Checks whether the damage comes from an explosion. */
    private static boolean isExplosion(Supplier<DamageSource> source) {
        try {
            final String type = source.get().getDamageType().getKey().getKey();
            return type.contains("explosion") || type.equals("bad_respawn_point");
        } catch (NoSuchMethodError e) {
            // Not every server names the source.
            return true;
        }
    }

    /* Stores the back. */
    private static void putBack(Entity vehicle, Location from) {
        try {
            vehicle.teleport(from, TeleportFlag.EntityState.RETAIN_PASSENGERS);
        } catch (UnsupportedOperationException | LinkageError e) {
            // Folia and servers without the flag: it stays where it was stopped.
        }
    }

    /**
     * Handles most player interactions with blocks and placeable items in (claimed) chunks.
     *
     * @param event Event to handle.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        final Player player = event.getPlayer();
        final Block clicked = event.getClickedBlock();
        final Location location = (clicked != null ? clicked.getLocation() : player.getLocation());
        final Chunk chunk = location.getChunk();
        final Runnable cancel = () -> event.setCancelled(true);
        final ItemStack item = event.getItem();

        if (item != null) {
            final Material itemType = item.getType();
            final String itn = itemType.name();

            final boolean placeSpawnItem =
                    itn.contains("BOAT") ||
                            itn.contains("ARMOR_STAND") ||
                            itn.contains("MINECART") ||
                            itn.contains("PAINTING") ||
                            isCushion(itn) ||
                            itemType == Material.BONE_MEAL ||
                            itemType == Material.ITEM_FRAME ||
                            itemType == Material.GLOW_ITEM_FRAME;

            if (placeSpawnItem) {
                checkPlayerFlag(player, chunk, location, PlayerFlag.PLACE_BLOCKS, cancel);

                // The click also reaches the block, unless the player sneaks.
                if (event.useInteractedBlock() == Event.Result.DENY || player.isSneaking()) {
                    return;
                }
            }
        }

        if (event.getAction() == Action.LEFT_CLICK_BLOCK && clicked != null && clicked.getType() == Material.DRAGON_EGG) {
            checkClaimedPlayerFlag(player, location, PlayerFlag.BREAK_BLOCKS, cancel);
        }

        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && clicked != null) {
            final Material type = clicked.getType();

            if (isShulkerBox(type)) {
                checkPlayerFlag(player, chunk, location, PlayerFlag.CONTAINERS, cancel);
            } else if (isAnySign(type)) {
                checkPlayerFlag(player, chunk, location, PlayerFlag.PLACE_BLOCKS, cancel);
            } else if (isContainerLike(type)) {
                checkPlayerFlag(player, chunk, location, PlayerFlag.CONTAINERS, cancel);
                checkOtherHalf(player, clicked, cancel);
            } else if (isAnvil(type)) {
                checkPlayerFlag(player, chunk, location, PlayerFlag.USE_ANVIL, cancel);
            } else if (Tag.TRAPDOORS.isTagged(type)) {
                checkPlayerFlag(player, chunk, location, PlayerFlag.TRAP_DOORS, cancel);
            } else if (Tag.DOORS.isTagged(type) || type.name().contains("DOOR")) {
                checkPlayerFlag(player, chunk, location, PlayerFlag.DOORS, cancel);
            } else if (isArchaeologyBlockWithBrush(type, item)) {
                checkPlayerFlag(player, chunk, location, PlayerFlag.BREAK_BLOCKS, cancel);
            } else if (Tag.BUTTONS.isTagged(type)) {
                checkPlayerFlag(player, chunk, location, PlayerFlag.BUTTONS, cancel);
            } else if (type.name().contains("FENCE_GATE")) {
                checkPlayerFlag(player, chunk, location, PlayerFlag.FENCE_GATES, cancel);
            } else if (isSmallInteractable(type)) {
                checkPlayerFlag(player, chunk, location, PlayerFlag.GENERAL_INTERACTION, cancel);
            } else if (isLecternOrVaultWithKey(type, item)) {
                checkPlayerFlag(player, chunk, location, PlayerFlag.CONTAINERS, cancel);
            } else if (type.name().endsWith("_BED")) {
                checkPlayerFlag(player, chunk, location, PlayerFlag.SLEEP, cancel);
            } else if (type == Material.LEVER) {
                checkPlayerFlag(player, chunk, location, PlayerFlag.LEVERS, cancel);
            } else if (type == Material.BELL) {
                checkPlayerFlag(player, chunk, location, PlayerFlag.USE_BELLS, cancel);
            } else if (isRedstoneInteraction(type)) {
                checkPlayerFlag(player, chunk, location, PlayerFlag.REDSTONE, cancel);
            } else if (reactsToClick(clicked, item, player)) {
                checkOtherBlock(event, clicked);
            }
            return;
        }

        if (event.getAction() == Action.PHYSICAL && clicked != null) {
            final Material type = clicked.getType();

            if (Tag.PRESSURE_PLATES.isTagged(type)) {
                checkPlayerFlag(player, chunk, location, PlayerFlag.PRESSURE_PLATES, cancel);
            } else if (type == Material.TRIPWIRE) {
                checkPlayerFlag(player, chunk, location, PlayerFlag.TRIGGER_TRIPWIRE, cancel);
            }
        }
    }

    /**
     * Returns whether a block without a check of its own reacts to this click. Where it does not, the item in
     * hand is used on it, and that has its own events.
     *
     * @param block Target block.
     * @param item Item to handle.
     * @param player Target player.
     * @return Whether a block without a check of its own reacts to this click. Where it does not, the item in hand is used on it, and that has its own events.
     */
    private boolean reactsToClick(Block block, ItemStack item, Player player) {
        final Material type = block.getType();
        final Material hand = item == null ? Material.AIR : item.getType();

        if (HARMLESS_BLOCKS.contains(type) || isCropBlock(block) || !type.isInteractable()) return false;

        // Sneaking with something in one of the hands never uses the block.
        if (player.isSneaking() && !(player.getInventory().getItemInMainHand().getType().isAir()
                && player.getInventory().getItemInOffHand().getType().isAir())) {
            return false;
        }

        final BlockData data = block.getBlockData();

        if (data instanceof Fence) return false;
        if (data instanceof Lectern lectern) return lectern.hasBook();
        if (data instanceof CaveVinesPlant vines) return vines.hasBerries();
        if (data instanceof Candle) return hand.isAir();
        if (data instanceof Beehive) return hand == Material.SHEARS || hand == Material.GLASS_BOTTLE;

        return switch (type) {
            case PUMPKIN -> hand == Material.SHEARS;
            case TNT -> hand == Material.FLINT_AND_STEEL || hand == Material.FIRE_CHARGE;
            case REDSTONE_ORE, DEEPSLATE_REDSTONE_ORE -> !hand.isBlock();
            default -> true;
        };
    }

    /**
     * Checks a click on a block that has no check of its own, in claims only.
     *
     * @param event Event to handle.
     * @param block Target block.
     */
    private void checkOtherBlock(PlayerInteractEvent event, Block block) {
        final Player player = event.getPlayer();
        final Location location = block.getLocation();
        final Material type = block.getType();
        final Runnable cancel = () -> event.setCancelled(true);

        if (type == Material.TNT) {
            checkClaimedPlayerFlag(player, location, PlayerFlag.IGNITE, cancel);
        } else if (type == Material.DRAGON_EGG) {
            checkClaimedPlayerFlag(player, location, PlayerFlag.BREAK_BLOCKS, cancel);
        } else if (type == Material.POWDER_SNOW_CAULDRON
                || type != Material.LECTERN && block.getState() instanceof InventoryHolder) {
            checkClaimedPlayerFlag(player, location, PlayerFlag.CONTAINERS, cancel);
        } else {
            checkClaimedPlayerFlag(player, location, PlayerFlag.GENERAL_INTERACTION,
                    () -> event.setUseInteractedBlock(Event.Result.DENY));
        }
    }

    /* Handles the projectile presses block event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onProjectilePressesBlock(EntityInteractEvent event) {
        // A mob that walks here by itself still presses what it steps on: the farms of the land need that.
        final Player player = playerBehind(event.getEntity());
        final String type = event.getBlock().getType().name();
        final PlayerFlag flag = type.endsWith("_BUTTON") ? PlayerFlag.BUTTONS
                : type.endsWith("_PRESSURE_PLATE") ? PlayerFlag.PRESSURE_PLATES
                : type.equals("TRIPWIRE") ? PlayerFlag.TRIGGER_TRIPWIRE : null;

        if (player != null && flag != null) {
            checkClaimedPlayerFlag(player, event.getBlock().getLocation(), flag, () -> event.setCancelled(true));
        }
    }

    /* Handles the entity place event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityPlace(EntityPlaceEvent event) {
        checkClaimedPlayerFlag(event.getPlayer(), event.getEntity().getLocation(),
                PlayerFlag.PLACE_BLOCKS, () -> event.setCancelled(true));
    }

    /* Handles the player bucket empty event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerBucketEmpty(PlayerBucketEmptyEvent event) {
        // The block that changes: the clicked one when it can hold the liquid itself, else the one next to it.
        final Location location = event.getBlock().getLocation();
        final Runnable cancel = () -> event.setCancelled(true);

        checkPlayerFlag(event.getPlayer(), location.getChunk(), location,
                PlayerFlag.PLACE_BLOCKS, cancel);
    }

    /* Handles the player bucket fill event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerBucketFill(PlayerBucketFillEvent event) {
        final Location location = event.getBlock().getLocation();
        final Runnable cancel = () -> event.setCancelled(true);

        checkPlayerFlag(event.getPlayer(), location.getChunk(), location,
                PlayerFlag.BREAK_BLOCKS, cancel);
    }

    /* Handles the player extinguish fire event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerExtinguishFire(PlayerInteractEvent event) {
        if (event.getAction() != Action.LEFT_CLICK_BLOCK) {
            return;
        }

        final Block targetBlock = event.getPlayer().getTargetBlock(null, 5);
        if (targetBlock.getType() != Material.FIRE) {
            return;
        }

        final Location location = targetBlock.getLocation();
        final Runnable cancel = () -> event.setCancelled(true);

        checkPlayerFlag(event.getPlayer(), location.getChunk(), location,
                PlayerFlag.IGNITE, cancel);
    }

    /* Handles the player trample block event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerTrampleBlock(PlayerInteractEvent event) {
        final Block blockClicked = event.getClickedBlock();

        if (event.getAction() != Action.PHYSICAL || blockClicked == null) {
            return;
        }

        if (List.of(Material.FARMLAND, Material.TURTLE_EGG).contains(blockClicked.getType())) {
            final Location location = blockClicked.getLocation();
            final Runnable cancel = () -> event.setCancelled(true);

            checkPlayerFlag(event.getPlayer(), location.getChunk(), location,
                    PlayerFlag.BLOCK_TRAMPLING, cancel);
        }
    }

    /* Handles the player harvest crop event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerHarvestCrop(PlayerInteractEvent event) {
        final Block blockClicked = event.getClickedBlock();

        if (blockClicked == null || !isCropBlock(blockClicked)) {
            return;
        }

        final Location location = blockClicked.getLocation();
        final Runnable cancel = () -> event.setCancelled(true);

        checkPlayerFlag(event.getPlayer(), location.getChunk(), location,
                PlayerFlag.HARVEST_CROPS, cancel);
    }

    // The two checks of an item in hand also run when only the block's part of the click was refused.
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerPlaceSpawnEgg(PlayerInteractEvent event) {
        if (event.useItemInHand() == Event.Result.DENY) {
            return;
        }

        final ItemStack item = event.getItem();
        final Block blockClicked = event.getClickedBlock();

        if (item == null || !item.getType().name().endsWith("_SPAWN_EGG")) {
            return;
        }

        final Player player = event.getPlayer();
        final Runnable cancel = () -> event.setCancelled(true);

        if (event.getAction() == Action.RIGHT_CLICK_BLOCK && blockClicked != null) {
            // The mob appears in the clicked block or next to it.
            final Location location = blockClicked.getLocation();
            final Location next = blockClicked.getRelative(event.getBlockFace()).getLocation();

            checkPlayerFlag(player, location.getChunk(), location, PlayerFlag.SPAWN_ENTITIES, cancel);
            checkPlayerFlag(player, next.getChunk(), next, PlayerFlag.SPAWN_ENTITIES, cancel);
        } else if (event.getAction() == Action.RIGHT_CLICK_AIR) {
            // A click on water is a click on air.
            final AttributeInstance reach = player.getAttribute(Attribute.BLOCK_INTERACTION_RANGE);
            final RayTraceResult water = player.rayTraceBlocks(reach == null ? 5 : reach.getValue(),
                    FluidCollisionMode.SOURCE_ONLY);
            final Location location = water == null || water.getHitBlock() == null
                    ? player.getLocation() : water.getHitBlock().getLocation();

            checkPlayerFlag(player, location.getChunk(), location, PlayerFlag.SPAWN_ENTITIES, cancel);
        }
    }

    /* Handles the player throw event. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onPlayerInteractThrowThrowable(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.useItemInHand() == Event.Result.DENY) {
            return;
        }

        final ItemStack item = event.getItem();
        if (item == null) {
            return;
        }

        final Material type = item.getType();
        final PlayerFlag flag;

        if (type == Material.ENDER_PEARL) {
            flag = PlayerFlag.TELEPORT;
        } else if (type == Material.SPLASH_POTION || type == Material.LINGERING_POTION) {
            flag = PlayerFlag.THROW_POTIONS;
        } else {
            return;
        }

        final Player player = event.getPlayer();
        final Location location = player.getLocation();
        final Runnable cancel = () -> event.setCancelled(true);

        checkPlayerFlag(player, location.getChunk(), location, flag, cancel);
    }

    /* Handles the player eat chorus fruit event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerEatChorusFruit(PlayerItemConsumeEvent event) {
        if (!event.getItem().getType().equals(Material.CHORUS_FRUIT)) {
            return;
        }

        final Player player = event.getPlayer();
        final Location location = player.getLocation();
        final Runnable cancel = () -> event.setCancelled(true);

        checkPlayerFlag(player, location.getChunk(), location,
                PlayerFlag.TELEPORT, cancel);
    }

    /* Handles the player teleport into claim event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerTeleportIntoClaim(PlayerTeleportEvent event) {
        final boolean thrown = event.getCause() == PlayerTeleportEvent.TeleportCause.ENDER_PEARL
                || event.getCause() == PlayerTeleportEvent.TeleportCause.CONSUMABLE_EFFECT;

        if (thrown && event.getTo() != null) {
            checkClaimedPlayerFlag(event.getPlayer(), event.getTo(), PlayerFlag.TELEPORT,
                    () -> event.setCancelled(true));
        }
    }

    /* Handles the player drop item event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerDropItem(PlayerDropItemEvent event) {
        final Player player = event.getPlayer();
        final Location location = player.getLocation();
        final Runnable cancel = () -> event.setCancelled(true);

        checkPlayerFlag(player, location.getChunk(), location,
                PlayerFlag.PICKUP_ITEMS, cancel);
    }

    /* Handles the player pickup item event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerPickupItem(EntityPickupItemEvent event) {
        if (!(event.getEntity() instanceof Player player)) {
            return;
        }

        final Location location = event.getItem().getLocation();
        final Runnable cancel = () -> event.setCancelled(true);

        checkPlayerFlag(player, location.getChunk(), location,
                PlayerFlag.PICKUP_ITEMS, cancel);
    }

    /* Handles the vehicle enter event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onVehicleEnter(VehicleEnterEvent event) {
        if (event.getEntered() instanceof Player player) {
            final Location location = event.getVehicle().getLocation();
            final Runnable cancel = () -> event.setCancelled(true);

            checkPlayerFlag(player, location.getChunk(), location,
                    PlayerFlag.VEHICLES, cancel);
            return;
        }

        final Location location = event.getEntered().getLocation();
        Player rider = rider(event.getVehicle());

        // An empty boat can be led there.
        if (rider == null) rider = leashHolder(event.getVehicle());

        if (rider != null) {
            checkClaimedPlayerFlag(rider, location, PlayerFlag.INTERACT_ENTITIES, () -> event.setCancelled(true));
        } else if (land(location) != null && !sameLand(land(event.getVehicle().getLocation()), land(location))) {
            event.setCancelled(true);
        }
    }

    /* Handles the vehicle collision event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onVehicleCollision(VehicleEntityCollisionEvent event) {
        final Entity pusher = event.getEntity();
        final Player player = pusher instanceof Player walking ? walking : rider(pusher);

        if (player != null && (event.getVehicle() instanceof Boat || event.getVehicle() instanceof Minecart)) {
            checkClaimedPlayerFlag(player, event.getVehicle().getLocation(), PlayerFlag.VEHICLES,
                    () -> event.setCancelled(true));
        }
    }

    /* Handles the vehicle destroy event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onVehicleDestroy(VehicleDestroyEvent event) {
        checkVehicleDamage(event.getVehicle(), event.getAttacker(), () -> event.getDamageSource(),
                () -> event.setCancelled(true));
    }

    /**
     * Checks in claims who or what may damage a vehicle. Without an attacker only explosions are checked:
     * cactus and lava are part of the land the vehicle is in.
     *
     * @param vehicle Vehicle involved in the event.
     * @param attacker Entity that attacked.
     * @param source Supplier of the damage source.
     * @param cancel Callback to run when the action is cancelled.
     */
    private void checkVehicleDamage(Vehicle vehicle, Entity attacker, Supplier<DamageSource> source, Runnable cancel) {
        final Location location = vehicle.getLocation();
        final Player player = attacker instanceof Player direct ? direct : shooter(attacker);

        if (player != null) {
            checkClaimedPlayerFlag(player, location, PlayerFlag.VEHICLES, cancel);
        } else if (attacker == null ? isExplosion(source) : Explosives.isExplosive(attacker)) {
            checkClaimedWorldFlag(location, WorldFlag.EXPLOSION_DAMAGE, cancel);
        } else if (attacker != null) {
            checkClaimedWorldFlag(location, WorldFlag.ENTITY_DAMAGE, cancel);
        }
    }

    /* Handles the vehicle damage event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onVehicleDamage(VehicleDamageEvent event) {
        if (event.getAttacker() instanceof Player player) {
            final Location location = event.getVehicle().getLocation();
            final Runnable cancel = () -> event.setCancelled(true);

            checkPlayerFlag(player, location.getChunk(), location,
                    PlayerFlag.VEHICLES, cancel);
        } else {
            checkVehicleDamage(event.getVehicle(), event.getAttacker(), () -> event.getDamageSource(),
                    () -> event.setCancelled(true));
        }
    }

    /* Handles the vehicle move event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onVehicleMove(VehicleMoveEvent event) {
        if (!(event.getVehicle() instanceof Minecart)) {
            return;
        }

        final Location from = event.getFrom();
        final Location to = event.getTo();

        if (from.getBlockX() >> 4 == to.getBlockX() >> 4 && from.getBlockZ() >> 4 == to.getBlockZ() >> 4) {
            return;
        }

        if (mayReach(land(from), land(to), WorldFlag.WILDERNESS_MINECARTS)) {
            return;
        }

        final Vehicle cart = event.getVehicle();
        final Player rider = rider(cart);

        if (rider == null
                || !LandProtection.hasPermission(rider, to.getChunk(), to, PlayerFlag.VEHICLES)) {
            cart.setVelocity(new Vector());
            putBack(cart, from);
        }
    }

    /* Handles the player catch entity event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerCatchEntity(PlayerFishEvent event) {
        final Entity caught = event.getCaught();

        if (event.getState() != PlayerFishEvent.State.CAUGHT_ENTITY || caught == null) {
            return;
        }

        final PlayerFlag flag = caught instanceof Vehicle ? PlayerFlag.VEHICLES
                : caught instanceof ArmorStand ? PlayerFlag.ARMOR_STANDS
                : caught instanceof Player ? PlayerFlag.PVP
                : caught instanceof Item ? PlayerFlag.PICKUP_ITEMS
                : PlayerFlag.INTERACT_ENTITIES;

        checkClaimedPlayerFlag(event.getPlayer(), caught.getLocation(), flag, () -> event.setCancelled(true));
    }

    /* Handles the leash event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onLeashEvent(PlayerLeashEntityEvent event) {
        final Entity entity = event.getEntity();
        final Location location = entity.getLocation();
        final Runnable cancel = () -> event.setCancelled(true);

        checkPlayerFlag(event.getPlayer(), location.getChunk(), location,
                PlayerFlag.INTERACT_ENTITIES, cancel);
    }

    /* Handles the player unleash entity event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerUnleashEntity(PlayerUnleashEntityEvent event) {
        final Location location = event.getEntity().getLocation();
        final Block block = location.getBlock();
        if (!(block.getBlockData() instanceof Fence)) {
            return;
        }

        final Runnable cancel = () -> event.setCancelled(true);

        checkPlayerFlag(event.getPlayer(), location.getChunk(), location,
                PlayerFlag.INTERACT_ENTITIES, cancel);
    }

    /* Handles the player frost walker enchanted boots usage event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerFrostWalkerEnchantedBootsUsage(EntityBlockFormEvent event) {
        final Entity entity = event.getEntity();
        if (!(entity instanceof Player player)) {
            return;
        }

        final Location location = event.getBlock().getLocation();
        final Chunk chunk = location.getChunk();
        final EntityEquipment equipment = player.getEquipment();

        if (equipment == null) return;

        final ItemStack boots = equipment.getBoots();

        if (boots != null && boots.getEnchantments().containsKey(Enchantment.FROST_WALKER)) {
            final Runnable cancel = () -> event.setCancelled(true);

            checkPlayerFlag(player, chunk, location, PlayerFlag.FROST_WALKER, cancel);
        }
    }

    /* Handles the player fall damage event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerFallDamage(EntityDamageEvent event) {
        final DamageCause cause = event.getCause();
        if (cause != DamageCause.FALL && cause != DamageCause.FLY_INTO_WALL) {
            return;
        }

        if (event.getEntity() instanceof Player player) {
            if (cause == DamageCause.FALL && ClaimFlySession.endFall(player)) {
                event.setCancelled(true);
                return;
            }

            final Location location = player.getLocation();
            final Runnable cancel = () -> event.setCancelled(true);

            checkPlayerFlag(player, location.getChunk(), location,
                    PlayerFlag.TAKE_FALL_DAMAGE, cancel);
        }
    }

    /* Handles the player brush block event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerBrushBlock(BlockDropItemEvent event) {
        final Material type = event.getBlockState().getType();

        if (isArchaeologyBlock(type)) {
            final Location location = event.getBlock().getLocation();
            final Runnable cancel = () -> event.setCancelled(true);

            checkPlayerFlag(event.getPlayer(), location.getChunk(), location,
                    PlayerFlag.BREAK_BLOCKS, cancel);
        }
    }

    /* Handles the player punch frame event. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPlayerPunchFrame(EntityDamageByEntityEvent event) {
        final Entity entity = event.getEntity();

        if (entity instanceof ItemFrame && event.getDamager() instanceof Player player) {
            final Location location = entity.getLocation();
            final Runnable cancel = () -> event.setCancelled(true);

            checkPlayerFlag(player, location.getChunk(), location,
                    PlayerFlag.BREAK_BLOCKS, cancel);
        }
    }
}
