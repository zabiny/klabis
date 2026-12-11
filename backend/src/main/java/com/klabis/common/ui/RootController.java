package com.klabis.common.ui;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.mvc.MvcComponent;
import com.klabis.common.security.KlabisJwtAuthenticationToken;
import com.klabis.common.users.Authority;
import com.klabis.common.users.infrastructure.restapi.RootApi;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.Link;
import org.springframework.hateoas.MediaTypes;
import org.springframework.hateoas.server.RepresentationModelProcessor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * API root resource for HAL+JSON navigation.
 */
@RestController
@RequestMapping(produces = {MediaTypes.HAL_JSON_VALUE, MediaTypes.HAL_FORMS_JSON_VALUE})
class RootController implements RootApi {

    // Links are added in postprocessors from respective modules, bound on EntityModel<RootModel>.
    @Override
    public ResponseEntity<RootModel> rootNavigation() {
        HalResponseContext.markHalResource();
        return ResponseEntity.ok(new RootModel());
    }

}

/**
 * Adds the {@code admin} link that unlocks developer-only UI affordances (raw API response
 * inspection, admin route-limiting mode). Gated on the {@link Authority#SYSTEM_ADMINISTRATOR} authority,
 * which the bootstrap admin holds implicitly.
 */
@MvcComponent
class RootAdminLinkProcessor implements RepresentationModelProcessor<EntityModel<RootModel>> {

    private final AuthorizationEvaluator authorizationEvaluator;

    RootAdminLinkProcessor(AuthorizationEvaluator authorizationEvaluator) {
        this.authorizationEvaluator = authorizationEvaluator;
    }

    @Override
    public EntityModel<RootModel> process(EntityModel<RootModel> model) {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication instanceof KlabisJwtAuthenticationToken
            && authentication.isAuthenticated()
            && authorizationEvaluator.has(Authority.SYSTEM_ADMINISTRATOR)) {
            model.add(Link.of("/admin").withRel("admin"));
        }
        return model;
    }
}
