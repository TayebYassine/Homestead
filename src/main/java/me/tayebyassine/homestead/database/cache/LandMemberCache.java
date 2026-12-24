package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.database.models.LandMember;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Members by identifier, with an index by land. The index may hold more than the cache while a
 * member is added, moved or removed, so every lookup also checks the member itself.
 */
public final class LandMemberCache extends AbstractCache<LandMember> {

    private final ConcurrentHashMap<Long, Map<Long, LandMember>> lands = new ConcurrentHashMap<>();

    /* Returns the ID. */
    @Override
    protected long getId(LandMember model) {
        return model.getUniqueId();
    }

    /**
     * Get the members of a land, without scanning the members of the others.
     *
     * @param landId the land ID
     * @return a new list of its members
     */
    public List<LandMember> getByLand(long landId) {
        List<LandMember> members = new ArrayList<>();

        for (LandMember member : lands.getOrDefault(landId, Map.of()).values()) {
            if (isIn(member, landId)) {
                members.add(member);
            }
        }

        return members;
    }

    /**
     * Check whether a player is a member of a land.
     *
     * @param landId the land ID
     * @param playerId the player UUID
     * @return {@code true} if the player is a member
     */
    public boolean isMember(long landId, UUID playerId) {
        for (LandMember member : lands.getOrDefault(landId, Map.of()).values()) {
            if (member.getPlayerId().equals(playerId) && isIn(member, landId)) {
                return true;
            }
        }

        return false;
    }

    /* Checks whether the member is in the land. */
    private boolean isIn(LandMember member, long landId) {
        return member.getLandId() == landId && get(member.getUniqueId()) == member;
    }

    /**
     * List a member under a land, if the member is cached.
     *
     * @param member   the member
     * @param landId the land ID
     */
    public void index(LandMember member, long landId) {
        if (get(member.getUniqueId()) == member) {
            addToIndex(member, landId);
        }
    }

    /* Adds the member to the index. */
    private void addToIndex(LandMember member, long landId) {
        lands.compute(landId, (id, members) -> {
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
     * @param member   the member
     * @param landId the land ID
     */
    public void removeFromIndex(LandMember member, long landId) {
        lands.computeIfPresent(landId, (id, members) -> {
            if (!isIn(member, landId)) {
                members.remove(member.getUniqueId(), member);
            }
            return members.isEmpty() ? null : members;
        });
    }

    /* Stores the member. */
    @Override
    public LandMember put(Long id, LandMember member) {
        // Before, so that it is never missing; after, in case it was moved meanwhile.
        addToIndex(member, member.getLandId());
        LandMember old = super.put(id, member);
        addToIndex(member, member.getLandId());

        if (old != null && old != member) {
            removeFromIndex(old, old.getLandId());
        }

        return old;
    }

    /* Stores the member if absent. */
    @Override
    public LandMember putIfAbsent(Long id, LandMember member) {
        addToIndex(member, member.getLandId());
        LandMember old = super.putIfAbsent(id, member);
        addToIndex(member, member.getLandId());

        if (old != null && old != member) {
            removeFromIndex(member, member.getLandId());
        }

        return old;
    }

    /* Removes the member. */
    @Override
    public LandMember remove(Object id) {
        LandMember old = super.remove(id);

        if (old != null) {
            removeFromIndex(old, old.getLandId());
        }

        return old;
    }

    /* Clears all entries. */
    @Override
    public void clear() {
        // The index first: an entry too many is ignored, a missing one would hide a member added meanwhile.
        lands.clear();
        super.clear();
    }
}
