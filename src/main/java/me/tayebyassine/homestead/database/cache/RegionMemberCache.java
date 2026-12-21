package me.tayebyassine.homestead.database.cache;

import me.tayebyassine.homestead.models.RegionMember;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Members by identifier, with an index by region. The index may hold more than the cache while a
 * member is added, moved or removed, so every lookup also checks the member itself.
 */
public final class RegionMemberCache extends AbstractCache<RegionMember> {

    private final ConcurrentHashMap<Long, Map<Long, RegionMember>> regions = new ConcurrentHashMap<>();

    /* Returns the ID. */
    @Override
    protected long getId(RegionMember model) {
        return model.getUniqueId();
    }

    /**
     * Get the members of a region, without scanning the members of the others.
     *
     * @param regionId the region ID
     * @return a new list of its members
     */
    public List<RegionMember> getByRegion(long regionId) {
        List<RegionMember> members = new ArrayList<>();

        for (RegionMember member : regions.getOrDefault(regionId, Map.of()).values()) {
            if (isIn(member, regionId)) {
                members.add(member);
            }
        }

        return members;
    }

    /**
     * Check whether a player is a member of a region.
     *
     * @param regionId the region ID
     * @param playerId the player UUID
     * @return {@code true} if the player is a member
     */
    public boolean isMember(long regionId, UUID playerId) {
        for (RegionMember member : regions.getOrDefault(regionId, Map.of()).values()) {
            if (member.getPlayerId().equals(playerId) && isIn(member, regionId)) {
                return true;
            }
        }

        return false;
    }

    /* Checks whether the member is in the region. */
    private boolean isIn(RegionMember member, long regionId) {
        return member.getRegionId() == regionId && get(member.getUniqueId()) == member;
    }

    /**
     * List a member under a region, if the member is cached.
     *
     * @param member   the member
     * @param regionId the region ID
     */
    public void index(RegionMember member, long regionId) {
        if (get(member.getUniqueId()) == member) {
            addToIndex(member, regionId);
        }
    }

    /* Adds the member to the index. */
    private void addToIndex(RegionMember member, long regionId) {
        regions.compute(regionId, (id, members) -> {
            if (members == null) {
                members = new ConcurrentHashMap<>();
            }
            members.put(member.getUniqueId(), member);
            return members;
        });
    }

    /**
     * Take a member out of the list of a region it is no longer in.
     *
     * @param member   the member
     * @param regionId the region ID
     */
    public void removeFromIndex(RegionMember member, long regionId) {
        regions.computeIfPresent(regionId, (id, members) -> {
            if (!isIn(member, regionId)) {
                members.remove(member.getUniqueId(), member);
            }
            return members.isEmpty() ? null : members;
        });
    }

    /* Stores the member. */
    @Override
    public RegionMember put(Long id, RegionMember member) {
        // Before, so that it is never missing; after, in case it was moved meanwhile.
        addToIndex(member, member.getRegionId());
        RegionMember old = super.put(id, member);
        addToIndex(member, member.getRegionId());

        if (old != null && old != member) {
            removeFromIndex(old, old.getRegionId());
        }

        return old;
    }

    /* Stores the member if absent. */
    @Override
    public RegionMember putIfAbsent(Long id, RegionMember member) {
        addToIndex(member, member.getRegionId());
        RegionMember old = super.putIfAbsent(id, member);
        addToIndex(member, member.getRegionId());

        if (old != null && old != member) {
            removeFromIndex(member, member.getRegionId());
        }

        return old;
    }

    /* Removes the member. */
    @Override
    public RegionMember remove(Object id) {
        RegionMember old = super.remove(id);

        if (old != null) {
            removeFromIndex(old, old.getRegionId());
        }

        return old;
    }

    /* Clears all entries. */
    @Override
    public void clear() {
        // The index first: an entry too many is ignored, a missing one would hide a member added meanwhile.
        regions.clear();
        super.clear();
    }
}
