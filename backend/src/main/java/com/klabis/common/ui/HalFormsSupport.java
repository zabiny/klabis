package com.klabis.common.ui;

import com.klabis.common.authorization.AuthorizationEvaluator;
import com.klabis.common.authorization.FieldAccess;
import com.klabis.common.authorization.TargetRef;
import com.klabis.common.authorization.TargetType;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import jakarta.servlet.http.HttpServletRequest;
import org.jspecify.annotations.Nullable;
import org.openapitools.jackson.nullable.JsonNullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.support.SpringFactoriesLoader;
import org.springframework.hateoas.*;
import org.springframework.hateoas.mediatype.AffordanceModelFactory;
import org.springframework.hateoas.mediatype.ConfiguredAffordance;
import org.springframework.hateoas.mediatype.html.HtmlInputType;
import org.springframework.hateoas.server.core.DummyInvocationUtils;
import org.springframework.hateoas.server.core.LastInvocationAware;
import org.springframework.hateoas.server.core.MethodInvocation;
import org.springframework.hateoas.server.mvc.WebMvcLinkBuilder;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.Assert;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.lang.reflect.Parameter;
import java.lang.reflect.RecordComponent;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Stream;

import static com.klabis.common.ui.CollectionPropertyContext.markCollectionProperty;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.afford;
import static org.springframework.hateoas.server.mvc.WebMvcLinkBuilder.linkTo;

@Component
public class HalFormsSupport {

    // static because the affordance helpers are called from controllers and postprocessors that have no
    // access to the Spring context
    private static HalFormsSupport INSTANCE;

    private final AuthorizationEvaluator authorizationEvaluator;

    public HalFormsSupport(AuthorizationEvaluator authorizationEvaluator) {
        this.authorizationEvaluator = authorizationEvaluator;
    }

    @PostConstruct
    void init() {
        INSTANCE = this;
    }

    @PreDestroy
    void destroy() {
        if (INSTANCE == this) {
            INSTANCE = null;
        }
    }

    /**
     * Test hook: several cached test contexts share one JVM, so the instance registered last by
     * {@link #init()} does not have to belong to the context the current test runs against.
     */
    static void useInstance(HalFormsSupport instance) {
        INSTANCE = instance;
    }

    private static HalFormsSupport instance() {
        HalFormsSupport instance = INSTANCE;
        Assert.state(instance != null, "HalFormsSupport is not initialised: no HalFormsSupport bean in the application context");
        return instance;
    }

    public static Optional<WebMvcLinkBuilder> klabisLinkTo(Object invocation) {
        LastInvocationAware lastInvocationAware = getLastInvocationAware(invocation);

        if (!instance().isMethodAuthorized(lastInvocationAware)) {
            return Optional.empty();
        }

        return Optional.of(linkTo(invocation));
    }

    public static List<Affordance> klabisAfford(Object invocation) {
        return klabisAfford(invocation, Set.of(), false);
    }

    /**
     * Like {@link #klabisAfford(Object)}, for a {@code DELETE} whose body properties belong in the template.
     * Spring HATEOAS emits no properties for DELETE, so the template is built as a PUT and
     * {@link #DELETE_BODY_MARKER} makes the serializer write the method back as DELETE. The named properties
     * are marked required, for rules that depend on who asks and about whom, which a static {@code required}
     * in the spec cannot express.
     */
    public static List<Affordance> klabisAffordWithDeleteBody(Object invocation, Set<String> requiredProperties) {
        return klabisAfford(invocation, requiredProperties, true);
    }

    private static List<Affordance> klabisAfford(Object invocation, Set<String> requiredProperties,
                                                  boolean deleteBody) {
        LastInvocationAware lastInvocationAware = getLastInvocationAware(invocation);

        if (!instance().isMethodAuthorized(lastInvocationAware)) {
            return Collections.emptyList();
        }

        Affordance result = afford(lastInvocationAware);

        // update affordance model: if request body is record, change `readOnly` attribute based on @HalForms annotation (if not present, leave original value)
        Affordance modifiedResult = modifyAffordanceForHalForms(result, lastInvocationAware, Map.of(), requiredProperties,
                deleteBody);

        return List.of(modifiedResult);
    }

