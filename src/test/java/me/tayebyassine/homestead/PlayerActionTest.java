package me.tayebyassine.homestead;

import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.listeners.protection.PlayerActionHandler;
import me.tayebyassine.homestead.resources.ResourceType;
import me.tayebyassine.homestead.resources.Resources;
import me.tayebyassine.homestead.resources.files.FlagsFile;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Crafter;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.*;
import org.bukkit.entity.*;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityInteractEvent;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.*;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

/** What a player does is judged by the land of the block or entity he does it to. */
class PlayerActionTest extends LandFixture {

    private final PlayerActionHandler actions = new PlayerActionHandler();

    private boolean bucket(Player player, boolean empty, Block changed) {
        // clicked from the next land: the block next to the clicked one is never the one that changes here
        final Block clicked = changed.getRelative(BlockFace.WEST).getRelative(BlockFace.WEST);
        final Class<? extends PlayerBucketEvent> type = empty ? PlayerBucketEmptyEvent.class : PlayerBucketFillEvent.class;
        final PlayerBucketEvent event = event(type);
        Mockito.when(event.getPlayer()).thenReturn(player);
        Mockito.when(event.getBlock()).thenReturn(changed);
        Mockito.when(event.getBlockClicked()).thenReturn(clicked);
        Mockito.when(event.getBlockFace()).thenReturn(BlockFace.WEST);
        if (empty) actions.onPlayerBucketEmpty((PlayerBucketEmptyEvent) event);
        else actions.onPlayerBucketFill((PlayerBucketFillEvent) event);
        return !event.isCancelled();
    }

    @Test
    void buckets() {
        for (boolean empty : new boolean[]{true, false}) {
            for (Player player : List.of(owner, friend, op)) assertTrue(bucket(player, empty, block(OWN)));
            for (Player player : List.of(visitor, stranger)) assertFalse(bucket(player, empty, block(OWN)));
            assertTrue(bucket(owner, empty, block(16, Y, 8)), "second land, clicked from the first");
            assertTrue(bucket(stranger, empty, block(32, Y, 8)), "his own land, clicked from outside");
            assertFalse(bucket(owner, empty, block(32, Y, 8)), "the neighbour's land, clicked from his own");
            assertFalse(bucket(stranger, empty, block(LOST)));
            assertTrue(bucket(stranger, empty, block(FREE2)));
            flags(visitor, empty ? PlayerFlag.PLACE_BLOCKS : PlayerFlag.BREAK_BLOCKS);
            assertTrue(bucket(visitor, empty, block(OWN)));
            flags(visitor);
        }
    }

    // ---- clicks on blocks ----

    private static final int ALLOWED = 0, BLOCK_ONLY = 1, REFUSED = 2;

    private int click(Player player, Action action, int land, Material type, Class<? extends BlockData> data, Material hand) {
        final Block block = block(land);
        Mockito.when(block.getType()).thenReturn(type);
        final BlockData blockData = data == null ? null : data(data);
        Mockito.when(block.getBlockData()).thenReturn(blockData);
        final BlockState state = type == Material.CRAFTER ? Mockito.mock(Crafter.class)
                : type == Material.LECTERN ? Mockito.mock(org.bukkit.block.Lectern.class)
                : type == Material.BARRIER ? Mockito.mock(BlockState.class, Mockito.withSettings().extraInterfaces(InventoryHolder.class))
                : Mockito.mock(BlockState.class);
        Mockito.when(block.getState()).thenReturn(state);
        final ItemStack item = hand == null ? null : item(hand);
        final ItemStack held = item(hand == null ? Material.AIR : hand);
        final ItemStack off = item(Material.AIR);
        Mockito.when(player.getInventory().getItemInMainHand()).thenReturn(held);
        Mockito.when(player.getInventory().getItemInOffHand()).thenReturn(off);
        final PlayerInteractEvent event = new PlayerInteractEvent(player, action, item, block, BlockFace.UP, EquipmentSlot.HAND);
        actions.onPlayerInteract(event);
        return event.useItemInHand() == Event.Result.DENY ? REFUSED
                : event.useInteractedBlock() == Event.Result.DENY ? BLOCK_ONLY : ALLOWED;
    }

