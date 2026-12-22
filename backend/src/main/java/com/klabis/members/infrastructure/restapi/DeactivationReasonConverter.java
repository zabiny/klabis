package com.klabis.members.infrastructure.restapi;

import com.klabis.common.mapping.MapstructSpringMapperConfig;
import org.mapstruct.Mapper;
import org.springframework.core.convert.converter.Converter;

/**
 * Implements Spring's {@link Converter} (rather than a plain {@code @Mapper}) so {@code @WebMvcTest}
 * slices pick it up automatically — {@code WebMvcTypeExcludeFilter} always lets {@link Converter}
 * beans through, regardless of the test's {@code controllers} filter. Global {@code @RestControllerAdvice}
 * classes rely on this to use {@code ConversionService} without test-side wiring.
 */
@Mapper(config = MapstructSpringMapperConfig.class)
interface DeactivationReasonConverter extends Converter<DeactivationReason, com.klabis.members.domain.DeactivationReason> {

    @Override
    com.klabis.members.domain.DeactivationReason convert(DeactivationReason source);
}