    public static <T, D> EntityModel<T> entityModelWithDomain(T dto, D domain) {
        return new EntityModelWithDomain<>(dto, domain);
    }

    private static final String OPTIONS_DEF_REQUEST_ATTR = HalFormsSupport.class.getName() + ".optionsDef";

    /**
     * Options are tied to one property of one template, not to a property name: two templates on the same
     * resource may both have a {@code memberId} with different options. Spring HATEOAS gives the options
     * writer nothing but the serialized property, so the property's {@code type} carries a token that
     * addresses its options in the request context; {@link #stripOptionsToken} removes it again on the way out.
     */
    static final char OPTIONS_TOKEN_SEPARATOR = '\u001F';

    /**
     * Rides on the {@code type} of every property of a template that was built as a PUT to get its properties
     * past Spring HATEOAS, which emits none for DELETE; {@code HalFormsMultiPropertyModule} writes the method
     * back as DELETE and removes the marker.
     */
    static final char DELETE_BODY_MARKER = '\u001E';

    static String stripDeleteBodyMarker(String type) {
        return type == null ? null : type.replace(String.valueOf(DELETE_BODY_MARKER), "");
    }

    /**
     * Returns the options definition (value list, inline value+prompt pairs, or remote link) addressed by
     * the token in the given serialized property type, or null if the property has none.
     */
    static HalFormsOptionsDef getOptionsDefForType(String type) {
        HttpServletRequest request = currentRequest();
        if (request == null || type == null) {
            return null;
        }
        int separator = type.indexOf(OPTIONS_TOKEN_SEPARATOR);
        List<HalFormsOptionsDef> ctx = getOptionsDefContext(request);
        return separator < 0 || ctx == null ? null : ctx.get(Integer.parseInt(type.substring(separator + 1)));
    }

    static String stripOptionsToken(String type) {
        if (type == null) {
            return null;
        }
        int separator = type.indexOf(OPTIONS_TOKEN_SEPARATOR);
        return separator < 0 ? type : type.substring(0, separator);
    }

    private static String registerOptionsDef(HttpServletRequest request, HalFormsOptionsDef optionsDef) {
        List<HalFormsOptionsDef> ctx = getOptionsDefContext(request);
        if (ctx == null) {
            ctx = new ArrayList<>();
            request.setAttribute(OPTIONS_DEF_REQUEST_ATTR, ctx);
        }
        ctx.add(optionsDef);
        return Integer.toString(ctx.size() - 1);
    }

    @SuppressWarnings("unchecked")
    private static List<HalFormsOptionsDef> getOptionsDefContext(HttpServletRequest request) {
        return (List<HalFormsOptionsDef>) request.getAttribute(OPTIONS_DEF_REQUEST_ATTR);
    }

