# REST Controller

Spec-first controllers implementing generated `*Api` interfaces, PATCH handling and current-user
parameters. `docs/openapi/spec/*.yaml` is the source of truth for everything the generator emits —
see the `klabis-api-spec` skill for authoring that spec. Response hypermedia is in `hateoas.md`,
DTO↔domain conversion in `dto-mapping.md`.

## Contents
- Spec-First: the Controller Implements a Generated `*Api` Interface
- `@HasAuthority` — declared in the spec
- PATCH controller method / PATCH endpoints (prefill + overlay)
- Which annotations belong on the override (HV000151)
- Current User Parameters (`@ActingUser` / `@ActingMember`)
- `@MvcComponent`

## Spec-First: the Controller Implements a Generated `*Api` Interface

The REST layer is **spec-first**. `docs/openapi/spec/*.yaml` is the source of truth; the build generates, per module, an `*Api` interface plus the request/response DTOs into `backend/build/generated/openapi/<module>/`. A controller's job is to `implements <X>Api` and supply method bodies — nothing else. The only controllers outside this rule are ones serving no spec'd endpoint at all (e.g. `FrontendController`, which forwards `/auth/callback` to the SPA shell).

```java
@PrimaryAdapter
@RestController
@RequestMapping(produces = MediaTypes.HAL_FORMS_JSON_VALUE)
@ExposesResourceFor(Member.class)
public class MemberController implements MembersApi {

    private final ManagementPort managementService;
    private final ConversionService conversionService;
    // constructor injection …

    @Override
    public ResponseEntity<MemberDetailsResponse> getMember(UUID id,
                                                           @ActingUser CurrentUserData currentUser) { … }
}
```

**What is generated onto the interface — so it must NOT be written on the controller:**

| Concern | Generated from | Spec source |
|---|---|---|
| `@RequestMapping(method=…, value=PATH_…, produces=…)` | path + operation | the path item itself |
| `@HasAuthority({Authority.X, …})` | `x-klabis-authority: MEMBERS_READ` (or a list) | per-operation |
| `@TargetId(TargetType.X)` | `x-klabis-target-id: MEMBER` | per path parameter |
| `@Operation`, `@Parameter`, `@ApiResponse`, `@Tag`, `@SecurityRequirement` | `documentationProvider=springdoc` | summary/description/responses |
| `@RequestBody`, `@RequestParam`, `@PathVariable`, `@Valid`, Bean Validation | parameter + schema definitions | parameters/requestBody |

Writing any of these on the controller is either drift (a hand-written `@Operation` that no longer matches the spec) or a silent break (see "Bean Validation is all-or-nothing" below). **To change an endpoint's URL, authority, status codes, or validation, edit the spec YAML and regenerate — never patch the controller.** The `klabis-api-spec` skill covers the spec authoring side (`x-klabis-*` extensions, module layout).

The generated interface also exposes path constants — `MembersApi.PATH_GET_MEMBER` = `"/api/members/{id}"` — for anything that needs the literal path (security config, tests) rather than re-typing it.

**A controller adapts HTTP, nothing more.** It parses and validates input (enum parse, sort whitelist, request flags), calls the primary port(s) of the operation, maps the returned view to the DTO and builds HAL links. Everything else sits behind the port, which takes the acting user or member (`@ActingUser`/`@ActingMember`) and returns a view record:
- no defaults that are business decisions (dates, "today", status filters, currency, region) — commands carry `null` for "not given" and the service resolves it;
- no access or visibility rules — `authorization.md`. A view whose content depends on the viewer comes whole from the port; enriching a response through another module's query port (`Members`, `LegalGuardians`) stays in the controller;
- no `Clock`/`ApplicationClock`. A default window that appears in a link URL (calendar month, "upcoming from today") is defined once in application or domain and the controller or link processor takes the resolved dates from there.

