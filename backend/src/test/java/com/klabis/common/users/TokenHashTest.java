package com.klabis.common.users;

import com.klabis.common.users.domain.TokenHash;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@DisplayName("TokenHash Value Object Tests")
class TokenHashTest {

    private static final String VALID_HASH_64_CHARS = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";
    private static final String VALID_PLAIN_TOKEN = "uuid-token-string-to-hash";

    @Nested
    @DisplayName("hash() method")
    class HashMethod {

        @Test
        @DisplayName("should hash plain token")
        void shouldHashPlainToken() {
            // When
            TokenHash hash = TokenHash.hash(VALID_PLAIN_TOKEN);

            // Then
            assertThat(hash).isNotNull();
            assertThat(hash.getValue()).hasSize(64); // SHA-256 produces 64 hex chars
            assertThat(hash.getValue()).matches("^[0-9a-fA-F]{64}$");
        }

        @Test
        @DisplayName("should produce same hash for same input")
        void shouldProduceSameHashForSameInput() {
            // When
            TokenHash hash1 = TokenHash.hash(VALID_PLAIN_TOKEN);
            TokenHash hash2 = TokenHash.hash(VALID_PLAIN_TOKEN);

            // Then
            assertThat(hash1).isEqualTo(hash2);
            assertThat(hash1.getValue()).isEqualTo(hash2.getValue());
        }

        @Test
        @DisplayName("should produce different hashes for different inputs")
        void shouldProduceDifferentHashesForDifferentInputs() {
            // When
            TokenHash hash1 = TokenHash.hash("token-one");
            TokenHash hash2 = TokenHash.hash("token-two");

            // Then
            assertThat(hash1).isNotEqualTo(hash2);
            assertThat(hash1.getValue()).isNotEqualTo(hash2.getValue());
        }

        @ParameterizedTest
        @NullSource
        @ValueSource(strings = {"", "  "})
        @DisplayName("should reject a missing or blank plain token")
        void shouldRejectBlankPlainTokenForHashing(String plainToken) {
            assertThatThrownBy(() -> TokenHash.hash(plainToken))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Plain token is required");
        }

        @Test
        @DisplayName("should hash special characters in token")
        void shouldHashSpecialCharactersInToken() {
            // Given
            String tokenWithSpecialChars = "token-UUID_123!@#$%^&*()";

            // When
            TokenHash hash = TokenHash.hash(tokenWithSpecialChars);

            // Then
            assertThat(hash).isNotNull();
            assertThat(hash.matches(tokenWithSpecialChars)).isTrue();
        }
    }

    @Nested
    @DisplayName("matches() method")
    class MatchesMethod {

        @Test
        @DisplayName("should match correct plain token")
        void shouldMatchCorrectPlainToken() {
            // Given
            TokenHash hash = TokenHash.hash(VALID_PLAIN_TOKEN);

            // When/Then
            assertThat(hash.matches(VALID_PLAIN_TOKEN)).isTrue();
        }

        @ParameterizedTest
        @ValueSource(strings = {"wrong-token", "short", "this-is-a-much-longer-token-string"})
        @DisplayName("should not match incorrect plain token")
        void shouldNotMatchIncorrectPlainToken(String incorrectToken) {
            TokenHash hash = TokenHash.hash(VALID_PLAIN_TOKEN);

            assertThat(hash.matches(incorrectToken)).isFalse();
        }

        @Test
        @DisplayName("should not match null token")
        void shouldNotMatchNullToken() {
            // Given
            TokenHash hash = TokenHash.hash(VALID_PLAIN_TOKEN);

            // When/Then
            assertThat(hash.matches(null)).isFalse();
        }

        @Test
        @DisplayName("SECURITY: constant-time comparison handles single character differences")
        void constantTimeComparisonHandlesSingleCharacterDifferences() {
            // Given
            String token = "token-with-single-char-difference-test";
            String[] variations = {
                    "Xoken-with-single-char-difference-test", // First char different
                    "tXken-with-single-char-difference-test", // Second char different
                    "tokXn-with-single-char-difference-test", // Middle char different
                    "token-with-single-char-difference-tesX", // Second to last char different
                    "token-with-single-char-difference-test"  // Exact match (last char)
            };

            TokenHash hash = TokenHash.hash(token);

            // When/Then - all comparisons should complete without early exit
            for (String variation : variations) {
                boolean result = hash.matches(variation);

                // Only the exact match should return true
                if (variation.equals(token)) {
                    assertThat(result).isTrue();
                } else {
                    assertThat(result).isFalse();
                }
            }
        }
    }