    private static HttpServletRequest currentRequest() {
        ServletRequestAttributes attributes = (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
        return attributes != null ? attributes.getRequest() : null;
    }

    /**
     * Like {@link #klabisAfford}, but injects HAL-FORMS options for the given properties — a plain
     * value list, inline value+prompt pairs, or a link the client follows to fetch options separately
     * (see {@link HalFormsOptionsDef}). A single affordance can mix all three kinds across its fields.
     * Options are stored as request attributes and are automatically scoped to the current HTTP request.
     */
    public static List<Affordance> klabisAffordWithOptions(Object invocation, Map<String, HalFormsOptionsDef> optionsDef) {
        LastInvocationAware lastInvocationAware = getLastInvocationAware(invocation);

        if (!instance().isMethodAuthorized(lastInvocationAware)) {
            return Collections.emptyList();
        }

        Affordance result = afford(lastInvocationAware);
        Affordance modifiedResult = modifyAffordanceForHalForms(result, lastInvocationAware, optionsDef, Set.of(), false);
        return List.of(modifiedResult);
    }

    private boolean isMethodAuthorized(LastInvocationAware invocation) {
        MethodInvocation methodInvocation = invocation.getLastInvocation();
        Method method = methodInvocation.getMethod();
        return authorizationEvaluator.canInvoke(method, method.getDeclaringClass(), methodInvocation.getArguments());
    }

    /**
     * Decides, through the same evaluator that enforces request bodies, what the user may do with a template
     * property: change it, only see it, or neither.
     */
    private record FieldAuthorization(AuthorizationEvaluator evaluator,
                                      Function<TargetType, @Nullable TargetRef> targetOfKind) {

        static FieldAuthorization of(MethodInvocation invocation) {
            AuthorizationEvaluator evaluator = instance().authorizationEvaluator;
            Method method = invocation.getMethod();
            return new FieldAuthorization(evaluator,
                    kind -> evaluator.targetOf(method, method.getDeclaringClass(), invocation.getArguments(), kind));
        }

        FieldAccess accessTo(@Nullable Class<?> payloadType, String property) {
            return evaluator.requestFieldAccess(payloadType, property, targetOfKind);
        }
    }

    private static LastInvocationAware getLastInvocationAware(Object invocation) {
        Assert.isInstanceOf(LastInvocationAware.class, invocation);

        return DummyInvocationUtils.getLastInvocationAware(invocation);
    }


    private static Optional<AffordanceModelFactory> getHalFormsModelFactory() {
        return SpringFactoriesLoader.loadFactories(AffordanceModelFactory.class, HalFormsSupport.class.getClassLoader())
                .stream().filter(f -> MediaTypes.HAL_FORMS_JSON.equals(f.getMediaType())).findFirst();
    }

    /**
     * Modifies affordance to apply @HalForms annotations from record components
     */
    private static Affordance modifyAffordanceForHalForms(Affordance affordance, LastInvocationAware invocation,
                                                           Map<String, HalFormsOptionsDef> optionsDef,
                                                           Set<String> requiredProperties, boolean deleteBody) {
        // Get method metadata
        MethodInvocation methodInvocation = invocation.getLastInvocation();
        Method method = methodInvocation.getMethod();
        Parameter[] parameters = method.getParameters();

        // Find @RequestBody parameter
        for (Parameter param : parameters) {
            if (param.isAnnotationPresent(RequestBody.class)) {
                Class<?> requestBodyType = param.getType();

                // Check if it's a record
                if (requestBodyType.isRecord()) {
                    return createModifiedAffordance(affordance, optionsDef, requiredProperties, deleteBody,
                            FieldAuthorization.of(methodInvocation));
                }
            }
        }

        return affordance;
    }

    /**
     * Creates new affordance using AffordanceModelFactory with modified InputPayloadMetadata
     */
    private static Affordance createModifiedAffordance(Affordance original,
                                                        Map<String, HalFormsOptionsDef> optionsDef,
                                                        Set<String> requiredProperties, boolean deleteBody,
                                                        FieldAuthorization fieldAuthorization) {
        Optional<AffordanceModelFactory> halFormsFactoryOpt = getHalFormsModelFactory();

        if (halFormsFactoryOpt.isEmpty()) {
            return original; // No factory available, return original
        }

        AffordanceModelFactory halFormsFactory = halFormsFactoryOpt.get();

        // Need to get the original MediaType mapping from Affordance
        Map<MediaType, AffordanceModel> originalModels = getModelsFromAffordance(original);

        Map<MediaType, AffordanceModel> newModels = new HashMap<>();

        for (Map.Entry<MediaType, AffordanceModel> entry : originalModels.entrySet()) {
            MediaType mediaType = entry.getKey();
            AffordanceModel model = entry.getValue();

            // For HAL-FORMS models, use our modified version
            if (model.getClass().getSimpleName().contains("HalForms")) {
                ConfiguredAffordance configured = new HalFormsConfiguredAffordance(model, optionsDef, requiredProperties, deleteBody,
                        fieldAuthorization);
                AffordanceModel newModel = halFormsFactory.getAffordanceModel(configured);
                newModels.put(mediaType, newModel);
            } else {
                // For other media types, keep the original model
                newModels.put(mediaType, model);
            }
        }

        return new Affordance(newModels);
    }

    /**
     * Extract the models map from Affordance using reflection (since getModels() is package-private)
     */
    private static Map<MediaType, AffordanceModel> getModelsFromAffordance(Affordance affordance) {
        try {
            java.lang.reflect.Field modelsField = Affordance.class.getDeclaredField("models");
            modelsField.setAccessible(true);

            @SuppressWarnings("unchecked")
            Map<MediaType, AffordanceModel> models = (Map<MediaType, AffordanceModel>) modelsField.get(affordance);

            return models;
        } catch (Exception e) {
            throw new RuntimeException("Failed to extract models from affordance", e);
        }
    }

    /**
     * ConfiguredAffordance wrapper that modifies InputPayloadMetadata based on @HalForms annotations
     */
    private static class HalFormsConfiguredAffordance implements ConfiguredAffordance {

        private final AffordanceModel delegate;
        private final HalFormsInputPayloadMetadata modifiedInput;
        private final boolean deleteBody;

        private HalFormsConfiguredAffordance(AffordanceModel delegate,
                                             Map<String, HalFormsOptionsDef> optionsDef,
                                             Set<String> requiredProperties, boolean deleteBody,
                                             FieldAuthorization fieldAuthorization) {
            this.delegate = delegate;
            this.deleteBody = deleteBody && HttpMethod.DELETE.equals(delegate.getHttpMethod());
            this.modifiedInput = new HalFormsInputPayloadMetadata(delegate.getInput(), optionsDef, requiredProperties,
                    this.deleteBody, fieldAuthorization);
        }

        @Override
        public String getNameOrDefault() {
            return delegate.getName();
        }

        @Override
        public Link getTarget() {
            return delegate.getLink();
        }

        @Override
        public HttpMethod getMethod() {
            return deleteBody ? HttpMethod.PUT : delegate.getHttpMethod();
        }

        @Override
        public AffordanceModel.InputPayloadMetadata getInputMetadata() {
            return modifiedInput;
        }

        @Override
        public List<QueryParameter> getQueryParameters() {
            return delegate.getQueryMethodParameters();
        }

        @Override
        public AffordanceModel.PayloadMetadata getOutputMetadata() {
            return delegate.getOutput();
        }
    }

    /**
     * InputPayloadMetadata wrapper that modifies PropertyMetadata based on @HalForms annotations.
     * Inline options are stored in request attributes so they remain available during Jackson serialization
     * without relying on ThreadLocal. Request attributes are automatically scoped to the HTTP request lifecycle.
     */
    private static class HalFormsInputPayloadMetadata implements AffordanceModel.InputPayloadMetadata {
        private static final Logger LOG = LoggerFactory.getLogger(KlabisHalFormsPropertyMetadataWrapper.class);

        private final AffordanceModel.InputPayloadMetadata inputPayloadMetadata;
        private final Map<String, HalFormsOptionsDef> optionsDef;
        private final Set<String> requiredProperties;
        private final boolean deleteBody;
        private final FieldAuthorization fieldAuthorization;

        HalFormsInputPayloadMetadata(AffordanceModel.InputPayloadMetadata inputPayloadMetadata,
                                     Map<String, HalFormsOptionsDef> optionsDef,
                                     Set<String> requiredProperties, boolean deleteBody,
                                     FieldAuthorization fieldAuthorization) {
            this.inputPayloadMetadata = inputPayloadMetadata;
            this.optionsDef = Map.copyOf(optionsDef);
            this.requiredProperties = Set.copyOf(requiredProperties);
            this.deleteBody = deleteBody;
            this.fieldAuthorization = fieldAuthorization;
        }

        @Override
        public Stream<AffordanceModel.PropertyMetadata> stream() {
            HttpServletRequest request = currentRequest();
            Stream<AffordanceModel.PropertyMetadata> properties = inputPayloadMetadata.stream()
                    .map(this::wrapPropertyMetadata)
                    .filter(this::isPropertyDisplayed)
                    .map(property -> requiredProperties.contains(property.getName())
                            ? new RequiredPropertyMetadata(property)
                            : property)
                    .map(property -> deleteBody ? new DeleteBodyMarkerPropertyMetadata(property) : property);
            if (request == null || optionsDef.isEmpty()) {
                return properties;
            }
            return properties.map(property -> optionsDef.containsKey(property.getName())
                    ? new OptionsTokenPropertyMetadata(property,
                    registerOptionsDef(request, optionsDef.get(property.getName())))
                    : property);
        }

        private AffordanceModel.PropertyMetadata wrapPropertyMetadata(AffordanceModel.PropertyMetadata metadata) {
            boolean isPayloadClassRecord = inputPayloadMetadata.getType() != null && inputPayloadMetadata.getType()
                    .isRecord();

            AffordanceModel.PropertyMetadata wrapped = getAnnotatedElementForProperty(inputPayloadMetadata, metadata)
                    .map(annotatedElement -> (AffordanceModel.PropertyMetadata) new KlabisHalFormsPropertyMetadataWrapper(
                            metadata,
                            annotatedElement,
                            isPayloadClassRecord,
                            fieldAuthorization.accessTo(inputPayloadMetadata.getType(), metadata.getName())))
                    .orElse(metadata);

            if (wrapped instanceof KlabisHalFormsPropertyMetadataWrapper wrapper && wrapper.isCollectionType()) {
                markCollectionProperty(metadata.getName());
            }

            return wrapped;
        }

        private boolean isPropertyDisplayed(AffordanceModel.PropertyMetadata propertyMetadata) {
            if (propertyMetadata instanceof KlabisHalFormsPropertyMetadataWrapper wrapper) {
                return wrapper.isDisplayed();
            }
            return true;
        }

        private static Optional<AnnotatedElement> getAnnotatedElementForProperty(AffordanceModel.PayloadMetadata payloadMetadata, AffordanceModel.PropertyMetadata delegate) {
            String propertyName = delegate.getName();

            Class<?> payloadClass = payloadMetadata.getType();
            Assert.notNull(payloadClass, "payloadClass cannot be null");

            if (payloadClass.isRecord()) {
                RecordComponent[] components = payloadClass.getRecordComponents();
                return Stream.of(components)
                        .filter(c -> c.getName().equals(propertyName))
                        .map(AnnotatedElement.class::cast)
                        .findFirst();
            }

            try {
                return Optional.of(payloadClass.getDeclaredField(propertyName));
            } catch (NoSuchFieldException e) {
                LOG.debug("Didn't find field %s on class %s".formatted(propertyName, payloadClass.getName()));
            }

            return Optional.empty();
        }

        @Override
        public List<String> getI18nCodes() {
            return inputPayloadMetadata.getI18nCodes();
        }

        @Override
        public AffordanceModel.InputPayloadMetadata withMediaTypes(List<MediaType> mediaTypes) {
            return new HalFormsInputPayloadMetadata(inputPayloadMetadata.withMediaTypes(mediaTypes), optionsDef,
                    requiredProperties, deleteBody, fieldAuthorization);
        }

        @Override
        public List<MediaType> getMediaTypes() {
            return inputPayloadMetadata.getMediaTypes();
        }

        @Override
        public Class<?> getType() {
            return inputPayloadMetadata.getType();
        }

        @Override
        public <T extends AffordanceModel.Named> T customize(T target, java.util.function.Function<AffordanceModel.PropertyMetadata, T> customizer) {
            return inputPayloadMetadata.customize(target, customizer);
        }
    }

    /**
     * Marks the property of a template built as PUT for a DELETE; see {@link #DELETE_BODY_MARKER}.
     */
    private static class DeleteBodyMarkerPropertyMetadata implements AffordanceModel.PropertyMetadata {

        private final AffordanceModel.PropertyMetadata delegate;

        DeleteBodyMarkerPropertyMetadata(AffordanceModel.PropertyMetadata delegate) {
            this.delegate = delegate;
        }

        @Override
        public String getName() {
            return delegate.getName();
        }

        @Override
        public boolean isRequired() {
            return delegate.isRequired();
        }

        @Override
        public boolean isReadOnly() {
            return delegate.isReadOnly();
        }

        @Override
        public Optional<String> getPattern() {
            return delegate.getPattern();
        }

        @Override
        public org.springframework.core.ResolvableType getType() {
            return delegate.getType();
        }

        @Override
        public Number getMin() {
            return delegate.getMin();
        }

        @Override
        public Number getMax() {
            return delegate.getMax();
        }

        @Override
        public Long getMinLength() {
            return delegate.getMinLength();
        }

        @Override
        public Long getMaxLength() {
            return delegate.getMaxLength();
        }

        @Override
        public String getInputType() {
            String type = delegate.getInputType();
            return (type == null ? "" : type) + DELETE_BODY_MARKER;
        }
    }

    private static class RequiredPropertyMetadata implements AffordanceModel.PropertyMetadata {

        private final AffordanceModel.PropertyMetadata delegate;

        RequiredPropertyMetadata(AffordanceModel.PropertyMetadata delegate) {
            this.delegate = delegate;
        }

        @Override
        public String getName() {
            return delegate.getName();
        }

        @Override
        public boolean isRequired() {
            return true;
        }

        @Override
        public boolean isReadOnly() {
            return delegate.isReadOnly();
        }

        @Override
        public Optional<String> getPattern() {
            return delegate.getPattern();
        }

        @Override
        public org.springframework.core.ResolvableType getType() {
            return delegate.getType();
        }

        @Override
        public Number getMin() {
            return delegate.getMin();
        }

        @Override
        public Number getMax() {
            return delegate.getMax();
        }

        @Override
        public Long getMinLength() {
            return delegate.getMinLength();
        }

        @Override
        public Long getMaxLength() {
            return delegate.getMaxLength();
        }

        @Override
        public String getInputType() {
            return delegate.getInputType();
        }
    }

    /**
     * Carries the token of the property's options in its input type; see {@link #OPTIONS_TOKEN_SEPARATOR}.
     */
    private static class OptionsTokenPropertyMetadata implements AffordanceModel.PropertyMetadata {

        private final AffordanceModel.PropertyMetadata delegate;
        private final String token;

        OptionsTokenPropertyMetadata(AffordanceModel.PropertyMetadata delegate, String token) {
            this.delegate = delegate;
            this.token = token;
        }

        @Override
        public String getName() {
            return delegate.getName();
        }

        @Override
        public boolean isRequired() {
            return delegate.isRequired();
        }

        @Override
        public boolean isReadOnly() {
            return delegate.isReadOnly();
        }

        @Override
        public Optional<String> getPattern() {
            return delegate.getPattern();
        }

        @Override
        public org.springframework.core.ResolvableType getType() {
            return delegate.getType();
        }

        @Override
        public Number getMin() {
            return delegate.getMin();
        }

        @Override
        public Number getMax() {
            return delegate.getMax();
        }

        @Override
        public Long getMinLength() {
            return delegate.getMinLength();
        }

        @Override
        public Long getMaxLength() {
            return delegate.getMaxLength();
        }

        @Override
        public String getInputType() {
            String type = delegate.getInputType();
            return (type == null ? "" : type) + OPTIONS_TOKEN_SEPARATOR + token;
        }
    }

    /**
     * PropertyMetadata wrapper that overrides isReadOnly() and provides correct type for DTO properties
     */
    private static class KlabisHalFormsPropertyMetadataWrapper implements AffordanceModel.PropertyMetadata {

        private final AffordanceModel.PropertyMetadata delegate;
        private final HalForms propertyAnnotation;
        private final boolean defaultIsReadOnly;
        private final FieldAccess access;

        public KlabisHalFormsPropertyMetadataWrapper(AffordanceModel.PropertyMetadata delegate, AnnotatedElement propertyElement, boolean isRecord, FieldAccess access) {
            this.delegate = delegate;
            this.defaultIsReadOnly = isRecord ? false : delegate.isReadOnly();
            this.propertyAnnotation = propertyElement.isAnnotationPresent(HalForms.class) ? propertyElement.getAnnotation(
                    HalForms.class) : null;
            this.access = access;
        }

        @Override
        public String getName() {
            return delegate.getName();
        }

        @Override
        public boolean isRequired() {
            return delegate.isRequired();
        }

        @Override
        public boolean isReadOnly() {
            if (access != FieldAccess.WRITE) {
                return true;
            }
            if (propertyAnnotation != null) {
                // Component has @HalForms annotation, use its access value
                HalForms.Access access = propertyAnnotation.access();

                return switch (access) {
                    case READ_ONLY -> true;
                    case NONE, READ_WRITE -> false;
                    case DEFAULT -> defaultIsReadOnly;
                };
            }

            return defaultIsReadOnly;
        }

        @Override
        public Optional<String> getPattern() {
            return delegate.getPattern();
        }

        @Override
        public org.springframework.core.ResolvableType getType() {
            return delegate.getType();
        }

        @Override
        public Number getMin() {
            return delegate.getMin();
        }

        @Override
        public Number getMax() {
            return delegate.getMax();
        }

        @Override
        public Long getMinLength() {
            return delegate.getMinLength();
        }

        @Override
        public Long getMaxLength() {
            return delegate.getMaxLength();
        }

        public boolean isDisplayed() {
            if (access == FieldAccess.NONE) {
                return false;
            }
            return propertyAnnotation == null || !HalForms.Access.NONE.equals(propertyAnnotation.access());
        }

        private Class<?> getEnclosedClass() {
            return delegate.getType().getRawClass();
        }

        @Override
        public String getInputType() {
            if (propertyAnnotation != null && StringUtils.hasLength(propertyAnnotation.formInputType())) {
                return propertyAnnotation.formInputType();
            }

            String result = delegate.getInputType();
            if (result == null) {
                result = getTypeFromClass(getEnclosedClass());
            }

            if (Optional.class.getSimpleName().equalsIgnoreCase(result)
                || JsonNullable.class.getSimpleName().equalsIgnoreCase(result)
                || isCollectionType()) {
                Class<?> generic0 = delegate.getType().getGeneric(0).getRawClass();
                if (isSupportedCollectionType(generic0)) {
                    // JsonNullable<Collection<T>> — unwrap both to get the element type
                    result = getTypeFromClass(delegate.getType().getGeneric(0).getGeneric(0).getRawClass());
                } else {
                    result = getTypeFromClass(generic0);
                }
            }

            return result;
        }

        boolean isCollectionType() {
            Class<?> enclosedClass = getEnclosedClass();
            if (isSupportedCollectionType(enclosedClass)) {
                return true;
            }
            // JsonNullable<Collection<T>> — treat as collection for multi=true HAL Forms rendering
            if (JsonNullable.class.isAssignableFrom(enclosedClass)) {
                Class<?> wrappedType = delegate.getType().getGeneric(0).getRawClass();
                return isSupportedCollectionType(wrappedType);
            }
            return false;
        }

        static boolean isSupportedCollectionType(Class<?> type) {
            return Collection.class.isAssignableFrom(type) && !Map.class.isAssignableFrom(type);
        }

        private Optional<HtmlInputType> fromClass(Class<?> type) {
            return Optional.ofNullable(HtmlInputType.from(type));
        }

        private String getTypeFromClass(Class<?> type) {
            return fromClass(type).map(HtmlInputType::value).orElse(type.getSimpleName());
        }


    }

}

