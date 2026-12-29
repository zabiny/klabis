package com.klabis.common.email;

import com.klabis.common.ClubProperties;
import com.klabis.common.templating.TemplateRenderer;
import com.klabis.common.templating.ThymeleafTemplateRenderer;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;

import static org.assertj.core.api.Assertions.assertThat;

@ExtendWith(OutputCaptureExtension.class)
@DisplayName("EmailComposer")
class EmailComposerTest {

    private static final String FOOTER = "Tuto zprávu poslal automaticky Klabis, neodpovídejte na ni.";
    private static final String ACTION_URL = "https://klabis.example/events/1b2c";

    private final EmailComposer composer = composer("SK Brno Žabovřesky", "https://klabis.example");

    @Test
    @DisplayName("builds both versions with heading, content, button, visible address, logo and footer")
    void composesBothVersions() {
        EmailMessage message = composer.compose(draft()
                .action(new EmailComposer.Link("Otevřít v Klabisu", ACTION_URL))
                .build());

        assertThat(message.to()).isEqualTo("eva@example.com");
        assertThat(message.subject()).isEqualTo("Předmět");
        assertThat(message.htmlBody())
                .containsPattern("<h1[^>]*>Nadpis zprávy</h1>")
                .contains("<p>Obsah zprávy</p>")
                .containsPattern("<a[^>]*href=\"" + ACTION_URL + "\"[^>]*>Otevřít v Klabisu</a>")
                .containsPattern(">" + ACTION_URL + "</a>")
                .containsPattern("<img[^>]*src=\"https://klabis.example/email-logo.png\"[^>]*>")
                .containsPattern("<img[^>]*alt=\"SK Brno Žabovřesky\"[^>]*>")
                .contains(FOOTER);
        assertThat(message.textBody())
                .contains("Nadpis zprávy")
                .contains("Obsah zprávy v textu")
                .contains("Otevřít v Klabisu: " + ACTION_URL)
                .contains(FOOTER);
    }

    @Test
    @DisplayName("has no button and no address when there is no action")
    void noButtonWithoutAction() {
        EmailMessage message = composer.compose(draft().build());

        assertThat(message.htmlBody())
                .doesNotContain("<a ")
                .doesNotContain("Nefunguje tlačítko");
        assertThat(message.textBody()).doesNotContain("http");
    }

    @Test
    @DisplayName("shows the note below the button and above the address, in both versions")
    void noteBelowAction() {
        EmailMessage message = composer.compose(draft()
                .action(new EmailComposer.Link("Otevřít v Klabisu", ACTION_URL))
                .noteBelowAction("Platnost odkazu: 4 h.")
                .build());

        assertThat(message.htmlBody()).containsSubsequence(
                "Otevřít v Klabisu</a>", "Platnost odkazu: 4 h.", "Nefunguje tlačítko");
        assertThat(message.textBody()).containsSubsequence(ACTION_URL, "Platnost odkazu: 4 h.", FOOTER);
    }

    @Test
    @DisplayName("adds the footer link to both versions")
    void footerLink() {
        EmailMessage message = composer.compose(draft()
                .footerLink(new EmailComposer.Link("Nastavení notifikací",
                        "https://klabis.example/settings/notifications"))
                .build());

        assertThat(message.htmlBody()).containsSubsequence(FOOTER,
                "href=\"https://klabis.example/settings/notifications\"", "Nastavení notifikací</a>");
        assertThat(message.textBody()).containsSubsequence(FOOTER,
                "Nastavení notifikací: https://klabis.example/settings/notifications");
    }

    @Test
    @DisplayName("escapes the heading and the club name")
    void escapesHeadingAndClubName() {
        EmailComposer hostile = composer("Klub <b>\"A\"</b>", "https://klabis.example/");

        EmailMessage message = hostile.compose(draft().heading("<script>x</script>").build());

        assertThat(message.htmlBody())
                .doesNotContain("<script>")
                .doesNotContain("<b>")
                .contains("&lt;script&gt;x&lt;/script&gt;")
                .contains("Klub &lt;b&gt;&quot;A&quot;&lt;/b&gt;")
                .contains("src=\"https://klabis.example/email-logo.png\"");
    }

    @Test
    @DisplayName("sends plain text only and logs the template without personal data when the content cannot be rendered")
    void plainTextWhenContentFails(CapturedOutput output) {
        EmailMessage message = composer.compose(draft()
                .htmlContent(() -> {
                    throw new IllegalStateException("Cannot render for Jan Novák eva@example.com");
                })
                .build());

        assertThat(message.hasHtmlBody()).isFalse();
        assertThat(message.textBody()).contains("Nadpis zprávy", "Obsah zprávy v textu", FOOTER);
        assertThat(output).contains("ERROR", "email/content.html")
                .doesNotContain("eva@example.com")
                .doesNotContain("Novák");
    }

    @Test
    @DisplayName("sends plain text only when the layout cannot be rendered")
    void plainTextWhenLayoutFails(CapturedOutput output) {
        TemplateRenderer failing = template -> {
            throw new IllegalStateException("Cannot render for eva@example.com");
        };
        EmailComposer broken = new EmailComposer(failing, new ClubProperties(),
                EmailProperties.withFrom("noreply@klabis.cz"));

        EmailMessage message = broken.compose(draft().build());

        assertThat(message.hasHtmlBody()).isFalse();
        assertThat(message.textBody()).contains("Obsah zprávy v textu");
        assertThat(output).contains("ERROR", "templates/email/layout.html", "email/content.html")
                .doesNotContain("eva@example.com");
    }

    private static EmailComposerDraftBuilder draft() {
        return EmailComposerDraftBuilder.builder()
                .to("eva@example.com")
                .subject("Předmět")
                .heading("Nadpis zprávy")
                .contentTemplate("email/content.html")
                .htmlContent(() -> "<p>Obsah zprávy</p>")
                .textContent("Obsah zprávy v textu");
    }

    private static EmailComposer composer(String clubName, String baseUrl) {
        ClubProperties club = new ClubProperties();
        club.setName(clubName);
        EmailProperties email = EmailProperties.withFrom("noreply@klabis.cz");
        email.setBaseUrl(baseUrl);
        return new EmailComposer(new ThymeleafTemplateRenderer(), club, email);
    }
}
