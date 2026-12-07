package com.klabis.groups.traininggroup;

import com.klabis.TestApplicationConfiguration;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.common.tagging.domain.Tag;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest
@ActiveProfiles({"test", "test-bootstrap"})
@Import(TestApplicationConfiguration.class)
@DisplayName("Example data training groups have tags")
class ExampleTrainingGroupTagsIntegrationTest {

    @Autowired
    private TaggingPort tagging;

    @Test
    @DisplayName("every example training group has a tag named after it")
    void shouldTagExampleGroups() {
        assertThat(tagging.listTags()).extracting(Tag::getName)
                .contains("Pulci", "Žáci", "Dorost", "Hobby");
    }
}