    private static ItemStack item(Material type) {
        final ItemStack item = Mockito.mock(ItemStack.class);
        Mockito.when(item.getType()).thenReturn(type);
        return item;
    }

    private static BlockData data(Class<? extends BlockData> type) {
        final BlockData data = Mockito.mock(type);
        if (data instanceof Lectern lectern) Mockito.when(lectern.hasBook()).thenReturn(true);
        if (data instanceof CaveVinesPlant vines) Mockito.when(vines.hasBerries()).thenReturn(true);
        return data;
    }

    private record Click(Material type, Class<? extends BlockData> data, Material hand, PlayerFlag flag, int refusal) {
    }

    private static final List<Click> CLICKS = List.of(
            new Click(Material.CRAFTER, null, null, PlayerFlag.CONTAINERS, REFUSED),
            new Click(Material.BARRIER, null, null, PlayerFlag.CONTAINERS, REFUSED),
            new Click(Material.POWDER_SNOW_CAULDRON, null, Material.STICK, PlayerFlag.CONTAINERS, REFUSED),
            new Click(Material.BEEHIVE, Beehive.class, Material.SHEARS, PlayerFlag.GENERAL_INTERACTION, BLOCK_ONLY),
            new Click(Material.BEE_NEST, Beehive.class, Material.GLASS_BOTTLE, PlayerFlag.GENERAL_INTERACTION, BLOCK_ONLY),
            new Click(Material.CANDLE, Candle.class, null, PlayerFlag.GENERAL_INTERACTION, BLOCK_ONLY),
            new Click(Material.CANDLE_CAKE, null, Material.STICK, PlayerFlag.GENERAL_INTERACTION, BLOCK_ONLY),
            new Click(Material.CAVE_VINES, CaveVinesPlant.class, null, PlayerFlag.GENERAL_INTERACTION, BLOCK_ONLY),
            new Click(Material.RESPAWN_ANCHOR, null, Material.GLOWSTONE, PlayerFlag.GENERAL_INTERACTION, BLOCK_ONLY),
            new Click(Material.COPPER_GOLEM_STATUE, null, null, PlayerFlag.GENERAL_INTERACTION, BLOCK_ONLY),
            new Click(Material.PUMPKIN, null, Material.SHEARS, PlayerFlag.GENERAL_INTERACTION, BLOCK_ONLY),
            new Click(Material.LECTERN, Lectern.class, null, PlayerFlag.GENERAL_INTERACTION, BLOCK_ONLY),
            new Click(Material.REDSTONE_ORE, null, Material.STICK, PlayerFlag.GENERAL_INTERACTION, BLOCK_ONLY),
            new Click(Material.TNT, null, Material.FLINT_AND_STEEL, PlayerFlag.IGNITE, REFUSED),
            new Click(Material.TNT, null, Material.FIRE_CHARGE, PlayerFlag.IGNITE, REFUSED),
            new Click(Material.DRAGON_EGG, null, null, PlayerFlag.BREAK_BLOCKS, REFUSED),
            // the block's own check also runs with a boat or a painting in hand
            new Click(Material.CHEST, null, Material.OAK_BOAT, PlayerFlag.CONTAINERS, REFUSED),
            new Click(Material.LEVER, null, Material.PAINTING, PlayerFlag.LEVERS, REFUSED),
            new Click(Material.CRAFTER, null, Material.OAK_BOAT, PlayerFlag.CONTAINERS, REFUSED),
            new Click(Material.RESPAWN_ANCHOR, null, Material.OAK_BOAT, PlayerFlag.GENERAL_INTERACTION, BLOCK_ONLY));

