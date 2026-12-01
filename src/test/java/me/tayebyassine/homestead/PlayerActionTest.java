package me.tayebyassine.homestead;

import me.tayebyassine.homestead.flags.PlayerFlag;
import me.tayebyassine.homestead.listeners.protection.PlayerActionHandler;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.BlockState;
import org.bukkit.block.Crafter;
import org.bukkit.block.data.BlockData;
import org.bukkit.block.data.type.*;
import org.bukkit.entity.Boat;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityPlaceEvent;
import org.bukkit.event.player.*;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.junit.jupiter.api.*;
import org.mockito.Mockito;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/** What a player does is judged by the land of the block or entity he does it to. */
class PlayerActionTest extends LandFixture {

    private final PlayerActionHandler actions = new PlayerActionHandler();

    private boolean bucket(Player player, boolean empty, Block changed) {
        // clicked from the next land: the block next to the clicked one is never the one that changes here
        Block clicked = changed.getRelative(BlockFace.WEST).getRelative(BlockFace.WEST);
        Class<? extends PlayerBucketEvent> type = empty ? PlayerBucketEmptyEvent.class : PlayerBucketFillEvent.class;
        PlayerBucketEvent event = event(type);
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
        Block block = block(land);
        Mockito.when(block.getType()).thenReturn(type);
        BlockData blockData = data == null ? null : data(data);
        Mockito.when(block.getBlockData()).thenReturn(blockData);
        BlockState state = type == Material.CRAFTER ? Mockito.mock(Crafter.class)
                : type == Material.LECTERN ? Mockito.mock(org.bukkit.block.Lectern.class)
                : type == Material.BARRIER ? Mockito.mock(BlockState.class, Mockito.withSettings().extraInterfaces(InventoryHolder.class))
                : Mockito.mock(BlockState.class);
        Mockito.when(block.getState()).thenReturn(state);
        ItemStack item = hand == null ? null : item(hand);
        ItemStack held = item(hand == null ? Material.AIR : hand);
        ItemStack off = item(Material.AIR);
        Mockito.when(player.getInventory().getItemInMainHand()).thenReturn(held);
        Mockito.when(player.getInventory().getItemInOffHand()).thenReturn(off);
        PlayerInteractEvent event = new PlayerInteractEvent(player, action, item, block, BlockFace.UP, EquipmentSlot.HAND);
        actions.onPlayerInteract(event);
        return event.useItemInHand() == Event.Result.DENY ? REFUSED
                : event.useInteractedBlock() == Event.Result.DENY ? BLOCK_ONLY : ALLOWED;
    }

    private static ItemStack item(Material type) {
        ItemStack item = Mockito.mock(ItemStack.class);
        Mockito.when(item.getType()).thenReturn(type);
        return item;
    }

    private static BlockData data(Class<? extends BlockData> type) {
        BlockData data = Mockito.mock(type);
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
            boolean spawn = c.hand == Material.OAK_BOAT || c.hand == Material.PAINTING;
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
            List<PlayerFlag> others = new ArrayList<>(List.of(PlayerFlag.values()));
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
        Block block = block(OWN);
        Mockito.when(block.getType()).thenReturn(Material.LECTERN);
        Lectern lectern = Mockito.mock(Lectern.class);
        CaveVinesPlant vines = Mockito.mock(CaveVinesPlant.class);
        for (BlockData data : List.of(lectern, vines)) {
            Mockito.when(block.getBlockData()).thenReturn(data);
            PlayerInteractEvent event = new PlayerInteractEvent(stranger, Action.RIGHT_CLICK_BLOCK, null, block, BlockFace.UP, EquipmentSlot.HAND);
            actions.onPlayerInteract(event);
            assertEquals(Event.Result.ALLOW, event.useInteractedBlock());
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
        PlayerInteractEvent event = new PlayerInteractEvent(player, action, item(hand), block(OWN), BlockFace.UP, EquipmentSlot.HAND);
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

    private boolean place(Player player, int land) {
        Boat boat = entity(Boat.class, land);
        EntityPlaceEvent event = event(EntityPlaceEvent.class);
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
}
