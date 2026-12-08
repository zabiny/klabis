package com.klabis.common.tagging.domain;

import com.klabis.common.tagging.TagSource;
import com.klabis.common.tagging.TaggableType;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Tag")
class TagTest {

    private static final TagSource SOURCE = new TagSource("TRAINING_GROUP", UUID.randomUUID());

    @Test
    @DisplayName("define() keeps name, source and object types")
    void shouldDefineTag() {
        Tag tag = Tag.define(SOURCE, "Žáci", Set.of(TaggableType.EVENT, TaggableType.CALENDAR_ITEM));

        assertThat(tag.getId()).isNotNull();
        assertThat(tag.getName()).isEqualTo("Žáci");
        assertThat(tag.getSource()).isEqualTo(SOURCE);
        assertThat(tag.getObjectTypes()).containsExactlyInAnyOrder(TaggableType.EVENT, TaggableType.CALENDAR_ITEM);
    }

    @Test
    @DisplayName("rename() changes the name and keeps identity")
    void shouldRename() {
        Tag tag = Tag.define(SOURCE, "Žáci", Set.of(TaggableType.EVENT));
        var id = tag.getId();

        tag.rename("Mladší žáci");

        assertThat(tag.getName()).isEqualTo("Mladší žáci");
        assertThat(tag.getId()).isEqualTo(id);
    }

    @Test
    @DisplayName("rename() rejects a blank name")
    void shouldRejectBlankRename() {
        Tag tag = Tag.define(SOURCE, "Žáci", Set.of(TaggableType.EVENT));

        assertThatThrownBy(() -> tag.rename(" ")).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("define() requires at least one object type")
    void shouldRequireObjectType() {
        assertThatThrownBy(() -> Tag.define(SOURCE, "Žáci", Set.of()))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    @DisplayName("define() rejects a blank name")
    void shouldRejectBlankName() {
        assertThatThrownBy(() -> Tag.define(SOURCE, "", Set.of(TaggableType.EVENT)))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
