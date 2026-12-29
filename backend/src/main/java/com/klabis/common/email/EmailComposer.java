package com.klabis.common.email;

import com.klabis.common.ClubProperties;
import com.klabis.common.templating.Template;
import com.klabis.common.templating.TemplateRenderer;
import io.soabase.recordbuilder.core.RecordBuilder;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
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

    private static final Logger log = LoggerFactory.getLogger(EmailComposer.class);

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
     * @param contentTemplate name of the template behind {@code htmlContent}, for the log of a rendering failure
     * @param htmlContent     inserted into the layout unescaped, so it may come only from a rendered template
     * @param textContent     plain-text counterpart of the content, without heading, action and footer
     * @param noteBelowAction plain text shown under the button
     */
    @RecordBuilder
    public record Draft(
            String to,
            String subject,
            String heading,
            String contentTemplate,
            Supplier<String> htmlContent,
            String textContent,
            @Nullable Link action,
            @Nullable String noteBelowAction,
            @Nullable Link footerLink) {

        public Draft {
            Assert.hasText(to, "Recipient is required");
            Assert.hasText(subject, "Subject is required");
            Assert.hasText(heading, "Heading is required");
            Assert.hasText(contentTemplate, "Content template is required");
            Assert.notNull(htmlContent, "HTML content is required");
            Assert.hasText(textContent, "Text content is required");
        }
    }

    /**
     * The message has the plain-text version only when the HTML one cannot be rendered.
     */
    public EmailMessage compose(Draft draft) {
        String text = plainText(draft);
        try {
            return EmailMessage.multipart(draft.to(), draft.subject(), html(draft), text);
        } catch (RuntimeException e) {
            // The exception message is left out: it may quote the values being rendered
            log.error("HTML e-mail from content template {} and layout {} cannot be rendered ({}), sending plain text only",
                    draft.contentTemplate(), LAYOUT, e.getClass().getName());
            return EmailMessage.text(draft.to(), draft.subject(), text);
        }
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
