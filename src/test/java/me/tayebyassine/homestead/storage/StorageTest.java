package me.tayebyassine.homestead.storage;

import me.tayebyassine.homestead.Fixture;
import me.tayebyassine.homestead.Homestead;
import me.tayebyassine.homestead.gui.InventoryManager;
import me.tayebyassine.homestead.gui.helpers.MenuButtons;
import me.tayebyassine.homestead.gui.helpers.MenuTitles;
import me.tayebyassine.homestead.logs.Logger;
import me.tayebyassine.homestead.database.models.Land;
import me.tayebyassine.homestead.utility.chat.ColorTranslator;
import me.tayebyassine.homestead.utility.chat.Messages;
import org.bukkit.Material;
import org.bukkit.Server;
import org.bukkit.entity.Player;
import org.bukkit.event.inventory.ClickType;
import org.bukkit.event.inventory.InventoryAction;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.inventory.InventoryDragEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.PlayerInventory;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.MockedStatic;
import org.mockito.Mockito;

import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.FileDescriptor;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

/** Items of a storage are neither made nor lost, whoever clicks at the same time. */
class StorageTest {

    private static final int SIZE = 9;

    @TempDir(cleanup = CleanupMode.NEVER)
    Path folder;
    private final List<MockedStatic<?>> statics = new ArrayList<>();
    private Server server;
    private Land land;

    /** An item without a server: kind, amount, at most 64. */
    static final class Item extends ItemStack {
        private final int kind;
        private int amount;

        Item(int kind, int amount) {
            this.kind = kind;
            this.amount = amount;
        }

        @Override
        public Material getType() {
            return kind == 0 ? Material.AIR : Material.STONE;
        }

        @Override
        public int getAmount() {
            return amount;
        }

        @Override
        public void setAmount(int amount) {
            this.amount = amount;
        }

        @Override
        public int getMaxStackSize() {
            return 64;
        }

        @Override
        public boolean isSimilar(ItemStack other) {
            return other instanceof Item item && item.kind == kind;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Item item && item.kind == kind && item.amount == amount;
        }

        @Override
        public int hashCode() {
            return kind;
        }

        @Override
        public ItemStack clone() {
            return new Item(kind, amount);
        }

        @Override
        public byte[] serializeAsBytes() {
            if (kind == 666) throw new IllegalStateException("test");
            return new byte[]{(byte) kind, (byte) amount};
        }

        @Override
        public String toString() {
            return amount + "x" + kind;
        }
    }

    private static Item item(int kind, int amount) {
        return new Item(kind, amount);
    }

    private <T> MockedStatic<T> fake(Class<T> type) {
        final MockedStatic<T> mock = Mockito.mockStatic(type);
        statics.add(mock);
        return mock;
    }

    @BeforeEach
    void start() throws Exception {
        server = Fixture.reset();
        Mockito.when(Homestead.getInstance().getDataFolder()).thenReturn(folder.toFile());
        Mockito.doAnswer(call -> {
            call.getArgument(0, Runnable.class).run();
            return null;
        }).when(Homestead.getInstance()).runAsyncTask(Mockito.any());
        storages().clear();
        StorageManager.init();
        land = new Land(10, "r", new UUID(1, 1), 1);
        Homestead.LAND_CACHE.putOrUpdate(land);
        fake(ColorTranslator.class);
        fake(InventoryManager.class);
        fake(MenuTitles.class).when(() -> MenuTitles.getTitle(Mockito.any())).thenReturn("t");
        fake(MenuButtons.class);
    }

    @AfterEach
    void stop() throws Exception {
        statics.forEach(MockedStatic::close);
        StorageManager.closeAllMenus(10);
        final Field config = StorageManager.class.getDeclaredField("storageConfig");
        config.setAccessible(true);
        config.set(null, null);
        storages().clear();
    }

    @SuppressWarnings("unchecked")
    private static Map<Long, SharedStorage> storages() throws Exception {
        final Field all = StorageManager.class.getDeclaredField("STORAGES");
        all.setAccessible(true);
        return (Map<Long, SharedStorage>) all.get(null);
    }

    /** A player with an inventory, a cursor and the open window. */
    private final class Viewer {
        final Player player = Mockito.mock(Player.class, Mockito.withSettings().stubOnly().defaultAnswer(Mockito.RETURNS_DEEP_STUBS));
        final ItemStack[] own = new ItemStack[36];
        final ItemStack[] window = new ItemStack[SIZE];
        final Inventory top = Mockito.mock(Inventory.class, Mockito.withSettings().stubOnly());
        final List<ItemStack> dropped = new ArrayList<>();
        ItemStack cursor;
        ItemStack offhand;
        StorageMenu menu;

