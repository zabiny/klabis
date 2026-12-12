package com.klabis.common.tagging.application;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.TargetType;
import com.klabis.common.exceptions.InsufficientAuthorityException;
import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.TagSource;
import com.klabis.common.tagging.TagView;
import com.klabis.common.tagging.TaggableRef;
import com.klabis.common.users.Authority;
import com.klabis.common.users.UserId;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.domain.Tag;
import com.klabis.common.tagging.domain.TagFilter;
import com.klabis.common.tagging.domain.TagRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.springframework.beans.factory.ObjectProvider;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@DisplayName("TaggingService")
@ExtendWith(MockitoExtension.class)
class TaggingServiceTest {

    private static final String KIND = "TRAINING_GROUP";
    private static final TagSource SOURCE = new TagSource(KIND, UUID.randomUUID());
    private static final Set<TaggableType> TYPES = Set.of(TaggableType.EVENT, TaggableType.CALENDAR_ITEM);

    @Mock
    private TagRepository tagRepository;

    @Mock
    private AuthorizationEvaluator authorizationEvaluator;

    private List<TagFollowerSource> followerSources = List.of();

    @SuppressWarnings("unchecked")
    private TaggingService service() {
        ObjectProvider<TagFollowerSource> provider = org.mockito.Mockito.mock(ObjectProvider.class);
        org.mockito.Mockito.lenient().when(provider.orderedStream()).thenAnswer(invocation -> followerSources.stream());
        return new TaggingService(tagRepository, authorizationEvaluator, provider);
    }

    @Test
    @DisplayName("defineTag() saves a new tag and returns its id")
    void shouldDefineTag() {
        when(tagRepository.findOne(TagFilter.all().withSourceIs(SOURCE))).thenReturn(Optional.empty());
        when(tagRepository.save(any(Tag.class))).thenAnswer(invocation -> invocation.getArgument(0));

        var id = service().defineTag(SOURCE, "Žáci", TYPES);

        verify(tagRepository).save(org.mockito.ArgumentMatchers.argThat(tag ->
                tag.getId().equals(id) && tag.getName().equals("Žáci") && tag.getSource().equals(SOURCE)));
    }

    @Test
    @DisplayName("defineTag() refuses a second tag for the same source")
    void shouldRefuseSecondTagOfSource() {
        when(tagRepository.findOne(TagFilter.all().withSourceIs(SOURCE)))
                .thenReturn(Optional.of(Tag.define(SOURCE, "Žáci", TYPES)));

        assertThatThrownBy(() -> service().defineTag(SOURCE, "Jiný", TYPES))
                .isInstanceOf(IllegalStateException.class);
        verify(tagRepository, never()).save(any());
    }

    @Test
    @DisplayName("renameTagOf() renames the tag of the source")
    void shouldRenameTagOfSource() {
        Tag tag = Tag.define(SOURCE, "Žáci", TYPES);
        when(tagRepository.findOne(TagFilter.all().withSourceIs(SOURCE))).thenReturn(Optional.of(tag));

        service().renameTagOf(SOURCE, "Mladší žáci");

        assertThat(tag.getName()).isEqualTo("Mladší žáci");
        verify(tagRepository).save(tag);
    }

    @Test
    @DisplayName("renameTagOf() fails when the source has no tag")
    void shouldFailRenameWithoutTag() {
        when(tagRepository.findOne(TagFilter.all().withSourceIs(SOURCE))).thenReturn(Optional.empty());

        assertThatThrownBy(() -> service().renameTagOf(SOURCE, "X")).isInstanceOf(IllegalStateException.class);
    }

    @Test
    @DisplayName("removeTagOf() deletes the tag of the source")
    void shouldRemoveTagOfSource() {
        Tag tag = Tag.define(SOURCE, "Žáci", TYPES);
        when(tagRepository.findOne(TagFilter.all().withSourceIs(SOURCE))).thenReturn(Optional.of(tag));

        service().removeTagOf(SOURCE);

        verify(tagRepository).delete(tag.getId());
    }

    @Test
    @DisplayName("removeTagOf() does nothing when the source has no tag")
    void shouldIgnoreRemoveWithoutTag() {
        when(tagRepository.findOne(TagFilter.all().withSourceIs(SOURCE))).thenReturn(Optional.empty());

        service().removeTagOf(SOURCE);

        verify(tagRepository, never()).delete(any());
    }

