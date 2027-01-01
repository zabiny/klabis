package com.klabis.common.jdbc;

import com.klabis.common.concurrency.ConcurrencyConflicts;
import com.klabis.common.encryption.EncryptedString;
import com.klabis.common.encryption.EncryptionConfiguration;
import org.springframework.beans.factory.SmartInitializingSingleton;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.convert.converter.Converter;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.AuditorAware;
import org.springframework.data.jdbc.core.JdbcAggregateTemplate;
import org.springframework.data.jdbc.core.convert.DataAccessStrategy;
import org.springframework.data.jdbc.core.convert.JdbcConverter;
import org.springframework.data.jdbc.core.convert.JdbcCustomConversions;
import org.springframework.data.jdbc.core.mapping.JdbcMappingContext;
import org.springframework.data.jdbc.repository.config.AbstractJdbcConfiguration;
import org.springframework.data.jdbc.repository.config.EnableJdbcAuditing;
import org.springframework.data.jdbc.repository.config.EnableJdbcRepositories;
import org.springframework.data.relational.core.mapping.RelationalPersistentEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.time.Clock;
import java.util.List;
import java.util.Optional;

/**
 * Spring Data JDBC configuration.
 * <p>
 * It provides:
 * - JDBC repository support
 * - Auditing support (createdDate, lastModifiedDate, createdBy, lastModifiedBy)
 * - Custom type converters for value objects
 * <p>
 * The configuration is disabled by default (JPA is the default persistence implementation).
 * To enable JDBC persistence, set the environment variable: PERSISTENCE_TYPE=jdbc
 */
@Configuration
@EnableJdbcRepositories(basePackages = {"com.klabis"})
@EnableJdbcAuditing(dateTimeProviderRef = "auditingDateTimeProvider")
@Import({EncryptionConfiguration.class, ConcurrencyConflicts.class})
public class JdbcConfiguration extends AbstractJdbcConfiguration {

    private final Converter<EncryptedString, String> encryptedStringToStringConverter;
    private final Converter<String, EncryptedString> stringToEncryptedStringConverter;

    public JdbcConfiguration(Converter<EncryptedString, String> encryptedStringToStringConverter, Converter<String, EncryptedString> stringToEncryptedStringConverter) {
        this.encryptedStringToStringConverter = encryptedStringToStringConverter;
        this.stringToEncryptedStringConverter = stringToEncryptedStringConverter;
    }

    @Override
    public JdbcCustomConversions jdbcCustomConversions() {
        return new JdbcCustomConversions(List.of(
                encryptedStringToStringConverter,
                stringToEncryptedStringConverter
        ));
    }

    @Override
    @Bean
    public JdbcAggregateTemplate jdbcAggregateTemplate(ApplicationContext applicationContext,
                                                       JdbcMappingContext mappingContext,
                                                       JdbcConverter converter,
                                                       DataAccessStrategy dataAccessStrategy) {
        return new VersionGuardingJdbcAggregateTemplate(applicationContext, mappingContext, converter, dataAccessStrategy,
                applicationContext.getBean(ConcurrencyConflicts.class));
    }

    // Runs after all repositories are created, which is when the mapping context knows their stored classes
    @Bean
    public SmartInitializingSingleton conflictCounters(JdbcMappingContext mappingContext, ConcurrencyConflicts conflicts) {
        return () -> mappingContext.getPersistentEntities().stream()
                .filter(RelationalPersistentEntity::hasVersionProperty)
                .forEach(entity -> conflicts.expectSameMoment(entity.getType()));
    }

    // Without it, Spring Data stamps audit dates from the system clock and bypasses application time (ADR-016).
    @Bean
    public DateTimeProvider auditingDateTimeProvider(Clock clock) {
        return () -> Optional.of(clock.instant());
    }

    @Bean
    public AuditorAware<String> auditorProvider() {
        return new AuditorAwareImpl();
    }

    /**
     * AuditorAware implementation that extracts username from SecurityContext.
     * Returns the authenticated user's registrationNumber, or "system" if not authenticated.
     */
    static class AuditorAwareImpl implements AuditorAware<String> {

        @Override
        public Optional<String> getCurrentAuditor() {
            Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
            if (authentication != null && authentication.isAuthenticated()) {
                return Optional.of(authentication.getName());
            }
            return Optional.of("system");
        }
    }

}
