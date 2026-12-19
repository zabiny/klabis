package com.klabis.common.timetravel.infrastructure.jdbc;

import com.klabis.common.timetravel.application.DatabaseSnapshot;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.io.IOException;
import java.nio.file.FileSystems;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.PosixFilePermissions;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.UUID;

@Component
@Profile("time-travel")
class H2DatabaseSnapshot implements DatabaseSnapshot {

    private static final Logger log = LoggerFactory.getLogger(H2DatabaseSnapshot.class);

    private final DataSource dataSource;
    private final Path directory;

    private Path snapshotFile;
    private Path signInFile;

    @Autowired
    H2DatabaseSnapshot(DataSource dataSource) {
        this(dataSource, Path.of(System.getProperty("java.io.tmpdir")));
    }

    H2DatabaseSnapshot(DataSource dataSource, Path directory) {
        this.dataSource = dataSource;
        this.directory = directory;
    }

    @Override
    public synchronized void createSnapshot() {
        Path file = directory.resolve("klabis-time-travel-" + UUID.randomUUID() + ".sql");
        try (Connection connection = dataSource.getConnection()) {
            connection.setTransactionIsolation(Connection.TRANSACTION_REPEATABLE_READ);
            connection.setAutoCommit(false);
            try (Statement statement = connection.createStatement()) {
                statement.execute("SCRIPT TO " + quote(file));
            } finally {
                connection.rollback();
            }
            restrictToOwner(file);
            snapshotFile = file;
        } catch (SQLException | IOException | RuntimeException e) {
            deleteQuietly(file);
            log.error("Creating the time travel database snapshot failed", e);
            throw new IllegalStateException("Creating the time travel database snapshot failed", e);
        }
    }

    @Override
    public synchronized boolean restoreSnapshot() {
        if (snapshotFile == null) {
            return false;
        }
        try (Connection connection = dataSource.getConnection(); Statement statement = connection.createStatement()) {
            if (signInFile == null) {
                Path file = directory.resolve("klabis-time-travel-signin-" + UUID.randomUUID() + ".sql");
                statement.execute("SCRIPT DROP TO " + quote(file)
                        + " TABLE oauth2_authorization, oauth2_authorization_consent");
                restrictToOwner(file);
                signInFile = file;
            }
            if (!Files.exists(snapshotFile)) {
                throw new IllegalStateException("Time travel database snapshot file is missing: " + snapshotFile);
            }
            statement.execute("DROP ALL OBJECTS");
            statement.execute("RUNSCRIPT FROM " + quote(snapshotFile));
            statement.execute("RUNSCRIPT FROM " + quote(signInFile));
        } catch (SQLException | IOException | RuntimeException e) {
            log.error("Restoring the time travel database snapshot failed", e);
            throw new IllegalStateException("Restoring the time travel database snapshot failed", e);
        }
        deleteQuietly(snapshotFile);
        deleteQuietly(signInFile);
        snapshotFile = null;
        signInFile = null;
        return true;
    }

    private static void restrictToOwner(Path file) throws IOException {
        file.toFile().deleteOnExit();
        if (FileSystems.getDefault().supportedFileAttributeViews().contains("posix")) {
            Files.setPosixFilePermissions(file, PosixFilePermissions.fromString("rw-------"));
        }
    }

    private static String quote(Path file) {
        return "'" + file.toAbsolutePath().toString().replace("'", "''") + "'";
    }

    private static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException e) {
            log.warn("Could not delete time travel snapshot file {}", file, e);
        }
    }
}
