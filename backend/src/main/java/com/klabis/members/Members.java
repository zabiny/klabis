package com.klabis.members;

import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@PrimaryPort
public interface Members {

    Optional<MemberDto> findById(MemberId memberId);

    boolean exists(MemberId memberId);

    boolean isMinor(MemberId memberId);

    Map<MemberId, MemberDto> findByIds(Collection<MemberId> memberIds);

    Map<MemberId, MemberDto> findAllActive();

    /**
     * Returns the IDs of all members, including suspended ones.
     * <p>
     * Suspended members are intentionally included: a reactivated member without a fee level choice
     * would otherwise be able to register for events without penalty. Including them in sanction
     * detection ensures the admin must perform an emergency assignment after reactivation.
     */
    Set<MemberId> findAllIds();

    /**
     * Members who belonged to the club at some point of the range: registered on or before its end and either
     * active now or suspended on or after its start (only the last suspension is known).
     */
    Map<MemberId, MemberDto> findActiveBetween(LocalDate from, LocalDate to);

    Map<MemberId, MemberDto> findActiveByIds(Collection<MemberId> memberIds);

    Map<MemberId, LocalDate> birthDatesOf(Collection<MemberId> memberIds);

    Map<MemberId, MemberAccommodationDto> findAccommodationDataByIds(Collection<MemberId> memberIds);

    /**
     * Telephone to reach each member on: a minor without an own number shows the legal guardian's. Members
     * with no telephone at all are absent from the result.
     */
    Map<MemberId, String> findEffectiveTelephonesByIds(Collection<MemberId> memberIds);

    Optional<MemberDto> findByRegistrationNumber(String registrationNumber);

    /**
     * Active members as select options, sorted by prompt in Czech order, without the excluded ones.
     */
    List<MemberOption> activeMemberOptionsExcluding(Collection<MemberId> excluded);

    record MemberOption(MemberId memberId, String prompt) {
    }
}
