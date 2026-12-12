package com.klabis.notifications.application;

import com.klabis.common.templating.ThymeleafTemplateRenderer;
import com.klabis.common.users.UserId;
import com.klabis.members.MemberDto;
import com.klabis.members.MemberDtoBuilder;
import com.klabis.members.MemberId;
import com.klabis.members.Members;
import com.klabis.notifications.domain.NegativeBalanceHandler;
import com.klabis.notifications.domain.NegativeBalanceNotification;
import com.klabis.notifications.TestNotificationPropertiesConfiguration;
import com.klabis.notifications.domain.NotificationChannel;
import com.klabis.notifications.infrastructure.rendering.NegativeBalanceLinkBuilder;
import com.klabis.notifications.infrastructure.rendering.NotificationMessageFactory;
import com.klabis.notifications.infrastructure.rendering.NotificationRenderer;
import com.klabis.notifications.application.RenderedNotification;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.thymeleaf.autoconfigure.ThymeleafAutoConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.thymeleaf.TemplateEngine;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.when;

@DisplayName("negative-balance templates")
@SpringBootTest(classes = {ThymeleafAutoConfiguration.class, NegativeBalanceTemplatesTest.Config.class})
class NegativeBalanceTemplatesTest {

    private static final MemberId CHILD = new MemberId(UUID.randomUUID());
    private static final UserId GUARDIAN = new UserId(UUID.randomUUID());
    private static final Instant NOW = Instant.parse("2026-03-01T10:00:00Z");

    @TestConfiguration
    @Import({NegativeBalanceMapper.class, NotificationTypes.class, NotificationTypeRegistry.class,
            TestNotificationPropertiesConfiguration.class, NotificationRendering.class,
            NegativeBalanceLinkBuilder.class, NotificationMessageFactory.class,
            NotificationRenderer.class})
    static class Config {
        @Bean
        ThymeleafTemplateRenderer templateRenderer(TemplateEngine templateEngine) {
            return new ThymeleafTemplateRenderer(templateEngine);
        }

        @Bean
        NegativeBalanceHandler negativeBalanceHandler() {
            return new NegativeBalanceHandler();
        }
    }

    @MockitoBean
    private Members members;

    @Autowired
    private NotificationRendering renderer;

    @Autowired
    private NegativeBalanceHandler handler;

    private NegativeBalanceNotification forOwner(String balance) {
        MemberDto child = MemberDtoBuilder.builder().memberId(CHILD.uuid()).firstName("Jan").lastName("Novák").build();
        MemberDto guardian = MemberDtoBuilder.builder().memberId(GUARDIAN.uuid()).firstName("Eva")
                .lastName("Nováková").build();
        when(members.findByIds(anyCollection())).thenReturn(Map.of(CHILD, child, MemberId.fromUserId(GUARDIAN), guardian));
        return new NegativeBalanceNotification(CHILD.toUserId(), NOW, CHILD, new BigDecimal(balance));
    }

    private NegativeBalanceNotification forGuardian(String balance) {
        return (NegativeBalanceNotification) forOwner(balance).copyFor(GUARDIAN);
    }

    @Test
    @DisplayName("feed names the addressee and states the new balance in Kč")
    void feed() {
        RenderedNotification rendered = renderer.render(forOwner("-50"), NotificationChannel.FEED);

        assertThat(rendered.title()).isEqualTo("Záporný zůstatek: Jan Novák");
        assertThat(rendered.text()).isEqualTo("Zůstatek na účtu Jan Novák je -50 Kč.");
    }

    @Test
    @DisplayName("guardian copy of the feed names the child")
    void feedForGuardian() {
        RenderedNotification rendered = renderer.render(forGuardian("-30.5"), NotificationChannel.FEED);

        assertThat(rendered.title()).isEqualTo("Záporný zůstatek: Jan Novák");
        assertThat(rendered.text()).isEqualTo("Zůstatek na účtu Jan Novák je -30,5 Kč.");
    }

    @Test
    @DisplayName("push names the addressee and does not state the amount")
    void push() {
        RenderedNotification rendered = renderer.render(forOwner("-1234"), NotificationChannel.PUSH);

        assertThat(rendered.title()).isEqualTo("Záporný zůstatek: Jan Novák");
        assertThat(rendered.text()).isEqualTo("Zůstatek na účtu Jan Novák je záporný.");
        assertThat(rendered.text()).doesNotContain("1234").doesNotContain("Kč");
    }

    @Test
    @DisplayName("guardian copy of the push names the child")
    void pushForGuardian() {
        RenderedNotification rendered = renderer.render(forGuardian("-50"), NotificationChannel.PUSH);

        assertThat(rendered.title()).isEqualTo("Záporný zůstatek: Jan Novák");
        assertThat(rendered.text()).contains("Jan Novák");
    }

    @Test
    @DisplayName("e-mail names the addressee, states the balance and links to the account")
    void email() {
        RenderedNotification rendered = renderer.render(forOwner("-100"), NotificationChannel.EMAIL);

        assertThat(rendered.title()).isEqualTo("Záporný zůstatek: Jan Novák");
        assertThat(rendered.text()).contains("Jan Novák").contains("<span>-100</span> Kč")
                .contains("href=\"https://klabis.example.org/members/" + CHILD.uuid() + "/account\"");
    }

    @Test
    @DisplayName("guardian copy of the e-mail names the child and links to the child's account")
    void emailForGuardian() {
        RenderedNotification rendered = renderer.render(forGuardian("-30"), NotificationChannel.EMAIL);

        assertThat(rendered.title()).isEqualTo("Záporný zůstatek: Jan Novák");
        assertThat(rendered.text()).contains("Jan Novák")
                .contains("href=\"https://klabis.example.org/members/" + CHILD.uuid() + "/account\"");
    }

    @Test
    @DisplayName("all six templates exist")
    void templatesExist() {
        assertThat(NotificationRenderer.missingTemplates(handler.type())).isEmpty();
    }
}
