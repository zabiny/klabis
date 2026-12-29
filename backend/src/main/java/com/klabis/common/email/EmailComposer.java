package com.klabis.common.email;

import com.klabis.common.ClubProperties;
import com.klabis.common.templating.Template;
import com.klabis.common.templating.TemplateRenderer;
import io.soabase.recordbuilder.core.RecordBuilder;
import org.jspecify.annotations.Nullable;
import org.springframework.core.io.ClassPathResource;
import org.springframework.util.Assert;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.HashMap;
import java.util.Map;
import java.util.StringJoiner;
import java.util.function.Supplier;

/**
 * Builds both versions of an e-mail in the appearance shared by all e-mails.
 */
public class EmailComposer {

    private static final String LAYOUT = "templates/email/layout.html";
    // Fixed name: delivered e-mails keep pointing to it
    private static final String LOGO_PATH = "/email-logo.png";
    private static final String FOOTER = "Tuto zprávu poslal automaticky Klabis, neodpovídejte na ni.";

    private final TemplateRenderer templateRenderer;
    private final ClubProperties clubProperties;
    private final EmailProperties emailProperties;

    public EmailComposer(TemplateRenderer templateRenderer, ClubProperties clubProperties,
                         EmailProperties emailProperties) {
        this.templateRenderer = templateRenderer;
        this.clubProperties = clubProperties;
        this.emailProperties = emailProperties;
    }

    public record Link(String label, String url) {
        public Link {
            Assert.hasText(label, "Link label is required");
            Assert.hasText(url, "Link URL is required");
        }
    }

    /**
     * @param htmlContent     inserted into the layout unescaped, so it may come only from a rendered template
     * @param textContent     plain-text counterpart of the content, without heading, action and footer
     * @param noteBelowAction plain text shown under the button
     */
    @RecordBuilder
    public record Draft(
            String to,
            String subject,
            String heading,
            Supplier<String> htmlContent,
            String textContent,
            @Nullable Link action,
            @Nullable String noteBelowAction,
            @Nullable Link footerLink) {

        public Draft {
            Assert.hasText(to, "Recipient is required");
            Assert.hasText(subject, "Subject is required");
            Assert.hasText(heading, "Heading is required");
            Assert.notNull(htmlContent, "HTML content is required");
            Assert.hasText(textContent, "Text content is required");
        }
    }

    public EmailMessage compose(Draft draft) {
        return EmailMessage.multipart(draft.to(), draft.subject(), html(draft), plainText(draft));
    }

    private String html(Draft draft) {
        // HashMap: the optional parts are null
        Map<String, Object> variables = new HashMap<>();
        variables.put("clubName", clubProperties.getName());
        variables.put("logoUrl", UriComponentsBuilder.fromUriString(emailProperties.getBaseUrl())
                .path(LOGO_PATH)
                .toUriString());
        variables.put("heading", draft.heading());
        variables.put("content", draft.htmlContent().get());
        variables.put("action", draft.action());
        variables.put("note", draft.noteBelowAction());
        variables.put("footer", FOOTER);
        variables.put("footerLink", draft.footerLink());
        return templateRenderer.render(new Template(new ClassPathResource(LAYOUT), variables));
    }

    private String plainText(Draft draft) {
        StringJoiner paragraphs = new StringJoiner("\n\n", "", "\n");
        paragraphs.add(draft.heading());
        paragraphs.add(draft.textContent().strip());
        if (draft.action() != null) {
            paragraphs.add(asText(draft.action()));
        }
        if (draft.noteBelowAction() != null) {
            paragraphs.add(draft.noteBelowAction());
        }
        paragraphs.add(draft.footerLink() == null ? FOOTER : FOOTER + "\n" + asText(draft.footerLink()));
        return paragraphs.toString();
    }

    private static String asText(Link link) {
        return link.label() + ": " + link.url();
    }
}
