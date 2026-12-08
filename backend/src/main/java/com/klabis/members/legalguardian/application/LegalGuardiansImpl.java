package com.klabis.members.legalguardian.application;

import com.klabis.common.users.UserId;
import com.klabis.members.LegalGuardianContactDto;
import com.klabis.members.LegalGuardianDto;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberId;
import com.klabis.members.legalguardian.domain.LegalGuardianRepository;
import com.klabis.members.legalguardiangroup.application.LegalGuardianGroupPort;
import org.jmolecules.ddd.annotation.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
class LegalGuardiansImpl implements LegalGuardians {

    private final LegalGuardianRepository legalGuardianRepository;

    private final LegalGuardianGroupPort legalGuardianGroupPort;
    private final GuardianContactResolver guardianContactResolver;

    LegalGuardiansImpl(LegalGuardianRepository legalGuardianRepository, LegalGuardianGroupPort legalGuardianGroupPort,
                       GuardianContactResolver guardianContactResolver) {
        this.legalGuardianRepository = legalGuardianRepository;
        this.legalGuardianGroupPort = legalGuardianGroupPort;
        this.guardianContactResolver = guardianContactResolver;
    }

    @Transactional(readOnly = true)
    @Override
    public List<LegalGuardianContactDto> guardiansOf(MemberId minor) {
        Set<UserId> guardians = legalGuardianGroupPort.guardiansOf(minor);
        if (guardians.isEmpty()) {
            return List.of();
        }
        return guardianContactResolver.resolve(guardians).stream()
                .map(contact -> new LegalGuardianContactDto(contact.userId(), contact.firstName(),
                        contact.lastName(), contact.email()))
                .toList();
    }

    @Transactional(readOnly = true)
    @Override
    public Set<MemberId> wardsOf(UserId guardian) {
        return legalGuardianGroupPort.wardsOf(guardian);
    }

    @Transactional(readOnly = true)
    @Override
    public Optional<LegalGuardianDto> findById(UserId userId) {
        return legalGuardianRepository.findById(userId).map(guardian -> new LegalGuardianDto(
                guardian.getId().uuid(), guardian.getFirstName(), guardian.getLastName(),
                guardian.getEmail().value(),
                LocalDateTime.ofInstant(guardian.getLastModifiedAt(), ZoneId.of("Europe/Prague"))));
    }
}
