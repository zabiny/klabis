package com.klabis.notifications.application;

import com.klabis.common.templating.ThymeleafTemplateRenderer;
import com.klabis.members.LegalGuardians;
import com.klabis.members.Members;
import com.klabis.notifications.TestNotificationPropertiesConfiguration;
import com.klabis.notifications.infrastructure.rendering.CapacityReachedLinkBuilder;
import com.klabis.notifications.infrastructure.rendering.GroupChangesLinkBuilder;
import com.klabis.notifications.infrastructure.rendering.GroupInvitationsLinkBuilder;
import com.klabis.notifications.infrastructure.rendering.NegativeBalanceLinkBuilder;
import com.klabis.notifications.infrastructure.rendering.NotificationMessageFactory;
import com.klabis.notifications.infrastructure.rendering.NotificationRenderer;
import com.klabis.notifications.infrastructure.rendering.RegistrationsByOthersLinkBuilder;
import com.klabis.notifications.infrastructure.rendering.TrainingGroupPlacementLinkBuilder;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Single shared context of the tests that render the real templates of all registered notification types.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Documented
@SpringJUnitConfig(NotificationTemplatesContext.Config.class)
@MockitoBean(types = {Members.class, LegalGuardians.class})
@interface NotificationTemplatesContext {

    @TestConfiguration
    @Import({NotificationsConfiguration.class, NotificationTypes.class, NotificationTypeRegistry.class,
            NotificationRendering.class, NotificationMessageFactory.class, NotificationRenderer.class,
            TestNotificationPropertiesConfiguration.class,
            CapacityReachedMapper.class, GroupChangesMapper.class, GroupInvitationsMapper.class,
            NegativeBalanceMapper.class, RegistrationsByOthersMapper.class, TrainingGroupPlacementMapper.class,
            CapacityReachedLinkBuilder.class, GroupChangesLinkBuilder.class, GroupInvitationsLinkBuilder.class,
            NegativeBalanceLinkBuilder.class, RegistrationsByOthersLinkBuilder.class,
            TrainingGroupPlacementLinkBuilder.class})
    class Config {
        @Bean
        ThymeleafTemplateRenderer templateRenderer() {
            return new ThymeleafTemplateRenderer();
        }
    }
}
