package com.klabis.common.ui;

import com.klabis.CommonSliceTest;
import org.springframework.boot.test.context.SpringBootTest;
import com.klabis.common.WithKlabisMockUser;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.hateoas.EntityModel;
import org.springframework.hateoas.MediaTypes;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

import static com.klabis.common.ui.HalFormsSupport.klabisAfford;
import static com.klabis.common.ui.HalFormsSupport.klabisLinkTo;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.methodOn;
import static org.hamcrest.Matchers.containsStringIgnoringCase;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultHandlers.print;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Covers HalFormsOptionsDef (D3 in app-review-fixes-2026-09/design.md): options given to klabisAfford
 * must render a Values-wrapped option as a plain value-only inline list (the wire format the
 * frontend localises), an Inline-wrapped option as value/prompt pairs, and a Remote-wrapped
 * option as a HAL-FORMS options.link pointing at the given href.
 */
@SpringBootTest
@CommonSliceTest
@AutoConfigureMockMvc
@Import(CommonUiExampleControllers.class)
class HalFormsSupportOptionsDefTest {

    @Autowired
    MockMvc mockMvc;

    @WithKlabisMockUser(username = "Tester")
    @Test
    @DisplayName("Values-wrapped option renders as a plain value-only options.inline list")
    void valuesOptionRendersAsPlainInlineOptions() throws Exception {
        mockMvc.perform(get("/api/testOptionsDef/values")
                        .contentType(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._templates.edit.properties[?(@.name == 'category')].options.inline").isArray())
                .andExpect(jsonPath("$._templates.edit.properties[?(@.name == 'category')].options.inline[0]").value("Elite"))
                .andExpect(jsonPath("$._templates.edit.properties[?(@.name == 'category')].options.inline[0].value").doesNotExist())
                .andExpect(jsonPath("$._templates.edit.properties[?(@.name == 'category')].options.link").doesNotExist());
    }

    @WithKlabisMockUser(username = "Tester")
    @Test
    @DisplayName("Inline-wrapped option renders as options.inline, same as a plain inline list")
    void inlineOptionRendersAsInlineOptions() throws Exception {
        mockMvc.perform(get("/api/testOptionsDef/inline")
                        .contentType(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._templates.edit.properties[?(@.name == 'category')].options.inline").isArray())
                .andExpect(jsonPath("$._templates.edit.properties[?(@.name == 'category')].options.inline[0].value").value("1"))
                .andExpect(jsonPath("$._templates.edit.properties[?(@.name == 'category')].options.inline[0].prompt").value("Elite"))
                .andExpect(jsonPath("$._templates.edit.properties[?(@.name == 'category')].options.link").doesNotExist());
    }

    @WithKlabisMockUser(username = "Tester")
    @Test
    @DisplayName("Remote-wrapped option renders as options.link pointing at the given href")
    void remoteOptionRendersAsOptionsLink() throws Exception {
        mockMvc.perform(get("/api/testOptionsDef/remote")
                        .contentType(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._templates.edit.properties[?(@.name == 'category')].options.link.href").value("/api/testOptionsDef/categories"))
                .andExpect(jsonPath("$._templates.edit.properties[?(@.name == 'category')].options.inline").doesNotExist());
    }

    @WithKlabisMockUser(username = "Tester")
    @Test
    @DisplayName("two templates sharing a property name keep their own options")
    void templatesSharingPropertyNameKeepOwnOptions() throws Exception {
        mockMvc.perform(get("/api/testOptionsDef/twoTemplates")
                        .contentType(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._templates.edit.properties[?(@.name == 'category')].options.inline[0]").value("Elite"))
                .andExpect(jsonPath("$._templates.edit.properties[?(@.name == 'category')].options.link").doesNotExist())
                .andExpect(jsonPath("$._templates.rename.properties[?(@.name == 'category')].options.link.href").value("/api/testOptionsDef/categories"))
                .andExpect(jsonPath("$._templates.rename.properties[?(@.name == 'category')].options.inline").doesNotExist())
                .andExpect(jsonPath("$._templates.rename.properties[?(@.name == 'category')].type").value("text"));
    }

    @WithKlabisMockUser(username = "Tester")
    @Test
    @DisplayName("collection property keeps its own options per template and exposes no token in type")
    void collectionPropertyKeepsOwnOptions() throws Exception {
        mockMvc.perform(get("/api/testOptionsDef/collections")
                        .contentType(MediaTypes.HAL_FORMS_JSON_VALUE))
                .andDo(print())
                .andExpect(status().isOk())
                .andExpect(jsonPath("$._templates.editTags.properties[?(@.name == 'tags')].options.inline[0]").value("A"))
                .andExpect(jsonPath("$._templates.editTags.properties[?(@.name == 'tags')].multi").value(true))
                .andExpect(jsonPath("$._templates.renameTags.properties[?(@.name == 'tags')].options.link.href").value("/api/testOptionsDef/categories"))
                .andExpect(jsonPath("$._templates.editTags.properties[?(@.name == 'tags')].type").value("text"))
                .andExpect(jsonPath("$._templates.renameTags.properties[?(@.name == 'tags')].type").value("text"))
                .andExpect(content().string(not(containsStringIgnoringCase("\\u001f"))));
    }
}

record OptionsDefTagsRequest(List<String> tags) {
}

record OptionsDefEditRequest(String category) {
}

record OptionsDefDummy(String value) {
}

@RestController
@RequestMapping("/api/testOptionsDef")
class OptionsDefExampleController {

    @GetMapping(value = "/values", produces = MediaTypes.HAL_FORMS_JSON_VALUE)
    public ResponseEntity<EntityModel<OptionsDefDummy>> getWithValueOptions() {
        EntityModel<OptionsDefDummy> model = EntityModel.of(new OptionsDefDummy("dummy"));
        klabisLinkTo(methodOn(OptionsDefExampleController.class).getWithValueOptions()).ifPresent(link ->
                model.add(link.withSelfRel()
                        .andAffordances(klabisAfford(
                                methodOn(OptionsDefExampleController.class).edit(null),
                                HalFormsCustomization.options(Map.of("category", HalFormsOptionsDef.values(List.of("Elite"))))))));
        return ResponseEntity.ok(model);
    }

    @GetMapping(value = "/inline", produces = MediaTypes.HAL_FORMS_JSON_VALUE)
    public ResponseEntity<EntityModel<OptionsDefDummy>> getWithInlineOptions() {
        EntityModel<OptionsDefDummy> model = EntityModel.of(new OptionsDefDummy("dummy"));
        klabisLinkTo(methodOn(OptionsDefExampleController.class).getWithInlineOptions()).ifPresent(link ->
                model.add(link.withSelfRel()
                        .andAffordances(klabisAfford(
                                methodOn(OptionsDefExampleController.class).edit(null),
                                HalFormsCustomization.options(Map.of("category", new HalFormsOptionsDef.Inline(
                                        List.of(new HalFormsInlineOption("1", "Elite")))))))));
        return ResponseEntity.ok(model);
    }

    @GetMapping(value = "/remote", produces = MediaTypes.HAL_FORMS_JSON_VALUE)
    public ResponseEntity<EntityModel<OptionsDefDummy>> getWithRemoteOptions() {
        EntityModel<OptionsDefDummy> model = EntityModel.of(new OptionsDefDummy("dummy"));
        klabisLinkTo(methodOn(OptionsDefExampleController.class).getWithRemoteOptions()).ifPresent(link ->
                model.add(link.withSelfRel()
                        .andAffordances(klabisAfford(
                                methodOn(OptionsDefExampleController.class).edit(null),
                                HalFormsCustomization.options(Map.of("category", new HalFormsOptionsDef.Remote(
                                        org.springframework.hateoas.Link.of("/api/testOptionsDef/categories"))))))));
        return ResponseEntity.ok(model);
    }

    @GetMapping(value = "/twoTemplates", produces = MediaTypes.HAL_FORMS_JSON_VALUE)
    public ResponseEntity<EntityModel<OptionsDefDummy>> getWithTwoTemplates() {
        EntityModel<OptionsDefDummy> model = EntityModel.of(new OptionsDefDummy("dummy"));
        klabisLinkTo(methodOn(OptionsDefExampleController.class).getWithTwoTemplates()).ifPresent(link ->
                model.add(link.withSelfRel()
                        .andAffordances(klabisAfford(
                                methodOn(OptionsDefExampleController.class).edit(null),
                                HalFormsCustomization.options(Map.of("category", HalFormsOptionsDef.values(List.of("Elite"))))))
                        .andAffordances(klabisAfford(
                                methodOn(OptionsDefExampleController.class).rename(null),
                                HalFormsCustomization.options(Map.of("category", new HalFormsOptionsDef.Remote(
                                        org.springframework.hateoas.Link.of("/api/testOptionsDef/categories"))))))));
        return ResponseEntity.ok(model);
    }

    @GetMapping(value = "/collections", produces = MediaTypes.HAL_FORMS_JSON_VALUE)
    public ResponseEntity<EntityModel<OptionsDefDummy>> getWithCollectionProperty() {
        EntityModel<OptionsDefDummy> model = EntityModel.of(new OptionsDefDummy("dummy"));
        klabisLinkTo(methodOn(OptionsDefExampleController.class).getWithCollectionProperty()).ifPresent(link ->
                model.add(link.withSelfRel()
                        .andAffordances(klabisAfford(
                                methodOn(OptionsDefExampleController.class).editTags(null),
                                HalFormsCustomization.options(Map.of("tags", HalFormsOptionsDef.values(List.of("A"))))))
                        .andAffordances(klabisAfford(
                                methodOn(OptionsDefExampleController.class).renameTags(null),
                                HalFormsCustomization.options(Map.of("tags", new HalFormsOptionsDef.Remote(
                                        org.springframework.hateoas.Link.of("/api/testOptionsDef/categories"))))))));
        return ResponseEntity.ok(model);
    }

    @GetMapping(value = "/categories", produces = MediaTypes.HAL_FORMS_JSON_VALUE)
    public ResponseEntity<List<String>> listCategories() {
        return ResponseEntity.ok(List.of("Elite"));
    }

    @PutMapping(value = "/editTags", produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<Void> editTags(@RequestBody OptionsDefTagsRequest request) {
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/renameTags", produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<Void> renameTags(@RequestBody OptionsDefTagsRequest request) {
        return ResponseEntity.noContent().build();
    }

    @PostMapping(value = "/rename", produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<Void> rename(@RequestBody OptionsDefEditRequest request) {
        return ResponseEntity.noContent().build();
    }

    @PutMapping(value = "/edit", produces = MediaTypes.HAL_JSON_VALUE)
    public ResponseEntity<Void> edit(@RequestBody OptionsDefEditRequest request) {
        return ResponseEntity.noContent().build();
    }
}
