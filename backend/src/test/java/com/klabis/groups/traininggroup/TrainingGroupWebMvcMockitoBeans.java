package com.klabis.groups.traininggroup;

import com.klabis.groups.traininggroup.application.TrainingGroupManagementPort;
import com.klabis.groups.traininggroup.application.TrainingGroupViewPort;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Mocks the ports required by the web beans of the training group module (controllers, exception handlers, link
 * processors) so that other modules' {@code @WebMvcTest} slices can load its web beans without its application layer.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Documented
@MockitoBean(types = {
        TrainingGroupManagementPort.class,
        TrainingGroupViewPort.class
})
public @interface TrainingGroupWebMvcMockitoBeans {
}
