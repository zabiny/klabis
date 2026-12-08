package com.klabis.groups.traininggroup.infrastructure.bootstrap;

import com.klabis.CleanupTestData;
import com.klabis.KlabisModuleTest;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.common.tagging.domain.Tag;
import com.klabis.groups.traininggroup.application.TrainingGroupManagementPort;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.ActiveMembersByAgeProvider;
import com.klabis.members.MemberDto;
import com.klabis.members.LegalGuardians;
import com.klabis.members.Members;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.Mockito.when;

@KlabisModuleTest
@CleanupTestData
@DisplayName("TrainingGroupDataBootstrap")
class TrainingGroupDataBootstrapTest {

    @MockitoBean
    private Members members;

    @MockitoBean
    private ActiveMembersByAgeProvider activeMembersByAgeProvider;

    @MockitoBean
    @SuppressWarnings("unused")
    private LegalGuardians legalGuardians;

    @Autowired
    private TrainingGroupRepository trainingGroupRepository;

    @Autowired
    private TrainingGroupManagementPort trainingGroupManagement;

    @Autowired
    private TaggingPort tagging;

    @Test
    @DisplayName("creates the example training groups through the management port, so each has a tag")
    void shouldTagExampleGroups() {
        when(members.findByRegistrationNumber("ZBM9000")).thenReturn(Optional.of(
                new MemberDto(UUID.randomUUID(), "Admin", "Admin", "a@example.com", "ZBM9000", null, null)));
        when(activeMembersByAgeProvider.findActiveMemberIdsByAgeRange(anyInt(), anyInt())).thenReturn(List.of());

        new TrainingGroupDataBootstrap(trainingGroupRepository, trainingGroupManagement, members).bootstrapData();

        assertThat(tagging.listTags()).extracting(Tag::getName)
                .containsExactlyInAnyOrder("Pulci", "Žáci", "Dorost", "Hobby");
    }
}
