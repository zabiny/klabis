package com.klabis.notifications;

import com.klabis.notifications.application.NotificationDevicesPort;
import com.klabis.notifications.application.NotificationFeedPort;
import com.klabis.notifications.infrastructure.rendering.NotificationMessageFactory;
import com.klabis.notifications.infrastructure.rendering.NotificationRenderer;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Documented
@MockitoBean(types = {
        NotificationDevicesPort.class,
        NotificationFeedPort.class,
        NotificationRenderer.class,
        NotificationMessageFactory.class,
        PushNotifications.class
})
public @interface NotificationsWebMvcMockitoBeans {
}