        Viewer(int id) {
            Mockito.when(player.getUniqueId()).thenReturn(new UUID(1, id));
            Mockito.when(player.isOnline()).thenReturn(true);
            final PlayerInventory inventory = Mockito.mock(PlayerInventory.class, Mockito.withSettings().stubOnly());
            final org.bukkit.World world = Mockito.mock(org.bukkit.World.class, Mockito.withSettings().stubOnly());
            final org.bukkit.inventory.InventoryView view = Mockito.mock(org.bukkit.inventory.InventoryView.class, Mockito.withSettings().stubOnly());
            Mockito.when(player.getInventory()).thenReturn(inventory);
            Mockito.when(player.getWorld()).thenReturn(world);
            Mockito.when(player.getOpenInventory()).thenReturn(view);
            Mockito.when(view.getTopInventory()).thenReturn(top);
            Mockito.doAnswer(call -> {
                cursor = call.getArgument(0);
                return null;
            }).when(player).setItemOnCursor(Mockito.any());
            Mockito.when(world.dropItemNaturally(Mockito.any(), Mockito.any())).thenAnswer(call -> {
                dropped.add(call.getArgument(1));
                return null;
            });
            Mockito.when(inventory.getItem(Mockito.anyInt())).thenAnswer(call -> own[call.<Integer>getArgument(0)]);
            Mockito.doAnswer(call -> own[call.<Integer>getArgument(0)] = call.getArgument(1)).when(inventory).setItem(Mockito.anyInt(), Mockito.any());
            Mockito.when(inventory.getItemInOffHand()).thenAnswer(call -> offhand);
            Mockito.doAnswer(call -> offhand = call.getArgument(0)).when(inventory).setItemInOffHand(Mockito.any());
            Mockito.when(inventory.addItem(Mockito.any())).thenAnswer(call -> {
                final ItemStack given = ((ItemStack[]) call.getRawArguments()[0])[0].clone();
                for (int i = 0; i < own.length && given.getAmount() > 0; i++) {
                    final int has = own[i] == null ? 0 : own[i].getAmount();
                    if (own[i] != null && !own[i].isSimilar(given)) continue;
                    final int added = Math.min(64 - has, given.getAmount());
                    if (added <= 0) continue;
                    own[i] = given.clone();
                    own[i].setAmount(has + added);
                    given.setAmount(given.getAmount() - added);
                }
                final HashMap<Integer, ItemStack> rest = new HashMap<>();
                if (given.getAmount() > 0) rest.put(0, given);
                return rest;
            });
            Mockito.when(top.getSize()).thenReturn(SIZE);
            Mockito.when(top.getItem(Mockito.anyInt())).thenAnswer(call -> window[call.<Integer>getArgument(0)]);
            Mockito.doAnswer(call -> window[call.<Integer>getArgument(0)] = call.getArgument(1)).when(top).setItem(Mockito.anyInt(), Mockito.any());
        }

        Viewer open() {
            Mockito.doReturn(top).when(server).createInventory(Mockito.isNull(), Mockito.anyInt(), Mockito.<String>any());
            menu = new StorageMenu(player, 10, "t", SIZE);
            return this;
        }

        InventoryClickEvent click(ClickType type, int slot) {
            return click(type, slot, 0);
        }

        InventoryClickEvent click(ClickType type, int slot, int button) {
            final InventoryClickEvent event = Mockito.mock(InventoryClickEvent.class);
            final boolean[] cancelled = {false};
            Mockito.when(event.getWhoClicked()).thenReturn(player);
            Mockito.when(event.getInventory()).thenReturn(top);
            Mockito.when(event.getClick()).thenReturn(type);
            Mockito.when(event.getAction()).thenReturn(type == ClickType.DOUBLE_CLICK ? InventoryAction.COLLECT_TO_CURSOR : InventoryAction.UNKNOWN);
            Mockito.when(event.getRawSlot()).thenReturn(slot);
            Mockito.when(event.getSlot()).thenReturn(slot < SIZE ? slot : slot - SIZE);
            final ItemStack current = slot < 0 ? null : slot < SIZE ? window[slot] : own[slot - SIZE];
            Mockito.when(event.getCurrentItem()).thenReturn(current);
            Mockito.when(event.getHotbarButton()).thenReturn(button);
            final ItemStack now = cursor;
            Mockito.when(event.getCursor()).thenReturn(now);
            Mockito.doAnswer(call -> {
                cancelled[0] = call.getArgument(0);
                return null;
            }).when(event).setCancelled(Mockito.anyBoolean());
            Mockito.when(event.isCancelled()).thenAnswer(call -> cancelled[0]);
            menu.onInventoryClick(event);
            return event;
        }

        /** Spreads what is on the cursor over the slots, as the server does: one each or equal parts. */
        InventoryDragEvent drag(int each, int... slots) {
            final InventoryDragEvent event = Mockito.mock(InventoryDragEvent.class);
            final Map<Integer, ItemStack> shown = new HashMap<>();
            final ItemStack[] left = {cursor.clone()};
            final boolean[] cancelled = {false};
            for (int slot : slots) {
                final ItemStack before = slot < SIZE ? window[slot] : own[slot - SIZE];
                final int has = before == null ? 0 : before.getAmount();
                final int added = Math.min(each, 64 - has);
                final ItemStack after = cursor.clone();
                after.setAmount(has + added);
                shown.put(slot, after);
                left[0].setAmount(left[0].getAmount() - added);
            }
            final ItemStack old = cursor;
            if (left[0].getAmount() == 0) left[0] = null;
            Mockito.when(event.getWhoClicked()).thenReturn(player);
            Mockito.when(event.getInventory()).thenReturn(top);
            Mockito.when(event.getNewItems()).thenReturn(Collections.unmodifiableMap(shown));
            Mockito.when(event.getRawSlots()).thenReturn(shown.keySet());
            Mockito.when(event.getOldCursor()).thenReturn(old);
            Mockito.when(event.getCursor()).thenAnswer(call -> left[0]);
            Mockito.doAnswer(call -> left[0] = call.getArgument(0)).when(event).setCursor(Mockito.any());
            Mockito.doAnswer(call -> {
                cancelled[0] = call.getArgument(0);
                return null;
            }).when(event).setCancelled(Mockito.anyBoolean());
            final List<Runnable> later = new ArrayList<>();
            Mockito.doAnswer(call -> {
                later.add(call.getArgument(1));
                return null;
            }).when(Homestead.getInstance()).runPlayerTask(Mockito.any(), Mockito.any());
            menu.onInventoryDrag(event);
            if (cancelled[0]) {
                cursor = old;
            } else {
                cursor = left[0];
                shown.forEach((slot, after) -> {
                    if (slot < SIZE) window[slot] = after;
                    else own[slot - SIZE] = after;
                });
            }
            later.forEach(Runnable::run);
            Mockito.doAnswer(call -> {
                call.getArgument(1, Runnable.class).run();
                return null;
            }).when(Homestead.getInstance()).runPlayerTask(Mockito.any(), Mockito.any());
            return event;
        }

