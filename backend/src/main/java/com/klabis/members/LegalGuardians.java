package com.klabis.members;

import com.klabis.common.users.UserId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * Read access to non-member legal guardians for other modules.
 */
@PrimaryPort
public interface LegalGuardians {

    Optional<LegalGuardianDto> findById(UserId userId);

    /**
     * Guardians of the minor, whether they are members or non-member guardians; empty for an adult.
     */
    List<LegalGuardianContactDto> guardiansOf(MemberId minor);

    /**
     * Minors in the groups the user guards; empty when the user guards nobody.
     */
    Set<MemberId> wardsOf(UserId guardian);
}
