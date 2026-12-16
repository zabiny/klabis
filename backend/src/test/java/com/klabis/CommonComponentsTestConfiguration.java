package com.klabis;

import com.klabis.common.ClubProperties;
import com.klabis.common.bootstrap.BootstrapProperties;
import com.klabis.common.bootstrap.OAuth2ClientProperties;
import com.klabis.common.email.EmailProperties;
import com.klabis.common.security.FrontendProperties;
import com.klabis.common.users.application.PasswordSetupProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.core.type.classreading.MetadataReader;
import org.springframework.core.type.classreading.MetadataReaderFactory;
import org.springframework.core.type.filter.TypeFilter;

import java.io.IOException;

/**
 * Brings the beans of {@code com.klabis.common} into module tests.
 * <p>
 * {@code common} is not a Modulith module, so the module test bootstrap does not scan it. The scan deliberately
 * does not use {@code TypeExcludeFilter}: that delegates to Modulith's module filter, which would exclude
 * {@code common} again. {@link TestTypesExcludeFilter} mirrors Boot's package-private test type filter, so test
 * configurations and test classes located in {@code common} stay out of the context.
 * <p>
 * {@code @ConfigurationPropertiesScan} is no option either (its scanner also applies {@code TypeExcludeFilter}), so the
 * properties classes of {@code common} are listed explicitly.
 */
@TestConfiguration
@EnableConfigurationProperties({ClubProperties.class, BootstrapProperties.class, OAuth2ClientProperties.class,
        EmailProperties.class, FrontendProperties.class, PasswordSetupProperties.class})
@ComponentScan(
        basePackages = "com.klabis.common",
        excludeFilters = @ComponentScan.Filter(type = FilterType.CUSTOM, classes = CommonComponentsTestConfiguration.TestTypesExcludeFilter.class))
class CommonComponentsTestConfiguration {

    static class TestTypesExcludeFilter implements TypeFilter {

        private static final String TEST_COMPONENT = "org.springframework.boot.test.context.TestComponent";
        private static final String[] CLASS_ANNOTATIONS = {"org.junit.runner.RunWith",
                "org.junit.jupiter.api.extension.ExtendWith", "org.junit.platform.commons.annotation.Testable"};
        private static final String[] METHOD_ANNOTATIONS = {"org.junit.Test",
                "org.junit.platform.commons.annotation.Testable"};

        @Override
        public boolean match(MetadataReader reader, MetadataReaderFactory factory) throws IOException {
            if (isTestType(reader)) {
                return true;
            }
            String enclosing = reader.getClassMetadata().getEnclosingClassName();
            while (enclosing != null) {
                MetadataReader enclosingReader = factory.getMetadataReader(enclosing);
                if (isTestType(enclosingReader)) {
                    return true;
                }
                enclosing = enclosingReader.getClassMetadata().getEnclosingClassName();
            }
            return false;
        }

        private boolean isTestType(MetadataReader reader) {
            var metadata = reader.getAnnotationMetadata();
            if (metadata.isAnnotated(TEST_COMPONENT)) {
                return true;
            }
            for (String annotation : CLASS_ANNOTATIONS) {
                if (metadata.hasAnnotation(annotation)) {
                    return true;
                }
            }
            for (String annotation : METHOD_ANNOTATIONS) {
                if (metadata.hasAnnotatedMethods(annotation)) {
                    return true;
                }
            }
            return false;
        }
    }
}
