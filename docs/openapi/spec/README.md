# Hand-written OpenAPI spec

This directory is **the** source of truth for the Klabis REST API. Java DTOs, API interfaces and
frontend types are all generated from it.

## Pipeline

```
docs/openapi/spec/  ──npm run openapi (bundles, then generates)──▶  docs/openapi/klabis-full.json  ──▶  frontend types + Swagger UI
        │
        └──────────openApiGenerate<Module>──────────▶  backend DTOs + *Api interfaces
```

The two branches read **different documents**, which matters for HAL (see below): the frontend
consumes the bundle, while each `openApiGenerate<Module>` task reads its own
`docs/openapi/spec/<module>.yaml` directly.

- `docs/openapi/spec/` — hand-written spec; edit here
- `docs/openapi/klabis-full.json` — gitignored build artifact, generated; never hand-edit
- `docs/openapi/generated/klabis-codefirst.json` — springdoc dump of what the running app serves
  (gitignored). Nothing depends on it; it exists only for ad-hoc comparison against the spec. Since
  the generator runs with `documentationProvider=springdoc`, the annotations springdoc introspects
  are themselves generated from the spec, so the two documents now differ only in the Actuator paths
  springdoc auto-discovers.

**Change an endpoint by editing the spec, not the Java.** A generated DTO or `*Api` interface edited
by hand is overwritten on the next build.

## Layout

```
klabis.yaml          root document: info, servers, securitySchemes, $ref to module specs
_shared/
  hal.yaml           HAL and HAL-FORMS building blocks (media-type level, not Klabis-specific)
  problem.yaml       RFC 7807 ProblemDetail
  pagination.yaml    generic PageParam/SizeParam — see note below on why `sort` is not here
  money.yaml         Money / MoneyInput: an amount as text; its header says what a request property adds
<module>.yaml        one file per module, added as it is migrated
```

Module specs are pulled in from `klabis.yaml` via `$ref`. Shared components are hoisted into the
bundle on demand — a schema nobody references does not end up in the output.

### Every module file is a standalone OpenAPI document

Each `<module>.yaml` carries its own `openapi`, `info` and `servers`, so it opens directly in Swagger
UI or Redoc without being bundled first:

```bash
npx @redocly/cli preview-docs docs/openapi/spec/members.yaml
```

Serve it from this directory — its `./_shared/*.yaml` refs are relative, so a module file moved out
of here stops resolving.

That standalone-ness costs three keys duplicated from `klabis.yaml`: `openapi`, `info.version` and
`components.securitySchemes`. The last one is not optional decoration — operations carry
`security: [KlabisAuth: [...]]`, and a security requirement naming a scheme the document does not
define is an error, not a warning.

The bundler **ignores all three**: modules are pulled in through a `#/paths/...` pointer, so nothing
outside `paths` and the referenced `components` is ever read. A module that drifted from the root
would therefore keep bundling cleanly and only mislead whoever opened that one file — so
`validateModuleDocuments` (validate.mjs) pins each to the root's value. Change `info.version` in
`klabis.yaml` and the bundle fails until every module matches.

`securitySchemes` is inlined in `klabis.yaml` rather than shared from `_shared/`, because a root
component that only `$ref`s another file collapses to a self-referencing
`$ref: '#/components/securitySchemes/KlabisAuth'` in the bundle — a ref into `#/components/` is
localized, not expanded.

`_shared/*.yaml` are fragments, not modules: they hold `components` only and are never opened on
their own, so they carry no header. The check derives its module list from the files `klabis.yaml`
routes a path to, so anything it does not route to — `_shared/`, or a scratch file left in this
directory — is simply not a module and is not checked.

## Commands

Run from `backend/`:

| command | what it does |
|---|---|
| `./gradlew openapiBundle` | validates the spec and writes `docs/openapi/klabis-full.json` |
| `./gradlew openapiBundle -PopenapiCheck` | validates only, writes nothing (what CI runs) |
| `./gradlew openapiBundle -PopenapiOut=<path>` | writes the bundle elsewhere |

Or directly from `tools/openapi-bundle/`: `node bundle.mjs [--check] [--out <path>]`.

`drift.mjs` is still there for comparing the spec against a springdoc dump, but it needs
`docs/openapi/generated/klabis-codefirst.json`, which only exists after `./gradlew generateOpenApiDocs`.

