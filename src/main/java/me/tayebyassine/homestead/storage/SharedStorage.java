package me.tayebyassine.homestead.storage;

import org.bukkit.inventory.ItemStack;

import java.io.*;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Thread-safe, in-memory representation of a region's shared storage.
 *
 * <p>Items are stored by slot index and serialized to a Base64-encoded
 * string for persistence. All public methods are synchronized on an
 * internal lock to allow safe concurrent access.
 * </p>
 */
public final class SharedStorage {

    private final long regionId;
    private final int size;
    private final Map<Integer, ItemStack> items;
    private final Object lock;

    // Nothing is put into it or taken out of it anymore.
    private boolean closed;
    private boolean complete = true;

    /**
     * Create a new storage with the given capacity.
     *
     * @param regionId the unique region ID that owns this storage
     * @param size     the inventory size (must be a valid Bukkit size)
     */
    public SharedStorage(long regionId, int size) {
        this.regionId = regionId;
        this.size = size;
        this.items = new HashMap<>();
        this.lock = new Object();
    }

    /**
     * Deserialise a storage from its Base64-encoded representation.
     *
     * @param regionId the unique region ID
     * @param data     the Base64-encoded storage data
     * @return the deserialised storage, or what could be read of it; see {@link #isComplete()}
     */
    public static SharedStorage deserialize(long regionId, String data) {
        SharedStorage storage = createEmpty(regionId);
        try {
            ByteArrayInputStream inputStream = new ByteArrayInputStream(Base64.getDecoder().decode(data));
            DataInputStream dataInput = new DataInputStream(inputStream);
            int size = dataInput.readInt();
            int itemCount = dataInput.readInt();
            if (size <= 0 || size > 1080 || itemCount < 0 || itemCount > 1080) {
                throw new IllegalArgumentException("Invalid storage size or item count");
            }
            storage = new SharedStorage(regionId, size);
            for (int i = 0; i < itemCount; i++) {
                int slot = dataInput.readInt();
                int itemBytesLen = dataInput.readInt();
                if (itemBytesLen <= 0 || itemBytesLen > dataInput.available()) {
                    throw new IllegalArgumentException("Invalid item length");
                }
                byte[] itemBytes = new byte[itemBytesLen];
                dataInput.readFully(itemBytes);
                try {
                    ItemStack item = ItemStack.deserializeBytes(itemBytes);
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
     * Whether everything in the data could be read.
     *
     * @return {@code false} if something is missing
     */
    boolean isComplete() {
        return complete;
    }

    /**
     * Ends the storage: from now on nothing is put into it or taken out of it.
     *
     * @return what it contained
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
     * @return {@code false} if it contains something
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
     * @param slot   the slot index
     * @param amount the highest amount
     * @return what was taken, or {@code null} if nothing was there
     */
    public ItemStack take(int slot, int amount) {
        synchronized (lock) {
            ItemStack stored = items.get(slot);
            if (closed || stored == null || amount <= 0) return null;

            ItemStack taken = stored.clone();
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
     * @param slot the slot index
     * @return what was taken, or {@code null} if nothing was there
     */
    public ItemStack takeHalf(int slot) {
        synchronized (lock) {
            ItemStack stored = items.get(slot);
            return stored == null ? null : take(slot, Math.max(1, stored.getAmount() / 2));
        }
    }

    /**
     * Put items into a slot that is empty or contains the same item.
     *
     * @param slot   the slot index
     * @param item   the item
     * @param amount the highest amount
     * @return how many of them are in the storage now
     */
    public int put(int slot, ItemStack item, int amount) {
        synchronized (lock) {
            if (closed || slot < 0 || slot >= size || item == null || item.getType().isAir()) return 0;

            ItemStack stored = items.get(slot);
            if (stored != null && !stored.isSimilar(item)) return 0;

            int before = stored == null ? 0 : stored.getAmount();
            int added = Math.min(Math.min(amount, item.getAmount()), item.getMaxStackSize() - before);
            if (added <= 0) return 0;

            ItemStack now = item.clone();
            now.setAmount(before + added);
            items.put(slot, now);
            return added;
        }
    }

    /**
     * Replace what is in a slot, if it is still what the caller saw there.
     *
     * @param slot     the slot index
     * @param expected what was seen, or {@code null} for nothing
     * @param item     the new item, or {@code null} for nothing
     * @return {@code false} if nothing was changed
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
     * Create an empty storage with the default size of 54 slots.
     *
     * @param regionId the unique region ID
     * @return a new empty storage
     */
    public static SharedStorage createEmpty(long regionId) {
        return new SharedStorage(regionId, 54);
    }

    /**
     * Serialize the storage to a Base64-encoded string for persistence.
     *
     * @return the encoded storage data
     */
    public String serialize() {
        synchronized (lock) {
            try {
                ByteArrayOutputStream outputStream = new ByteArrayOutputStream();
                DataOutputStream dataOutput = new DataOutputStream(outputStream);
                dataOutput.writeInt(size);
                dataOutput.writeInt(items.size());
                for (Map.Entry<Integer, ItemStack> entry : items.entrySet()) {
                    dataOutput.writeInt(entry.getKey());
                    byte[] itemBytes = entry.getValue().serializeAsBytes();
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
     * Get the unique region ID that owns this storage.
     *
     * @return the region ID
     */
    public long getRegionId() {
        return regionId;
    }

    /**
     * Get the inventory size of this storage.
     *
     * @return the number of slots
     */
    public int getSize() {
        return size;
    }

    /**
     * Get a clone of the item in the given slot.
     *
     * @param slot the slot index
     * @return a clone of the item, or {@code null} if the slot is empty
     */
    public ItemStack getItem(int slot) {
        synchronized (lock) {
            ItemStack item = items.get(slot);
            return item != null ? item.clone() : null;
        }
    }

    /**
     * Get a snapshot of all items in this storage.
     *
     * @return a map of slot index to cloned item
     */
    public Map<Integer, ItemStack> getAllItems() {
        synchronized (lock) {
            Map<Integer, ItemStack> copy = new HashMap<>();
            for (Map.Entry<Integer, ItemStack> entry : items.entrySet()) {
                copy.put(entry.getKey(), entry.getValue().clone());
            }
            return copy;
        }
    }

    /**
     * Set the item in the given slot, replacing any existing item. Air or
     * {@code null} items are treated as removals.
     *
     * @param slot the slot index
     * @param item the item to place, or {@code null} to clear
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
     * @param slot the slot index
     * @return a clone of the removed item, or {@code null} if the slot was empty
     */
    public ItemStack takeItem(int slot) {
        synchronized (lock) {
            ItemStack item = closed ? null : items.remove(slot);
            return item != null ? item.clone() : null;
        }
    }

    /**
     * Place an item into the given slot, removing it if air or
     * {@code null}.
     *
     * @param slot the slot index
     * @param item the item to place, or {@code null} to clear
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
     * @param slot    the slot index
     * @param newItem the item to place, or {@code null} to clear
     * @return a clone of the previous item, or {@code null} if the slot was empty
     */
    public ItemStack swapItem(int slot, ItemStack newItem) {
        synchronized (lock) {
            if (closed) return newItem;

            ItemStack old = items.get(slot);
            if (newItem == null || newItem.getType().isAir()) {
                items.remove(slot);
            } else {
                items.put(slot, newItem.clone());
            }
            return old != null ? old.clone() : null;
        }
    }
}
