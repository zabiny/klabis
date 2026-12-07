package com.klabis.common.tagging.infrastructure.jdbc;

import com.klabis.CleanupTestData;
import com.klabis.common.tagging.TagSource;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.domain.Tag;
import com.klabis.common.tagging.domain.TagFilter;
import com.klabis.common.tagging.domain.TagRepository;
import org.jmolecules.ddd.annotation.Repository;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Tag repository")
@DataJdbcTest(includeFilters = @ComponentScan.Filter(
        type = FilterType.ANNOTATION,
        value = {Repository.class}))
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@CleanupTestData
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD, statements = "DELETE FROM common.tags")
class TagRepositoryAdapterTest {

    private static final String KIND = "TRAINING_GROUP";

    @Autowired
    private TagRepository tagRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Tag define(String name) {
        return Tag.define(new TagSource(KIND, UUID.randomUUID()), name,
                Set.of(TaggableType.EVENT, TaggableType.CALENDAR_ITEM));
    }

    @Test
    @DisplayName("round-trips a tag with its source and object types")
    void shouldRoundTrip() {
        Tag saved = tagRepository.save(define("Žáci"));

        Tag loaded = tagRepository.findOne(TagFilter.all().withSourceIs(saved.getSource())).orElseThrow();

        assertThat(loaded.getId()).isEqualTo(saved.getId());
        assertThat(loaded.getName()).isEqualTo("Žáci");
        assertThat(loaded.getSource()).isEqualTo(saved.getSource());
        assertThat(loaded.getObjectTypes()).containsExactlyInAnyOrder(TaggableType.EVENT, TaggableType.CALENDAR_ITEM);
        assertThat(loaded.getAuditMetadata()).isNotNull();
    }

    @Test
    @DisplayName("persists a rename of a loaded tag")
    void shouldPersistRename() {
        Tag saved = tagRepository.save(define("Žáci"));
        Tag loaded = tagRepository.findOne(TagFilter.all().withSourceIs(saved.getSource())).orElseThrow();

        loaded.rename("Mladší žáci");
        tagRepository.save(loaded);

        assertThat(tagRepository.findOne(TagFilter.all().withSourceIs(saved.getSource())).orElseThrow().getName())
                .isEqualTo("Mladší žáci");
    }

    @Test
    @DisplayName("a source has at most one tag")
    void shouldRejectSecondTagOfSource() {
        Tag first = tagRepository.save(define("Žáci"));

        assertThatThrownBy(() -> tagRepository.save(Tag.define(first.getSource(), "Jiný", Set.of(TaggableType.EVENT))))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("findAll lists tags by name and filters by source kind and ids")
    void shouldFilterAndOrderByName() {
        Tag zaci = tagRepository.save(define("Žáci"));
        Tag dorost = tagRepository.save(define("Dorost"));
        tagRepository.save(Tag.define(new TagSource("OTHER", UUID.randomUUID()), "Cizí", Set.of(TaggableType.EVENT)));

        assertThat(tagRepository.findAll(TagFilter.all()))
                .extracting(Tag::getName).containsExactly("Cizí", "Dorost", "Žáci");
        assertThat(tagRepository.findAll(TagFilter.all()
                .withSourceIn(KIND, Set.of(zaci.getSource().id(), dorost.getSource().id()))))
                .extracting(Tag::getName).containsExactly("Dorost", "Žáci");
        assertThat(tagRepository.findAll(TagFilter.all().withSourceIn(KIND, Set.of()))).isEmpty();
    }

    @Test
    @DisplayName("deleting a tag removes its attachments only")
    void shouldCascadeDeleteToAttachments() {
        Tag removed = tagRepository.save(define("Žáci"));
        Tag kept = tagRepository.save(define("Dorost"));
        attach(removed, UUID.randomUUID());
        attach(kept, UUID.randomUUID());

        tagRepository.delete(removed.getId());

        List<UUID> remaining = jdbcTemplate.queryForList("SELECT tag_id FROM common.tag_attachments", UUID.class);
        assertThat(remaining).containsExactly(kept.getId().uuid());
    }

    private void attach(Tag tag, UUID objectId) {
        jdbcTemplate.update("INSERT INTO common.tag_attachments (tag_id, object_type, object_id) VALUES (?, 'EVENT', ?)",
                tag.getId().uuid(), objectId);
    }
}