        int has() {
            int sum = cursor == null ? 0 : cursor.getAmount();
            if (offhand != null) sum += offhand.getAmount();
            for (ItemStack item : own) if (item != null) sum += item.getAmount();
            for (ItemStack item : dropped) sum += item.getAmount();
            return sum;
        }

        int has(int kind) {
            final List<ItemStack> all = new ArrayList<>(Arrays.asList(own));
            all.add(cursor);
            all.add(offhand);
            all.addAll(dropped);
            return all.stream().filter(item -> item instanceof Item one && one.kind == kind).mapToInt(ItemStack::getAmount).sum();
        }
    }

    private static int has(SharedStorage storage, int kind) {
        return storage.getAllItems().values().stream().filter(item -> ((Item) item).kind == kind).mapToInt(ItemStack::getAmount).sum();
    }

    // ---- one player ----

    @Test
    void theCursorIsWhatThePlayerHolds() {
        final SharedStorage storage = StorageManager.createStorage(10, SIZE);
        storage.setItem(0, item(1, 10));
        final Viewer viewer = new Viewer(1).open();
        viewer.click(ClickType.LEFT, 0);
        assertEquals(item(1, 10), viewer.cursor);
        assertNull(viewer.window[0]);
        // Put down in the own inventory, which is not the storage's business.
        viewer.own[3] = viewer.cursor;
        viewer.cursor = null;
        viewer.click(ClickType.RIGHT, 5);
        viewer.click(ClickType.DOUBLE_CLICK, 5);
        viewer.click(ClickType.SHIFT_LEFT, 6);
        assertNull(viewer.cursor);
        assertEquals(10, viewer.has());
    }

    @Test
    void everyClickMovesWhatItSays() {
        final SharedStorage storage = StorageManager.createStorage(10, SIZE);
        final Viewer viewer = new Viewer(1).open();
        viewer.cursor = item(1, 10);
        viewer.click(ClickType.RIGHT, 0);
        assertEquals(item(1, 9), viewer.cursor);
        assertEquals(item(1, 1), storage.getItem(0));
        viewer.click(ClickType.LEFT, 0);
        assertNull(viewer.cursor);
        assertEquals(item(1, 10), storage.getItem(0));
        assertEquals(item(1, 10), viewer.window[0]);
        viewer.click(ClickType.RIGHT, 0);
        assertEquals(item(1, 5), viewer.cursor);
        viewer.cursor = item(1, 62);
        viewer.click(ClickType.LEFT, 0);
        assertEquals(item(1, 3), viewer.cursor, "not more than a stack");
        assertEquals(item(1, 64), storage.getItem(0));
        viewer.click(ClickType.LEFT, 0);
        assertEquals(item(1, 3), viewer.cursor);
        viewer.click(ClickType.RIGHT, 0);
        assertEquals(item(1, 3), viewer.cursor);

        // Another item: swapped with the left, refused with the right button.
        final ItemStack refused = item(2, 7);
        viewer.cursor = refused;
        viewer.click(ClickType.RIGHT, 0);
        assertSame(refused, viewer.cursor, "the cursor is not even set again");
        viewer.click(ClickType.LEFT, 0);
        assertEquals(item(1, 64), viewer.cursor);
        assertEquals(item(2, 7), storage.getItem(0));

        viewer.cursor = null;
        viewer.click(ClickType.SHIFT_LEFT, 0);
        assertEquals(item(2, 7), viewer.own[0]);
        assertNull(storage.getItem(0));
        assertTrue(viewer.click(ClickType.SHIFT_LEFT, SIZE).isCancelled());
        assertNull(viewer.own[0]);
        assertEquals(item(2, 7), storage.getItem(0));

        viewer.click(ClickType.DROP, 0);
        assertEquals(List.of(item(2, 1)), viewer.dropped);
        viewer.click(ClickType.CONTROL_DROP, 0);
        assertEquals(List.of(item(2, 1), item(2, 6)), viewer.dropped);
        assertNull(storage.getItem(0));
        assertNull(viewer.window[0]);

        viewer.own[4] = item(3, 8);
        viewer.click(ClickType.NUMBER_KEY, 0, 4);
        assertEquals(item(3, 8), storage.getItem(0));
        assertNull(viewer.own[4]);
        viewer.offhand = item(4, 9);
        viewer.click(ClickType.SWAP_OFFHAND, 0);
        assertEquals(item(4, 9), storage.getItem(0));
        assertEquals(item(3, 8), viewer.offhand);

        // Only one item: the right button takes it.
        storage.setItem(0, item(5, 1));
        viewer.click(ClickType.RIGHT, 0);
        assertEquals(item(5, 1), viewer.cursor);
        assertNull(storage.getItem(0));
    }

