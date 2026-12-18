package com.klabis;

import com.klabis.common.tagging.application.TaggingPort;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.autoproxy.DefaultAdvisorAutoProxyCreator;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationContext;
import org.springframework.util.ClassUtils;

import static org.assertj.core.api.Assertions.assertThat;

@KlabisModuleTest(module = "sync")
@DisplayName("@KlabisModuleTest common beans")
class KlabisModuleTestCommonBeansTest {

    @Autowired
    private ApplicationContext context;

    @Test
    @DisplayName("contains beans of the shared kernel com.klabis.common")
    void containsCommonBeans() {
        assertThat(context.getBeanNamesForType(TaggingPort.class)).isNotEmpty();
    }

    @Test
    @DisplayName("does not contain test configurations nested in common tests")
    void doesNotContainTestConfigurationsOfCommonTests() throws ClassNotFoundException {
        Class<?> nestedTestConfiguration = ClassUtils.forName(
                "com.klabis.common.users.infrastructure.restapi.HasAuthorityAspectTest$HasAuthorityInterceptorTestConfiguration",
                getClass().getClassLoader());

        assertThat(context.getBeanNamesForType(nestedTestConfiguration)).isEmpty();
        assertThat(context.getBeanNamesForType(DefaultAdvisorAutoProxyCreator.class)).isEmpty();
    }
}