From `frontend/`, `npm run openapi` bundles the spec first (equivalent to `node bundle.mjs`), then
regenerates both `src/api/klabisApi.d.ts` (schemas, via openapi-typescript) and
`src/api/halTypes.ts` (link/template relations, via `tools/openapi-bundle/haltypes.mjs`). A
standalone `./gradlew openapiBundle` run is only needed to inspect the bundle directly or when
driving backend codegen manually — `npm run openapi` doesn't need it as a separate step.

## Klabis extensions

Field-level authorization, on schema properties:

| extension | generates |
|---|---|
| `x-klabis-target-id: MEMBER` | `@TargetId(TargetType.MEMBER)` — the property identifies the target the record is about |
| `x-klabis-authority: MEMBERS_MANAGE` or `[MEMBERS_MANAGE, MEMBERS_EDIT_PROFILE]` | `@HasAuthority({Authority.MEMBERS_MANAGE, ...})` — any one of the listed authorities suffices |
| `x-klabis-read-authority: [MEMBERS_READ]` | `@ReadAuthority({Authority.MEMBERS_READ})` — **request schemas only**: HAL-FORMS shows the field read-only to a user who holds one of these but may not change it |
| `x-klabis-halforms-access: READ_ONLY` | `@HalForms(access = READ_ONLY)` |

The generator renders the complete annotation text from these keys (`x-klabis-authority` /
`x-klabis-read-authority` accept a single name or a list) and the templates print it verbatim.

Endpoint authorization uses the same keys one level up: `x-klabis-authority` on the **operation**,
`x-klabis-target-id: <TYPE>` on its **path parameters** (`TYPE` is `MEMBER`, `EVENT`, ...). An operation may
identify several targets, one per kind (e.g. a member and an event); each listed authority is checked over the
target of its own kind. The target-id parameter may be a shared `$ref` — `@TargetId` is inert unless the method is
guarded by an authority held over specific targets.

There is no owner rule. A user's access to their own data is a self-grant: the members module
grants every user the relevant authorities over themself (and legal guardians over their minors) as relationships,
so the operation or field needs nothing beyond `x-klabis-authority` and a target. `validate.mjs` enforces during
bundling that:

- every authority in the list is a constant of `Authority.java`;
- an operation listing an authority that may be held over specific targets (`GrantForm.SPECIFIC`)
  has exactly one `x-klabis-target-id` parameter of that authority's `targetType`; with authorities of
  different kinds, one parameter per kind. `ALL`-only authorities are target-agnostic and need none;
- `x-klabis-target-id` sits on a path parameter or a schema property, never on an operation;
- `x-klabis-read-authority` sits only on properties of schemas reachable from a request body.

The former owner extensions (`x-klabis-owner-id` and its successor for "the target is the caller") no longer exist; the validator rejects them as unknown.

Codegen directives, on schema properties (consumed by `KlabisSpringCodegen` and stripped from the
bundle by `derive.mjs`, so frontend types never see them):

| extension | generates |
|---|---|
| `x-hal-input-type: CategoryRequest` | `@HalForms(formInputType = "CategoryRequest")`, assembled into a single `@HalForms` with `x-klabis-halforms-access` (`@HalForms` is not `@Repeatable`) |
| `x-klabis-nullable: true` | `JsonNullable<T>` without any `oneOf` composition (the bundle keeps the legacy `oneOf: [{$ref}, {type: 'null'}]` shape) |
| `x-klabis-nullable: false` | plain `T` despite a nullable wire type — request bodies want `true`; `false` narrows the frontend type while the wire stays nullable, so it belongs on response fields only |

Hypermedia, on **response objects** (not on schemas — links belong to the representation):

- `x-hal-links` — link relations the response may carry
- `x-hal-templates` — HAL-FORMS templates the response may carry
- `x-hal-embedded` — a nested collection the controller assembles at runtime
- `x-hal-item-links` / `x-hal-item-templates` — relations carried by each **row** (see below)

Both `x-hal-links` and `x-hal-templates` describe the **maximal variant**. `klabisLinkTo` returns
`Optional` and `klabisAfford` returns an empty list when the user lacks authorization, so any link or
template may be absent at runtime, and the same endpoint returns different `_links`/`_templates` per
user. Properties of a template may also be absent per instance and user: the backend tailors a
template and leaves out the properties the actor may not or need not write (ADR-024), so the request
schema describes the maximal variant. Conditions are not expressible here — put them in `description`.