    @Test
    void aFullInventoryLeavesTheRestInTheStorage() {
        final SharedStorage storage = StorageManager.createStorage(10, SIZE);
        storage.setItem(0, item(1, 30));
        final Viewer viewer = new Viewer(1).open();
        Arrays.setAll(viewer.own, i -> item(9, 64));
        viewer.own[7] = item(1, 50);
        viewer.click(ClickType.SHIFT_LEFT, 0);
        assertEquals(item(1, 64), viewer.own[7]);
        assertEquals(item(1, 16), storage.getItem(0));
        assertEquals(item(1, 16), viewer.window[0]);
        assertTrue(viewer.dropped.isEmpty());

        // Another player put something else there meanwhile: nothing is lost.
        viewer.own[7] = item(1, 60);
        final PlayerInventory inventory = viewer.player.getInventory();
        Mockito.doAnswer(call -> {
            storage.put(0, item(2, 5), 5);
            return new HashMap<>(Map.of(0, item(1, 12)));
        }).when(inventory).addItem(Mockito.any());
        viewer.click(ClickType.SHIFT_LEFT, 0);
        assertEquals(List.of(item(1, 12)), viewer.dropped);
        assertEquals(item(2, 5), storage.getItem(0));
    }

    @Test
    void aShiftClickFillsStacksFirst() {
        final SharedStorage storage = StorageManager.createStorage(10, SIZE);
        storage.setItem(5, item(1, 60));
        final Viewer viewer = new Viewer(1).open();
        viewer.menu.addItem(0, item(8, 1), (player, event) -> { });
        viewer.own[2] = item(1, 10);
        viewer.click(ClickType.SHIFT_RIGHT, SIZE + 2);
        assertEquals(item(1, 64), storage.getItem(5));
        assertNull(storage.getItem(0), "a button");
        assertEquals(item(1, 6), storage.getItem(1));
        assertNull(viewer.own[2]);
        for (int i = 1; i < SIZE; i++) storage.setItem(i, item(2, 64));
        viewer.own[2] = item(1, 10);
        viewer.click(ClickType.SHIFT_RIGHT, SIZE + 2);
        assertEquals(item(1, 10), viewer.own[2]);
        // Other clicks in the own inventory are left to the server, except the one that collects from the window.
        assertFalse(viewer.click(ClickType.LEFT, SIZE + 2).isCancelled());
        assertTrue(viewer.click(ClickType.DOUBLE_CLICK, SIZE + 2).isCancelled());
        assertTrue(viewer.click(ClickType.MIDDLE, 1).isCancelled());
        assertTrue(viewer.click(ClickType.LEFT, 1).isCancelled());
        assertTrue(viewer.click(ClickType.LEFT, 0).isCancelled());
        assertTrue(viewer.click(ClickType.LEFT, -999).isCancelled());
    }

    @Test
    void aDragIsDividedOnce() {
        final SharedStorage storage = StorageManager.createStorage(10, SIZE);
        final Viewer viewer = new Viewer(1).open();
        viewer.cursor = item(1, 10);
        viewer.drag(4, 0, SIZE + 1);
        assertEquals(item(1, 2), viewer.cursor);
        assertEquals(item(1, 4), storage.getItem(0));
        assertEquals(item(1, 4), viewer.own[1]);
        viewer.drag(1, 0, 1);
        assertNull(viewer.cursor);
        assertEquals(item(1, 5), storage.getItem(0));
        assertEquals(item(1, 1), storage.getItem(1));

        // Another player changed what the window showed.
        viewer.cursor = item(1, 6);
        storage.setItem(2, item(1, 62));
        storage.setItem(3, item(2, 1));
        viewer.window[2] = null;
        viewer.window[3] = null;
        viewer.drag(3, 2, 3);
        assertEquals(item(1, 64), storage.getItem(2));
        assertEquals(item(2, 1), storage.getItem(3));
        assertEquals(item(1, 4), viewer.cursor);
        assertEquals(item(1, 64), viewer.window[2], "the window shows the storage");
        assertEquals(item(2, 1), viewer.window[3]);

        viewer.menu.addItem(8, item(8, 1), (player, event) -> { });
        viewer.drag(1, 8, 4);
        assertEquals(item(1, 4), viewer.cursor);
        assertNull(storage.getItem(4));
        // Not the storage's business.
        Mockito.verify(viewer.drag(1, SIZE + 1), Mockito.never()).setCancelled(true);
        assertEquals(item(1, 3), viewer.cursor);
    }

    // ---- two players ----