    @TestFactory
    List<DynamicTest> reactingBlocks() {
        return CLICKS.stream().map(c -> DynamicTest.dynamicTest(c.type + " with " + c.hand, () -> {
            final boolean spawn = c.hand == Material.OAK_BOAT || c.hand == Material.PAINTING;
            for (Player player : List.of(owner, friend, op)) {
                assertEquals(ALLOWED, click(player, Action.RIGHT_CLICK_BLOCK, OWN, c.type, c.data, c.hand));
            }
            assertEquals(ALLOWED, click(owner, Action.RIGHT_CLICK_BLOCK, SECOND, c.type, c.data, c.hand));
            assertEquals(spawn ? REFUSED : c.refusal, click(stranger, Action.RIGHT_CLICK_BLOCK, OWN, c.type, c.data, c.hand));
            assertEquals(spawn ? REFUSED : c.refusal, click(stranger, Action.RIGHT_CLICK_BLOCK, LOST, c.type, c.data, c.hand));
            assertEquals(ALLOWED, click(stranger, Action.RIGHT_CLICK_BLOCK, FREE, c.type, c.data, c.hand));
            assertEquals(ALLOWED, click(stranger, Action.RIGHT_CLICK_BLOCK, NEIGHBOUR, c.type, c.data, c.hand));
            flags(visitor, c.flag, PlayerFlag.PLACE_BLOCKS);
            assertEquals(ALLOWED, click(visitor, Action.RIGHT_CLICK_BLOCK, OWN, c.type, c.data, c.hand), "with the flag");
            final List<PlayerFlag> others = new ArrayList<>(List.of(PlayerFlag.values()));
            others.remove(c.flag);
            flags(visitor, others.toArray(PlayerFlag[]::new));
            assertEquals(c.refusal, click(visitor, Action.RIGHT_CLICK_BLOCK, OWN, c.type, c.data, c.hand), "without the flag");
            flags(visitor);
        })).toList();
    }

    @Test
    void blocksThatStayOpen() {
        for (Material type : List.of(Material.CRAFTING_TABLE, Material.ENDER_CHEST, Material.ENCHANTING_TABLE,
                Material.STONECUTTER, Material.GRINDSTONE, Material.LOOM, Material.SMITHING_TABLE,
                Material.CARTOGRAPHY_TABLE, Material.FLETCHING_TABLE, Material.STONE)) {
            assertEquals(ALLOWED, click(stranger, Action.RIGHT_CLICK_BLOCK, OWN, type, null, null), type.name());
        }
        // where the block does not react, the item in hand has its own events: a friend may go on placing
        flags(visitor, PlayerFlag.PLACE_BLOCKS);
        assertEquals(ALLOWED, click(visitor, Action.RIGHT_CLICK_BLOCK, OWN, Material.PUMPKIN, null, Material.STONE));
        assertEquals(ALLOWED, click(visitor, Action.RIGHT_CLICK_BLOCK, OWN, Material.REDSTONE_ORE, null, Material.STONE));
        assertEquals(ALLOWED, click(visitor, Action.RIGHT_CLICK_BLOCK, OWN, Material.BEEHIVE, Beehive.class, Material.STONE));
        assertEquals(ALLOWED, click(visitor, Action.RIGHT_CLICK_BLOCK, OWN, Material.CANDLE, Candle.class, Material.CANDLE));
        assertEquals(ALLOWED, click(visitor, Action.RIGHT_CLICK_BLOCK, OWN, Material.OAK_FENCE, Fence.class, Material.STONE));
        assertEquals(ALLOWED, click(visitor, Action.RIGHT_CLICK_BLOCK, OWN, Material.TNT, null, Material.STONE));
        assertEquals(ALLOWED, click(visitor, Action.RIGHT_CLICK_BLOCK, OWN, Material.SWEET_BERRY_BUSH, null, null), "crops have a check");
        assertEquals(ALLOWED, click(visitor, Action.LEFT_CLICK_BLOCK, OWN, Material.CRAFTER, null, null), "left click");
        Mockito.when(visitor.isSneaking()).thenReturn(true);
        assertEquals(ALLOWED, click(visitor, Action.RIGHT_CLICK_BLOCK, OWN, Material.CRAFTER, null, Material.HOPPER), "sneaking with a block");
        assertEquals(ALLOWED, click(visitor, Action.RIGHT_CLICK_BLOCK, OWN, Material.CHEST, null, Material.PAINTING), "a painting on a chest");
        assertEquals(REFUSED, click(visitor, Action.RIGHT_CLICK_BLOCK, OWN, Material.CRAFTER, null, null), "sneaking with empty hands");
    }

