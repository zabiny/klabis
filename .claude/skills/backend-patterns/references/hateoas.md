# HATEOAS & HAL-FORMS

How responses get `_links`, `_templates` and `_embedded`: `HalResponseContext`,
`HalResponseBodyAdvice`, postprocessors, `klabisLinkTo`/`klabisAfford`, `HalFormsCustomization`.

## Contents
- Controllers Return Plain DTOs; HalResponseBodyAdvice Wraps Them
- HATEOAS Rules
- Template customisation (HAL-FORMS options, hidden/read-only/required properties)
- Root Navigation Postprocessors
- Choosing the postprocessor type

## HATEOAS — Controllers Return Plain DTOs; HalResponseBodyAdvice Wraps Them

Controller methods return the plain JSON-payload type from the generated API interface (`ResponseEntity<SomeResponse>` / `ResponseEntity<Page<SomeResponse>>`) — the generator does not produce `EntityModel`/`PagedModel` return types. Hypermedia wrapping happens **after** the controller returns, via `HalResponseBodyAdvice` (a `ResponseBodyAdvice` in `com.klabis.common.ui`), driven by a request-scoped `HalResponseContext` that the controller populates with the domain object(s) behind the DTO.

**Controller — return the plain DTO, stash the domain object(s) in `HalResponseContext` before returning:**

```java
@Override
public ResponseEntity<MemberDetailsResponse> getMember(UUID id, @ActingUser CurrentUserData currentUser) {
    Member member = managementService.getMemberAndRecordView(new MemberId(id), currentUser.userId(), ...);

    HalResponseContext.setDomain(member);          // must run after everything that can throw
    return ResponseEntity.ok(conversionService.convert(member, MemberDetailsResponse.class));
}
```

For a collection, use `setDomainList` — same order as the DTO content, paired 1:1 by index. This works for both a `Page<Dto>` (wrapped into `PagedModel`) and a plain `List<Dto>`/`Collection<Dto>` (wrapped into `CollectionModel`); a size mismatch between the two lists fails fast with `IllegalStateException` rather than silently pairing the wrong domain object with a DTO:

```java
@Override
public ResponseEntity<Page<MemberSummaryResponse>> listMembers(..., @ParameterObject Pageable pageable, ...) {
    Page<Member> memberPage = memberRepository.findAll(filter, pageable);

    HalResponseContext.setDomainList(memberPage.getContent());
    return ResponseEntity.ok(memberPage.map(member -> conversionService.convert(member, MemberSummaryResponse.class)));
}
```

**A second, independently-shaped collection alongside a single-item payload** goes through `HalResponseContext.embedDeferred(() -> collection, ItemType.class)`, which renders it under `_embedded` next to the item's `_links`/`_templates`. The supplier is resolved lazily, only when the advice wraps a HAL response, so a plain-JSON request never runs the lookup. It lives on the controller rather than in a postprocessor because the payload's postprocessor is often shared with a *list* endpoint that has no such collection. One collection per response — a second call replaces the first. Current callers: `EventController` (registrations on an event) and `MembershipFeeGroupController` (members in a group).

```java
HalResponseContext.setDomain(group);
HalResponseContext.embedDeferred(() -> buildGroupMembers(group), MemberInGroupResponse.class);
return ResponseEntity.ok(conversionService.convert(group, MembershipFeeGroupResponse.class));
```

**Always call `HalResponseContext.set*` last, after any code that can throw.** If the controller throws afterwards, `MvcExceptionHandler` returns a `ProblemDetail`; `HalResponseBodyAdvice` detects that and clears the context instead of wrapping the error body, but only if nothing between `set*` and the exception can leave stale context data for a *different* concern.

**What the advice does for you:** wraps a single DTO into `EntityModelWithDomain` and runs all postprocessors; wraps `Page<Dto>` / `Collection<Dto>` into `PagedModel` / `CollectionModel` **with the self link already built** from the current request (never add one yourself); renders `embedDeferred` after the postprocessors. It leaves plain `application/json` responses, `ProblemDetail` bodies and responses without a `HalResponseContext` entry untouched.

**Postprocessor — extend `ModelWithDomainPostprocessor<T, D>`, which receives the DTO-shaped `EntityModel<T>` and the domain aggregate `D`.** Derive state-driven affordances from the aggregate (`member.isActive()`), not from what the DTO happens to carry:

```java
@MvcComponent
class MemberDetailsPostprocessor extends ModelWithDomainPostprocessor<MemberDetailsResponse, Member> {

    @Override
    public void process(EntityModel<MemberDetailsResponse> dtoModel, Member member) {
        klabisLinkTo(methodOn(MembersApi.class).getMember(member.getId().uuid(), null))
            .map(link -> {
                var self = link.withSelfRel()
                    .andAffordances(klabisAfford(methodOn(MembersApi.class).updateMember(member.getId().uuid(), null, null, null)));
                if (member.isActive()) {
                    self = self.andAffordances(klabisAfford(methodOn(MembersApi.class).suspendMember(member.getId().uuid(), null, null)));
                } else {
                    self = self.andAffordances(klabisAfford(methodOn(MembersApi.class).resumeMember(member.getId().uuid(), null)));
                }
                return self;
            })
            .ifPresent(dtoModel::add);
    }
}
```

