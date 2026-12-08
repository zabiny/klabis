package com.klabis.common.tagging.infrastructure.restapi;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.exceptions.InsufficientAuthorityException;
import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.tagging.TagId;
import com.klabis.common.tagging.TaggableRef;
import com.klabis.common.tagging.TaggableType;
import com.klabis.common.tagging.application.TaggingPort;
import com.klabis.common.tagging.domain.Tag;
import com.klabis.common.ui.HalResponseContext;
import com.klabis.common.ui.RootModel;
import com.klabis.common.users.Authority;
import org.jmolecules.architecture.hexagonal.PrimaryAdapter;
import org.springframework.core.convert.ConversionService;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Set;
import java.util.UUID;

import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;

@RestController
@RequestMapping(produces = MediaTypes.HAL_FORMS_JSON_VALUE)
@PrimaryAdapter
class TagController implements TagsApi {

    private final TaggingPort taggingPort;
    private final AuthorizationEvaluator authorizationEvaluator;
    private final ConversionService conversionService;

    TagController(TaggingPort taggingPort, AuthorizationEvaluator authorizationEvaluator,
                  ConversionService conversionService) {
        this.taggingPort = taggingPort;
        this.authorizationEvaluator = authorizationEvaluator;
        this.conversionService = conversionService;
    }

    @Override
    public ResponseEntity<List<TagResponse>> listTags() {
        if (!authorizationEvaluator.has(Authority.TAGS_ASSIGN)) {
            throw new InsufficientAuthorityException(Authority.TAGS_ASSIGN.getValue());
        }
        List<Tag> tags = taggingPort.listTags();

        HalResponseContext.setDomainList(tags);
        return ResponseEntity.ok(tags.stream()
                .map(tag -> conversionService.convert(tag, TagResponse.class))
                .toList());
    }

    @Override
    public ResponseEntity<List<TagOptionResponse>> listTagOptions(TaggableObjectTypeParam objectType,
                                                                  Boolean assignable) {
        TaggableType type = taggableType(objectType);
        Set<TagId> allowed = Boolean.TRUE.equals(assignable) ? taggingPort.assignableTags(type) : null;
        return ResponseEntity.ok(taggingPort.options(type).stream()
                .filter(tag -> allowed == null || allowed.contains(tag.id()))
                .map(tag -> TagOptionResponseBuilder.builder()
                        .value(tag.id().toString())
                        .prompt(tag.name())
                        .build())
                .toList());
    }

    @Override
    public ResponseEntity<List<ListAssignedTags200ResponseInner>> listAssignedTags(TaggableObjectTypeParam objectType,
                                                                      UUID objectId) {
        return ResponseEntity.ok(taggingPort.tagsOf(new TaggableRef(taggableType(objectType), objectId)).stream()
                .map(tag -> ListAssignedTags200ResponseInnerBuilder.builder()
                        .id(tag.id().uuid())
                        .name(tag.name())
                        .build())
                .toList());
    }

    private static TaggableType taggableType(TaggableObjectTypeParam param) {
        return TaggableType.valueOf(param.getValue());
    }
}

/**
 * TAGS:ASSIGN can be held over specific tags, which does not entitle to the tag list, so the link is gated on
 * the grant over all tags, the same check {@link TagController#listTags()} makes.
 */
@MvcComponent
class TagsRootLinkProcessor implements RepresentationModelProcessor<EntityModel<RootModel>> {

    private final AuthorizationEvaluator authorizationEvaluator;

    TagsRootLinkProcessor(AuthorizationEvaluator authorizationEvaluator) {
        this.authorizationEvaluator = authorizationEvaluator;
    }

    @Override
    public EntityModel<RootModel> process(EntityModel<RootModel> model) {
        if (authorizationEvaluator.has(Authority.TAGS_ASSIGN)) {
            model.add(linkTo(methodOn(TagsApi.class).listTags()).withRel("tags"));
        }
        return model;
    }
}
