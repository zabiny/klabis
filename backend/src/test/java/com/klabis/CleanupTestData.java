package com.klabis;

import com.klabis.common.ClockConfiguration;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.jdbc.Sql;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.ANNOTATION_TYPE, ElementType.TYPE, ElementType.METHOD})
@Sql(executionPhase = Sql.ExecutionPhase.BEFORE_TEST_CLASS, scripts = {"classpath:/db/cleanup.sql"})
@Sql(executionPhase = Sql.ExecutionPhase.AFTER_TEST_CLASS, scripts = {"classpath:/db/cleanup.sql"})
// DataJdbcTest slices scan every @Repository bean of the application; those that need the application time
// (e.g. the events adapters) fail to start without the Clock bean.
@Import(ClockConfiguration.class)
public @interface CleanupTestData {
}