**Collection-level affordances (not per item) go on the `PagedModel` itself**, in a plain `RepresentationModelProcessor<PagedModel<EntityModel<Dto>>>` — the self link already exists (built by the advice), this processor only adds affordances that point at *other* endpoints:

```java
@MvcComponent
class MemberListPostprocessor implements RepresentationModelProcessor<PagedModel<EntityModel<MemberSummaryResponse>>> {

    @Override
    public PagedModel<EntityModel<MemberSummaryResponse>> process(PagedModel<EntityModel<MemberSummaryResponse>> pagedModel) {
        pagedModel.mapLink(IanaLinkRelations.SELF, selfLink -> (Link) selfLink
                .andAffordances(klabisAfford(methodOn(MembersApi.class).updateMember(null, null, null, null)))
                .andAffordances(klabisAfford(methodOn(RegistrationApi.class).registerMember(null, null))));
        return pagedModel;
    }
}
```

## HATEOAS Rules

Use `klabisLinkTo()` (returns `Optional<WebMvcLinkBuilder>`) and `klabisAfford()` — with a
`HalFormsCustomization` when the template is tailored to this request; never the standard Spring HATEOAS helpers
(they skip the authorization check, see `authorization.md`).

- **`methodOn(...)` takes the generated `*Api` interface, never the controller class.** The override
  carries no `@RequestBody`, so an affordance recorded against the controller silently renders every
  template field `readOnly: true`. `AffordanceRoutingArchitectureTest` enforces this.
- Links (`withSelfRel()`, `withRel()`) — ONLY for GET endpoints
- Affordances (`klabisAfford()`) — ONLY for POST/PUT/PATCH/DELETE endpoints
- POST/PUT/PATCH/DELETE return 204 No Content or 201 Created with Location header — no response body
- `klabisAfford` handles authorization internally — do not duplicate authorization checks

## Links across modules

`*.infrastructure.restapi` is module-private (ADR-018): never import a foreign module's controller, generated `*Api`, response DTO or a `methodOn(...)` on one. Three ways to cross the boundary:

| Need | Use |
|---|---|
| Link to a foreign resource, or its remote HAL-FORMS options, from your response | The target module's `@PrimaryPort` link port in its root package: `MemberLinks` (`memberItem`, `memberOptions`, `groupMemberOptions`), `EventLinks`, `SyncLinks.addTo(model, target)`. The adapter (`*LinksAdapter`, `@MvcComponent` in the target's `restapi`) builds it with `klabisLinkTo(methodOn(...))`, so links stay authorization-aware |
| Add your link to a member detail/list row | Implement `members.MemberLinkContributor` (`detailLinks` / `summaryLinks`) in your `restapi`; keep the authorization condition inside. `members.infrastructure.restapi` applies all contributors. Examples: `AccountMemberLinkContributor`, `MemberFeeHistoryLinkContributor`, `MemberTrainingGroupLinkContributor` |
| Link to a group from a members problem response | `members.application.OwnedGroupLinkPort`, implemented by the group adapters |

A new foreign link means a method on the target's link port (or a contributor), never a processor on the foreign DTO. `ModuleStructureVerificationTest` fails on a cross-module `restapi` reference.

## Template customisation

### HAL-FORMS options

Enum-typed request properties get their options **automatically** — never hand-write them.
`EnumOptionsAutoConfiguration` (ADR-007) scans records in `*.infrastructure.restapi` and registers
every enum property (also inside `JsonNullable`/`Optional`/collections) via
`HalFormsConfiguration.withOptions(payloadType, property, …)`. Values are the `@JsonValue` strings
in enum declaration order, serialized as value-only `options.inline: ["A","B"]`; the frontend
localises them (see `x-hal-input-type` in `klabis-api-spec`).

Use explicit options only when the offered set is **not** "all enum constants" — a filtered subset
or data-driven values. Pass them in a `HalFormsCustomization` (`options(map)` for several properties,
`withOptions(property, def)` for one):

```java
klabisAfford(
        methodOn(PermissionsApi.class).updatePermissions(id, null),
        HalFormsCustomization.options(Map.of("authorities", HalFormsOptionsDef.values(assignableAuthorities))));
```

| `HalFormsOptionsDef` | Wire format | Use for |
|---|---|---|
| `values(Collection<String>)` | `inline: ["A","B"]` | enum subset — frontend translates the values |
| `new Inline(List<HalFormsInlineOption>)` | `inline: [{value, prompt}]` | server-provided labels (e.g. ranking or event-type names) |
| `remote(methodOn(...))` | `link: {href}` | large or lazily loaded sets (member pickers) |

Rules:
- Explicit options override the auto-registered ones for that property; an **empty** `values`/`Inline`
  list falls back to them (it does not mean "no options").
- Options are bound to the one affordance built in that call — they never leak into other templates. Two
  templates on one resource may therefore share a property name (e.g. `memberId` of `addGroupOwner` and
  `inviteMember`) with different options. Do not key options by property name.
