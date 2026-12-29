# Backend Developer Memory

## Project

- [Shared HAL envelope base models](project_hal_shared_envelope_models.md) — bundler deriver composes EntityModel/CollectionModel/PagedModel from _shared/hal.yaml via allOf; markers keep flat shape
- [Event aggregate signature growth](project_event_aggregate_signature_growth.md) — add fields to Event/EventRegistration factories via delegating overloads + non-canonical record constructor; ~60 positional call sites otherwise
- [SyncEntityType addition (spec-first)](project_sync_entity_type_addition.md) — edit sync.yaml SyncEntityTypeParam enum, regen via openapiBundle+compileJava, then add domain SyncEntityType constant by hand
- [Member sync projection mapping quirks](project_member_sync_projection.md) — si==0→null chip, blank→null, phone needs CZ-only E.164 normalization, Member.register() never sets chipNumber
- [FeeYearLifecycleService clock scoping](project_fee_year_lifecycle_clock_scoping.md) — merged test needs per-nested-class clock overrides; read queries live on MemberFeeHistoryPort, not the lifecycle port
- [MDC userId leak from auth event listener](project_mdc_user_id_leak.md) — only RequestLoggingFilter may write userId, inside its /api try/finally; global AuthenticationSuccessEvent listener polluted pooled threads

## Project patterns confirmed

### ResponseEntity.noContent() is a HeadersBuilder, not BodyBuilder
- `ResponseEntity.noContent()` returns `HeadersBuilder<?>`, cannot be assigned to `BodyBuilder`
- To conditionally add headers to 204 responses, use chained approach:
  ```java
  if (!warnings.isEmpty()) {
      return ResponseEntity.noContent().header("X-Warnings", ...).build();
  }
  return ResponseEntity.noContent().build();
  ```

### BirthNumber domain model (Czech birth numbers)
- Month ranges: 01-12 = MALE, 21-32 = MALE (extra), 51-62 = FEMALE, 71-82 = FEMALE (extra)
- Month 71-82 is valid — was not originally handled but added as part of consistency warning task
- `extractDate(birthYear)` uses the caller-provided full birth year (e.g. 1990) to build LocalDate
- `indicatesGender()` returns MALE or FEMALE based on month range

### X-Warnings response header pattern
- Use `response.header("X-Warnings", warnings.toArray(String[]::new))` to set multiple values
- Header is set only when list is non-empty
- Works with both 201 Created and 204 No Content

### Test patterns — MVC static imports
- `patch()` method requires explicit static import: `import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;`
- Not included by default when other MockMvcRequestBuilders are imported

### Existing test guard — shouldThrowWhenMonthIsInvalid
- Original test used month 71 as invalid; after adding 71-82 support, month 71 became valid
- Updated test to use month 83 (outside all valid ranges: 01-12, 21-32, 51-62, 71-82)

### Never use Optional as method parameter
- See [feedback_optional_parameter.md](feedback_optional_parameter.md)
- Use `boolean flag + @Nullable T value` instead for tri-state parameters

### One test-runner at a time
- See [feedback_no_duplicate_test_runner.md](feedback_no_duplicate_test_runner.md)
- A second test-runner started to "wait for" the first can fire a concurrent Gradle run; wait for the completion notification instead

### Field-level authorization on records (Jackson BeanSerializerModifier)
- See [feedback_field_level_auth_pattern.md](feedback_field_level_auth_pattern.md) for full pattern
- Annotations (`@PreAuthorize`, `@HasAuthority`, `@HandleAuthorizationDenied`) go directly on record components — no interface required
- `FieldSecurityBeanSerializerModifier` + `SecuredBeanPropertyWriter` evaluate auth during Jackson serialization
- `FieldSecurityJacksonModule` registered via `@JsonComponent` — auto-discovered in `@WebMvcTest` and `@SpringBootTest`
- HAL+FORMS template filtering (`HalFormsSupport`) already reads the same record component annotations — no extra wiring needed
- [Test snapshot infra for canInvoke](project_rebac2_test_snapshot_infra.md) — slice vs full-context snapshot providers; scanned nested configs pitfall
- [Field security via evaluator](project_rebac2_field_security_evaluator.md) — serializer/advice/HAL-FORMS share evaluator; HalFormsSupport comes from KlabisWebMvcSliceConfiguration
- [Authority list in templates](project_authority_list_mustache.md) — codegen renders full @HasAuthority text into x-klabis-authority-annotation; templates print verbatim
- [HalFormsSupport static instance](project_halformssupport_static_instance.md) — fail-fast; listener for Spring tests, extension for plain tests
- [Common slice test infra](project_common_slice_test_infra.md) — @CommonSliceTest via ContextCustomizerFactory; common scan in @KlabisModuleTest; MvcConfiguration scan pitfall
- [@NotBlank rejects PATCH null](project_notblank_rejects_patch_null.md) — no x-klabis-not-blank on clearable nullable PATCH fields
- [Money text field](project_money_text_field.md) — spec snippet for amounts, no pattern, strict decimals
- [JobRunr scheduling pitfalls](project_jobrunr_scheduling.md) — public request handler; small-context test needs @Configuration; server off in tests
- [Scheduled job run trigger](project_scheduled_job_overview.md) — RunTrigger enum, new common controller port goes to CommonWebMvcMockitoBeans
- [Retry on module listeners](project_listener_retry_advisor_order.md) — advisor order async->retry->completion->tx; testable with sync executor
- [Test runs without oris-client](project_test_run_without_oris_client.md) — 401/429 workaround harness; Modulith silently SKIPs tests
