package com.klabis.common.templating;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.thymeleaf.TemplateSpec;
import org.thymeleaf.spring6.SpringTemplateEngine;
import org.thymeleaf.context.Context;
import org.thymeleaf.templatemode.TemplateMode;
import org.thymeleaf.templateresolver.StringTemplateResolver;

import java.util.Map;

/**
 * Renders templates using Thymeleaf template engine.
 */
public class ThymeleafTemplateRenderer implements TemplateRenderer {

    private static final Logger log = LoggerFactory.getLogger(ThymeleafTemplateRenderer.class);

    private final SpringTemplateEngine stringTemplateEngine;

    public ThymeleafTemplateRenderer() {
        this.stringTemplateEngine = new SpringTemplateEngine();
        this.stringTemplateEngine.setTemplateResolver(new StringTemplateResolver());
    }

    /**
     * Renders the content of the template resource (not a template name), in HTML mode for {@code .html}
     * resources and in TEXT mode otherwise.
     */
    @Override
    public String render(Template template) {
        try {
            Context context = new Context();
            context.setVariables(template.variables());

            TemplateMode mode = template.getTemplateName() != null && template.getTemplateName().endsWith(".html")
                    ? TemplateMode.HTML : TemplateMode.TEXT;
            String html = stringTemplateEngine.process(
                    new TemplateSpec(template.getTemplateContent(), mode), context);
            log.debug("Rendered template: {}", template.getTemplateName());
            return html;
        } catch (Exception e) {
            log.error("Failed to render template '{}': {}", template.getTemplateName(), e.getMessage());
            throw new TemplateRenderException("Failed to render template: " + template.getTemplateName(), e);
        }
    }

    /**
     * Exception thrown when template rendering fails.
     */
    public static class TemplateRenderException extends RuntimeException {
        public TemplateRenderException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}