    @Test
    @DisplayName("tagIds() returns the ids of the tags matching the filter")
    void shouldReturnTagIdsOfSources() {
        Tag tag = Tag.define(SOURCE, "Žáci", TYPES);
        Set<UUID> ids = Set.of(SOURCE.id());
        when(tagRepository.findAll(TagFilter.all().withSourceIn(KIND, ids))).thenReturn(List.of(tag));

        assertThat(service().tagIds(TagFilter.all().withSourceIn(KIND, ids))).containsExactly(tag.getId());
    }

    @Test
    @DisplayName("objectsTaggedWithAny() returns the ids of objects of the type carrying any of the tags")
    void shouldReturnObjectsTaggedWithAny() {
        TagId tag = new TagId(UUID.randomUUID());
        UUID object = UUID.randomUUID();
        when(tagRepository.findObjectIdsAttachedToAny(Set.of(tag), TaggableType.EVENT)).thenReturn(Set.of(object));

        assertThat(service().objectsTaggedWithAny(Set.of(tag), TaggableType.EVENT)).containsExactly(object);
    }

    @Test
    @DisplayName("tagsFollowedBy() returns the union of the tags of all follower sources")
    void shouldUniteTagsFollowedAcrossSources() {
        UserId user = new UserId(UUID.randomUUID());
        TagId shared = new TagId(UUID.randomUUID());
        TagId first = new TagId(UUID.randomUUID());
        TagId second = new TagId(UUID.randomUUID());
        followerSources = List.of(u -> Set.of(shared, first), u -> Set.of(shared, second));

        assertThat(service().tagsFollowedBy(user)).containsExactlyInAnyOrder(shared, first, second);
    }

    @Test
    @DisplayName("tagsFollowedBy() is empty without any follower source")
    void shouldFollowNothingWithoutSources() {
        assertThat(service().tagsFollowedBy(new UserId(UUID.randomUUID()))).isEmpty();
    }

    @Test
    @DisplayName("listTags() returns every tag")
    void shouldListTags() {
        Tag tag = Tag.define(SOURCE, "Žáci", TYPES);
        when(tagRepository.findAll(TagFilter.all())).thenReturn(List.of(tag));

        assertThat(service().listTags()).containsExactly(tag);
    }

    @Nested
    @DisplayName("tag assignment")
    class Assignment {

        private final Tag mine = tag("Dorost", TaggableType.EVENT);
        private final Tag foreign = tag("Žáci", TaggableType.EVENT);
        private final Tag calendarOnly = tag("Jen kalendář", TaggableType.CALENDAR_ITEM);
        private final TaggableRef event = new TaggableRef(TaggableType.EVENT, UUID.randomUUID());

        private Tag tag(String name, TaggableType type) {
            return Tag.define(new TagSource(KIND, UUID.randomUUID()), name, Set.of(type));
        }

        private void allTagsExist() {
            when(tagRepository.findAll(TagFilter.all())).thenReturn(List.of(mine, foreign, calendarOnly));
        }

        private void selectionResolves(Tag... tags) {
            Set<UUID> ids = new HashSet<>();
            for (Tag tag : tags) {
                ids.add(tag.getId().uuid());
            }
            when(tagRepository.findAll(TagFilter.all().withIdIn(ids))).thenReturn(List.of(tags));
        }

        private void trainerOf(Tag tag) {
            when(authorizationEvaluator.has(Authority.TAGS_ASSIGN)).thenReturn(false);
            when(authorizationEvaluator.targetIdsOf(Authority.TAGS_ASSIGN, TargetType.TAG))
                    .thenReturn(Set.of(tag.getId().uuid()));
        }

        @Test
        @DisplayName("assignableTags() gives a holder over all every tag of the type")
        void shouldAssignAllTagsOfTypeToHolderOverAll() {
            allTagsExist();
            when(authorizationEvaluator.has(Authority.TAGS_ASSIGN)).thenReturn(true);

            assertThat(service().assignableTags(TaggableType.EVENT)).containsExactlyInAnyOrder(mine.getId(), foreign.getId());
        }

        @Test
        @DisplayName("assignableTags() gives a trainer only the granted tags of the type")
        void shouldAssignOnlyGrantedTagsToTrainer() {
            allTagsExist();
            trainerOf(mine);

            assertThat(service().assignableTags(TaggableType.EVENT)).containsExactly(mine.getId());
        }

        @Test
        @DisplayName("assignableTags() drops a granted tag that does not list the type")
        void shouldDropGrantedTagOfOtherType() {
            allTagsExist();
            trainerOf(calendarOnly);

            assertThat(service().assignableTags(TaggableType.EVENT)).isEmpty();
        }

