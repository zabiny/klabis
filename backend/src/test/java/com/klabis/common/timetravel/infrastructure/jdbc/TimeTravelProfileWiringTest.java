package com.klabis.common.timetravel.infrastructure.jdbc;

import com.klabis.common.timetravel.application.DatabaseSnapshot;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.jdbc.datasource.DriverManagerDataSource;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class TimeTravelProfileWiringTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withUserConfiguration(H2DatabaseSnapshot.class, TimeTravelStartupGuard.class);

    private static DataSource h2() {
        return new DriverManagerDataSource("jdbc:h2:mem:wiring;DB_CLOSE_DELAY=-1");
    }

    private static DataSource postgres() throws SQLException {
        DataSource dataSource = mock(DataSource.class);
        Connection connection = mock(Connection.class);
        DatabaseMetaData metaData = mock(DatabaseMetaData.class);
        when(dataSource.getConnection()).thenReturn(connection);
        when(connection.getMetaData()).thenReturn(metaData);
        when(metaData.getDatabaseProductName()).thenReturn("PostgreSQL");
        return dataSource;
    }

    @Test
    void withoutProfileNoSnapshotBeanExists() {
        runner.withBean(DataSource.class, TimeTravelProfileWiringTest::h2)
                .run(context -> assertThat(context).doesNotHaveBean(DatabaseSnapshot.class));
    }

    @Test
    void withProfileSnapshotBeanExists() {
        runner.withInitializer(ctx -> ctx.getEnvironment().setActiveProfiles("time-travel"))
                .withBean(DataSource.class, TimeTravelProfileWiringTest::h2)
                .run(context -> assertThat(context).hasSingleBean(DatabaseSnapshot.class));
    }

    @Test
    void startupFailsTogetherWithOrisProfile() {
        runner.withInitializer(ctx -> ctx.getEnvironment().setActiveProfiles("time-travel", "oris"))
                .withBean(DataSource.class, TimeTravelProfileWiringTest::h2)
                .run(context -> assertThat(context).hasFailed()
                        .getFailure().hasStackTraceContaining("oris"));
    }

    @Test
    void startupFailsOnNonH2Database() {
        runner.withInitializer(ctx -> ctx.getEnvironment().setActiveProfiles("time-travel"))
                .withBean(DataSource.class, () -> {
                    try {
                        return postgres();
                    } catch (SQLException e) {
                        throw new IllegalStateException(e);
                    }
                })
                .run(context -> assertThat(context).hasFailed()
                        .getFailure().hasStackTraceContaining("H2"));
    }
}
