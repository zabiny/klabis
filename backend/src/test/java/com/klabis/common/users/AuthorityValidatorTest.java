package com.klabis.common.users;

import com.klabis.common.users.domain.AuthorityValidator;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("AuthorityValidator tests")
class AuthorityValidatorTest {

    @Nested
    @DisplayName("validateAuthorityEnums(Set<Authority>) method")
    class ValidateAuthorityEnumsMethod {

        @Test
        @DisplayName("should accept valid authority enums")
        void shouldAcceptValidAuthorityEnums() {
            AuthorityValidator.validateAuthorityEnums(Set.of(Authority.MEMBERS_READ, Authority.MEMBERS_MANAGE));
        }

        @Test
        @DisplayName("should accept single authority enum")
        void shouldAcceptSingleAuthorityEnum() {
            AuthorityValidator.validateAuthorityEnums(Set.of(Authority.MEMBERS_READ));
        }

        @Test
        @DisplayName("should accept all authority enums")
        void shouldAcceptAllAuthorityEnums() {
            AuthorityValidator.validateAuthorityEnums(Set.of(Authority.values()));
        }

        @Test
        @DisplayName("should throw exception for null authority enums")
        void shouldThrowExceptionForNullAuthorityEnums() {
            assertThatThrownBy(() -> AuthorityValidator.validateAuthorityEnums(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Authorities required");
        }

        @Test
        @DisplayName("should accept empty authority enums")
        void shouldAcceptEmptyAuthorityEnums() {
            // No exception should be thrown
            AuthorityValidator.validateAuthorityEnums(Set.of());
        }
    }

    @Nested
    @DisplayName("Instantiation")
    class Instantiation {

        @Test
        @DisplayName("should not allow instantiation")
        void shouldNotAllowInstantiation() {
            assertThatThrownBy(() -> {
                var constructor = AuthorityValidator.class.getDeclaredConstructor();
                constructor.setAccessible(true);
                constructor.newInstance();
            })
                    .hasCauseInstanceOf(UnsupportedOperationException.class)
                    .getCause()
                    .hasMessageContaining("Utility class cannot be instantiated");
        }
    }
}