        @Test
        @DisplayName("assignableTags() is empty for a user without grants")
        void shouldAssignNothingToNobody() {
            allTagsExist();
            when(authorizationEvaluator.has(Authority.TAGS_ASSIGN)).thenReturn(false);
            when(authorizationEvaluator.targetIdsOf(Authority.TAGS_ASSIGN, TargetType.TAG)).thenReturn(Set.of());

            assertThat(service().assignableTags(TaggableType.EVENT)).isEmpty();
        }

        @Test
        @DisplayName("assignedSelection() lists only the attached tags the caller may assign")
        void shouldSelectOnlyAttachedAssignableTags() {
            allTagsExist();
            trainerOf(mine);
            when(tagRepository.findAttachedTagIds(event)).thenReturn(Set.of(mine.getId(), foreign.getId()));

            assertThat(service().assignedSelection(event)).containsExactly(mine.getId());
        }

        @Test
        @DisplayName("assignedSelection() is empty when nothing assignable is attached")
        void shouldSelectNothingWhenNoAssignableTagAttached() {
            allTagsExist();
            trainerOf(mine);
            when(tagRepository.findAttachedTagIds(event)).thenReturn(Set.of(foreign.getId()));

            assertThat(service().assignedSelection(event)).isEmpty();
        }

        @Test
        @DisplayName("changeTags() keeps attached tags outside the assignable set")
        void shouldKeepTagsOutsideAssignableSet() {
            allTagsExist();
            trainerOf(mine);
            selectionResolves(mine);
            when(tagRepository.findAttachedTagIds(event)).thenReturn(Set.of(foreign.getId()));

            service().changeTags(event, Set.of(mine.getId()));

            verify(tagRepository).replaceAttachments(event, Set.of(foreign.getId(), mine.getId()));
        }

        @Test
        @DisplayName("changeTags() with an empty selection removes only assignable tags")
        void shouldRemoveOnlyAssignableTagsOnEmptySelection() {
            allTagsExist();
            trainerOf(mine);
            selectionResolves();
            when(tagRepository.findAttachedTagIds(event)).thenReturn(Set.of(foreign.getId(), mine.getId()));

            service().changeTags(event, Set.of());

            verify(tagRepository).replaceAttachments(event, Set.of(foreign.getId()));
        }

        @Test
        @DisplayName("changeTags() rejects a selected tag outside the assignable set")
        void shouldRejectTagOutsideAssignableSet() {
            allTagsExist();
            trainerOf(mine);
            selectionResolves(foreign);

            assertThatThrownBy(() -> service().changeTags(event, Set.of(foreign.getId())))
                    .isInstanceOf(InsufficientAuthorityException.class);
            verify(tagRepository, never()).replaceAttachments(any(), any());
        }

        @Test
        @DisplayName("changeTags() denies a user with nothing assignable, even for an empty selection")
        void shouldDenyWhenNothingAssignable() {
            allTagsExist();
            when(authorizationEvaluator.has(Authority.TAGS_ASSIGN)).thenReturn(false);
            when(authorizationEvaluator.targetIdsOf(Authority.TAGS_ASSIGN, TargetType.TAG)).thenReturn(Set.of());

            assertThatThrownBy(() -> service().changeTags(event, Set.of()))
                    .isInstanceOf(InsufficientAuthorityException.class);
            verify(tagRepository, never()).replaceAttachments(any(), any());
        }

        @Test
        @DisplayName("changeTags() denies a user with nothing assignable before revealing unknown tags")
        void shouldDenyBeforeValidatingTags() {
            allTagsExist();
            when(authorizationEvaluator.has(Authority.TAGS_ASSIGN)).thenReturn(false);
            when(authorizationEvaluator.targetIdsOf(Authority.TAGS_ASSIGN, TargetType.TAG)).thenReturn(Set.of());

            assertThatThrownBy(() -> service().changeTags(event, Set.of(TagId.generate())))
                    .isInstanceOf(InsufficientAuthorityException.class);
            verify(tagRepository, never()).replaceAttachments(any(), any());
        }

        @Test
        @DisplayName("changeTags() rejects an unknown tag as invalid")
        void shouldRejectUnknownTag() {
            allTagsExist();
            when(authorizationEvaluator.has(Authority.TAGS_ASSIGN)).thenReturn(true);
            TagId unknown = TagId.generate();
            when(tagRepository.findAll(TagFilter.all().withIdIn(Set.of(unknown.uuid())))).thenReturn(List.of());

            assertThatThrownBy(() -> service().changeTags(event, Set.of(unknown)))
                    .isInstanceOf(InvalidTagException.class);
            verify(tagRepository, never()).replaceAttachments(any(), any());
        }