    @Test
    void emptyLecternAndVines() {
        final Block block = block(OWN);
        Mockito.when(block.getType()).thenReturn(Material.LECTERN);
        final Lectern lectern = Mockito.mock(Lectern.class);
        final CaveVinesPlant vines = Mockito.mock(CaveVinesPlant.class);
        for (BlockData data : List.of(lectern, vines)) {
            Mockito.when(block.getBlockData()).thenReturn(data);
            final PlayerInteractEvent event = new PlayerInteractEvent(stranger, Action.RIGHT_CLICK_BLOCK, null, block, BlockFace.UP, EquipmentSlot.HAND);
            actions.onPlayerInteract(event);
            assertEquals(Event.Result.ALLOW, event.useInteractedBlock());
        }
    }

    private Event.Result clickWith(EquipmentSlot slot, Material type, Material main, Material off) {
        final Block block = block(OWN);
        Mockito.when(block.getType()).thenReturn(type);
        Mockito.when(block.getBlockData()).thenReturn(Mockito.mock(Lectern.class));
        final ItemStack mainItem = item(main), offItem = item(off);
        Mockito.when(visitor.getInventory().getItemInMainHand()).thenReturn(mainItem);
        Mockito.when(visitor.getInventory().getItemInOffHand()).thenReturn(offItem);
        final PlayerInteractEvent event = new PlayerInteractEvent(visitor, Action.RIGHT_CLICK_BLOCK,
                slot == EquipmentSlot.HAND ? mainItem : offItem, block, BlockFace.UP, slot);
        actions.onPlayerInteract(event);
        return event.useInteractedBlock();
    }

    @Test
    void theHandThatClicksDecides() {
        for (Material type : List.of(Material.SUSPICIOUS_SAND, Material.LECTERN, Material.VAULT)) {
            final Material tool = type == Material.LECTERN ? Material.WRITTEN_BOOK
                    : type == Material.VAULT ? Material.TRIAL_KEY : Material.BRUSH;
            final PlayerFlag flag = type == Material.SUSPICIOUS_SAND ? PlayerFlag.BREAK_BLOCKS : PlayerFlag.CONTAINERS;
            flags(visitor, PlayerFlag.GENERAL_INTERACTION);
            assertEquals(Event.Result.DENY, clickWith(EquipmentSlot.OFF_HAND, type, Material.STICK, tool), type + " off hand");
            assertEquals(Event.Result.DENY, clickWith(EquipmentSlot.HAND, type, tool, Material.STICK), type + " main hand");
            assertEquals(Event.Result.ALLOW, clickWith(EquipmentSlot.HAND, type, Material.STICK, tool), type + " the other hand");
            flags(visitor, flag);
            assertEquals(Event.Result.ALLOW, clickWith(EquipmentSlot.OFF_HAND, type, Material.STICK, tool));
        }
    }

    @Test
    void dragonEggLeftClick() {
        for (Player player : List.of(owner, friend, op)) {
            assertEquals(ALLOWED, click(player, Action.LEFT_CLICK_BLOCK, OWN, Material.DRAGON_EGG, null, null));
        }
        assertEquals(REFUSED, click(visitor, Action.LEFT_CLICK_BLOCK, OWN, Material.DRAGON_EGG, null, null));
        assertEquals(REFUSED, click(stranger, Action.LEFT_CLICK_BLOCK, LOST, Material.DRAGON_EGG, null, null));
        assertEquals(ALLOWED, click(stranger, Action.LEFT_CLICK_BLOCK, FREE, Material.DRAGON_EGG, null, null));
        flags(visitor, PlayerFlag.BREAK_BLOCKS);
        assertEquals(ALLOWED, click(visitor, Action.LEFT_CLICK_BLOCK, OWN, Material.DRAGON_EGG, null, null));
    }

