package me.tayebyassine.homestead.database.cache;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

/* Base cache backed by a map keyed by ID. */
public abstract class AbstractCache<V> extends ConcurrentHashMap<Long, V> implements Cache<Long, V> {
    /* Returns the ID. */
    protected abstract long getId(V item);

    /* Returns all entries. */
    @Override
    public List<V> getAll() {
        return new ArrayList<>(this.values());
    }

    /* Stores all entries. */
    @Override
    public void putAll(List<V> items) {
        for (V item : items) {
            putOrUpdate(item);
        }
    }

    /* Stores or updates the entry. */
    @Override
    public void putOrUpdate(V item) {
        this.put(getId(item), item);
    }

    /* Returns the latency. */
    @Override
    public long getLatency() {
        final long before = System.currentTimeMillis();
        this.getAll();
        return System.currentTimeMillis() - before;
    }

    /**
     * Store an item again after it changed. An item that was removed stays removed.
     *
     * @param item Changed item.
     */
    public void update(V item) {
        this.replace(getId(item), item, item);
    }
}
