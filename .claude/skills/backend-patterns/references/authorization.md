# Authorization Model

Who may do what, and how code asks. Rationale: ADR-010 and ADR-013 in `docs/design-decisions.md`. Field-level
specifics (hiding/masking response fields, PATCH request fields) are in `field-security.md`; the
spec extensions that generate the annotations are in the `klabis-api-spec` skill.

## Contents
- Grants: over everything vs. over specific targets
- The permission snapshot
- `AuthorizationEvaluator` — the only place that decides
- Annotations: `@HasAuthority`, `@TargetId`, `@ReadAuthority`
- Imperative checks in application code
- Adding a relationship-based permission (`RelationshipSource`)
- Testing

## Grants: over everything vs. over specific targets

An authority is held either **over everything** of its target type (today's "global" permission,
including targets created later) or **over specific targets** (derived from a relationship).
`Authority` declares which forms are allowed:

```java
MEMBERS_MANAGE("MEMBERS:MANAGE", TargetType.MEMBER, GrantForm.ALL),
EVENTS_MANAGE("EVENTS:MANAGE", TargetType.EVENT, GrantForm.ALL),
SYNC_MANAGE("SYNC:MANAGE", TargetType.NONE, GrantForm.ALL),
```

- `targetType` (`common.authorization.TargetType`): `MEMBER`, `EVENT`, or `NONE` (not about a target).
- `grantForms` (`GrantForm`): `ALL` = may be held over everything, i.e. be a user's direct authority
  (`Authority.grantableOverAll()`; the permissions dialog offers `Authority.assignableAuthorities()`, which drops
  the standard authorities and `DEVELOPER`); `SPECIFIC` = may come from a relationship (`Authority.holdableOverTargets()`; the free-group delegation filters it
  further to MEMBER-typed ones).
  An `{ALL}`-only authority is an administrator authority and can never be delegated. `UserPermissions` rejects
  a direct authority without `ALL` (`AuthorityNotGrantableOverAllException`, HTTP 400), so a `{SPECIFIC}`-only
  authority can never be held over everything; bootstrap code grants `Authority.grantableOverAll()`, never
  `Authority.values()`.

A target is a `TargetRef(TargetType type, UUID id)` (`TargetRef.member(id)`, `TargetRef.event(id)`).

## The permission snapshot

`AuthorizationSnapshot` is the immutable set of a user's grants for one request:
`overAll` (from `PermissionService` + standard authorities) and `overTargets` (union of all
`RelationshipSource` beans). The snapshot is carried by the authentication: the resource server builds a new
`KlabisJwtAuthenticationToken` per request, and the token holds a memoized supplier that calls
`AuthorizationSnapshotLoader.loadFor(userId)` on the first authorization question. Every later decision of
the request reads the same instance — one permission set per request, no request-scoped bean.
`AuthorizationSnapshotProvider.current()` just reads the snapshot from the current authentication.

- Access tokens of users carry **no** `authorities` claim. `KlabisJwtAuthenticationToken.getAuthorities()`
  returns the snapshot's `overAll`, so a grant or revocation applies on the next request.
- `client_credentials` tokens (no `user_id`) keep their scope-derived authorities; the provider turns
  them into a snapshot with no targeted grants (`AuthorizationSnapshot.ofGrantedAuthorities`).
- Without an authenticated user (event listeners, scheduled jobs) the snapshot is empty: the evaluator
  denies. Do not authorize in listeners.

## `AuthorizationEvaluator` — the only place that decides

Every decision goes through `com.klabis.common.authorization.AuthorizationEvaluator`:

