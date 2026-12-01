package com.klabis.members;

import com.klabis.common.users.UserId;
import org.jmolecules.architecture.hexagonal.PrimaryPort;

import java.util.List;
import java.util.Optional;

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
}