    @Test
    void twoPlayersKeepTheSum() throws Exception {
        final SharedStorage storage = StorageManager.createStorage(10, SIZE);
        Mockito.doReturn(null).when(Homestead.getInstance()).runAsyncTask(Mockito.any());
        final Viewer[] viewers = {new Viewer(1).open(), new Viewer(2).open()};
        // The window of a player is changed on his thread, between two of his clicks.
        final Map<Player, Queue<Runnable>> tasks = new HashMap<>();
        for (Viewer viewer : viewers) tasks.put(viewer.player, new java.util.concurrent.ConcurrentLinkedQueue<>());
        Mockito.doAnswer(call -> {
            tasks.get(call.<Player>getArgument(0)).add(call.getArgument(1));
            return null;
        }).when(Homestead.getInstance()).runPlayerTask(Mockito.any(), Mockito.any());
        for (int kind = 1; kind <= 2; kind++) {
            for (Viewer viewer : viewers) for (int i = 0; i < 3; i++) viewer.own[kind * 4 + i] = item(kind, 40);
            storage.setItem(kind, item(kind, 33));
        }
        final int[] before = new int[3];
        for (int kind = 1; kind <= 2; kind++) before[kind] = viewers[0].has(kind) + viewers[1].has(kind) + has(storage, kind);
        final ClickType[] types = {ClickType.LEFT, ClickType.RIGHT, ClickType.SHIFT_LEFT, ClickType.NUMBER_KEY, ClickType.SWAP_OFFHAND, ClickType.LEFT, ClickType.DROP};
        final AtomicReference<Throwable> error = new AtomicReference<>();
        final CountDownLatch start = new CountDownLatch(1);
        final Thread[] threads = new Thread[2];
        for (int t = 0; t < 2; t++) {
            final Viewer viewer = viewers[t];
            final Random random = new Random(t);
            threads[t] = new Thread(() -> {
                try {
                    start.await();
                    for (int i = 0; i < 5000; i++) {
                        for (Runnable task = tasks.get(viewer.player).poll(); task != null; task = tasks.get(viewer.player).poll()) task.run();
                        // What was thrown away is picked up again.
                        for (ItemStack item : viewer.dropped) {
                            for (int slot = 0; slot < viewer.own.length; slot++) {
                                if (viewer.own[slot] == null) {
                                    viewer.own[slot] = item;
                                    break;
                                }
                                if (viewer.own[slot].isSimilar(item) && viewer.own[slot].getAmount() + item.getAmount() <= 64) {
                                    viewer.own[slot].setAmount(viewer.own[slot].getAmount() + item.getAmount());
                                    break;
                                }
                            }
                        }
                        viewer.dropped.clear();
                        int kind = random.nextInt(6);
                        if (kind == 0) viewer.click(ClickType.SHIFT_LEFT, SIZE + random.nextInt(36));
                        else if (kind == 1 && viewer.cursor != null && viewer.cursor.getAmount() >= 2) {
                            final int one = random.nextInt(2);
                            final int two = 2 + random.nextInt(2);
                            boolean fits = true;
                            for (int slot : new int[]{one, two}) {
                                fits &= viewer.window[slot] == null || viewer.window[slot].isSimilar(viewer.cursor) && viewer.window[slot].getAmount() < 64;
                            }
                            if (fits) dragOfThread(viewer, one, two);
                        } else viewer.click(types[random.nextInt(types.length)], random.nextInt(4), random.nextInt(9));
                    }
                } catch (Throwable e) {
                    error.compareAndSet(null, e);
                }
            });
            threads[t].setDaemon(true);
            threads[t].start();
        }
        start.countDown();
        for (Thread thread : threads) {
            thread.join(120_000);
            assertFalse(thread.isAlive());
        }
        if (error.get() != null) throw new AssertionError(error.get());
        for (int kind = 1; kind <= 2; kind++) {
            assertEquals(before[kind], viewers[0].has(kind) + viewers[1].has(kind) + has(storage, kind), "kind " + kind);
        }
        for (ItemStack item : storage.getAllItems().values()) assertTrue(item.getAmount() >= 1 && item.getAmount() <= 64, item.toString());
    }

    /** As {@link Viewer#drag}, without changing the server of the other thread. */
    private void dragOfThread(Viewer viewer, int one, int two) {
        final ItemStack[] left = {viewer.cursor.clone()};
        final Map<Integer, ItemStack> shown = new HashMap<>();
        for (int slot : new int[]{one, two}) {
            final ItemStack after = viewer.cursor.clone();
            final ItemStack before = viewer.window[slot];
            after.setAmount(1 + (before == null ? 0 : before.getAmount()));
            shown.put(slot, after);
        }
        left[0].setAmount(left[0].getAmount() - 2);
        if (left[0].getAmount() == 0) left[0] = null;
        final ItemStack old = viewer.cursor;
        final InventoryDragEvent event = Mockito.mock(InventoryDragEvent.class);
        Mockito.when(event.getWhoClicked()).thenReturn(viewer.player);
        Mockito.when(event.getInventory()).thenReturn(viewer.top);
        Mockito.when(event.getNewItems()).thenReturn(shown);
        Mockito.when(event.getOldCursor()).thenReturn(old);
        Mockito.when(event.getCursor()).thenAnswer(call -> left[0]);
        Mockito.doAnswer(call -> left[0] = call.getArgument(0)).when(event).setCursor(Mockito.any());
        viewer.menu.onInventoryDrag(event);
        viewer.cursor = left[0];
    }

    @Test
    void anOperationSaysWhatItDid() {
        SharedStorage storage = new SharedStorage(1, SIZE);
        assertEquals(10, storage.put(0, item(1, 10), 50));
        assertEquals(0, storage.put(0, item(2, 10), 10));
        assertEquals(0, storage.put(SIZE, item(1, 1), 1));
        assertEquals(0, storage.put(-1, item(1, 1), 1));
        assertEquals(0, storage.put(1, null, 1));
        assertEquals(0, storage.put(1, item(1, 1), 0));
        assertNull(storage.getItem(1));
        assertEquals(0, storage.put(1, item(0, 1), 1), "air");
        assertTrue(storage.swap(1, null, item(0, 1)));
        assertNull(storage.getItem(1), "air is nothing");
        assertFalse(storage.swap(0, null, item(2, 1)));
        assertFalse(storage.swap(0, item(1, 9), item(2, 1)));
        assertFalse(storage.swap(SIZE, null, item(2, 1)));
        assertTrue(storage.swap(0, item(1, 10), item(2, 1)));
        assertTrue(storage.swap(1, null, item(1, 3)));
        assertTrue(storage.swap(0, item(2, 1), null));
        assertNull(storage.getItem(0));
        assertNull(storage.take(0, 1));
        assertNull(storage.takeHalf(0));
        assertNull(storage.take(1, 0));
        assertEquals(item(1, 2), storage.take(1, 2));
        assertEquals(item(1, 1), storage.take(1, 2));
        assertNull(storage.take(1, 2));
        assertTrue(storage.closeIfEmpty());
        assertEquals(0, storage.put(0, item(1, 1), 1), "an empty storage that is closed takes nothing");

        storage = new SharedStorage(1, SIZE);
        storage.setItem(0, item(1, 10));
        assertFalse(storage.closeIfEmpty());
        assertEquals(item(1, 5), storage.takeHalf(0));
        assertEquals(Map.of(0, item(1, 5)), storage.close());
        assertEquals(0, storage.put(0, item(1, 1), 1));
        assertNull(storage.take(0, 1));
        assertNull(storage.takeItem(0));
        assertFalse(storage.swap(0, item(1, 5), null));
        assertEquals(item(3, 3), storage.swapItem(0, item(3, 3)));
        storage.setItem(0, null);
        storage.placeItem(0, item(3, 3));
        assertEquals(item(1, 5), storage.getItem(0));
    }