        @Test
        @DisplayName("changeTags() rejects a tag that does not list the object type as invalid")
        void shouldRejectTagNotListingType() {
            allTagsExist();
            when(authorizationEvaluator.has(Authority.TAGS_ASSIGN)).thenReturn(true);
            selectionResolves(calendarOnly);

            assertThatThrownBy(() -> service().changeTags(event, Set.of(calendarOnly.getId())))
                    .isInstanceOf(InvalidTagException.class);
            verify(tagRepository, never()).replaceAttachments(any(), any());
        }

        @Test
        @DisplayName("options() lists the tags of the type in repository (name) order")
        void shouldListOptionsOfType() {
            allTagsExist();

            assertThat(service().options(TaggableType.EVENT, false))
                    .containsExactly(new TagView(mine.getId(), "Dorost"), new TagView(foreign.getId(), "Žáci"));
        }

        @Test
        @DisplayName("options(assignableOnly) lists only the granted tags for a trainer")
        void shouldListOnlyAssignableOptionsForTrainer() {
            allTagsExist();
            trainerOf(mine);

            assertThat(service().options(TaggableType.EVENT, true))
                    .containsExactly(new TagView(mine.getId(), "Dorost"));
        }

        @Test
        @DisplayName("options(assignableOnly) lists every tag of the type for a holder over all")
        void shouldListAllOptionsForHolderOverAll() {
            allTagsExist();
            when(authorizationEvaluator.has(Authority.TAGS_ASSIGN)).thenReturn(true);

            assertThat(service().options(TaggableType.EVENT, true))
                    .containsExactly(new TagView(mine.getId(), "Dorost"), new TagView(foreign.getId(), "Žáci"));
        }

        @Test
        @DisplayName("options(assignableOnly) is empty for a user without grants")
        void shouldListNoOptionsWithoutGrants() {
            allTagsExist();
            when(authorizationEvaluator.has(Authority.TAGS_ASSIGN)).thenReturn(false);
            when(authorizationEvaluator.targetIdsOf(Authority.TAGS_ASSIGN, TargetType.TAG)).thenReturn(Set.of());

            assertThat(service().options(TaggableType.EVENT, true)).isEmpty();
        }

        @Test
        @DisplayName("options() without assignableOnly does not consult grants")
        void shouldNotConsultGrantsWhenNotAssignableOnly() {
            allTagsExist();

            service().options(TaggableType.EVENT, false);

            verifyNoInteractions(authorizationEvaluator);
        }

        @Test
        @DisplayName("tagsOf() returns the attached tags ordered by name")
        void shouldReturnAttachedTags() {
            when(tagRepository.findAttachedTagIds(event)).thenReturn(Set.of(mine.getId(), foreign.getId()));
            selectionResolves(mine, foreign);

            assertThat(service().tagsOf(event)).containsExactly(
                    new TagView(mine.getId(), "Dorost"), new TagView(foreign.getId(), "Žáci"));
        }

        @Test
        @DisplayName("tagsOf(refs) resolves all objects with one repository read and orders tags by name")
        void shouldBatchTagsOfManyObjects() {
            TaggableRef other = new TaggableRef(TaggableType.EVENT, UUID.randomUUID());
            TaggableRef untagged = new TaggableRef(TaggableType.CALENDAR_ITEM, UUID.randomUUID());
            when(tagRepository.findAttachedTagIds(Set.of(event, other, untagged))).thenReturn(java.util.Map.of(
                    event, Set.of(mine.getId(), foreign.getId()),
                    other, Set.of(foreign.getId())));
            selectionResolves(mine, foreign);

            var result = service().tagsOf(Set.of(event, other, untagged));

            assertThat(result.get(event)).containsExactly(
                    new TagView(mine.getId(), "Dorost"), new TagView(foreign.getId(), "Žáci"));
            assertThat(result.get(other)).containsExactly(new TagView(foreign.getId(), "Žáci"));
            assertThat(result.getOrDefault(untagged, List.of())).isEmpty();
            verify(tagRepository, org.mockito.Mockito.times(1)).findAttachedTagIds(any(Set.class));
        }

        @Test
        @DisplayName("detachAll() removes every attachment of the object")
        void shouldDetachAll() {
            service().detachAll(event);

            verify(tagRepository).detachAll(eq(event));
        }
    }
}
