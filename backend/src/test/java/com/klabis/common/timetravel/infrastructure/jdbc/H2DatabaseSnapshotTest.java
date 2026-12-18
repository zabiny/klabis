package com.klabis.common.timetravel.infrastructure.jdbc;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.Flyway;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class H2DatabaseSnapshotTest {

    private static final String AUTHORIZATION_INSERT = """
            INSERT INTO oauth2_authorization (id, registered_client_id, principal_name, authorization_grant_type)
            VALUES ('%s', 'klabis-web', 'ZBM9000', 'authorization_code')
            """;

    @TempDir
    Path snapshotDir;

    HikariDataSource dataSource;
    H2DatabaseSnapshot snapshot;

    @BeforeEach
    void setUp() throws SQLException {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl("jdbc:h2:mem:snapshot-" + UUID.randomUUID()
                + ";MODE=PostgreSQL;DATABASE_TO_LOWER=TRUE;DEFAULT_NULL_ORDERING=HIGH;DB_CLOSE_DELAY=-1;DB_CLOSE_ON_EXIT=FALSE");
        config.setMaximumPoolSize(3);
        dataSource = new HikariDataSource(config);
        Flyway.configure().dataSource(dataSource).locations("classpath:db/migration").load().migrate();
        execute("INSERT INTO common.users (id, user_name, password_hash) VALUES ('" + UUID.randomUUID() + "', 'ZBM9000', 'x')");
        execute("INSERT INTO common.users (id, user_name, password_hash) VALUES ('" + UUID.randomUUID() + "', 'ZBM9500', 'x')");
        execute("INSERT INTO events.disciplines (id, code, name, created_by, modified_by) VALUES ('" + UUID.randomUUID() + "', 'OB', 'Orienteering', 'sys', 'sys')");
        snapshot = new H2DatabaseSnapshot(dataSource, snapshotDir);
    }

    @AfterEach
    void tearDown() {
        dataSource.close();
    }

    @Test
    void restoreBringsEverySchemaBackToTheStateOfTheSnapshot() throws Exception {
        Object sequenceAtSnapshot = scalar("SELECT NEXT VALUE FOR members.legal_guardian_login_number_seq");
        List<String> before = allRows();
        snapshot.createSnapshot();

        execute("INSERT INTO common.users (id, user_name, password_hash) VALUES ('" + UUID.randomUUID() + "', 'ZBM9501', 'x')");
        execute("UPDATE events.disciplines SET name = 'Changed'");
        execute("DELETE FROM common.users WHERE user_name = 'ZBM9500'");
        execute("INSERT INTO calendar.calendar_items (id, name, start_date, end_date, created_by, last_modified_by) VALUES ('" + UUID.randomUUID() + "', 'x', CURRENT_DATE, CURRENT_DATE, 's', 's')");
        scalar("SELECT NEXT VALUE FOR members.legal_guardian_login_number_seq");
        execute("DELETE FROM flyway_schema_history WHERE installed_rank = 3");

        assertThat(snapshot.restoreSnapshot()).isTrue();

        assertThat(allRows()).isEqualTo(before);
        assertThat(scalar("SELECT NEXT VALUE FOR members.legal_guardian_login_number_seq"))
                .isEqualTo(((Number) sequenceAtSnapshot).longValue() + 1);
    }

    @Test
    void insertSucceedsAfterRestore() throws Exception {
        snapshot.createSnapshot();
        execute("DELETE FROM common.users");

        snapshot.restoreSnapshot();

        execute("INSERT INTO common.users (id, user_name, password_hash) VALUES ('" + UUID.randomUUID() + "', 'ZBM9777', 'x')");
        assertThat(scalar("SELECT COUNT(*) FROM common.users")).isEqualTo(3L);
    }

    @Test
    void pooledConnectionOpenedBeforeRestoreStillWorks() throws Exception {
        snapshot.createSnapshot();
        try (Connection connection = dataSource.getConnection();
             PreparedStatement statement = connection.prepareStatement("SELECT COUNT(*) FROM common.users")) {
            try (ResultSet rs = statement.executeQuery()) {
                rs.next();
            }

            snapshot.restoreSnapshot();

            try (ResultSet rs = statement.executeQuery()) {
                assertThat(rs.next()).isTrue();
                assertThat(rs.getLong(1)).isEqualTo(2L);
            }
        }
    }

    @Test
    void authorizationSavedAfterSnapshotSurvivesRestore() throws Exception {
        execute(AUTHORIZATION_INSERT.formatted("before"));
        snapshot.createSnapshot();
        execute(AUTHORIZATION_INSERT.formatted("during"));
        execute("DELETE FROM oauth2_authorization WHERE id = 'before'");
        execute("INSERT INTO oauth2_authorization_consent (registered_client_id, principal_name, authorities) VALUES ('klabis-web', 'ZBM9000', 'x')");

        snapshot.restoreSnapshot();

        assertThat(scalar("SELECT COUNT(*) FROM oauth2_authorization WHERE id = 'during'")).isEqualTo(1L);
        assertThat(scalar("SELECT COUNT(*) FROM oauth2_authorization WHERE id = 'before'")).isEqualTo(0L);
        assertThat(scalar("SELECT COUNT(*) FROM oauth2_authorization_consent")).isEqualTo(1L);
    }

    @Test
    void snapshotFilesAreDeletedAfterRestore() throws Exception {
        snapshot.createSnapshot();
        assertThat(filesInSnapshotDir()).hasSize(1);

        snapshot.restoreSnapshot();

        assertThat(filesInSnapshotDir()).isEmpty();
    }

    @Test
    void restoreWithoutSnapshotReturnsFalseAndKeepsData() throws Exception {
        execute("DELETE FROM common.users WHERE user_name = 'ZBM9500'");

        assertThat(snapshot.restoreSnapshot()).isFalse();

        assertThat(scalar("SELECT COUNT(*) FROM common.users")).isEqualTo(1L);
    }

    @Test
    void restoreFailsBeforeDroppingDataWhenSnapshotFileIsMissing() throws Exception {
        snapshot.createSnapshot();
        Files.delete(onlySnapshotFile());

        assertThatThrownBy(snapshot::restoreSnapshot).isInstanceOf(RuntimeException.class);

        assertThat(scalar("SELECT COUNT(*) FROM common.users")).isEqualTo(2L);
    }

    @Test
    void snapshotFileIsReadableOnlyByOwner() throws Exception {
        org.junit.jupiter.api.Assumptions.assumeTrue(
                java.nio.file.FileSystems.getDefault().supportedFileAttributeViews().contains("posix"));
        snapshot.createSnapshot();

        assertThat(Files.getPosixFilePermissions(onlySnapshotFile()))
                .containsExactlyInAnyOrder(java.nio.file.attribute.PosixFilePermission.OWNER_READ,
                        java.nio.file.attribute.PosixFilePermission.OWNER_WRITE);
    }

    @Test
    void secondRestoreWithoutNewSnapshotReturnsFalse() throws Exception {
        snapshot.createSnapshot();
        snapshot.restoreSnapshot();

        assertThat(snapshot.restoreSnapshot()).isFalse();
    }

    @Test
    void failedCreateLeavesNoFile() throws Exception {
        Path blocker = Files.createFile(snapshotDir.resolve("blocker"));
        H2DatabaseSnapshot failing = new H2DatabaseSnapshot(dataSource, blocker.resolve("sub"));

        assertThatThrownBy(failing::createSnapshot).isInstanceOf(RuntimeException.class);

        assertThat(failing.restoreSnapshot()).isFalse();
        assertThat(filesInSnapshotDir()).containsExactly("blocker");
    }

    @Test
    void failedRestoreKeepsFilesAndCanBeRepeated() throws Exception {
        List<String> before = allRows();
        snapshot.createSnapshot();
        Path file = onlySnapshotFile();
        byte[] original = Files.readAllBytes(file);
        Files.writeString(file, "THIS IS NOT SQL;\n", java.nio.file.StandardOpenOption.APPEND);
        execute("DELETE FROM common.users");

        assertThatThrownBy(snapshot::restoreSnapshot).isInstanceOf(RuntimeException.class);

        assertThat(filesInSnapshotDir()).hasSize(2);
        Files.write(file, original);

        assertThat(snapshot.restoreSnapshot()).isTrue();
        assertThat(allRows()).isEqualTo(before);
        assertThat(filesInSnapshotDir()).isEmpty();
    }

    private Path onlySnapshotFile() throws IOException {
        try (Stream<Path> files = Files.list(snapshotDir)) {
            return files.findFirst().orElseThrow();
        }
    }

    private List<String> filesInSnapshotDir() throws IOException {
        try (Stream<Path> files = Files.list(snapshotDir)) {
            return files.map(p -> p.getFileName().toString()).toList();
        }
    }

    private void execute(String sql) throws SQLException {
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement()) {
            s.execute(sql);
        }
    }

    private Object scalar(String sql) throws SQLException {
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement(); ResultSet rs = s.executeQuery(sql)) {
            rs.next();
            return rs.getObject(1);
        }
    }

    private List<String> allRows() throws SQLException {
        List<String> rows = new ArrayList<>();
        try (Connection c = dataSource.getConnection(); Statement s = c.createStatement()) {
            List<String> tables = new ArrayList<>();
            try (ResultSet rs = s.executeQuery("SELECT table_schema, table_name FROM information_schema.tables WHERE table_type = 'BASE TABLE' AND table_schema NOT IN ('information_schema', 'pg_catalog')")) {
                while (rs.next()) {
                    tables.add(rs.getString(1) + "." + rs.getString(2));
                }
            }
            for (String table : tables) {
                try (ResultSet rs = s.executeQuery("SELECT * FROM " + table)) {
                    int columns = rs.getMetaData().getColumnCount();
                    while (rs.next()) {
                        StringBuilder row = new StringBuilder(table.replaceFirst("^public\\.", "")).append('|');
                        for (int i = 1; i <= columns; i++) {
                            row.append(rs.getObject(i)).append('|');
                        }
                        rows.add(row.toString());
                    }
                }
            }
        }
        rows.sort(String::compareTo);
        return rows;
    }
}
