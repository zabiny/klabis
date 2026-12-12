package com.klabis.oris;

import com.klabis.oris.application.OrisEventImportQuery;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Mocks the always-available primary ports required by the web beans of the oris module.
 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
@Documented
@MockitoBean(types = OrisEventImportQuery.class)
public @interface OrisWebMvcMockitoBeans {
}