### Row relations: `x-hal-item-links` / `x-hal-item-templates`

`x-hal-links` / `x-hal-templates` describe the response itself. Rows have their own relations
(a member row carries `self`, `suspendMember`, ...), which the item keys describe. Same map format
(rel -> `{operation?, description}`), two placements:

| placement | rows described |
|---|---|
| a **response** with an array payload **or** `x-hal-embedded` | each row in `_embedded` (`listMembers`; event registrations in `getEvent`) |
| an array **property** next to `x-hal-entity-items: true` | each item of that array (`owners`, `members` of `getGroup`) |

```yaml
# listMembers response
x-hal-templates:                 # on the collection
  registerMember: { operation: registerMember, description: Present only for callers with MEMBERS:MANAGE }
x-hal-item-templates:            # on every row
  suspendMember: { operation: suspendMember, description: Present for active members and callers with MEMBERS:MANAGE }

# getGroup response schema
owners:
  type: array
  x-hal-entity-items: true
  x-hal-item-links:
    member: { operation: getMember, description: The owner's member resource }
  x-hal-item-templates:
    removeGroupOwner: { operation: removeGroupOwner, description: Present only when the caller is an owner and the group has more than one owner }
  items: { $ref: '#/components/schemas/OwnerResponse' }
```

`validate.mjs` rejects the keys on a response that has neither an array payload nor `x-hal-embedded`,
on a response that has **both** (the row schema would be ambiguous), on an array property without
`x-hal-entity-items`, on an array whose `items` is not a `$ref`, and anywhere else.

`haltypes.mjs` turns them into frontend row types in `halTypes.ts`:

- response placement: `<Op>ItemResource` (`ListMembersItemResource`) = the row's `EntityModel` payload
  plus `<Op>ItemHal` (typed `_links` / `_templates`) and `<Op>ItemRels`;
- property placement: `<Op><Prop>ItemResource` (`GetGroupOwnersItemResource`), and the parent
  `<Op>Resource` overrides the array property with it (`Omit<EntityModelX, 'owners'> & {owners?: ...[]}`).

The backend ignores both keys (`KlabisSpringCodegen` reads only `x-hal-entity-items` and
`x-hal-input-type`); they exist for frontend types and documentation.

Derive the rels from the backend postprocessor or assembler that adds them, not from the frontend,
and write authorisation conditions in `description`. When the backend adds a template to both the
collection and each row (`updateMember` for `listMembers`), list it at both levels.

## HAL envelopes are derived, not written

A response declares its `application/json` payload and nothing else:

```yaml
        '200':
          description: Member found
          content:
            application/json:
              schema:
                $ref: '#/components/schemas/MemberDetailsResponse'
```

`tools/openapi-bundle/lib/derive.mjs` adds the `application/prs.hal-forms+json` content entry and the
`EntityModel`/`CollectionModel`/`PagedModel` schema behind it when writing `klabis-full.json` — the
single place in the repo encoding envelope structure. The envelopes exist for the frontend types and
Swagger UI only; Spring HATEOAS builds the real ones at runtime from the plain DTO, and the backend
codegen reads the module YAML, where no envelope appears.

**HAL is the default.** Every 2xx response with an `application/json` schema gets one. What the
deriver produces:

| payload schema | derived envelope | generated Java |
|---|---|---|
| `$ref: FooResponse` | `EntityModelFooResponse` | `FooResponse` |
| `type: array, items: $ref FooDto` | `CollectionModelEntityModelFooDto` | `List<FooDto>` |
| the same, with `x-spring-paginated: true` on the operation | `PagedModelEntityModelFooDto` + `page` | `Page<FooDto>` |

The `_embedded` key is the payload's declared `x-klabis-relation.collectionRelation`, or Spring
HATEOAS's default `uncapitalize(schemaName) + "List"` — so renaming a payload schema renames a JSON
key clients read literally.

Three facts the payload cannot state get an extension:

