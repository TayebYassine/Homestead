package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.Member;
import org.jetbrains.annotations.NotNull;
import org.jspecify.annotations.NonNull;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Members by identifier, with an index by land. The index may hold more than the cache while a
 * member is added, moved or removed, so every lookup also checks the member itself.
 */
public final class MemberCache extends AbstractCache<Member> {
    private final ConcurrentHashMap<Long, Map<Long, Member>> cache = new ConcurrentHashMap<>();

    /* Returns the ID. */
    @Override
    protected long getId(Member model) {
        return model.getUniqueId();
    }

    /**
     * Get the members of a land, without scanning the members of the others.
     *
     * @param landId ID of the land.
     * @return A new list of its members.
     */
    public List<Member> getByLand(long landId) {
        final List<Member> members = new ArrayList<>();

        for (Member member : cache.getOrDefault(landId, Map.of()).values()) {
            if (isIn(member, landId)) {
                members.add(member);
            }
        }

        return members;
    }

    /**
     * Check whether a player is a member of a land.
     *
     * @param landId ID of the land.
     * @param playerId UUID of the player.
     * @return {@code true} if the player is a member.
     */
    public boolean isMember(long landId, UUID playerId) {
        for (Member member : cache.getOrDefault(landId, Map.of()).values()) {
            if (member.getPlayerId().equals(playerId) && isIn(member, landId)) {
                return true;
            }
        }

        return false;
    }

    /* Checks whether the member is in the land. */
    private boolean isIn(Member member, long landId) {
        return member.getLandId() == landId && get(member.getUniqueId()) == member;
    }

    /**
     * List a member under a land, if the member is cached.
     *
     * @param member Target member.
     * @param landId ID of the land.
     */
    public void index(Member member, long landId) {
        if (get(member.getUniqueId()) == member) {
            addToIndex(member, landId);
        }
    }

    /* Adds the member to the index. */
    private void addToIndex(Member member, long landId) {
        cache.compute(landId, (id, members) -> {
            if (members == null) {
                members = new ConcurrentHashMap<>();
            }
            members.put(member.getUniqueId(), member);
            return members;
        });
    }

    /**
     * Take a member out of the list of a land it is no longer in.
     *
     * @param member Target member.
     * @param landId ID of the land.
     */
    public void removeFromIndex(Member member, long landId) {
        cache.computeIfPresent(landId, (id, members) -> {
            if (!isIn(member, landId)) {
                members.remove(member.getUniqueId(), member);
            }
            return members.isEmpty() ? null : members;
        });
    }

    /* Stores the member. */
    @Override
    public Member put(@NonNull Long id, @NonNull Member member) {
        // Before, so that it is never missing; after, in case it was moved meanwhile.
        addToIndex(member, member.getLandId());
        final Member old = super.put(id, member);
        addToIndex(member, member.getLandId());

        if (old != null && old != member) {
            removeFromIndex(old, old.getLandId());
        }

        return old;
    }

    /* Stores the member if absent. */
    @Override
    public Member putIfAbsent(@NotNull Long id, @NotNull Member member) {
        addToIndex(member, member.getLandId());
        final Member old = super.putIfAbsent(id, member);
        addToIndex(member, member.getLandId());

        if (old != null && old != member) {
            removeFromIndex(member, member.getLandId());
        }

        return old;
    }

    /* Removes the member. */
    @Override
    public Member remove(@NonNull Object id) {
        final Member old = super.remove(id);

        if (old != null) {
            removeFromIndex(old, old.getLandId());
        }

        return old;
    }

    /* Clears all entries. */
    @Override
    public void clear() {
        // The index first: an entry too many is ignored, a missing one would hide a member added meanwhile.
        cache.clear();
        super.clear();
    }
}