- Data needed for the options (primary ports) may be injected straight into the postprocessor —
  register the dependency in the owning module's `*WebMvcMockitoBeans` (see `testing-webmvc.md`). Real examples: `PermissionController` (assignable
  authorities), `SyncStatePostprocessor` (`SynchronizationPort.supportedResolutions`),
  `MembershipFeeTypeController` (`Inline`).

### Hidden, read-only and required properties (ADR-024)

`klabisAfford(invocation, HalFormsCustomization)` is the single entry point for tailoring a template to
the instance and the acting user. Start from `HalFormsCustomization.none()` (or `options(map)`) and chain:

| Method | Effect on the template |
|---|---|
| `hide(props…)` / `hideUnless(condition, props…)` | property not emitted, nor its options |
| `readOnly(props…)` | property emitted with `readOnly: true` — the client shows it and sends it back unchanged |
| `require(props…)` / `requireIf(condition, props…)` | property emitted with `required: true` |
| `withOptions(prop, def)` | options for one property (see above) |
| `withDeleteBody()` | a `DELETE` template keeps its body properties (built as PUT, written back as DELETE); ignored for other methods |

```java
klabisAfford(methodOn(EventRegistrationsApi.class).unregisterFromEvent(eventId, memberId.value(), null, null),
        HalFormsCustomization.none()
                .hideUnless(reasonRequired, "reason")
                .requireIf(reasonRequired, "reason")
                .withDeleteBody());
```

Rules:
- **Precedence:** hidden > read-only > required. A property that is read-only and required is emitted
  read-only without `required`.
- Field security (`@HalForms` access, field-level `@HasAuthority`) applies first; the customisation only
  narrows, never widens.
- Every name must be a property of the request body: an unknown name throws `IllegalStateException`
  when the affordance is built, so a MockMvc test catches typos.
- `withDeleteBody()` with every property hidden yields a plain `DELETE` without properties.
- `require(...)` works on `PATCH` templates too. Spring HATEOAS forces every PATCH property optional, so
  a PATCH template with required properties is built as a PUT and written back as PATCH
  (`HalFormsSupport.PutDisguise`, the same trick `withDeleteBody()` uses for DELETE). Only the named
  properties come out `required`; the others stay optional instead of picking up the PUT's bean-validation
  constraints. It describes the form only: the PATCH handler still accepts a partial body. Example:
  `EventController`'s `updateEvent` requires `name`, `eventDate`, `organizer`, `siUsage`.
- Decide what to hide/lock from **domain predicates**; the customisation only maps them to property names
  (ADR-017 keeps that mapping in infrastructure).
- The request handler must still accept a body without a hidden property — ignore it or keep the recorded
  value. The frontend renders and sends exactly the properties the template carries
  (`hal-navigator-patterns`), so never rely on the client re-deriving the rule.
- The OpenAPI `x-hal-templates` and request schema describe the maximal variant; the description says when
  a property is absent (`klabis-api-spec`).

## Root Navigation Postprocessors

Root navigation (`/api`) is **NOT** an aggregate-backed endpoint — `RootModel` is just a marker for the entry point and there is no domain object to piggy-back. Use a plain `RepresentationModelProcessor<EntityModel<RootModel>>`. Place the class at the end of the file containing the referenced controller, annotated `@MvcComponent`:

```java
@MvcComponent
class MembersRootPostprocessor implements RepresentationModelProcessor<EntityModel<RootModel>> {
    @Override
    public EntityModel<RootModel> process(EntityModel<RootModel> model) {
        klabisLinkTo(methodOn(MembersApi.class).listMembers(Pageable.unpaged(), null))
            .ifPresent(link -> model.add(link.withRel("members")));
        return model;
    }
}
```

Same HATEOAS rules apply — no affordances to POST endpoints.

## Choosing the postprocessor type

| Situation | Use |
|---|---|
| Controller loads an aggregate and returns its detail/summary | `ModelWithDomainPostprocessor<Dto, Aggregate>` — controller calls `HalResponseContext.setDomain(aggregate)` before returning the plain DTO |
| Collection-level affordances to other endpoints | Plain `RepresentationModelProcessor<PagedModel<EntityModel<Dto>>>` — the self link itself is built by `HalResponseBodyAdvice`; this processor only adds affordances |
| Root navigation (`RootModel`) | Plain `RepresentationModelProcessor<EntityModel<RootModel>>` — no domain involved |
| Adding a link to another module's resource | Never a processor on the foreign DTO — see "Links across modules" |

Do not gate a `RepresentationModelProcessor<CollectionModel<EntityModel<X>>>` on a request attribute for fear of cross-contamination: `RepresentationModelProcessorInvoker` resolves the full generic signature, so a processor typed on `EntityModel<X>` never runs for another endpoint's `CollectionModel<EntityModel<Y>>`. Gate only when the processor needs data the model cannot carry — `EventRegistrationController.RegistrationListPostprocessor` reads `eventId` from a request attribute because an *empty* list has no item to recover it from.
