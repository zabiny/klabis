package com.klabis.common.ui;

import com.klabis.CommonSliceTest;
import com.klabis.common.WithKlabisMockUser;
import jakarta.validation.constraints.NotNull;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.HttpMethod;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

import static com.klabis.common.ui.HalFormsSupport.klabisAfford;
import static com.klabis.common.ui.HalFormsSupport.klabisLinkTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.empty;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@CommonSliceTest
@AutoConfigureMockMvc
@Import(CommonUiExampleControllers.class)
@DisplayName("HAL-FORMS template customisation")
class HalFormsCustomizationTest {

    @Autowired
    MockMvc mockMvc;

    private ResultActions perform(String scenario) throws Exception {
        return mockMvc.perform(get("/api/testCustomization/" + scenario).contentType(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andExpect(status().isOk());
    }

    private static String property(String template, String name) {
        return "$._templates.%s.properties[?(@.name == '%s')]".formatted(template, name);
    }

    @Test
    @WithKlabisMockUser
    @DisplayName("hidden property is not in the template, together with its options")
    void hiddenPropertyIsRemoved() throws Exception {
        perform("hidden")
                .andExpect(jsonPath(property("edit", "category")).value(empty()))
                .andExpect(jsonPath(property("edit", "note")).value(empty()))
                .andExpect(jsonPath(property("edit", "reason")).isNotEmpty())
                .andExpect(jsonPath("$._templates.edit.properties[*].options").value(empty()));
    }

    @Test
    @WithKlabisMockUser
    @DisplayName("readOnly and required are emitted")
    void readOnlyAndRequiredAreEmitted() throws Exception {
        perform("flags")
                .andExpect(jsonPath(property("edit", "category") + ".readOnly").value(true))
                .andExpect(jsonPath(property("edit", "note") + ".required").value(true))
                .andExpect(jsonPath(property("edit", "reason") + ".required").value(empty()));
    }

    @Test
    @WithKlabisMockUser
    @DisplayName("hidden wins over readOnly, readOnly wins over required")
    void precedence() throws Exception {
        perform("precedence")
                .andExpect(jsonPath(property("edit", "category")).value(empty()))
                .andExpect(jsonPath(property("edit", "note") + ".readOnly").value(true))
                .andExpect(jsonPath(property("edit", "note") + ".required").value(empty()));
    }

    @Test
    @WithKlabisMockUser
    @DisplayName("required survives on PATCH, where only the named properties are required")
    void requiredOnPatch() throws Exception {
        perform("patch")
                .andExpect(jsonPath("$._templates.amend.method").value("PATCH"))
                .andExpect(jsonPath(property("amend", "note") + ".required").value(true))
                .andExpect(jsonPath(property("amend", "category") + ".required").value(empty()))
                .andExpect(jsonPath(property("amend", "note") + ".type").value("text"))
                .andExpect(jsonPath(property("amend", "category") + ".options.inline[0]").value("Elite"));
    }

    @Test
    @WithKlabisMockUser
    @DisplayName("PATCH with nothing required by name keeps the validation-required properties optional")
    void patchWithoutRequire() throws Exception {
        perform("patchWithoutRequire")
                .andExpect(jsonPath("$._templates.amend.method").value("PATCH"))
                .andExpect(jsonPath(property("amend", "category")).isNotEmpty())
                .andExpect(jsonPath(property("amend", "category") + ".required").value(empty()));
    }

    @Test
    @DisplayName("only a PATCH naming required properties is built as PUT")
    void patchWithoutRequireIsNotDisguised() {
        // the serialized template looks the same either way, so only the decision itself can be checked
        assertThat(HalFormsSupport.PutDisguise.neededBy(HttpMethod.PATCH, HalFormsCustomization.none())).isEmpty();
    }

    @Test
    @WithKlabisMockUser
    @DisplayName("options of one affordance do not leak to another")
    void optionsDoNotLeak() throws Exception {
        perform("twoTemplates")
                .andExpect(jsonPath(property("edit", "category") + ".options.inline[0]").value("Elite"))
                .andExpect(jsonPath(property("rename", "category") + ".options").value(empty()))
                .andExpect(jsonPath(property("rename", "note")).isNotEmpty());
    }

    @Nested
    @DisplayName("unknown property name fails when the affordance is built")
    class UnknownNames {

        @Test
        @WithKlabisMockUser
        void hidden() {
            assertFails(HalFormsCustomization.none().hide("reasons"));
        }

        @Test
        @WithKlabisMockUser
        void readOnly() {
            assertFails(HalFormsCustomization.none().readOnly("reasons"));
        }

        @Test
        @WithKlabisMockUser
        void required() {
            assertFails(HalFormsCustomization.none().require("reasons"));
        }

        @Test
        @WithKlabisMockUser
        void options() {
            assertFails(HalFormsCustomization.none()
                    .withOptions("reasons", HalFormsOptionsDef.values(List.of("A"))));
        }

        private void assertFails(HalFormsCustomization customization) {
            assertThatThrownBy(() -> klabisAfford(
                    methodOn(CustomizationExampleController.class).edit(null), customization))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("reasons");
        }
    }

    @Nested
    @DisplayName("delete body")
    class DeleteBody {

        @Test
        @WithKlabisMockUser
        @DisplayName("with properties is a DELETE with properties")
        void withProperties() throws Exception {
            perform("delete")
                    .andExpect(jsonPath("$._templates.remove.method").value("DELETE"))
                    .andExpect(jsonPath(property("remove", "reason") + ".required").value(true));
        }

        @Test
        @WithKlabisMockUser
        @DisplayName("with every property hidden is a DELETE without properties")
        void withEveryPropertyHidden() throws Exception {
            perform("deleteAllHidden")
                    .andExpect(jsonPath("$._templates.remove.method").value("DELETE"))
                    .andExpect(jsonPath("$._templates.remove.properties[*]").value(empty()));
        }
    }
}

record CustomizationRequest(String category, String note, String reason) {
}

record CustomizationPatchRequest(@NotNull String category, String note) {
}

record CustomizationDeleteRequest(String reason) {
}

record CustomizationDummy(String value) {
}

@RestController
@RequestMapping("/api/testCustomization")
class CustomizationExampleController {

    private static final HalFormsOptionsDef CATEGORIES = HalFormsOptionsDef.values(List.of("Elite"));

    @GetMapping(value = "/{scenario}", produces = MediaTypes.HAL_FORMS_JSON_VALUE)
    public ResponseEntity<EntityModel<CustomizationDummy>> get(@PathVariable String scenario) {
        EntityModel<CustomizationDummy> model = EntityModel.of(new CustomizationDummy("dummy"));
        var none = HalFormsCustomization.none();
        klabisLinkTo(methodOn(CustomizationExampleController.class).get(scenario)).ifPresent(link -> {
            var self = link.withSelfRel();
            model.add(switch (scenario) {
                case "hidden" -> self.andAffordances(editTemplate(none.withOptions("category", CATEGORIES)
                        .hide("category")
                        .hideUnless(false, "note")
                        .hideUnless(true, "reason")));
                case "flags" -> self.andAffordances(editTemplate(none.readOnly("category")
                        .requireIf(true, "note")
                        .requireIf(false, "reason")));
                case "precedence" -> self.andAffordances(editTemplate(none.hide("category")
                        .readOnly("category", "note")
                        .require("category", "note")));
                case "twoTemplates" -> self
                        .andAffordances(editTemplate(HalFormsCustomization.options(java.util.Map.of("category", CATEGORIES))))
                        .andAffordances(klabisAfford(methodOn(CustomizationExampleController.class).rename(null)));
                case "patch" -> self.andAffordances(klabisAfford(
                        methodOn(CustomizationExampleController.class).amend(null),
                        HalFormsCustomization.options(java.util.Map.of("category", CATEGORIES)).require("note")));
                case "patchWithoutRequire" -> self.andAffordances(klabisAfford(
                        methodOn(CustomizationExampleController.class).amend(null), none));
                case "delete" -> self.andAffordances(removeTemplate(none.require("reason").withDeleteBody()));
                case "deleteAllHidden" -> self.andAffordances(removeTemplate(none.hide("reason").withDeleteBody()));
                default -> throw new IllegalArgumentException(scenario);
            });
        });
        return ResponseEntity.ok(model);
    }

    private static List<org.springframework.hateoas.Affordance> editTemplate(HalFormsCustomization customization) {
        return klabisAfford(methodOn(CustomizationExampleController.class).edit(null), customization);
    }

    private static List<org.springframework.hateoas.Affordance> removeTemplate(HalFormsCustomization customization) {
        return klabisAfford(methodOn(CustomizationExampleController.class).remove(null), customization);
    }

    @PutMapping("/edit")
    public ResponseEntity<Void> edit(@RequestBody CustomizationRequest request) {
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/rename")
    public ResponseEntity<Void> rename(@RequestBody CustomizationRequest request) {
        return ResponseEntity.noContent().build();
    }

    @PatchMapping("/amend")
    public ResponseEntity<Void> amend(@RequestBody CustomizationPatchRequest request) {
        return ResponseEntity.noContent().build();
    }

    @DeleteMapping("/remove")
    public ResponseEntity<Void> remove(@RequestBody CustomizationDeleteRequest request) {
        return ResponseEntity.noContent().build();
    }
}
