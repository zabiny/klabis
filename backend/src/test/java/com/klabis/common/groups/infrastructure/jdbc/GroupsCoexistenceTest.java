package com.klabis.common.groups.infrastructure.jdbc;

import com.klabis.CleanupTestData;
import com.klabis.groups.freegroup.FreeGroupId;
import com.klabis.groups.freegroup.domain.FreeGroup;
import com.klabis.groups.freegroup.domain.FreeGroupFilter;
import com.klabis.groups.freegroup.domain.FreeGroupRepository;
import com.klabis.groups.traininggroup.PlacementKind;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.MemberId;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroup;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroupFilter;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroupRepository;
import org.jmolecules.ddd.annotation.Repository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("Groups coexistence test — type discriminator prevents cross-type leaks")
@DataJdbcTest(includeFilters = @ComponentScan.Filter(
        type = FilterType.ANNOTATION,
        value = {Repository.class}))
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@CleanupTestData
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD, statements = {
        "INSERT INTO members.members (id, registration_number, first_name, last_name, date_of_birth, nationality, gender, email, phone, street, city, postal_code, country, is_active, created_at, created_by, modified_at, modified_by, version) VALUES ('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', 'TEST001', 'Owner', 'Member', '1985-01-01', 'CZ', 'MALE', 'owner@example.com', '+420111111111', 'Street 1', 'City', '11000', 'CZ', true, CURRENT_TIMESTAMP, 'test', CURRENT_TIMESTAMP, 'test', 0)",
        "INSERT INTO members.members (id, registration_number, first_name, last_name, date_of_birth, nationality, gender, email, phone, street, city, postal_code, country, is_active, created_at, created_by, modified_at, modified_by, version) VALUES ('bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb', 'TEST002', 'Shared', 'Member', '2010-01-01', 'CZ', 'MALE', 'shared@example.com', '+420222222222', 'Street 2', 'City', '11000', 'CZ', true, CURRENT_TIMESTAMP, 'test', CURRENT_TIMESTAMP, 'test', 0)"
})
class GroupsCoexistenceTest {

    @Autowired
    private FreeGroupRepository freeGroupRepository;

    @Autowired
    private TrainingGroupRepository trainingGroupRepository;

    @Autowired
    private LegalGuardianGroupRepository legalGuardianGroupRepository;

    private static final MemberId OWNER = new MemberId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
    private static final MemberId SHARED_MEMBER = new MemberId(UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"));

    @Test
    @DisplayName("findAll with ownerOrMemberIs filter returns only FreeGroup (FREE) — not TRAINING or LEGAL_GUARDIAN rows")
    void freeGroupRepositoryFindsOnlyFreeType() {
        saveFreeGroupWithMember();
        saveTrainingGroupWithMember();
        saveLegalGuardianGroupWithMember();

        List<FreeGroup> result = freeGroupRepository.findAll(
                FreeGroupFilter.all().withOwnerOrMemberIs(SHARED_MEMBER));

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Free Group");
    }

    @Test
    @DisplayName("findOne(withMemberIs) returns only TrainingGroup (TRAINING) — not FREE or LEGAL_GUARDIAN rows")
    void trainingGroupRepositoryFindsOnlyTrainingType() {
        saveFreeGroupWithMember();
        saveTrainingGroupWithMember();
        saveLegalGuardianGroupWithMember();

        var result = trainingGroupRepository.findOne(TrainingGroupFilter.all().withMemberIs(SHARED_MEMBER));

        assertThat(result).isPresent();
        assertThat(result.get().getName()).isEqualTo("Training Group");
    }

    @Test
    @DisplayName("findOne(withMinorIs) returns only LegalGuardianGroup (LEGAL_GUARDIAN) — not FREE or TRAINING rows")
    void legalGuardianGroupRepositoryFindsOnlyLegalGuardianType() {
        saveFreeGroupWithMember();
        saveTrainingGroupWithMember();
        saveLegalGuardianGroupWithMember();

        var result = legalGuardianGroupRepository.findOne(
                LegalGuardianGroupFilter.all().withMinorIs(SHARED_MEMBER.toUserId()));

        assertThat(result).isPresent();
        assertThat(result.get().getName()).isEqualTo("Novák");
    }

    @Test
    @DisplayName("findById on FreeGroupRepository with a TrainingGroup UUID returns empty")
    void findByIdCrossTypeLookupReturnsEmpty() {
        TrainingGroup training = saveTrainingGroupWithMember();
        FreeGroupId trainingIdAsFreeLookup = new FreeGroupId(training.getId().value());

        var result = freeGroupRepository.findById(trainingIdAsFreeLookup);

        assertThat(result).isEmpty();
    }

    @Test
    @DisplayName("delete on FreeGroupRepository with a TrainingGroup UUID does not remove the TrainingGroup row")
    void deleteCrossTypeIsNoOp() {
        TrainingGroup training = saveTrainingGroupWithMember();
        FreeGroupId trainingIdAsFreeLookup = new FreeGroupId(training.getId().value());

        freeGroupRepository.delete(FreeGroup.reconstruct(trainingIdAsFreeLookup, "Not a training group",
                Set.of(OWNER), Set.of(), Set.of(), Set.of(), null));

        assertThat(trainingGroupRepository.findById(training.getId())).isPresent();
    }

    private void saveFreeGroupWithMember() {
        FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Free Group", OWNER, Set.of()));
        group.invite(OWNER, Set.of(SHARED_MEMBER));
        group.acceptInvitation(group.getPendingInvitations().get(0).getId(), SHARED_MEMBER);
        freeGroupRepository.save(group);
    }

    private TrainingGroup saveTrainingGroupWithMember() {
        TrainingGroup group = TrainingGroup.create(
                new TrainingGroup.CreateTrainingGroup("Training Group", OWNER, new AgeRange(5, 18)));
        group.assignEligibleMember(SHARED_MEMBER, PlacementKind.REGISTRATION);
        group.clearDomainEvents();
        return trainingGroupRepository.save(group);
    }

    private void saveLegalGuardianGroupWithMember() {
        LegalGuardianGroup group = LegalGuardianGroup.create(
                Set.of(new LegalGuardianGroup.Guardian(OWNER.toUserId(), "Novák")),
                new LegalGuardianGroup.Minor(SHARED_MEMBER, LocalDate.now().minusYears(9)));
        legalGuardianGroupRepository.save(group);
    }
}
