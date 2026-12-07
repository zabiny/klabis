package com.klabis.common.tagging.application;

import com.klabis.common.tagging.TagSource;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.domain.Tag;
import com.klabis.common.tagging.domain.TagFilter;
import com.klabis.common.tagging.domain.TagRepository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@DisplayName("TaggingService")
@ExtendWith(MockitoExtension.class)
class TaggingServiceTest {

    private static final String KIND = "TRAINING_GROUP";
    private static final TagSource SOURCE = new TagSource(KIND, UUID.randomUUID());
    private static final Set<TaggableType> TYPES = Set.of(TaggableType.EVENT, TaggableType.CALENDAR_ITEM);

    @Mock
    private TagRepository tagRepository;

    private TaggingService service() {
        return new TaggingService(tagRepository);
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
    @DisplayName("tagIdsOf() returns the ids of the tags of the given sources")
    void shouldReturnTagIdsOfSources() {
        Tag tag = Tag.define(SOURCE, "Žáci", TYPES);
        Set<UUID> ids = Set.of(SOURCE.id());
        when(tagRepository.findAll(TagFilter.all().withSourceIn(KIND, ids))).thenReturn(List.of(tag));

        assertThat(service().tagIdsOf(KIND, ids)).containsExactly(tag.getId());
    }

    @Test
    @DisplayName("listTags() returns every tag")
    void shouldListTags() {
        Tag tag = Tag.define(SOURCE, "Žáci", TYPES);
        when(tagRepository.findAll(TagFilter.all())).thenReturn(List.of(tag));

        assertThat(service().listTags()).containsExactly(tag);
    }
}
