package me.tayebyassine.homestead.storage;

import org.bukkit.inventory.ItemStack;

import java.io.*;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Thread-safe, in-memory representation of a land's shared storage. Items are stored by slot index
 * and serialized to a Base64-encoded string for persistence.
 */
public final class SharedStorage {

    private final long landId;
    private final int size;
    private final Map<Integer, ItemStack> items;
    private final Object lock;

    // Nothing is put into it or taken out of it anymore.
    private boolean closed;
    private boolean complete = true;

    /**
     * Creates a new storage with the given capacity.
     *
     * @param landId ID of the land.
     * @param size Storage size.
     */
    public SharedStorage(long landId, int size) {
        this.landId = landId;
        this.size = size;
        this.items = new HashMap<>();
        this.lock = new Object();
    }

    /**
     * Deserialise a storage from its Base64-encoded representation.
     * Returns what could be read if the data is corrupt; see {@link #isComplete()}.
     *
     * @param landId ID of the land.
     * @param data Base64-encoded storage data.
     * @return Storage from its Base64-encoded representation. Returns what could be read if the data is corrupt; see {@link #isComplete()}.
     */
    public static SharedStorage deserialize(long landId, String data) {
        SharedStorage storage = createEmpty(landId);
        try {
            final ByteArrayInputStream inputStream = new ByteArrayInputStream(Base64.getDecoder().decode(data));
            final DataInputStream dataInput = new DataInputStream(inputStream);
            final int size = dataInput.readInt();
            final int itemCount = dataInput.readInt();
            if (size <= 0 || size > 1080 || itemCount < 0 || itemCount > 1080) {
                throw new IllegalArgumentException("Invalid storage size or item count");
            }
            storage = new SharedStorage(landId, size);
            for (int i = 0; i < itemCount; i++) {
                final int slot = dataInput.readInt();
                final int itemBytesLen = dataInput.readInt();
                if (itemBytesLen <= 0 || itemBytesLen > dataInput.available()) {
                    throw new IllegalArgumentException("Invalid item length");
                }
                final byte[] itemBytes = new byte[itemBytesLen];
                dataInput.readFully(itemBytes);
                try {
                    final ItemStack item = ItemStack.deserializeBytes(itemBytes);
                    if (item != null && !item.getType().isAir()) {
                        storage.items.put(slot, item);
                    }
                } catch (Exception | LinkageError e) {
                    storage.complete = false;
                }
            }
            dataInput.close();
            return storage;
        } catch (IOException | RuntimeException e) {
            storage.complete = false;
            return storage;
        }
    }

    /**
     * Creates an empty storage with the default size of 54 slots.
     *
     * @param landId ID of the land.
     * @return Empty storage with the default size of 54 slots.
     */
    public static SharedStorage createEmpty(long landId) {
        return new SharedStorage(landId, 54);
    }

    /**
     * Whether everything in the data could be read.
     *
     * @return {@code false} if something is missing.
     */
    boolean isComplete() {
        return complete;
    }

    /**
     * Ends the storage: from now on nothing is put into it or taken out of it.
     *
     * @return What it contained.
     */
    Map<Integer, ItemStack> close() {
        synchronized (lock) {
            closed = true;
            return getAllItems();
        }
    }

    /**
     * Ends the storage if nothing is in it.
     *
     * @return {@code false} if it contains something.
     */
    boolean closeIfEmpty() {
        synchronized (lock) {
            if (!items.isEmpty()) return false;

            closed = true;
            return true;
        }
    }

    /**
     * Take items out of a slot.
     *
     * @param slot Inventory slot index.
     * @param amount Maximum number of items.
     * @return What was taken, or {@code null} if nothing was there.
     */
    public ItemStack take(int slot, int amount) {
        synchronized (lock) {
            final ItemStack stored = items.get(slot);
            if (closed || stored == null || amount <= 0) return null;

            final ItemStack taken = stored.clone();
            taken.setAmount(Math.min(amount, stored.getAmount()));

            if (taken.getAmount() == stored.getAmount()) {
                items.remove(slot);
            } else {
                stored.setAmount(stored.getAmount() - taken.getAmount());
            }
            return taken;
        }
    }

    /**
     * Take the smaller half of what is in a slot, or the only item.
     *
     * @param slot Inventory slot index.
     * @return What was taken, or {@code null} if nothing was there.
     */
    public ItemStack takeHalf(int slot) {
        synchronized (lock) {
            final ItemStack stored = items.get(slot);
            return stored == null ? null : take(slot, Math.max(1, stored.getAmount() / 2));
        }
    }