| Method | Used by |
|---|---|
| `canInvoke(method, targetClass, args)` | `HasAuthorityMethodInterceptor`, `HalFormsSupport` (`klabisAfford*`, `klabisLinkTo`) |
| `canReadField(accessor, record)` | `SecuredBeanPropertyWriter` (response fields) |
| `canReadField(recordType, property, target)` | application code that must decide before the response record exists (e.g. `MemberController` for the birth-number audit) — same rule as the serialized field; an unannotated property is not restricted; an unknown property throws IllegalArgumentException |
| `canWriteField(accessor, target)` | `RequestBodyFieldAuthorizationAdvice` |
| `requestFieldAccess(payloadType, property, target)` → `FieldAccess` (`WRITE` / `READ` / `NONE`) | HAL-FORMS property visibility / `readOnly` (`HalFormsSupport`) |
| `describeRequirement(method, class)` / `describeRequirement(accessor)` | the "Required: …" text of every denial — never compose it from annotations in the caller |
| `isGuarded(method, class)` (static) | the pointcut of `HasAuthorityMethodInterceptor` |
| `toTarget(type, rawId)` | converts a raw id (URI variable, argument) to a `TargetRef` through the same `ConversionService` as `canInvoke`; `null` when not convertible |
| `has(authority)` / `has(authority, target)` / `isSelf(target)` | application code (controllers, postprocessors) |
| `targetIdsOf(authority, type)` | application code that restricts a list query to the targets of that type the user holds `authority` over through a SPECIFIC grant |

Rule for an element guarded by authorities `[A1..An]`, where `t_Ai` is the identified target of the kind of `Ai`'s `targetType` (an operation may identify one target per kind):

```
allowed ⇔ ∃ Ai: (t_Ai present ? has(Ai, t_Ai) : hasOverAll(Ai))
```

There is no owner rule: a user's access to their own data is a self-grant (`SelfRelationshipSource`) like any
other relationship grant, so list the relevant `SPECIFIC` authority on the element and a target will do.

Because affordances and enforcement share this code path, an offered template or link is always one
the user may invoke — never compute "can the user do X" separately for a link.

`AuthorizationArchitectureTest` (ArchUnit) fails the build when code outside `common.authorization`
/ `common.security` reads `@HasAuthority`, `@TargetId`, `@ReadAuthority`,
or `Authentication.getAuthorities()`. *Applying* the annotations is fine; *reading* them is not.

## Annotations

On generated `*Api` interfaces and DTOs these come from the spec (`klabis-api-spec`) — never write
them by hand on generated code or on a controller override.

| Annotation | Spec extension | Meaning |
|---|---|---|
| `@HasAuthority({A, B})` (`common.users`) | `x-klabis-authority: A` or `[A, B]` | any one of the listed authorities suffices |
| `@TargetId(TargetType.MEMBER)` (`common.authorization`) | `x-klabis-target-id: MEMBER` | the path parameter / record component identifying the target |
| `@ReadAuthority({A})` (`common.security.fieldsecurity`) | `x-klabis-read-authority: [A]` | request field only: HAL-FORMS shows it read-only to holders of `A` who may not change it |

```java
// generated MembersApi — not hand-written
@HasAuthority({ Authority.MEMBERS_MANAGE, Authority.MEMBERS_EDIT_PROFILE })
ResponseEntity<Void> updateMember(@TargetId(TargetType.MEMBER) @PathVariable("id") UUID id,
                                  @RequestBody UpdateMemberRequest request);
```

Without a `@TargetId` parameter an authority must be held over everything. An operation may carry several
`@TargetId` parameters of different `TargetType`s (e.g. a member and an event); each authority is checked
over the target of its own kind, and two parameters of one kind are rejected. `validate.mjs` requires one
`x-klabis-target-id` parameter of the right kind for every `SPECIFIC` authority an operation lists.

`MethodSecurityAnnotations` resolves these annotations across the interface boundary; the
interceptor's pointcut only considers classes under `com.klabis.*`.

A hand-written Spring `@PreAuthorize("hasAuthority(...)")` on a **method** sees only grants over everything
(through `getAuthorities()`). Use it only for logic the annotations cannot express, and never for an
authority that may be held over a target. On a field or record component `@PreAuthorize` is not supported.

## Imperative checks in application code

When a decision cannot be declared (a flag that changes a query, a rule combining domain data,
a link or affordance that is offered under a condition other than the target operation's own
authorization), inject `AuthorizationEvaluator`:

```java
boolean canManage = authorizationEvaluator.has(Authority.MEMBERS_MANAGE);                      // over everything
boolean canEdit   = authorizationEvaluator.has(Authority.MEMBERS_MANAGE, TargetRef.member(id)); // over this member
boolean self      = authorizationEvaluator.isSelf(TargetRef.member(id)); // presentation only, never for access
```

- `CurrentUserData` (`@ActingUser`) identifies the caller (`userId`, `memberId`) — it carries no
  authorities. Never read `Authentication.getAuthorities()` / `SecurityContextHolder` for a decision.
