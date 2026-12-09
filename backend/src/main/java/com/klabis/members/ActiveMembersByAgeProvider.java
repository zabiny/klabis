package com.klabis.members;

import java.util.List;

/**
 * Port for querying active member IDs by birth year. Implemented by the members module, consumed by the groups
 * module to place existing members when a new training group is created. What age means is decided by the caller.
 */
public interface ActiveMembersByAgeProvider {

    /**
     * Returns IDs of all active members born in [fromYear, toYear] inclusive.
     */
    List<MemberId> findActiveMemberIdsBornBetween(int fromYear, int toYear);
}
