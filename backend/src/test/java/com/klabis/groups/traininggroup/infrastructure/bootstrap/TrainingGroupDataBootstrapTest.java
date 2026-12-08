package com.klabis.groups.traininggroup.infrastructure.bootstrap;

import com.klabis.groups.traininggroup.application.TrainingGroupManagementPort;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.MemberDto;
import com.klabis.members.Members;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
@DisplayName("TrainingGroupDataBootstrap")
class TrainingGroupDataBootstrapTest {

    @Mock
    private TrainingGroupRepository trainingGroupRepository;

    @Mock
    private TrainingGroupManagementPort trainingGroupManagement;

    @Mock
    private Members members;

    @Test
    @DisplayName("creates the example training groups through the management port")
    void shouldCreateExampleGroupsThroughManagementPort() {
        when(members.findByRegistrationNumber("ZBM9000")).thenReturn(Optional.of(
                new MemberDto(UUID.randomUUID(), "Admin", "Admin", "a@example.com", "ZBM9000", null, null)));

        new TrainingGroupDataBootstrap(trainingGroupRepository, trainingGroupManagement, members).bootstrapData();

        ArgumentCaptor<TrainingGroup.CreateTrainingGroup> captor =
                ArgumentCaptor.forClass(TrainingGroup.CreateTrainingGroup.class);
        verify(trainingGroupManagement, times(7)).createTrainingGroup(captor.capture());
        assertThat(captor.getAllValues()).extracting(TrainingGroup.CreateTrainingGroup::name)
                .containsExactly("Žabičky", "Pulci 1", "Pulci 2", "Žáci 1", "Žáci 2", "Dorost+", "Hobby");
    }

    @Test
    @DisplayName("creates nothing when the bootstrap trainer does not exist")
    void shouldSkipWhenTrainerMissing() {
        when(members.findByRegistrationNumber("ZBM9000")).thenReturn(Optional.empty());

        new TrainingGroupDataBootstrap(trainingGroupRepository, trainingGroupManagement, members).bootstrapData();

        verify(trainingGroupManagement, never()).createTrainingGroup(any());
    }
}
