package com.klabis.membershipfees.domain;

import org.jmolecules.architecture.hexagonal.SecondaryPort;
import com.klabis.members.MemberId;
import org.jmolecules.ddd.annotation.Repository;

@Repository
@SecondaryPort
public interface YearlyFeeChargeMarkerRepository {

    boolean existsByMemberIdAndYear(MemberId memberId, int year);

    void markCharged(MemberId memberId, int year);
}
