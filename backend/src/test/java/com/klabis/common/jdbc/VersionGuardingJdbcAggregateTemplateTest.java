package com.klabis.common.jdbc;

import com.klabis.CleanupTestData;
import com.klabis.common.concurrency.ConcurrencyConflicts;
import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jdbc.test.autoconfigure.DataJdbcTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.dao.InvalidDataAccessApiUsageException;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Transient;
import org.springframework.data.annotation.Version;
import org.springframework.data.domain.Persistable;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.data.jdbc.core.convert.DataAccessStrategy;
import org.springframework.data.relational.core.mapping.Column;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.context.jdbc.Sql;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;

@DisplayName("Saving of versioned aggregates")
@DataJdbcTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@ActiveProfiles("test")
@CleanupTestData
@ExtendWith(OutputCaptureExtension.class)
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_METHOD, statements = {
        "CREATE TABLE IF NOT EXISTS \"VERSION_PROBE\" (\"id\" UUID PRIMARY KEY, \"name\" VARCHAR(50), \"version\" BIGINT NOT NULL)",
        "DELETE FROM \"VERSION_PROBE\""
})
class VersionGuardingJdbcAggregateTemplateTest {

    @Autowired
    private JdbcAggregateTemplate template;

    @Autowired
    private ConcurrencyConflicts conflicts;

    @MockitoSpyBean
    private DataAccessStrategy dataAccessStrategy;

    private final MeterRegistry meterRegistry = new SimpleMeterRegistry();

    // the slice has no metrics auto-configuration, which would do the binding
    @BeforeEach
    void bindMeters() {
        conflicts.bindTo(meterRegistry);
    }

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

    @Test
    @DisplayName("counts every refused save once, also a refused batch")
    void shouldCountRefusedSaves() {
        UUID id = template.save(VersionProbe.newOne("first")).id;
        double before = conflictCount();

        assertThatThrownBy(() -> template.save(new VersionProbe(id, "outdated", 99L)))
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertThat(conflictCount()).isEqualTo(before + 1);

        assertThatThrownBy(() -> template.saveAll(
                List.of(VersionProbe.newOne("second"), new VersionProbe(id, "outdated", 99L))))
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertThat(conflictCount()).isEqualTo(before + 2);

        assertThatThrownBy(() -> template.update(new VersionProbe(id, "outdated", 99L)))
                .isInstanceOf(OptimisticLockingFailureException.class);
        assertThat(conflictCount()).isEqualTo(before + 3);
    }

    @Test
    @DisplayName("passes the refusal on unchanged")
    void shouldPassTheRefusalOnUnchanged() {
        VersionProbe saved = template.save(VersionProbe.newOne("first"));
        OptimisticLockingFailureException refusal = new OptimisticLockingFailureException("refused");
        doThrow(refusal).when(dataAccessStrategy).updateWithVersion(any(), any(), any());

        assertThatThrownBy(() -> template.save(new VersionProbe(saved.id, "outdated", saved.version)))
                .isSameAs(refusal);
    }

    @Test
    @DisplayName("counts neither a successful save nor another error")
    void shouldNotCountOtherOutcomes() {
        UUID id = template.save(VersionProbe.newOne("first")).id;
        VersionProbe stored = template.findById(id, VersionProbe.class);
        double before = conflictCount();

        template.save(new VersionProbe(id, "renamed", stored.version));
        assertThatThrownBy(() -> template.save(new VersionProbe(id, "x".repeat(51), stored.version + 1)))
                .isInstanceOf(DataIntegrityViolationException.class);

        assertThat(conflictCount()).isEqualTo(before);
    }

    private double conflictCount() {
        Counter counter = meterRegistry.find(ConcurrencyConflicts.METRIC_NAME)
                .tags("area", "version-probe", "kind", "same-moment")
                .counter();
        return counter == null ? 0 : counter.count();
    }

    private String storedName(UUID id) {
        return template.findById(id, VersionProbe.class).name;
    }

    // no @Table: the scan for entity types would pick it up in the contexts of other tests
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