    private Event.Result use(Player player, Material hand, Event.Result block, Event.Result item, Action action) {
        Mockito.when(player.getLocation()).thenAnswer(call -> at(OWN));
        final PlayerInteractEvent event = new PlayerInteractEvent(player, action, item(hand), block(OWN), BlockFace.UP, EquipmentSlot.HAND);
        event.setUseInteractedBlock(block);
        event.setUseItemInHand(item);
        actions.onPlayerPlaceSpawnEgg(event);
        actions.onPlayerInteractThrowThrowable(event);
        return event.useItemInHand();
    }

    @Test
    void itemsAreStillCheckedWhenOnlyTheBlockWasRefused() {
        for (Material hand : List.of(Material.ENDER_PEARL, Material.SPLASH_POTION, Material.COW_SPAWN_EGG)) {
            for (Event.Result block : List.of(Event.Result.ALLOW, Event.Result.DENY)) {
                assertEquals(Event.Result.DENY, use(visitor, hand, block, Event.Result.DEFAULT, Action.RIGHT_CLICK_BLOCK), hand.name());
                assertEquals(Event.Result.DEFAULT, use(owner, hand, block, Event.Result.DEFAULT, Action.RIGHT_CLICK_BLOCK), hand.name());
                assertEquals(Event.Result.DEFAULT, use(friend, hand, block, Event.Result.DEFAULT, Action.RIGHT_CLICK_BLOCK), hand.name());
            }
        }
        messages.clearInvocations();
        use(stranger, Material.ENDER_PEARL, Event.Result.DENY, Event.Result.DENY, Action.RIGHT_CLICK_BLOCK);
        messages.verifyNoInteractions();
    }

    private boolean egg(Player player, Action action, Block clicked, BlockFace face, Material hand) {
        final PlayerInteractEvent event = new PlayerInteractEvent(player, action, item(hand), clicked, face, EquipmentSlot.HAND);
        event.setUseItemInHand(Event.Result.DEFAULT);
        actions.onPlayerPlaceSpawnEgg(event);
        return event.useItemInHand() != Event.Result.DENY;
    }

    @Test
    void spawnEggsAreJudgedWhereTheMobAppears() {
        final Material hand = Material.COW_SPAWN_EGG;
        final Block outside = edge(SECOND);
        assertTrue(egg(stranger, Action.RIGHT_CLICK_BLOCK, block(NEIGHBOUR), BlockFace.UP, hand));
        assertFalse(egg(owner, Action.RIGHT_CLICK_BLOCK, outside, BlockFace.EAST, hand), "the next block is the neighbour's");
        assertTrue(egg(owner, Action.RIGHT_CLICK_BLOCK, outside, BlockFace.WEST, hand));
        assertFalse(egg(stranger, Action.RIGHT_CLICK_BLOCK, outside, BlockFace.EAST, hand), "the clicked block is not his");
        assertTrue(egg(stranger, Action.RIGHT_CLICK_BLOCK, outside, BlockFace.EAST, Material.STICK));
        // water is clicked as air
        for (Player player : List.of(owner, stranger)) {
            Mockito.when(player.getLocation()).thenAnswer(call -> at(FREE));
            final org.bukkit.attribute.AttributeInstance reach = Mockito.mock(org.bukkit.attribute.AttributeInstance.class);
            Mockito.when(reach.getValue()).thenReturn(7.0);
            Mockito.when(player.getAttribute(org.bukkit.attribute.Attribute.BLOCK_INTERACTION_RANGE)).thenReturn(null, reach);
            Mockito.when(player.rayTraceBlocks(5, org.bukkit.FluidCollisionMode.SOURCE_ONLY)).thenReturn(null);
            assertTrue(egg(player, Action.RIGHT_CLICK_AIR, null, BlockFace.SELF, hand), "stands in unclaimed land");
            final org.bukkit.util.RayTraceResult water = new org.bukkit.util.RayTraceResult(new org.bukkit.util.Vector(), block(OWN), BlockFace.UP);
            Mockito.when(player.rayTraceBlocks(7, org.bukkit.FluidCollisionMode.SOURCE_ONLY)).thenReturn(water);
            assertEquals(player == owner, egg(player, Action.RIGHT_CLICK_AIR, null, BlockFace.SELF, hand), "looks at water in the claim");
            assertTrue(egg(player, Action.RIGHT_CLICK_AIR, null, BlockFace.SELF, Material.STICK));
            Mockito.when(player.rayTraceBlocks(7, org.bukkit.FluidCollisionMode.SOURCE_ONLY)).thenReturn(null);
            Mockito.when(player.getLocation()).thenAnswer(call -> at(OWN));
            assertEquals(player == owner, egg(player, Action.RIGHT_CLICK_AIR, null, BlockFace.SELF, hand), "stands in the claim");
        }
        assertTrue(egg(stranger, Action.LEFT_CLICK_BLOCK, block(OWN), BlockFace.UP, hand));
    }

