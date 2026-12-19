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
- Granting an authority (direct, self, delegated, `RelationshipSource`)
- Testing
- Reference implementation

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
  the standard authorities and `SYSTEM_ADMINISTRATOR`); `SPECIFIC` = may come from a relationship (`Authority.holdableOverTargets()`; the free-group delegation filters it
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
the request reads the same instance — one permission set per request, no request-scoped bean. The converter bean resolves the loader through an `ObjectProvider`, because `@WebMvcTest` slices have no permission tables.
`AuthorizationSnapshotProvider.current()` just reads the snapshot from the current authentication.

- Access tokens of users carry **no** `authorities` claim. `KlabisJwtAuthenticationToken.getAuthorities()`
  returns the snapshot's `overAll`, so a grant or revocation applies on the next request.
- `client_credentials` tokens (no `user_id`) carry `authorities` = all `Authority.grantableOverAll()` of the granted
  scopes (scope = permission prefix, `Authority.scope()`/`knownScopes()`); the provider turns them into a
  snapshot with no targeted grants (`AuthorizationSnapshot.ofGrantedAuthorities`). Client `test` (any Klabis
  scope) exists only under `local-dev`/`test`.
- The `FE` scope is expanded to `knownScopes()` in the access-token `scope` claim; tokens with a Klabis scope get
  `aud` = `klabis-api`. The API chain uses `apiJwtDecoder` (issuer + `aud`); the authorization-server chain and
  UserInfo use the issuer-only `@Primary jwtDecoder`.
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
- An inline check on top of the declared authorities is right when they are too broad for part of an operation (e.g. one mode of the operation exposes a member's personal data, so it additionally requires `has(authority, TargetRef.member(id))`).
- **Viewer-dependent access lives in the application service.** Which rows or how much detail a user may see (list filters, full vs. limited view, own vs. others) is decided by an application service whose port takes the acting user or member and returns a view; the controller maps that view. The service asks `AuthorizationEvaluator` and throws the same exception types the controller would. Rules a view needs become domain predicates (`canRemoveTrainer()` on `TrainingGroup`). Declarative `@HasAuthority`/`@TargetId` and HAL link visibility through domain predicates or primary-port queries stay as described here.
- To restrict a list query to what the user holds a grant over (e.g. DRAFT events a coordinator may see), ask
  `targetIdsOf(authority, type)` in the application service and use the ids as a query criterion. Combine with
  `has(authority)` (grant over everything = unrestricted). Modules must not re-derive relationships
  (coordinator, guardian, ...) for access control in services or adapters — the grant is the single source.
- Prefer `has(authority, target)` whenever the question is about a specific member or event, so a
  future targeted grant works without touching the code.

## Granting an authority

Define the authority in `common.users.Authority` (key, `targetType`, `grantForms`), then pick how users get it.
Grants of all ways are unioned.

| Way | Requires | Where |
|---|---|---|
| Directly, over everything | `GrantForm.ALL` | assigned in the permissions dialog (`Authority.assignableAuthorities()`) or by bootstrap; stored by `PermissionService` |
| Self-grant, over the user's own member | `GrantForm.SPECIFIC`, target `MEMBER` | add the rule to `SelfRelationshipSource` (`members.infrastructure`) |
| Delegated through group membership | `GrantForm.SPECIFIC`, target `MEMBER` | the group type's `MemberGroup.delegatedAuthorities()`; for free groups also `FreeGroup.delegatableAuthorities()` |
| Through another relationship (coordinator, trainer, ...) | `GrantForm.SPECIFIC`, matching `targetType` | a new `RelationshipSource` (below) |

A `SPECIFIC` authority is not implied by any `ALL` authority: an operation an administrator must also reach lists
both (`x-klabis-authority: [ADMIN_AUTHORITY, SPECIFIC_AUTHORITY]`). An authority meant to come from one relationship
only stays out of `FreeGroup.delegatableAuthorities()`, out of `assignableAuthorities()` and out of the `Authority`
enum in `common.yaml` (never on the wire).

### Adding a `RelationshipSource`

1. Give the authority `GrantForm.SPECIFIC` and the right `targetType` in `Authority.java`.
2. Implement `RelationshipSource` in the owning module's `infrastructure`, querying the module's own
   repository (ADR-001 — never another module's repository):

   ```java
   @Component
   class MentorRelationshipSource implements RelationshipSource {
       @Override
       public Map<Authority, Set<TargetRef>> grantsOf(UserId userId) {
           // one query for "members the user mentors" -> MENTEE_VIEW over each of them
       }
   }
   ```

   Return all grants of the user at once — the snapshot calls each source once per request. Grants
   for authorities without `SPECIFIC`, or with a mismatched target type, are silently discarded.
   Group-based sources build their grants with `DelegatedGrants.of` / `DelegatedGrants.ownershipOf`.
3. In the spec, put `x-klabis-target-id: <TYPE>` on the path parameter of every operation listing the
   authority — `validate.mjs` requires exactly one, with the authority's `targetType`.
4. Response/request records whose fields the authority guards need the target component marked
   `x-klabis-target-id` too.

## Testing

`@WithKlabisMockUser` (incl. `targetGrants`), hand-built tokens and `HalFormsSupport` binding: `testing-guide.md`, "Security".

## Reference implementation

- Sources: `SelfRelationshipSource`, `LegalGuardianGroupRelationshipSource`, `FreeGroupRelationshipSource`
- Model: `common.authorization` — `AuthorizationSnapshot`, `AuthorizationSnapshotLoader`, `AuthorizationSnapshotProvider`,
  `AuthorizationEvaluator`, `RelationshipSource`, `TargetRef`, `TargetType`, `GrantForm`, `TargetId`
- Authorities: `common.users.Authority`, `common.users.HasAuthority`
- Enforcement: `common.security.HasAuthorityMethodInterceptor`, `common.ui.HalFormsSupport`
- Token: `common.security.KlabisJwtAuthenticationConverter`, `KlabisJwtAuthenticationToken` (carries the snapshot)
- Tests: `AuthorizationArchitectureTest`, `HasAuthorityMethodInterceptorTargetTest`,
  `AffordanceAuthorizationTest`, `PermissionChangesTakeEffectIntegrationTest`
