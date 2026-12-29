package com.klabis.common.email;

import com.klabis.common.ClubProperties;
import com.klabis.common.templating.TemplateRenderer;
import com.klabis.common.templating.ThymeleafTemplateRenderer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.mail.javamail.JavaMailSender;

@Configuration
public class EmailConfiguration {

    @Bean
    @Profile("email")
    public EmailService javaMailEmailService(JavaMailSender javaMailSender, EmailProperties emailProperties) {
        return new JavaMailEmailService(javaMailSender, emailProperties);
    }

    @Bean
    @Profile("!email")
    public EmailService loggingEmailService(EmailProperties emailProperties) {
        return new LoggingEmailService(emailProperties);
    }

    @Bean
    ThymeleafTemplateRenderer templateRenderer() {
        return new ThymeleafTemplateRenderer();
    }

    @Bean
    EmailComposer emailComposer(TemplateRenderer templateRenderer, ClubProperties clubProperties,
                                EmailProperties emailProperties) {
        return new EmailComposer(templateRenderer, clubProperties, emailProperties);
    }

}