- Never put a `has(A)` gate in front of `klabisLinkTo` / `klabisAfford*` when `A` is what the target
  operation already declares — those helpers ask `canInvoke` and drop the link or affordance
  themselves. Keep a gate only when the offering rule genuinely differs (e.g. a navigation entry for
  an operation any authenticated user may call, or hiding an owner-accessible link from the owner),
  and say why in a one-line comment.
- An inline check on top of the declared authorities is right when they are too broad for part of an operation: `EventRegistrationController.getRegistration` (`newRegistration=true`) additionally requires `has(EVENTS_REGISTER_MEMBER, member)`, because `EVENTS_REGISTRATIONS_OVERVIEW` over the event (coordinators) must not expose any member's name and SI card through the defaults.
- To restrict a list query to what the user holds a grant over (e.g. DRAFT events a coordinator may see), ask
  `targetIdsOf(authority, type)` in the controller and pass the ids down as a query criterion. Combine with
  `has(authority)` (grant over everything = unrestricted). Modules must not re-derive relationships
  (coordinator, guardian, ...) for access control in services or adapters — the grant is the single source.
- Prefer `has(authority, target)` whenever the question is about a specific member or event, so a
  future targeted grant works without touching the code.
- In plain unit tests of a hand-built component pass `SecurityContextAuthorizationEvaluator.create()`
  (test support in `com.klabis.common`): it decides over the authentication in the `SecurityContextHolder`.

## Adding a relationship-based permission (`RelationshipSource`)

