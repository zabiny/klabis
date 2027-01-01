package com.klabis.common.jdbc;

import com.klabis.CleanupTestData;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.annotation.Version;
import org.springframework.data.domain.Persistable;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.data.relational.core.mapping.Table;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.jdbc.Sql;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("Saving of versioned aggregates")
@DataJdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@CleanupTestData
@ExtendWith(OutputCaptureExtension.class)
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD, statements = {
        "CREATE TABLE IF NOT EXISTS version_probe (id UUID PRIMARY KEY, name VARCHAR(50), version BIGINT NOT NULL)",
        "DELETE FROM version_probe"
})
class VersionGuardingJdbcAggregateTemplateTest {

    @Autowired
    private JdbcAggregateTemplate template;

    @Test
    @DisplayName("inserts a new aggregate and updates it with the loaded version")
    void shouldInsertAndUpdateVersionedAggregate() {
        VersionProbe saved = template.save(VersionProbe.newOne("first"));

        template.save(new VersionProbe(saved.id, "renamed", saved.version));

        assertThat(storedName(saved.id)).isEqualTo("renamed");
    }

    @Test
    @DisplayName("refuses to save an existing aggregate without a version")
    void shouldRefuseSaveWithoutVersion(CapturedOutput output) {
        UUID id = template.save(VersionProbe.newOne("first")).id;

        assertRefused(() -> template.save(new VersionProbe(id, "overwritten", null)), id);
        assertThat(output).contains("ERROR").contains(VersionProbe.class.getName());
    }

    @Test
    @DisplayName("refuses to save a batch containing an existing aggregate without a version")
    void shouldRefuseSaveAllWithoutVersion() {
        UUID id = template.save(VersionProbe.newOne("first")).id;
        VersionProbe inserted = VersionProbe.newOne("second");

        assertRefused(() -> template.saveAll(List.of(inserted, new VersionProbe(id, "overwritten", null))), id);
        assertThat(template.existsById(inserted.id, VersionProbe.class)).isFalse();
    }

    @Test
    @DisplayName("refuses an explicit update without a version")
    void shouldRefuseUpdateWithoutVersion() {
        UUID id = template.save(VersionProbe.newOne("first")).id;

        assertRefused(() -> template.update(new VersionProbe(id, "overwritten", null)), id);
        assertRefused(() -> template.updateAll(List.of(new VersionProbe(id, "overwritten", null))), id);
    }

    private void assertRefused(Runnable saving, UUID id) {
        assertThatThrownBy(saving::run)
                .isInstanceOf(InvalidDataAccessApiUsageException.class)
                .hasMessageContaining("without a version");
        assertThat(storedName(id)).isEqualTo("first");
    }

    private String storedName(UUID id) {
        return template.findById(id, VersionProbe.class).name;
    }

    @Table("version_probe")
    static class VersionProbe implements Persistable<UUID> {

        @Id
        @Column("id")
        private final UUID id;
        @Column("name")
        private final String name;
        @Version
        @Column("version")
        private final Long version;
        @Transient
        private boolean isNew;

        VersionProbe(UUID id, String name, Long version) {
            this.id = id;
            this.name = name;
            this.version = version;
        }

        static VersionProbe newOne(String name) {
            VersionProbe probe = new VersionProbe(UUID.randomUUID(), name, null);
            probe.isNew = true;
            return probe;
        }

        @Override
        public UUID getId() {
            return id;
        }

        @Override
        public boolean isNew() {
            return isNew;
        }
    }
}