    private boolean place(Player player, int land) {
        final Boat boat = entity(Boat.class, land);
        final EntityPlaceEvent event = event(EntityPlaceEvent.class);
        Mockito.when(event.getEntity()).thenReturn(boat);
        Mockito.when(event.getPlayer()).thenReturn(player);
        actions.onEntityPlace(event);
        return !event.isCancelled();
    }

    @Test
    void placedEntities() {
        for (Player player : List.of(owner, friend, op)) assertTrue(place(player, OWN));
        for (Player player : List.of(visitor, stranger)) assertFalse(place(player, OWN));
        assertTrue(place(owner, SECOND));
        assertFalse(place(owner, NEIGHBOUR));
        assertFalse(place(stranger, LOST));
        assertTrue(place(stranger, FREE));
        assertTrue(place(null, OWN), "no player");
        flags(visitor, PlayerFlag.PLACE_BLOCKS);
        assertTrue(place(visitor, OWN));
    }

    // ---- fishing rods, arrows on switches, pearls and chorus ----

    private boolean pull(Player player, Class<? extends Entity> type, int land, PlayerFishEvent.State state) {
        final Entity caught = entity(type, land);
        final PlayerFishEvent event = event(PlayerFishEvent.class);
        Mockito.when(event.getPlayer()).thenReturn(player);
        Mockito.when(event.getCaught()).thenReturn(caught);
        Mockito.when(event.getState()).thenReturn(state);
        actions.onPlayerCatchEntity(event);
        return !event.isCancelled();
    }

    @TestFactory
    List<DynamicTest> fishingRods() {
        final Map<Class<? extends Entity>, PlayerFlag> flags = Map.of(Boat.class, PlayerFlag.VEHICLES,
                Minecart.class, PlayerFlag.VEHICLES, Horse.class, PlayerFlag.VEHICLES,
                ArmorStand.class, PlayerFlag.ARMOR_STANDS, Player.class, PlayerFlag.PVP,
                Item.class, PlayerFlag.PICKUP_ITEMS, Cow.class, PlayerFlag.INTERACT_ENTITIES,
                Villager.class, PlayerFlag.INTERACT_ENTITIES);
        return flags.entrySet().stream().map(e -> DynamicTest.dynamicTest(e.getKey().getSimpleName(), () -> {
            final PlayerFishEvent.State state = PlayerFishEvent.State.CAUGHT_ENTITY;
            for (Player player : List.of(owner, friend, op)) assertTrue(pull(player, e.getKey(), OWN, state));
            for (Player player : List.of(visitor, stranger)) assertFalse(pull(player, e.getKey(), OWN, state));
            assertTrue(pull(owner, e.getKey(), SECOND, state));
            assertTrue(pull(stranger, e.getKey(), FREE, state));
            assertFalse(pull(stranger, e.getKey(), LOST, state));
            assertTrue(pull(stranger, e.getKey(), OWN, PlayerFishEvent.State.CAUGHT_FISH));
            flags(visitor, e.getValue());
            assertTrue(pull(visitor, e.getKey(), OWN, state));
            final List<PlayerFlag> others = new ArrayList<>(List.of(PlayerFlag.values()));
            others.remove(e.getValue());
            flags(visitor, others.toArray(PlayerFlag[]::new));
            assertFalse(pull(visitor, e.getKey(), OWN, state));
            flags(visitor);
        })).toList();
    }