The controller keeps only: `@PrimaryAdapter`, `@RestController`, a `@RequestMapping(produces = …)` default, `@ExposesResourceFor(Aggregate.class)`, and `@Override` on each method. Note there is no `value=`/`path=` on the class-level `@RequestMapping` — the full path comes from the interface.

The generated `*Api` interface is class-level `@Validated`, so a constrained `@RequestParam` is rejected by `MethodValidationInterceptor` **before** MVC argument resolution: it throws `ConstraintViolationException`, not the `HandlerMethodValidationException` the exception handler maps — a 500 where a 400 is intended.

## `@HasAuthority` — declared in the spec, not the controller

Set `x-klabis-authority` on the operation; the generator emits `@HasAuthority` onto the interface method and `HasAuthorityMethodInterceptor` enforces it (403). Omitting the extension means "any authenticated caller" — a deliberate choice worth a comment in the YAML. A rule the annotations cannot express goes into the method body as an `AuthorizationEvaluator` call. Semantics, targets and imperative checks: `authorization.md`.

## PATCH controller method

Field-level write authorization on the request DTO is enforced before the controller runs — see `field-security.md`. The controller has a single command path, no role-based branching:

```java
@Override
public ResponseEntity<Void> updateTrainingGroup(UUID id, UpdateTrainingGroupRequest request) {
    TrainingGroupId groupId = new TrainingGroupId(id);  // Convert UUID → type-safe ID at boundary
    var prefilled = trainingGroupManagementService.prefilledUpdateCommand(groupId);
    var command = UpdateTrainingGroupRequestMapper.toCommand(request, prefilled);
    trainingGroupManagementService.updateTrainingGroup(groupId, command);
    return ResponseEntity.noContent().build();
}
```

The override carries no `@PathVariable` or `@RequestBody` — see "Which annotations belong on the override". The prefill + overlay step is the PATCH pattern below. An endpoint with `If-Match` has no `prefilledUpdateCommand` — see "Edit forms with `If-Match`" there.

## PATCH endpoints — `JsonNullable` stays in the adapter, never reaches the domain

A PATCH request has three states per field: **undefined** (absent → leave alone), **present-null** (`"x": null` → clear), **present-value** (set). The generated request DTO carries every field as `org.openapitools.jackson.nullable.JsonNullable<T>` to preserve that distinction on the wire (see the `PatchRequestWrapperArchitectureTest` guard, and `field-security.md` for why the wrapper also gates field-level auth).

**That `JsonNullable` must not leak past the mapper.** The update command (`Member.UpdateMember`, `UpdateTrainingGroupCommand`, …) holds plain domain types only — no `JsonNullable`, no framework import. The three-state merge is resolved in `infrastructure/restapi` by the **prefill + overlay** pattern:

1. **Prefill** — the application port exposes a baseline command built from current aggregate state (with `If-Match` the controller builds it itself, see below):

   ```java
   // TrainingGroupManagementPort
   UpdateTrainingGroupCommand prefilledUpdateCommand(TrainingGroupId id);   // = UpdateTrainingGroupCommand.from(load(id))
   ```

   The command owns the `from(aggregate)` factory: every field set to its current value, so applying the command unchanged is a no-op.

2. **Overlay** — the mapper takes the prefilled command as the baseline and writes only the fields the request actually carries, via the `@RecordBuilder` copy-builder:

   ```java
   static Member.UpdateMember toCommand(UpdateMemberRequest request, Member.UpdateMember prefilled, UserId updatedBy) {
       var b = MemberUpdateMemberBuilder.builder(prefilled).updatedBy(updatedBy);
       overlay(request.email(), v -> b.email(v == null ? null : EmailAddress.of(v)));      // clearable: present-null clears
       overlay(request.chipNumber(), b::chipNumber);
       overlayNonNull(request.firstName(), b::firstName);                                   // no cleared state: present-null retains
       // … one line per field
       return b.build();
   }
   ```

   `overlay` and `overlayNonNull` are static imports from `com.klabis.common.patch.PatchOverlay`, whose javadoc is the single definition of both rules. A mapper never declares its own overlay helpers; its javadoc only lists the fields without a cleared state.

