package me.tayebyassine.homestead.database.cache;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;

public abstract class AbstractCache<V> extends ConcurrentHashMap<Long, V> implements Cache<Long, V> {
    protected abstract long getId(V item);

    @Override
    public List<V> getAll() {
        return new ArrayList<>(this.values());
    }

    @Override
    public void putAll(List<V> items) {
        for (V item : items) {
            putOrUpdate(item);
        }
    }

    @Override
    public void putOrUpdate(V item) {
        this.put(getId(item), item);
    }

    @Override
    public long getLatency() {
        long before = System.currentTimeMillis();
        this.getAll();
        return System.currentTimeMillis() - before;
    }

    /**
     * Store an item again after it changed. An item that was removed stays removed.
     *
     * @param item the changed item
     */
    public void update(V item) {
        this.replace(getId(item), item, item);
    }
}