1. Add `GrantForm.SPECIFIC` to the authority in `Authority.java` (and the right `targetType`).
2. Implement `RelationshipSource` in the owning module's `infrastructure`, querying the module's own
   repository (ADR-001 — never another module's repository):

   ```java
   @Component
   class FreeGroupRelationshipSource implements RelationshipSource {
       @Override
       public Map<Authority, Set<TargetRef>> grantsOf(UserId userId) {
           // one query for "groups the user owns"; for each: group.delegatedAuthorities() -> its members
       }
   }
   ```

   Return all grants of the user at once — the snapshot calls each source once per request. Grants
   for authorities without `SPECIFIC`, or with a mismatched target type, are silently discarded.
3. In the spec, put `x-klabis-target-id: <TYPE>` on the path parameter of every operation listing the
   authority — `validate.mjs` requires exactly one, with the authority's `targetType`.
4. Response/request records whose fields the authority guards need the target component marked
   `x-klabis-target-id` too.

Existing sources (`SPECIFIC` authorities are not implied by `MEMBERS_MANAGE`, so rules list both):

| Source | Module | Grants |
|---|---|---|
| `SelfRelationshipSource` | `members.infrastructure` | the self-grant, over own `MemberId`: `MEMBERS_VIEW_PROFILE` always, `EVENTS_REGISTER_MEMBER` for a member, `MEMBERS_EDIT_PROFILE` unless a minor, `MEMBERS_SELECT_MEMBERSHIP_FEE_TYPE` for an adult member, `NOTIFICATIONS_MANAGE_SETTINGS` unless a minor — evaluated against today (replaces the former owner rule) |
| `LegalGuardianGroupRelationshipSource` | `members.legalguardiangroup.infrastructure` | for each group where the user is a guardian: the group's `delegatedAuthorities()` over each minor member (age not checked; the minor leaves the group in the daily run after turning 18), plus `GROUPS_OWNER` over each guarded group |
| `FreeGroupRelationshipSource` | `groups.freegroup.infrastructure` | for each free group the user owns: its `delegatedAuthorities()` over each member (not over co-owners; follows membership), plus `GROUPS_OWNER` over each owned group (all three group sources build their grants with `DelegatedGrants.of` / `DelegatedGrants.ownershipOf(groups, idToUuid)`) |
| `EventCoordinatorRelationshipSource` | `events.infrastructure` | `EVENTS_EDIT` and `EVENTS_REGISTRATIONS_OVERVIEW` (`SPECIFIC`, target `EVENT`) over every event the user coordinates, read through `EventRepository.findIdsCoordinatedBy` (ids only, no aggregates) |
| `TrainingGroupRelationshipSource` | `groups.traininggroup.infrastructure` | `GROUPS_OWNER` (`SPECIFIC`, target `GROUP`) over each training group the user trains |

Not every `SPECIFIC` authority is delegatable to others: the event coordinator authorities come from the coordinator
relationship only. They are not in `FreeGroup`'s delegatable set (MEMBER-typed only), not assignable in the permissions
dialog, and not in the `Authority` enum of `common.yaml` (never on the wire). They sit beside the ALL-only
`EVENTS_MANAGE` / `EVENTS_REGISTER_MEMBER` on the same operations (`x-klabis-authority: [EVENTS_MANAGE, EVENTS_EDIT]`,
`x-klabis-target-id: EVENT` on the path parameter), so `isAllowed(List.of(EVENTS_REGISTER_MEMBER, EVENTS_REGISTRATIONS_OVERVIEW),
TargetRef.event(id))` answers "may this caller read the event's registrations" for both holders. Publishing and
cancelling stay `EVENTS_MANAGE`-only, which is why the coordinator holds narrower authorities rather than `EVENTS_MANAGE`
over specific events.

`NOTIFICATIONS_MANAGE_SETTINGS` (`SPECIFIC`, target `MEMBER`, "may change this member's notification settings") is
self-granted to everyone except a minor member and delegated by `LegalGuardianGroup`, so a guardian holds it over each
child. It is not in `FreeGroup.delegatableAuthorities()` (free groups cannot hand it out), never assignable and not held
by administrators; the settings operation declares it on the `x-klabis-target-id: MEMBER` path parameter.

Delegation is modelled by `MemberGroup.delegatedAuthorities()`: `LegalGuardianGroup` = `{MEMBERS_EDIT_PROFILE, FINANCE_VIEW,
EVENTS_REGISTER_MEMBER, MEMBERS_SELECT_MEMBERSHIP_FEE_TYPE, NOTIFICATIONS_MANAGE_SETTINGS}`,
`TrainingGroup` = `∅` (no source — delegating nothing is the absence of a source), `FreeGroup` = the set chosen at
creation (immutable; the aggregate rejects authorities without `SPECIFIC` or with a non-`MEMBER` target with
`InvalidDelegatedAuthorityException`). Grants of all sources are unioned.

## Testing

- `@WithKlabisMockUser(authorities = {...})` installs grants over everything; add
  `targetGrants = @TargetGrant(authority = Authority.X, type = TargetType.MEMBER, ids = {"<uuid>"})`
  for grants over specific targets. The token carries a fixed snapshot, so `@WebMvcTest`s need no database;
  slices get the evaluator and provider from `KlabisWebMvcSliceConfiguration`.
- Tokens built by hand: `KlabisAuthenticationFactory.createAuthenticationToken(jwtParams[, snapshot])` —
  never construct a `Jwt` and a converter in a test.
- Integration tests with real tokens use the real provider and real sources.
- Ownership tests need `@WithKlabisMockUser(memberId = "...")`; `isSelf` compares with the token's user id and member id.
- `HalFormsSupportInstanceTestExecutionListener` binds the static `HalFormsSupport` instance to the
  running test's context; a plain unit test (no Spring extension) gets one from `PlainHalFormsSupportExtension` (auto-detected) deciding over the
  authentication in the `SecurityContextHolder`. `klabisAfford*` / `klabisLinkTo` fail fast (`IllegalStateException`) when no instance is bound.

## Reference implementation

- Sources: `SelfRelationshipSource`, `LegalGuardianGroupRelationshipSource`, `FreeGroupRelationshipSource`
- Model: `common.authorization` — `AuthorizationSnapshot`, `AuthorizationSnapshotLoader`, `AuthorizationSnapshotProvider`,
  `AuthorizationEvaluator`, `RelationshipSource`, `TargetRef`, `TargetType`, `GrantForm`, `TargetId`
- Authorities: `common.users.Authority`, `common.users.HasAuthority`
- Enforcement: `common.security.HasAuthorityMethodInterceptor`, `common.ui.HalFormsSupport`
- Token: `common.security.KlabisJwtAuthenticationConverter`, `KlabisJwtAuthenticationToken` (carries the snapshot)
- Tests: `AuthorizationArchitectureTest`, `HasAuthorityMethodInterceptorTargetTest`,
  `AffordanceAuthorizationTest`, `PermissionChangesTakeEffectIntegrationTest`
