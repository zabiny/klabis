package com.klabis.common.ui;

import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Per-request tailoring of one HAL-FORMS template; bound to the affordance built with it, never shared.
 * <p>
 * Every name must be a property of the request body. Hidden wins over read-only, read-only over required. The
 * customisation can only narrow what field security allows, never widen it.
 */
public record HalFormsCustomization(Set<String> hidden, Set<String> readOnly, Set<String> required,
                                    Map<String, HalFormsOptionsDef> options, boolean deleteBody) {

    private static final HalFormsCustomization NONE =
            new HalFormsCustomization(Set.of(), Set.of(), Set.of(), Map.of(), false);

    public HalFormsCustomization {
        hidden = Set.copyOf(hidden);
        readOnly = Set.copyOf(readOnly);
        required = Set.copyOf(required);
        options = Map.copyOf(options);
    }

    public static HalFormsCustomization none() {
        return NONE;
    }

    public static HalFormsCustomization options(Map<String, HalFormsOptionsDef> options) {
        return new HalFormsCustomization(Set.of(), Set.of(), Set.of(), options, false);
    }

    public HalFormsCustomization hide(String... properties) {
        return new HalFormsCustomization(plus(hidden, properties), readOnly, required, options, deleteBody);
    }

    public HalFormsCustomization hideUnless(boolean condition, String... properties) {
        return condition ? this : hide(properties);
    }

    public HalFormsCustomization readOnly(String... properties) {
        return new HalFormsCustomization(hidden, plus(readOnly, properties), required, options, deleteBody);
    }

    /**
     * On a {@code PATCH} it describes the form only, the request still accepts a body without the property.
     * Spring HATEOAS marks nothing required for PATCH, so such a template is built as a PUT and written back.
     */
    public HalFormsCustomization require(String... properties) {
        return new HalFormsCustomization(hidden, readOnly, plus(required, properties), options, deleteBody);
    }

    public HalFormsCustomization requireIf(boolean condition, String... properties) {
        return condition ? require(properties) : this;
    }

    public HalFormsCustomization withOptions(String property, HalFormsOptionsDef propertyOptions) {
        Map<String, HalFormsOptionsDef> merged = new HashMap<>(options);
        merged.put(property, propertyOptions);
        return new HalFormsCustomization(hidden, readOnly, required, merged, deleteBody);
    }

    /**
     * Keeps the body properties in the template of a {@code DELETE}; ignored for other methods. Spring HATEOAS
     * emits no properties for DELETE, so the template is built as a PUT and written back as DELETE.
     */
    public HalFormsCustomization withDeleteBody() {
        return new HalFormsCustomization(hidden, readOnly, required, options, true);
    }

    Set<String> propertyNames() {
        return Stream.of(hidden, readOnly, required, options.keySet())
                .flatMap(Set::stream)
                .collect(Collectors.toUnmodifiableSet());
    }

    private static Set<String> plus(Set<String> names, String... added) {
        Set<String> result = new HashSet<>(names);
        result.addAll(Arrays.asList(added));
        return result;
    }
}