    /**
     * Put items into a slot that is empty or contains the same item.
     *
     * @param slot Inventory slot index.
     * @param item Item to place.
     * @param amount Maximum number of items.
     * @return How many of them are in the storage now.
     */
    public int put(int slot, ItemStack item, int amount) {
        synchronized (lock) {
            if (closed || slot < 0 || slot >= size || item == null || item.getType().isAir()) return 0;

            final ItemStack stored = items.get(slot);
            if (stored != null && !stored.isSimilar(item)) return 0;

            final int before = stored == null ? 0 : stored.getAmount();
            final int added = Math.min(Math.min(amount, item.getAmount()), item.getMaxStackSize() - before);
            if (added <= 0) return 0;

            final ItemStack now = item.clone();
            now.setAmount(before + added);
            items.put(slot, now);
            return added;
        }
    }

    /**
     * Replace what is in a slot, if it is still what the caller saw there.
     *
     * @param slot Inventory slot index.
     * @param expected What was seen, or {@code null} for nothing.
     * @param item New item, or {@code null} for nothing.
     * @return {@code false} if nothing was changed.
     */
    public boolean swap(int slot, ItemStack expected, ItemStack item) {
        synchronized (lock) {
            if (closed || slot < 0 || slot >= size || !Objects.equals(items.get(slot), expected)) return false;

            if (item == null || item.getType().isAir()) {
                items.remove(slot);
            } else {
                items.put(slot, item.clone());
            }
            return true;
        }
    }

    /**
     * Serialize the storage to a Base64-encoded string for persistence.
     *
     * @return Serialized Storage to a Base64-encoded string for persistence.
     */
    public String serialize() {
        synchronized (lock) {
            try {
                final ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                final DataOutputStream dataOutput = new DataOutputStream(outputStream);
                dataOutput.writeInt(size);
                dataOutput.writeInt(items.size());
                for (Map.Entry<Integer, ItemStack> entry : items.entrySet()) {
                    dataOutput.writeInt(entry.getKey());
                    final byte[] itemBytes = entry.getValue().serializeAsBytes();
                    dataOutput.writeInt(itemBytes.length);
                    dataOutput.write(itemBytes);
                }
                dataOutput.close();
                return Base64.getEncoder().encodeToString(outputStream.toByteArray());
            } catch (IOException e) {
                throw new RuntimeException("Failed to serialize storage", e);
            }
        }
    }

    /**
     * Returns the unique land ID that owns this storage.
     *
     * @return Unique land ID that owns this storage.
     */
    public long getLandId() {
        return landId;
    }

    /**
     * Returns the inventory size of this storage.
     *
     * @return Inventory size of this storage.
     */
    public int getSize() {
        return size;
    }

    /**
     * Returns a clone of the item in the given slot.
     *
     * @param slot Inventory slot index.
     * @return Clone of the item in the given slot.
     */
    public ItemStack getItem(int slot) {
        synchronized (lock) {
            final ItemStack item = items.get(slot);
            return item != null ? item.clone() : null;
        }
    }

    /**
     * Returns a snapshot of all items in this storage.
     *
     * @return Snapshot of all items in this storage.
     */
    public Map<Integer, ItemStack> getAllItems() {
        synchronized (lock) {
            final Map<Integer, ItemStack> copy = new HashMap<>();
            for (Map.Entry<Integer, ItemStack> entry : items.entrySet()) {
                copy.put(entry.getKey(), entry.getValue().clone());
            }
            return copy;
        }
    }

    /**
     * Sets the item in the given slot, replacing any existing item.
     *
     * @param slot Inventory slot index.
     * @param item Item to place.
     */
    public void setItem(int slot, ItemStack item) {
        synchronized (lock) {
            if (closed) return;

            if (item == null || item.getType().isAir()) {
                items.remove(slot);
            } else {
                items.put(slot, item.clone());
            }
        }
    }

    /**
     * Take (remove and return) the item in the given slot.
     *
     * @param slot Inventory slot index.
     * @return Item that was taken, or {@code null} if the slot was empty.
     */
    public ItemStack takeItem(int slot) {
        synchronized (lock) {
            final ItemStack item = closed ? null : items.remove(slot);
            return item != null ? item.clone() : null;
        }
    }

    /**
     * Place an item into the given slot, removing it if air or {@code null}.
     *
     * @param slot Inventory slot index.
     * @param item Item to place.
     */
    public void placeItem(int slot, ItemStack item) {
        synchronized (lock) {
            if (closed) return;

            if (item == null || item.getType().isAir()) {
                items.remove(slot);
            } else {
                items.put(slot, item.clone());
            }
        }
    }

    /**
     * Atomically swap the item in the given slot with a new item.
     *
     * @param slot Inventory slot index.
     * @param newItem New item.
     * @return Item that was previously in the slot, or {@code null} if it was empty.
     */
    public ItemStack swapItem(int slot, ItemStack newItem) {
        synchronized (lock) {
            if (closed) return newItem;

            final ItemStack old = items.get(slot);
            if (newItem == null || newItem.getType().isAir()) {
                items.remove(slot);
            } else {
                items.put(slot, newItem.clone());
            }
            return old != null ? old.clone() : null;
        }
    }
}