    // ---- one storage, saved and deleted ----

    @Test
    void theFirstStorageStays() {
        final SharedStorage first = StorageManager.createStorage(10, SIZE);
        first.setItem(0, item(1, 1));
        assertSame(first, StorageManager.createStorage(10, 54));
        assertSame(first, StorageManager.getStorage(10));
    }

    @Test
    void aDeletedStorageStaysDeleted() {
        final SharedStorage storage = StorageManager.createStorage(10, SIZE);
        storage.setItem(0, item(1, 5));
        final Viewer viewer = new Viewer(1).open();
        StorageManager.deleteStorage(10);
        assertFalse(StorageManager.hasStorage(10));
        assertFalse(viewer.menu.isValid());
        // The window is still open for a moment.
        viewer.cursor = item(2, 4);
        viewer.click(ClickType.LEFT, 3);
        assertEquals(item(2, 4), viewer.cursor);
        viewer.cursor = null;
        assertNull(storage.take(0, 5));
        StorageManager.updateSlot(10, 0);
        StorageManager.saveStorage(10);
        StorageManager.saveAll();
        assertFalse(StorageManager.hasStorage(10));
        assertFalse(stored().contains("10"));

        // Asked for again, it is another one.
        assertNotSame(storage, StorageManager.getStorage(10));
        assertTrue(StorageManager.getStorage(10).getAllItems().isEmpty());
    }

    private Set<String> stored() {
        final org.bukkit.configuration.ConfigurationSection section = org.bukkit.configuration.file.YamlConfiguration
                .loadConfiguration(folder.resolve("storages.yml").toFile()).getConfigurationSection("storages");
        return section == null ? Set.of() : section.getKeys(false);
    }

    private static Object lock(String name) throws Exception {
        final Field field = StorageManager.class.getDeclaredField(name);
        field.setAccessible(true);
        return field.get(null);
    }

    @Test
    void askingForAStorageWaitsForItsDeletion() throws Exception {
        final Object lock = lock("SAVE_LOCK");
        for (Runnable task : List.<Runnable>of(() -> StorageManager.getStorage(10), () -> StorageManager.createStorage(10, SIZE),
                () -> StorageManager.deleteStorage(10), () -> StorageManager.deleteStorageIfEmpty(10), () -> StorageManager.isUnreadable(10),
                () -> StorageManager.replaceStorage(10, new SharedStorage(10, SIZE)))) {
            StorageManager.createStorage(10, SIZE);
            final SharedStorage before = StorageManager.getExistingStorage(10);
            final Thread thread = new Thread(task);
            synchronized (lock) {
                thread.start();
                thread.join(150);
                assertTrue(thread.isAlive(), "did not wait");
                assertSame(before, StorageManager.getExistingStorage(10));
            }
            thread.join(10_000);
            assertFalse(thread.isAlive());
        }
    }

    @Test
    void onlyAnEmptyStorageIsDeletedByAMerge() {
        assertTrue(StorageManager.deleteStorageIfEmpty(10), "none");
        final SharedStorage storage = StorageManager.createStorage(10, SIZE);
        storage.setItem(0, item(1, 5));
        assertFalse(StorageManager.deleteStorageIfEmpty(10));
        assertSame(storage, StorageManager.getStorage(10));
        assertEquals(1, storage.put(0, item(1, 1), 1));
        storage.take(0, 64);
        assertTrue(StorageManager.deleteStorageIfEmpty(10));
        assertFalse(StorageManager.hasStorage(10));
        assertEquals(0, storage.put(0, item(1, 1), 1));
    }

    @Test
    void aReplacedStorageTakesNothingAnymore() {
        final SharedStorage storage = StorageManager.createStorage(10, SIZE);
        storage.setItem(0, item(1, 5));
        final Viewer viewer = new Viewer(1).open();
        assertTrue(LandStorage.upgradeStorage(land, 18));
        assertFalse(viewer.menu.isValid());
        assertEquals(item(1, 5), StorageManager.getStorage(10).getItem(0));
        assertEquals(18, StorageManager.getStorage(10).getSize());
        assertNull(storage.take(0, 5));
        assertFalse(LandStorage.upgradeStorage(land, 18));

        final SharedStorage upgraded = StorageManager.getStorage(10);
        StorageManager.replaceStorage(10, new SharedStorage(10, SIZE));
        assertEquals(0, storage.put(1, item(1, 1), 1));
        assertEquals(0, upgraded.put(1, item(1, 1), 1), "the replaced one takes nothing either");
    }