3. **Apply** — the domain method applies the full snapshot unconditionally (`this.email = command.email()`), with no per-field "was it set?" branching. Validation runs over the resolved end-state values.

**Edit forms with `If-Match` (member, event, registration).** The `GET` of the resource hands the tag to the request-scoped `EditStateETag` bean (`editStateETag.send(tag)`), never to `ResponseEntity.eTag()`. Which of the two kinds to choose is decided in ADR-026 point 4; the `GET` description in the spec names it.

- **Edit request `ETag`** (event, registration): `EntityTag.fingerprintOf(Command.from(current))`.
  - The operation is the update of the same resource: `PATCH` on the path of the `GET`, or `PUT` when there is no `PATCH`. Never the request of another operation (`publishEvent`, `cancelEvent`, ...).
  - Fingerprint the command that request body maps to, filled with current values, not the request: a `PATCH` body may carry only some fields.
  - Every field of the request must be covered; `EditRequestFingerprintCoverageTest` checks it.
- **Version `ETag`** (member): `EntityTag.of(current.getVersion())`, or the same of the aggregate's "last updated at".
- **"Last updated at" of an entity inside an aggregate** (not used today):
  - It is not maintained automatically. Auditing fills the aggregate root but never entities held in a collection, and saving the aggregate writes all its entities again. The domain must set it in every operation which changes a value offered by the form, also when that value lives elsewhere (e.g. the car a member offers), and in no other one (seating, excuse, presence). Otherwise a change is lost silently or a form is refused needlessly. Test each operation.
  - Make the tag only from the value loaded from the database, never from the one just set in memory: the database precision differs.
  - The time comes from `ApplicationClock`, which can stand still or go back (tests with a fixed clock, time-travel reset), so two changes may get the same time. It therefore never replaces the aggregate `version`, which guards changes at the same moment.
  - The time must not reveal what the reader may not see (e.g. a hidden registration time).

The port takes `Function<Aggregate, Command>` instead of a command; the service applies it to the aggregate it loads for saving. The function first compares with `OutdatedForms.requireCurrent(...)`, then prefills (`Command.from(current)`), overlays and returns the command. Comparing first means an outdated form gets 412 even when building the command would fail validation or need a remote call:

```java
EntityTag openedWith = EntityTag.required(ifMatch);   // 428 without the header
managementService.updateMember(memberId, current -> {
    OutdatedForms.requireCurrent(concurrencyConflicts, OutdatedFormArea.MEMBER, memberId.uuid(),
            openedWith, EntityTag.of(current.getVersion()));
    return UpdateMemberRequestMapper.toCommand(request, Member.UpdateMember.from(current), currentUser.userId());
});
```

A registration is edited by PUT with all values, so it has no prefill and overlay, and it compares only when `If-Match` was sent. Nothing about ETags goes into `application` or `domain` (`LayerArchitectureTest`). Controller tests stub the port with `doAnswer` which applies the function to a stored aggregate (`StoredMember`).

**Consequences:**
- This mapper is **not** a `Converter<S,T>` — it is two inputs (request + prefilled baseline) plus merge semantics. Keep it a hand-written package-private class with static `toCommand`; the controller calls it directly, not through `ConversionService`.
- An empty PATCH body (`{}`) is a legitimate no-op that returns 204 — there is no "must contain at least one field" rule in the domain any more.
- `RequestBodyFieldAuthorizationAdvice` is unaffected — it inspects the `JsonNullable` components of the **request DTO**, before the mapper runs.
- `@WebMvcTest` for a PATCH controller without `If-Match` must stub **both** `prefilledUpdateCommand(...)` (return `Aggregate.UpdateCmd.from(stubAggregate())`) and the update method; without the first, the mapper hits `builder(null)` → NPE before the endpoint logic runs.
- Domain unit tests build the command from the baseline too: `MemberUpdateMemberBuilder.builder(Member.UpdateMember.from(member)).email(newValue).build()` — never the bare `builder()`, which would leave required fields null.