    @Nested
    @DisplayName("fromHashedValue() method")
    class FromHashedValueMethod {

        @Test
        @DisplayName("should create hash from valid hashed value")
        void shouldCreateHashFromValidHashedValue() {
            // When
            TokenHash hash = TokenHash.fromHashedValue(VALID_HASH_64_CHARS);

            // Then
            assertThat(hash.getValue()).isEqualTo(VALID_HASH_64_CHARS);
        }

        @Test
        @DisplayName("should reject null hashed value")
        void shouldRejectNullHashedValue() {
            assertThatThrownBy(() -> TokenHash.fromHashedValue(null))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Token hash is required");
        }

        @Test
        @DisplayName("should reject empty hashed value")
        void shouldRejectEmptyHashedValue() {
            assertThatThrownBy(() -> TokenHash.fromHashedValue("  "))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Token hash is required");
        }

        @Test
        @DisplayName("should reject hashed value with wrong length")
        void shouldRejectHashedValueWithWrongLength() {
            String wrongLength = "0123456789abcdef"; // Only 16 chars

            assertThatThrownBy(() -> TokenHash.fromHashedValue(wrongLength))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Token hash must be exactly 64 characters");
        }

        @Test
        @DisplayName("should reject hashed value with invalid characters")
        void shouldRejectHashedValueWithInvalidCharacters() {
            String invalidChars = "0123456789abcdefghij0123456789abcdefghij0123456789abcdefghij0124"; // Contains 'g', 'h', 'i', 'j'

            assertThatThrownBy(() -> TokenHash.fromHashedValue(invalidChars))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Token hash must contain only hexadecimal characters");
        }

        @Test
        @DisplayName("should be case insensitive for hex characters")
        void shouldBeCaseInsensitiveForHexCharacters() {
            // Given
            String uppercase = "0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF";
            String lowercase = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

            // When
            TokenHash hash1 = TokenHash.fromHashedValue(uppercase);
            TokenHash hash2 = TokenHash.fromHashedValue(lowercase);

            // Then - both should be valid, though they're different values
            assertThat(hash1.getValue()).isEqualTo(uppercase);
            assertThat(hash2.getValue()).isEqualTo(lowercase);
        }
    }

    @Nested
    @DisplayName("Object methods (equals, hashCode, toString)")
    class ObjectMethods {

        @Test
        @DisplayName("should implement equals correctly")
        void shouldImplementEqualsCorrectly() {
            // Given
            TokenHash hash1 = TokenHash.fromHashedValue(VALID_HASH_64_CHARS);
            TokenHash hash2 = TokenHash.fromHashedValue(VALID_HASH_64_CHARS);
            TokenHash hash3 = TokenHash.fromHashedValue(
                    "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdee");

            // Then
            assertThat(hash1).isEqualTo(hash2);
            assertThat(hash1).isNotEqualTo(hash3);
        }

        @Test
        @DisplayName("should implement hashCode correctly")
        void shouldImplementHashCodeCorrectly() {
            // Given
            TokenHash hash1 = TokenHash.fromHashedValue(VALID_HASH_64_CHARS);
            TokenHash hash2 = TokenHash.fromHashedValue(VALID_HASH_64_CHARS);

            // Then
            assertThat(hash1.hashCode()).isEqualTo(hash2.hashCode());
        }

        @Test
        @DisplayName("should have meaningful toString without exposing full hash")
        void shouldHaveMeaningfulToStringWithoutExposingFullHash() {
            // Given
            TokenHash hash = TokenHash.fromHashedValue(VALID_HASH_64_CHARS);

            // When
            String toString = hash.toString();

            // Then
            assertThat(toString).contains("TokenHash");
            assertThat(toString).contains("***"); // Redacted indicator
            assertThat(toString).doesNotContain(VALID_HASH_64_CHARS); // Full hash not exposed
            assertThat(toString).endsWith("89abcdef]"); // Shows last 8 chars (including brackets)
        }
    }
}