    @Test
    void aWindowIsNotOpenedForADeletedLand() {
        fake(Messages.class);
        final Player player = new Viewer(1).player;
        Mockito.when(player.hasPermission(Mockito.anyString())).thenReturn(true);
        Mockito.when(player.isOp()).thenReturn(true);
        Homestead.LAND_CACHE.remove(10L);
        LandStorage.openStorage(land, player);
        assertFalse(StorageManager.hasStorage(10));
    }

    @Test
    void aStorageThatCannotBeSavedIsNamedAndTheOthersAreSaved() {
        final MockedStatic<Logger> log = fake(Logger.class);
        for (long id = 1; id <= 5; id++) StorageManager.createStorage(id, SIZE).setItem(0, item(id == 3 ? 666 : 7, 5));
        StorageManager.saveAll();
        final org.bukkit.configuration.ConfigurationSection section = org.bukkit.configuration.file.YamlConfiguration
                .loadConfiguration(folder.resolve("storages.yml").toFile()).getConfigurationSection("storages");
        final String empty = new SharedStorage(3, SIZE).serialize();
        for (long id = 1; id <= 5; id++) assertEquals(id == 3, empty.equals(section.getString("" + id)), "storage " + id);
        log.verify(() -> Logger.error(Mockito.contains("land 3 ")));
        // A click in it does not throw either.
        StorageManager.saveStorage(3);
        log.verify(() -> Logger.error(Mockito.contains("land 3 ")), Mockito.times(2));
    }

    @Test
    void aClickDoesNotWaitForTheDisk() throws Exception {
        final SharedStorage storage = StorageManager.createStorage(10, SIZE);
        final CountDownLatch writing = new CountDownLatch(1);
        final CountDownLatch go = new CountDownLatch(1);
        final AtomicReference<Throwable> error = new AtomicReference<>();
        final Thread writer = new Thread(() -> {
            try (MockedStatic<StorageManager> storages = Mockito.mockStatic(StorageManager.class, Mockito.CALLS_REAL_METHODS)) {
                storages.when(() -> StorageManager.sync(Mockito.any(FileDescriptor.class))).thenAnswer(call -> {
                    writing.countDown();
                    assertTrue(go.await(20, TimeUnit.SECONDS));
                    return null;
                });
                StorageManager.saveAll();
            } catch (Throwable e) {
                error.set(e);
            }
        });
        writer.start();
        assertTrue(writing.await(20, TimeUnit.SECONDS));
        Mockito.doReturn(null).when(Homestead.getInstance()).runAsyncTask(Mockito.any());
        final Thread click = new Thread(() -> {
            storage.put(0, item(1, 1), 1);
            StorageManager.saveStorage(10);
            StorageManager.createStorage(11, SIZE);
            StorageManager.deleteStorage(11);
            StorageManager.hasStorage(12);
        });
        click.start();
        click.join(10_000);
        final boolean waited = click.isAlive();
        go.countDown();
        writer.join(20_000);
        assertFalse(waited, "waited for the disk");
        assertNull(error.get());
    }

    @Test
    void theStopWritesAtOnce() {
        StorageManager.createStorage(10, SIZE);
        Mockito.doReturn(null).when(Homestead.getInstance()).runAsyncTask(Mockito.any());
        StorageManager.deleteStorage(10);
        assertTrue(stored().contains("10"), "written by another thread");
        Mockito.when(Homestead.getInstance().isEnabled()).thenReturn(false);
        StorageManager.createStorage(11, SIZE);
        assertEquals(Set.of("11"), stored());
    }

    // ---- unreadable ----

    private static String data(byte[]... items) throws IOException {
        final ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        final DataOutputStream data = new DataOutputStream(bytes);
        data.writeInt(SIZE);
        data.writeInt(items.length);
        int slot = 0;
        for (byte[] item : items) {
            data.writeInt(slot++);
            data.writeInt(item.length);
            data.write(item);
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray());
    }

    @Test
    void whatCannotBeReadIsKeptAside() throws Exception {
        final MockedStatic<ItemStack> items = fake(ItemStack.class);
        items.when(() -> ItemStack.deserializeBytes(Mockito.any())).thenAnswer(call -> {
            final byte[] bytes = call.getArgument(0);
            if (bytes[0] == 66) throw new IllegalArgumentException("test");
            if (bytes[0] == 67) throw new NoSuchMethodError("test");
            return item(bytes[0], bytes[1]);
        });
        final MockedStatic<Messages> messages = fake(Messages.class);
        final Viewer viewer = new Viewer(1);
        Mockito.when(viewer.player.isOp()).thenReturn(true);
        Mockito.when(viewer.player.hasPermission(Mockito.anyString())).thenReturn(true);

        final String good = data(new byte[]{1, 5}, new byte[]{2, 6});
        final String cut = good.substring(0, good.length() - 8);
        final String tooLong = Base64.getEncoder().encodeToString(new byte[]{0, 0, 0, 9, 0, 0, 0, 1, 0, 0, 0, 0, 127, 127, 127, 127, 1});
        final String noLength = data(new byte[0], new byte[]{2, 6});
        final String badSize = Base64.getEncoder().encodeToString(new byte[8]);
        for (String text : List.of(good, "no base64 %", cut, tooLong, noLength, badSize, data(new byte[]{1, 5}, new byte[]{66, 1}, new byte[]{2, 6}), data(new byte[]{67, 1}))) {
            storages().clear();
            final org.bukkit.configuration.file.YamlConfiguration file = new org.bukkit.configuration.file.YamlConfiguration();
            file.set("storages.10", text);
            Files.writeString(folder.resolve("storages.yml"), file.saveToString());
            StorageManager.init();
            final SharedStorage storage = StorageManager.getStorage(10);
            final boolean readable = text.equals(good);
            assertEquals(!readable, StorageManager.isUnreadable(10), text);
            assertFalse(StorageManager.isUnreadable(11));
            messages.clearInvocations();
            Mockito.doReturn(viewer.top).when(server).createInventory(Mockito.isNull(), Mockito.anyInt(), Mockito.<String>any());
            LandStorage.openStorage(land, viewer.player);
            messages.verify(() -> Messages.send(viewer.player, "commands.storage.storage_read_error"), Mockito.times(readable ? 0 : 1));
            if (text.equals(good)) assertEquals(Map.of(0, item(1, 5), 1, item(2, 6)), storage.getAllItems());
            if (text.contains(data(new byte[]{66, 1}).substring(20))) assertEquals(2, storage.getAllItems().size());

            // What is put into it now does not overwrite the old text, also after a restart.
            storage.setItem(7, item(3, 3));
            StorageManager.saveStorage(10);
            StorageManager.closeAllMenus(10);
            storages().clear();
            StorageManager.init();
            assertEquals(item(3, 3), StorageManager.getStorage(10).getItem(7));
            final org.bukkit.configuration.ConfigurationSection aside = org.bukkit.configuration.file.YamlConfiguration
                    .loadConfiguration(folder.resolve("storages.yml").toFile()).getConfigurationSection("unreadable.10");
            if (readable) assertNull(aside);
            else assertEquals(List.of(text), new ArrayList<>(aside.getValues(false).values()));
            assertEquals(!readable, StorageManager.isUnreadable(10));
        }
    }

