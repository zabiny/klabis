package com.klabis.common.groups.infrastructure.jdbc;

import java.time.LocalDate;
import org.springframework.test.context.jdbc.Sql;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.FilterType;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.beans.factory.annotation.Autowired;
import org.jmolecules.ddd.annotation.Repository;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroupRepository;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.groups.traininggroup.PlacementKind;
import com.klabis.groups.freegroup.domain.FreeGroupRepository;
import com.klabis.common.groups.application.GroupParticipantsSource;
import com.klabis.CleanupTestData;
import com.klabis.common.groups.application.GroupParticipantsQuery.GroupParticipants;
import com.klabis.common.users.UserId;
import com.klabis.groups.freegroup.domain.FreeGroup;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.members.MemberId;
import com.klabis.members.legalguardiangroup.domain.LegalGuardianGroup;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DisplayName("GroupParticipantsJdbcSource")
@DataJdbcTest(includeFilters = @ComponentScan.Filter(
        type = FilterType.ANNOTATION,
        value = {Repository.class}))
@Import(GroupParticipantsJdbcSource.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@CleanupTestData
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD, statements = {
        "INSERT INTO members.members (id, registration_number, first_name, last_name, date_of_birth, nationality, gender, email, phone, street, city, postal_code, country, is_active, created_at, created_by, modified_at, modified_by, version) VALUES ('aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa', 'TEST001', 'Owner', 'Member', '1985-01-01', 'CZ', 'MALE', 'owner@example.com', '+420111111111', 'Street 1', 'City', '11000', 'CZ', true, CURRENT_TIMESTAMP, 'test', CURRENT_TIMESTAMP, 'test', 0)",
        "INSERT INTO members.members (id, registration_number, first_name, last_name, date_of_birth, nationality, gender, email, phone, street, city, postal_code, country, is_active, created_at, created_by, modified_at, modified_by, version) VALUES ('bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb', 'TEST002', 'Child', 'Member', '2010-01-01', 'CZ', 'MALE', 'child@example.com', '+420111111111', 'Street 1', 'City', '11000', 'CZ', true, CURRENT_TIMESTAMP, 'test', CURRENT_TIMESTAMP, 'test', 0)"
})
class GroupParticipantsJdbcSourceTest {

    private static final MemberId OWNER = new MemberId(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
    private static final MemberId MEMBER = new MemberId(UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"));

    @Autowired
    private GroupParticipantsSource source;
    @Autowired
    private FreeGroupRepository freeGroupRepository;
    @Autowired
    private TrainingGroupRepository trainingGroupRepository;
    @Autowired
    private LegalGuardianGroupRepository legalGuardianGroupRepository;

    @Test
    @DisplayName("free group: owners and members")
    void freeGroup() {
        FreeGroup group = FreeGroup.create(new FreeGroup.CreateFreeGroup("Free", OWNER, Set.of()));
        group.invite(OWNER, Set.of(MEMBER));
        group.acceptInvitation(group.getPendingInvitations().get(0).getId(), MEMBER);
        freeGroupRepository.save(group);

        assertThat(source.read(group.getId().value()))
                .contains(new GroupParticipants(Set.of(OWNER.uuid()), Set.of(MEMBER.uuid())));
    }

    @Test
    @DisplayName("training group: trainers and trainees")
    void trainingGroup() {
        TrainingGroup group = TrainingGroup.create(
                new TrainingGroup.CreateTrainingGroup("Training", OWNER, new AgeRange(6, 12)));
        group.addTrainee(MEMBER, PlacementKind.REGISTRATION, null);
        group.clearDomainEvents();
        trainingGroupRepository.save(group);

        assertThat(source.read(group.getId().value()))
                .contains(new GroupParticipants(Set.of(OWNER.uuid()), Set.of(MEMBER.uuid())));
    }

    @Test
    @DisplayName("legal guardian group: guardians (member or not) and minors")
    void legalGuardianGroup() {
        UserId nonMember = new UserId(UUID.randomUUID());
        LegalGuardianGroup group = LegalGuardianGroup.create(
                Set.of(new LegalGuardianGroup.Guardian(nonMember, "Novák"),
                        new LegalGuardianGroup.Guardian(OWNER.toUserId(), "Novák")),
                new LegalGuardianGroup.Minor(MEMBER, LocalDate.now().minusYears(9)));
        legalGuardianGroupRepository.save(group);

        assertThat(source.read(group.getId().uuid()))
                .contains(new GroupParticipants(Set.of(nonMember.uuid(), OWNER.uuid()), Set.of(MEMBER.uuid())));
    }

    @Test
    @DisplayName("unknown group id is empty")
    void unknownGroup() {
        assertThat(source.read(UUID.randomUUID())).isEmpty();
    }
}