## Which annotations belong on the override

The interface is the declaration site for everything the framework reads. The override carries the
method body and nothing else.

| Annotation | Where it belongs | Why |
|---|---|---|
| `@RequestBody`, `@RequestParam`, `@PathVariable` | interface only | Spring MVC and `HalFormsSupport` both read them from there |
| `@NotNull`, `@Size`, `@Pattern`, … | interface only | see "Bean Validation is all-or-nothing" below |
| `@Valid` | either | a cascade marker, not a constraint — repeating it is legal |
| `@Parameter`, `@Operation`, `@ApiResponse` | interface only, and generated | the generator emits them from the spec (`documentationProvider=springdoc`); a hand-written copy on the controller only drifts |

**Bean Validation is all-or-nothing.** Hibernate Validator rejects an override that *redefines* the
parameter constraint configuration of the method it overrides (`ConstraintDeclarationException:
HV000151`), and it compares the parameter list as a whole. So removing `@RequestBody` from a method
whose sibling parameter still carries `@NotNull` produces a signature that differs from the
interface's and fails **at request time**, not at compile time. Either the override declares the
interface's full constraint set, or none of it. Prefer none.

## Current User Parameters (`@ActingUser` / `@ActingMember`)

`CurrentUserArgumentResolver` resolves two annotations in controller method parameters:

**`@ActingUser CurrentUserData`** — resolves the authenticated user from the JWT token. Falls back gracefully when no member is associated with the user (e.g., admin-only users):

```java
@Override
public ResponseEntity<MemberDetailsResponse> getMyProfile(@ActingUser CurrentUserData currentUser) {
    // currentUser is resolved from the authenticated JWT token
}
```

Both annotations are declared on the generated interface (the spec marks the parameter), so the override just repeats the parameter — see the annotation table above.

**`@ActingMember MemberId`** — resolves the authenticated user's `MemberId` from the JWT `memberIdUuid` claim. Throws `MemberProfileRequiredException` (HTTP 403) if the user has no member profile. Use this instead of manually calling `requireMemberProfile(currentUser)`:

```java
@Override
public ResponseEntity<Void> inviteMember(UUID id,
                                         @ActingMember MemberId actingMember,
                                         InviteRequest request) {
    // actingMember is guaranteed to be a member — throws 403 otherwise
}
```

Use `@ActingUser` when the endpoint is accessible to non-member users (admins). Use `@ActingMember` when the endpoint requires a member profile.

## `@MvcComponent`

`@MvcComponent` (`com.klabis.common.mvc.MvcComponent`) is a project-specific marker for presentation-layer beans (postprocessors, link processors, MVC helpers). It is meta-annotated `@Component`, but it is NOT a generic alias — `MvcConfiguration` wires it up via a targeted component scan:

```java
@ComponentScan(
    basePackages = "com.klabis",
    includeFilters = @ComponentScan.Filter(type = FilterType.ANNOTATION, classes = MvcComponent.class),
    useDefaultFilters = false
)
@Configuration
class MvcConfiguration implements WebMvcConfigurer { ... }
```

A controller/postprocessor/converter depends only on primary ports (`@PrimaryPort`) — never on repositories or secondary ports — so REST tests mock nothing else. Test-slice consequences (module slicing, `*WebMvcMockitoBeans`) are in `testing-webmvc.md`.

**Consequences for production code:**
- `@MvcComponent` is the correct annotation for presentation-layer beans in `infrastructure/restapi/` — postprocessors (`ModelWithDomainPostprocessor`, plain `RepresentationModelProcessor`), Jackson modules, HAL helpers. Controllers keep `@RestController`.
- A postprocessor never targets a foreign module's response DTO (`restapi` is module-private). To add links to another module's resource use its link port or `MemberLinkContributor` (`hateoas.md`, "Links across modules").
