package com.klabis.common.tagging.infrastructure.restapi;

import com.klabis.common.mapping.MapstructSpringMapperConfig;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.domain.Tag;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.springframework.core.convert.converter.Converter;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

@Mapper(config = MapstructSpringMapperConfig.class)
interface TagResponseConverter extends Converter<Tag, TagResponse> {

    @Override
    @Mapping(target = "id", source = "id.value")
    @Mapping(target = "sourceKind", source = "source.kind")
    TagResponse convert(Tag tag);

    default List<String> objectTypeNames(Set<TaggableType> types) {
        return types.stream().sorted(Comparator.naturalOrder()).map(Enum::name).toList();
    }
}
