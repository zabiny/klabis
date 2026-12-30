package com.klabis.events.domain;

import com.klabis.events.WebsiteUrl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.*;

@DisplayName("WebsiteUrl Value Object Tests")
class WebsiteUrlTest {

    @Nested
    @DisplayName("Valid URLs")
    class ValidUrls {

        @ParameterizedTest
        @ValueSource(strings = {
                    "http://example.com",
                    "https://example.com",
                    "https://example.com/events/2024",
                    "https://example.com/events?year=2024&type=race",
                    "https://example.com:8080",
                    "https://events.example.com",
                    "https://example.com/page#section"
        })
        @DisplayName("Should accept valid http and https URLs")
        void shouldAcceptValidUrl(String url) {
            assertThat(WebsiteUrl.of(url).value()).isEqualTo(url);
        }
    }

    @Nested
    @DisplayName("Invalid Schemes")
    class InvalidSchemes {

        static Stream<Arguments> wrongSchemeUrls() {
            return Stream.of(
                    Arguments.of("ftp://example.com", "Website URL must use http or https protocol"),
                    Arguments.of("file:///path/to/file", "Website URL must use http or https protocol"),
                    Arguments.of("mailto:test@example.com", "Website URL must use http or https protocol"),
                    Arguments.of("example.com", "Invalid URL format"));
        }

        @ParameterizedTest(name = "'{0}' -> {1}")
        @MethodSource("wrongSchemeUrls")
        @DisplayName("Should reject a URL without an http or https scheme")
        void shouldRejectWrongScheme(String input, String expectedMessage) {
            assertThatThrownBy(() -> WebsiteUrl.of(input))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining(expectedMessage);
        }
    }

    @Nested
    @DisplayName("Invalid Format")
    class InvalidFormat {

        static Stream<Arguments> malformedUrls() {
            return Stream.of(
                    Arguments.of("not a url", "Invalid URL format"),
                    Arguments.of("https://example .com", "Invalid URL format"),
                    Arguments.of("https://example.com/<invalid>", "Invalid URL format"));
        }

        @ParameterizedTest(name = "'{0}' -> {1}")
        @MethodSource("malformedUrls")
        @DisplayName("Should reject a malformed URL")
        void shouldRejectMalformed(String input, String expectedMessage) {
            assertThatThrownBy(() -> WebsiteUrl.of(input))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining(expectedMessage);
        }
    }

    @Nested
    @DisplayName("Null and Blank Rejection")
    class NullAndBlankRejection {

        static Stream<Arguments> missingUrls() {
            return Stream.of(
                    Arguments.of(null, "Website URL is required"),
                    Arguments.of("   ", "Website URL is required"),
                    Arguments.of("", "Website URL is required"));
        }

        @ParameterizedTest(name = "'{0}' -> {1}")
        @MethodSource("missingUrls")
        @DisplayName("Should reject a missing URL")
        void shouldRejectMissingUrl(String input, String expectedMessage) {
            assertThatThrownBy(() -> WebsiteUrl.of(input))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining(expectedMessage);
        }
    }

    @Nested
    @DisplayName("Normalization")
    class Normalization {

        @Test
        @DisplayName("Should trim whitespace from URL")
        void shouldTrimWhitespaceFromUrl() {
            // Given
            String url = "  https://example.com  ";

            // When
            WebsiteUrl websiteUrl = WebsiteUrl.of(url);

            // Then
            assertThat(websiteUrl.value()).isEqualTo("https://example.com");
        }
    }
}