    @Test
    void aFileThatCannotBeReadIsKept() throws Exception {
        Files.writeString(folder.resolve("storages.yml"), "storages: [");
        StorageManager.init();
        StorageManager.createStorage(10, SIZE);
        assertEquals(Set.of("10"), stored());
        try (java.util.stream.Stream<Path> files = Files.list(folder)) {
            final Path aside = files.filter(path -> path.getFileName().toString().startsWith("storages.yml.unreadable-")).findFirst().orElseThrow();
            assertEquals("storages: [", Files.readString(aside));
        }

        // Not even that is possible: it is not overwritten.
        Files.writeString(folder.resolve("storages.yml"), "storages: [");
        storages().clear();
        assertTrue(folder.toFile().setWritable(false));
        try {
            StorageManager.init();
        } finally {
            assertTrue(folder.toFile().setWritable(true));
        }
        final SharedStorage storage = StorageManager.createStorage(10, SIZE);
        assertEquals(0, storage.put(0, item(1, 1), 1));
        assertTrue(StorageManager.isUnreadable(10));
        StorageManager.saveStorage(10);
        StorageManager.saveAll();
        StorageManager.deleteStorage(10);
        assertEquals("storages: [", Files.readString(folder.resolve("storages.yml")));
    }

    @Test
    void aWindowThatIsClosedBeforeItsTurnIsNotDrawn() {
        final SharedStorage storage = StorageManager.createStorage(10, SIZE);
        final Viewer one = new Viewer(1).open();
        final List<Runnable> later = new ArrayList<>();
        Mockito.doAnswer(call -> {
            later.add(call.getArgument(1));
            return null;
        }).when(Homestead.getInstance()).runPlayerTask(Mockito.any(), Mockito.any());
        storage.setItem(2, item(1, 4));
        StorageManager.updateSlot(10, 2);
        Mockito.when(one.player.isOnline()).thenReturn(false);
        later.forEach(Runnable::run);
        assertNull(one.window[2]);
    }

    @Test
    void otherWindowsAreChangedOnTheirOwnThreads() {
        final SharedStorage storage = StorageManager.createStorage(10, SIZE);
        final Viewer one = new Viewer(1).open();
        final Viewer two = new Viewer(2).open();
        final Set<Player> threads = new HashSet<>();
        Mockito.doAnswer(call -> {
            threads.add(call.getArgument(0));
            call.getArgument(1, Runnable.class).run();
            return null;
        }).when(Homestead.getInstance()).runPlayerTask(Mockito.any(), Mockito.any());
        storage.setItem(2, item(1, 4));
        StorageManager.updateSlot(10, 2);
        assertEquals(item(1, 4), two.window[2]);
        assertEquals(Set.of(one.player, two.player), threads);
        threads.clear();
        storage.setItem(3, item(1, 4));
        StorageManager.updateAllMenus(10);
        assertEquals(item(1, 4), one.window[3]);
        assertEquals(Set.of(one.player, two.player), threads);
        threads.clear();
        StorageManager.closeAllMenus(10);
        assertEquals(Set.of(one.player, two.player), threads);
        Mockito.verify(Homestead.getInstance(), Mockito.never()).runSyncTask(Mockito.any());
    }

    @Test
    void aClosedWindowDoesNothing() {
        final SharedStorage storage = StorageManager.createStorage(10, SIZE);
        storage.setItem(0, item(1, 1));
        final Viewer viewer = new Viewer(1).open();
        final InventoryCloseEvent event = Mockito.mock(InventoryCloseEvent.class);
        Mockito.when(event.getPlayer()).thenReturn(viewer.player);
        Mockito.when(event.getInventory()).thenReturn(viewer.top);
        viewer.menu.onInventoryClose(event);
        assertTrue(viewer.click(ClickType.LEFT, 0).isCancelled());
        assertNull(viewer.cursor);
        viewer.cursor = item(1, 2);
        Mockito.verify(viewer.drag(1, 0)).setCancelled(true);
        assertEquals(item(1, 1), storage.getItem(0));
        assertEquals(item(1, 2), viewer.cursor);
    }
}
