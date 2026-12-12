package com.klabis.groups.traininggroup.infrastructure;

import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.application.TagFollowerSource;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.common.tagging.domain.TagFilter;
import com.klabis.common.users.UserId;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.TrainingGroupTagSource;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.LegalGuardians;
import com.klabis.members.MemberId;
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * A user follows the groups they train or attend and, as a legal guardian, the groups of their wards. A user
 * without a member profile matches no group as a trainer or trainee, so the guardian path alone applies to them.
 */
@Component
@SecondaryAdapter
class TrainingGroupTagFollowerSource implements TagFollowerSource {

    private final TrainingGroupRepository groups;

    private final TaggingPort tagging;

    private final LegalGuardians legalGuardians;

    TrainingGroupTagFollowerSource(TrainingGroupRepository groups, TaggingPort tagging,
                                   LegalGuardians legalGuardians) {
        this.groups = groups;
        this.tagging = tagging;
        this.legalGuardians = legalGuardians;
    }

    @Override
    public Set<TagId> tagsFollowedBy(UserId user) {
        MemberId self = MemberId.fromUserId(user);
        Set<UUID> groupIds = new HashSet<>();
        collect(groupIds, TrainingGroupFilter.all().withMemberIs(self));
        collect(groupIds, TrainingGroupFilter.all().withTrainerIs(self));
        legalGuardians.wardsOf(user).forEach(ward -> collect(groupIds, TrainingGroupFilter.all().withMemberIs(ward)));
        if (groupIds.isEmpty()) {
            return Set.of();
        }
        return tagging.tagIds(TagFilter.all().withSourceIn(TrainingGroupTagSource.KIND, groupIds));
    }

    private void collect(Set<UUID> groupIds, TrainingGroupFilter filter) {
        groupIds.addAll(groups.findAll(filter).stream()
                .map(TrainingGroup::getId)
                .map(TrainingGroupId::uuid)
                .collect(Collectors.toSet()));
    }
}
