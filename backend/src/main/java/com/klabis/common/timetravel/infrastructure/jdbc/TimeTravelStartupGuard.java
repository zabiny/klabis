package com.klabis.common.timetravel.infrastructure.jdbc;

import org.springframework.context.annotation.Profile;
import org.springframework.core.env.Environment;
import org.springframework.core.env.Profiles;
import org.springframework.stereotype.Component;

import javax.sql.DataSource;
import java.sql.Connection;
import java.sql.SQLException;

@Component
@Profile("time-travel")
class TimeTravelStartupGuard {

    TimeTravelStartupGuard(Environment environment, DataSource dataSource) {
        if (environment.acceptsProfiles(Profiles.of("oris"))) {
            throw new IllegalStateException(
                    "Profile 'time-travel' cannot be combined with profile 'oris': data sent to ORIS while travelling in time cannot be taken back by the reset");
        }
        String product = databaseProduct(dataSource);
        if (!"H2".equals(product)) {
            throw new IllegalStateException(
                    "Profile 'time-travel' requires the H2 database (reset restores an H2 script snapshot), found: " + product);
        }
    }

    private static String databaseProduct(DataSource dataSource) {
        try (Connection connection = dataSource.getConnection()) {
            return connection.getMetaData().getDatabaseProductName();
        } catch (SQLException e) {
            throw new IllegalStateException("Cannot determine the database product for profile 'time-travel'", e);
        }
    }
}
