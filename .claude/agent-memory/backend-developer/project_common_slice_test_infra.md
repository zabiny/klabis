---
name: common-slice-test-infra
description: How tests load com.klabis.common beans now that common is not a Modulith module (CommonComponentsTestConfiguration, @CommonSliceTest, customizer factory pitfalls)
metadata:
  type: project
---

`@KlabisModuleTest` meta-imports `CommonComponentsTestConfiguration` (scan of com.klabis.common minus test types, explicit @EnableConfigurationProperties list because @ConfigurationPropertiesScan applies TypeExcludeFilter). `@CommonSliceTest` (+ `@EnableScenarios`) is registered by `CommonSliceContextCustomizerFactory` (spring.factories), not via `@TypeExcludeFilters`.

**Why:** `@TypeExcludeFilters` is single-valued and loses against `@WebMvcTest`'s own; `MvcConfiguration` scans all of com.klabis for `@MvcComponent` without TypeExcludeFilter (and must keep doing so: adding it breaks WebMvcTest, HateoasConfiguration is an @MvcComponent), so the customizer also registers a BeanDefinitionRegistryPostProcessor (as a bean definition, not addBeanFactoryPostProcessor, which runs before the scan) removing module-type definitions.

**How to apply:** nested test classes need `TestContextAnnotationUtils.hasAnnotation`, not MergedAnnotations TYPE_HIERARCHY. Tests in common.* needing module beans use `@KlabisModuleTest(module = "members", ...)`.