    private boolean shoot(Player shooter, Material type, int land) {
        final Block block = block(land);
        Mockito.when(block.getType()).thenReturn(type);
        final Arrow arrow = entity(Arrow.class, land);
        Mockito.when(arrow.getShooter()).thenReturn(shooter);
        final EntityInteractEvent event = event(EntityInteractEvent.class);
        Mockito.when(event.getEntity()).thenReturn(arrow);
        Mockito.when(event.getBlock()).thenReturn(block);
        actions.onProjectilePressesBlock(event);
        return !event.isCancelled();
    }

    @Test
    void arrowsOnSwitches() {
        final Map<Material, PlayerFlag> flags = Map.of(Material.OAK_BUTTON, PlayerFlag.BUTTONS,
                Material.OAK_PRESSURE_PLATE, PlayerFlag.PRESSURE_PLATES,
                Material.LIGHT_WEIGHTED_PRESSURE_PLATE, PlayerFlag.PRESSURE_PLATES,
                Material.TRIPWIRE, PlayerFlag.TRIGGER_TRIPWIRE);
        flags.forEach((type, flag) -> {
            for (Player player : List.of(owner, friend, op)) assertTrue(shoot(player, type, OWN));
            for (Player player : List.of(visitor, stranger)) assertFalse(shoot(player, type, OWN), type.name());
            assertTrue(shoot(owner, type, SECOND));
            assertTrue(shoot(stranger, type, FREE));
            assertFalse(shoot(stranger, type, LOST));
            assertTrue(shoot(null, type, OWN), "nobody shot it");
            flags(visitor, flag);
            assertTrue(shoot(visitor, type, OWN));
            flags(visitor);
            assertTrue(shoot(stranger, Material.STONE, OWN), "other blocks");
        });
    }

    private boolean presses(Entity entity) {
        final Block block = block(OWN);
        Mockito.when(block.getType()).thenReturn(Material.OAK_PRESSURE_PLATE);
        final EntityInteractEvent event = event(EntityInteractEvent.class);
        Mockito.when(event.getEntity()).thenReturn(entity);
        Mockito.when(event.getBlock()).thenReturn(block);
        actions.onProjectilePressesBlock(event);
        return !event.isCancelled();
    }

    @Test
    void whoeverIsBehindTheEntityPresses() {
        for (Player player : List.of(owner, friend, op, visitor, stranger)) {
            final boolean may = player == owner || player == friend || player == op;
            final Horse horse = entity(Horse.class, OWN);
            Mockito.when(horse.getPassengers()).thenReturn(List.of(player));
            assertEquals(may, presses(horse), "rides it");
            final Camel camel = entity(Camel.class, OWN);
            final Cow first = entity(Cow.class, OWN);
            Mockito.when(camel.getPassengers()).thenReturn(List.of(first, horse));
            assertEquals(may, presses(camel), "rides what rides it");
            final Cow cow = entity(Cow.class, OWN);
            Mockito.when(cow.getLeashHolder()).thenReturn(player);
            assertTrue(presses(cow), "leads nothing");
            Mockito.when(cow.isLeashed()).thenReturn(true);
            assertEquals(may, presses(cow), "leads it");
            final Item item = entity(Item.class, OWN);
            final UUID id = player.getUniqueId();
            Mockito.when(item.getThrower()).thenReturn(id);
            assertEquals(may, presses(item), "threw it");
        }
        final Item item = entity(Item.class, OWN);
        assertTrue(presses(item), "a dispenser threw it");
        Mockito.when(item.getThrower()).thenReturn(new UUID(7, 7));
        assertTrue(presses(item), "its thrower is gone");
        final Cow cow = entity(Cow.class, OWN);
        assertTrue(presses(cow), "walks by itself");
        Mockito.when(cow.isLeashed()).thenReturn(true);
        final LeashHitch knot = entity(LeashHitch.class, OWN);
        Mockito.when(cow.getLeashHolder()).thenReturn(knot);
        assertTrue(presses(cow), "tied to a fence");
    }

