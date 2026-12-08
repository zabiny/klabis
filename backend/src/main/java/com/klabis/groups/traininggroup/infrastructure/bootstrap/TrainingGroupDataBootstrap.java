package com.klabis.groups.traininggroup.infrastructure.bootstrap;

import com.klabis.common.bootstrap.BootstrapDataInitializer;
import com.klabis.groups.traininggroup.domain.AgeRange;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.application.TrainingGroupManagementPort;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.annotation.Profile;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

@Component
@Profile("example-data & !oris")
@Order(3)
class TrainingGroupDataBootstrap implements BootstrapDataInitializer {

    private static final Logger LOG = LoggerFactory.getLogger(TrainingGroupDataBootstrap.class);

    private final TrainingGroupRepository trainingGroupRepository;
    private final TrainingGroupManagementPort trainingGroupManagement;
    private final Members members;

    TrainingGroupDataBootstrap(TrainingGroupRepository trainingGroupRepository,
                               TrainingGroupManagementPort trainingGroupManagement,
                               Members members) {
        this.trainingGroupRepository = trainingGroupRepository;
        this.trainingGroupManagement = trainingGroupManagement;
        this.members = members;
    }

    @Override
    public boolean requiresBootstrap() {
        return !trainingGroupRepository.exists(TrainingGroupFilter.all());
    }

    @Override
    public void bootstrapData() {
        MemberId trainerId = members.findByRegistrationNumber("ZBM9000")
                .map(m -> new MemberId(m.memberId()))
                .orElse(null);

        if (trainerId == null) {
            LOG.warn("Bootstrap trainer (ZBM9000) not found — skipping training group bootstrap");
            return;
        }

        createGroup("Žabičky", trainerId, 0, 5);
        createGroup("Pulci 1", trainerId, 6, 7);
        createGroup("Pulci 2", trainerId, 8, 9);
        createGroup("Žáci 1", trainerId, 10, 11);
        createGroup("Žáci 2", trainerId, 12, 14);
        createGroup("Dorost+", trainerId, 15, 34);
        createGroup("Hobby", trainerId, 35, 100);

        LOG.info("Created 7 bootstrap training groups");
    }

    private void createGroup(String name, MemberId trainerId, int minAge, int maxAge) {
        trainingGroupManagement.createTrainingGroup(new TrainingGroup.CreateTrainingGroup(name, trainerId, new AgeRange(minAge, maxAge)));
    }
}
