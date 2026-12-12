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
import org.jmolecules.architecture.hexagonal.SecondaryAdapter;
import org.springframework.stereotype.Component;

import java.util.*;
import java.util.stream.Collectors;

/**
 * Trainers hold ownership of the groups they train, may attach the tags of those groups and manage the event
 * registrations of their trainees (within the regular registration window; event tags are not consulted).
 * Trainees gain nothing, and the grants follow placement: they disappear when a trainee is moved away.
 */
@Component
@SecondaryAdapter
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
        grants.putAll(DelegatedGrants.of(trained, TrainingGroupId::uuid, MemberId::uuid));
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
