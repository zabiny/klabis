# Field-Level Authorization

Per-field visibility on response DTOs and per-field write authorization on request DTOs,
enforced during Jackson serialization and by a request-body advice respectively. Every decision is
made by `AuthorizationEvaluator` over the request's permission snapshot — see `authorization.md` for
the model (grants over everything vs. over targets, the evaluator rule).

On generated request/response DTOs these annotations are emitted from the spec's `x-klabis-authority` / `x-klabis-target-id` / `x-klabis-read-authority` field extensions (see `klabis-api-spec`) — never add them by hand to generated code. The records below show the resulting shape.

## Response records

Annotations sit directly on record components; the controller returns the plain record. `FieldSecurityBeanSerializerModifier` wraps secured properties in `SecuredBeanPropertyWriter`, which asks `AuthorizationEvaluator.canReadField(accessor, record)` during Jackson serialization.

The record names the target its fields are about with one `@TargetId(TargetType.X)` component. A listed authority then passes when held over everything **or** over that target. The member's own access is a self-grant (`SelfRelationshipSource`), so the owner gets in through the `SPECIFIC` authority the source grants:

```java
@JsonInclude(JsonInclude.Include.NON_NULL)
@HandleAuthorizationDenied(handlerClass = NullDeniedHandler.class)  // default: denied field hidden
record MemberDetailResponse(
    @TargetId(TargetType.MEMBER) UUID id,         // the member the record is about
    String firstName,                              // always visible
    @HasAuthority({Authority.MEMBERS_MANAGE, Authority.MEMBERS_VIEW_PROFILE})
    String birthNumber,                            // MEMBERS_MANAGE, or VIEW_PROFILE over this member (self-grant, guardians)
    @HasAuthority({Authority.MEMBERS_MANAGE})
    @HandleAuthorizationDenied(handlerClass = MaskDeniedHandler.class)  // per-field override
    String bankAccountNumber                       // masked as "***"
) {}
```

- A record without a `@TargetId` component has no target: its authorities must be held over everything. There is no implicit member target.
- A `@TargetId` component holds one id; a collection of ids is not a target.
- `isSelf` compares a member target with the user id and member id of `KlabisJwtAuthenticationToken`; it serves presentation decisions only, never access.

In collections (`GET /members`), each item is evaluated independently — a user with a grant over themself sees more on their own record.

## Key rules

- `@JsonInclude(NON_NULL)` on the record — denied fields (handled by `NullDeniedHandler`) disappear from JSON
- Class-level `@HandleAuthorizationDenied(handlerClass = NullDeniedHandler.class)` sets default deny behavior
- Per-field override with `@HandleAuthorizationDenied(handlerClass = MaskDeniedHandler.class)` for masked fields
- `@HasAuthority({...})` lists authorities of which any one suffices; `@PreAuthorize` on a field or record component is **not** supported
- A record component annotation with `@Target(METHOD)` propagates to the accessor method (JLS §8.10.1)
- Never read these annotations yourself — `AuthorizationArchitectureTest` fails the build; ask the evaluator

## Field-Level Authorization on Request DTOs (PATCH)

`JsonNullable<T>` components with `@HasAuthority` are enforced by `RequestBodyFieldAuthorizationAdvice` via `AuthorizationEvaluator.canWriteField`. Only present fields are checked — absent (undefined) fields are skipped. An explicit `null` counts as present, so it is still authorized. The target is read from the handler method's `@TargetId` parameter, whose `@PathVariable` may be declared on the generated `*Api` interface; the raw URI variable is converted by `AuthorizationEvaluator.toTarget`. The check stays in `afterBodyRead`, so a forbidden field answers 403 before bean validation can answer 400. A denial is reported with `describeRequirement` — callers never compose the required-authority text themselves.

```java
record UpdateMemberRequest(
    JsonNullable<String> email,  // no annotation — anyone can update

    @HasAuthority({Authority.MEMBERS_MANAGE})
    JsonNullable<String> birthNumber,  // only MEMBERS_MANAGE — 403 otherwise

    @HasAuthority({Authority.MEMBERS_MANAGE, Authority.MEMBERS_EDIT_PROFILE})
    JsonNullable<String> chipNumber,  // MEMBERS_MANAGE, or EDIT_PROFILE over this member (self-grant, guardians)

    @HasAuthority({Authority.MEMBERS_MANAGE}) @ReadAuthority({Authority.MEMBERS_READ})
    JsonNullable<String> registrationNote  // writable by MEMBERS_MANAGE, shown read-only to MEMBERS_READ
) {}
```

The `@TargetId` path parameter lives on the generated interface method (shape in `authorization.md`, "Annotations"); the advice finds it there, so the override carries only `@Override` and the parameter names.

If an unauthorized user sends a present `JsonNullable` for a protected field, `FieldAuthorizationException` is thrown → HTTP 403.

## Available denied handlers (`com.klabis.common.security.fieldsecurity`)

| Handler | Behavior | Use case |
|---|---|---|
| `NullDeniedHandler` | Field absent from JSON | Default — hide sensitive fields |
| `MaskDeniedHandler` | Field shows `"***"` | Show field existence without value |

## HAL+FORMS template filtering

`klabisAfford()` decides each request-record property with one `AuthorizationEvaluator.requestFieldAccess` call, using the target of the afforded invocation (its `@TargetId` argument):

- `FieldAccess.WRITE` (same rule as `canWriteField`) → the property is offered as editable;
- otherwise a `@ReadAuthority` authority is held → the property is offered `readOnly`;
- otherwise (`FieldAccess.NONE`) the property is omitted from the template.

No extra configuration needed. The template itself is offered only when `canInvoke` passes for the afforded method.

## Reference implementation

- Serializer: `com.klabis.common.security.fieldsecurity.FieldSecurityBeanSerializerModifier`, `SecuredBeanPropertyWriter`
- Request auth: `com.klabis.common.security.fieldsecurity.RequestBodyFieldAuthorizationAdvice`
- Decisions: `com.klabis.common.authorization.AuthorizationEvaluator` (`canReadField`, `canWriteField`, `requestFieldAccess`, `describeRequirement`)
- Annotations: `@HasAuthority`, `@TargetId`, `@ReadAuthority`
- Handlers: `com.klabis.common.security.fieldsecurity.NullDeniedHandler`, `MaskDeniedHandler`
- Tests: `FieldLevelAuthorizationTest`, `TargetedFieldAuthorizationTest`, `HalFormsReadOnlyPropertiesTest`
- HAL+FORMS filtering: `com.klabis.common.ui.HalFormsSupport` (`FieldAuthorization`)
