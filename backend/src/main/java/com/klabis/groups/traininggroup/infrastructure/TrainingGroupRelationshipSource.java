package com.klabis.groups.traininggroup.infrastructure;

import com.klabis.common.authorization.DelegatedGrants;
import com.klabis.common.authorization.RelationshipSource;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.common.tagging.domain.TagFilter;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.groups.traininggroup.TrainingGroupId;
import com.klabis.groups.traininggroup.TrainingGroupTagSource;
import com.klabis.groups.traininggroup.domain.TrainingGroup;
import com.klabis.groups.traininggroup.domain.TrainingGroupFilter;
import com.klabis.groups.traininggroup.domain.TrainingGroupRepository;
import com.klabis.members.MemberId;
import org.springframework.stereotype.Component;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Trainers hold ownership of the groups they train and may attach the tags of those groups. Trainees gain
 * nothing, and training groups delegate nothing over their members.
 */
@Component
class TrainingGroupRelationshipSource implements RelationshipSource {

    private final TrainingGroupRepository groups;

    private final TaggingPort tagging;

    TrainingGroupRelationshipSource(TrainingGroupRepository groups, TaggingPort tagging) {
        this.groups = groups;
        this.tagging = tagging;
    }

    @Override
    public Map<Authority, Set<TargetRef>> grantsOf(UserId userId) {
        List<TrainingGroup> trained = groups.findAll(TrainingGroupFilter.all().withTrainerIs(MemberId.fromUserId(userId)));
        Map<Authority, Set<TargetRef>> grants = new EnumMap<>(Authority.class);
        grants.putAll(DelegatedGrants.ownershipOf(trained, TrainingGroupId::uuid));
        Set<UUID> trainedGroupIds = trained.stream().map(group -> group.getId().uuid()).collect(Collectors.toSet());
        Set<TargetRef> tags = tagging.tagIds(TagFilter.all().withSourceIn(TrainingGroupTagSource.KIND, trainedGroupIds)).stream()
                .map(tagId -> TargetRef.tag(tagId.uuid()))
                .collect(Collectors.toUnmodifiableSet());
        if (!tags.isEmpty()) {
            grants.put(Authority.TAGS_ASSIGN, tags);
        }
        return grants;
    }
}