| extension | where | states |
|---|---|---|
| `x-klabis-hal: false` | operation | not a hypermedia endpoint — the sole opt-out (6 operations: the pre-auth password endpoints, `getMySchedule`, `listOrisEvents`) |
| `x-hal-entity-items: true` | an array **property** | its items are independently addressable resources: each gets its own `EntityModel`, and the generated Java property becomes `List<EntityModel<Item>>` |
| `x-hal-embedded: {items, suffix}` | a **response** | a nested collection assembled at runtime via `HalResponseContext.embed`. `items` names the row payload (its own `x-klabis-relation` supplies the key); `suffix` keeps the name distinct from the plain `EntityModel<Payload>` |

Two exceptions to "never write an envelope", both in `common.yaml`: `EntityModelRootModel` and
`EntityModelDashboardModel`. `GET /api` and `GET /api/dashboard` are pure navigation — their response
is nothing but `_links`, so there is no payload to derive from, and a `schemaMappings` entry keeps
each from being emitted as a Java class.

Extension values are validated during bundling: authorities must be constants of
`Authority.java` (see above), and `operation:` inside `x-hal-*` must match an existing `operationId`. The
codegen directives are validated too — `x-hal-input-type` must be a non-empty string, and
`x-klabis-nullable` must be a plain boolean, must not sit next to `oneOf`/`allOf` on the same
property, and must not declare a nullability the type already states. A `@HalForms(...)`
inside `x-field-extra-annotation` is rejected outright (use `x-hal-input-type`).

`x-klabis-*` keys are consumed by the overridden templates in `backend/src/main/openapi-templates/`
— `pojo.mustache` for schema properties, `api.mustache` for operations, `pathParams.mustache` for
parameters. The bundler passes them through untouched, so the published contract states each rule
once, in the spec's own vocabulary, rather than alongside a Java string derived from it.
**`api.mustache` and `pathParams.mustache` are forks of the stock `JavaSpring` templates** and
nothing detects drift: on a generator upgrade, diff each against its new stock version and port the
Klabis branch across. Each file opens with a note saying so.

> **Never put a field-authorization extension on a property that uses `oneOf`/`allOf`.** The
> generator drops property-level vendor extensions from composed schemas, and an `allOf` also
> generates a bare type instead of `JsonNullable<T>` — which
> `RequestBodyFieldAuthorizationAdvice` skips outright. Either way the field silently stops being
> authorization-checked. Inline the type instead (see `UpdateMemberRequest.gender` in
> `members.yaml`), and add a `schemaMappings` entry for the generated `<Parent>_<property>` name if
> it needs to stay a domain type. `PatchRequestWrapperArchitectureTest` guards this.

## Rules

- API DTOs carry **wire types**, not domain types — `string`/`format: uuid`, never a `MemberId` object.
  Conversion to domain types belongs in the mapper or controller.
- Never hand-edit `docs/openapi/klabis-full.json` — it is generated and gitignored.
- Never write an `EntityModel*`/`CollectionModel*`/`PagedModel*` schema or an
  `application/prs.hal-forms+json` content entry — the bundler derives both. A hal-forms entry that
  is already present makes the deriver skip that response. The exception is a bodyless `201`/`204`,
  which has no `application/json` payload to derive from and so declares the media type itself with
  an empty schema (`application/prs.hal-forms+json: {}`); without it the endpoint answers **406** to
  the `Accept` header the frontend sends.
- Never give a payload schema a `_links` or `_embedded` property. The deriver identifies envelopes by
  shape and would skip the payload as one; `validate.mjs` reports this.
- Reference operations by `operation: <operationId>`, not by escaped `operationRef` pointers.
- **Nullable properties use the OpenAPI 3.1 union spelling**, `type: [string, 'null']`, never the
  3.0 `nullable: true`. These documents declare `openapi: 3.1.0`; `nullable: true` is a 3.0 keyword
  that a 3.1-aware tool (Redocly, `openApiNullable`) does not recognize as nullable at all. For a
  `$ref` property use `$ref` + `x-klabis-nullable: true` — no composition, sibling vendor extensions
  survive, and the bundle emits the same `oneOf: [{$ref}, {type: 'null'}]` shape frontend types were
  built on. The legacy `oneOf: [{$ref: ...}, {type: 'null'}]` spelling still generates the same
  wrapper but strips sibling vendor extensions; every property was migrated off it, so don't write
  new ones.
