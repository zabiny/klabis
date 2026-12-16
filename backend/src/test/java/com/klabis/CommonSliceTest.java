package com.klabis;

import org.springframework.modulith.test.EnableScenarios;
import org.springframework.test.context.ActiveProfiles;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Restricts a {@code @SpringBootTest} or {@code @WebMvcTest} to the shared kernel {@code com.klabis.common}:
 * every type that belongs to a Modulith module is excluded from component scanning.
 * <p>
 * The filter is registered by {@link CommonSliceContextCustomizerFactory}.
 * <p>
 * {@code common} is not a module, so {@code @ApplicationModuleTest} cannot be used for it.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Inherited
@ActiveProfiles("test")
@EnableScenarios
public @interface CommonSliceTest {
}
