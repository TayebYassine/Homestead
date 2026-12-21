package me.tayebyassine.homestead.database.cache;

import java.util.List;

/* Common interface for caches. */
public interface Cache<K, V> {
    /* Returns all entries. */
    List<V> getAll();

    /* Stores all entries. */
    void putAll(List<V> items);

    /* Stores or updates the entry. */
    void putOrUpdate(V item);

    /* Returns the latency. */
    long getLatency();
}