    private boolean teleport(Player player, int from, int to, PlayerTeleportEvent.TeleportCause cause) {
        final PlayerTeleportEvent event = new PlayerTeleportEvent(player, at(from), to < 0 ? null : at(to), cause);
        actions.onPlayerTeleportIntoClaim(event);
        return !event.isCancelled();
    }

    @Test
    void pearlsAndChorus() {
        for (var cause : List.of(PlayerTeleportEvent.TeleportCause.ENDER_PEARL, PlayerTeleportEvent.TeleportCause.CONSUMABLE_EFFECT)) {
            for (Player player : List.of(owner, friend, op)) assertTrue(teleport(player, FREE, OWN, cause));
            for (Player player : List.of(visitor, stranger)) assertFalse(teleport(player, FREE, OWN, cause));
            assertFalse(teleport(stranger, NEIGHBOUR, SECOND, cause), "from his own land into another");
            assertFalse(teleport(stranger, FREE, LOST, cause));
            assertTrue(teleport(stranger, FREE, FREE2, cause));
            assertTrue(teleport(stranger, OWN, FREE, cause), "out of a claim");
            assertTrue(teleport(stranger, FREE, NEIGHBOUR, cause), "home");
            assertFalse(teleport(visitor, OWN, SECOND, cause), "inside the land of one owner");
            assertFalse(teleport(visitor, OWN, OWN, cause), "into a locked room of the same land");
            assertTrue(teleport(friend, OWN, OWN, cause));
            assertTrue(teleport(stranger, FREE, -1, cause));
            flags(visitor, PlayerFlag.TELEPORT);
            assertTrue(teleport(visitor, FREE, OWN, cause));
            flags(visitor);
        }
        assertTrue(teleport(stranger, FREE, OWN, PlayerTeleportEvent.TeleportCause.PLUGIN));
        assertTrue(teleport(stranger, FREE, OWN, PlayerTeleportEvent.TeleportCause.COMMAND));
    }

    @Test
    void itemsAreCheckedThoughTheBlockWasRefused() throws Exception {
        for (String name : List.of("onPlayerPlaceSpawnEgg", "onPlayerInteractThrowThrowable")) {
            assertFalse(PlayerActionHandler.class.getMethod(name, PlayerInteractEvent.class)
                    .getAnnotation(org.bukkit.event.EventHandler.class).ignoreCancelled(), name);
        }
    }

    @Test
    void nobodyPlacesAsBefore() {
        for (int land : new int[]{OWN, LOST, FREE}) assertTrue(place(null, land));
    }

    @Test
    void theRulesOfUnclaimedLandStayWhereTheyWere() {
        final FlagsFile flags = Resources.get(ResourceType.Flags);
        Mockito.when(flags.isWildernessFlagsEnabled()).thenReturn(true);
        Mockito.when(flags.getWorldPlayerFlags(Mockito.anyString())).thenReturn(0L);
        assertTrue(place(stranger, FREE));
        assertTrue(pull(stranger, Cow.class, FREE, PlayerFishEvent.State.CAUGHT_ENTITY));
        assertTrue(teleport(stranger, OWN, FREE, PlayerTeleportEvent.TeleportCause.ENDER_PEARL));
    }
}
