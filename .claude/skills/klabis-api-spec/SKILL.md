---
name: klabis-api-spec
description: This skill should be used when adding, changing or removing a REST endpoint, request/response field, HAL link or HAL+FORMS template, when writing the API chapter of an OpenSpec design.md, or when migrating a module from code-first to spec-first. Covers authoring the hand-written OpenAPI spec in docs/openapi/spec/ — x-klabis-* field-security and x-hal-* hypermedia extensions, module layout, and the spec-first workflow.
user-invocable: false
version: 0.10.0
---

# Klabis API Spec

`docs/openapi/spec/` is **the** source of truth for the REST API: Java DTOs, the `*Api` interfaces
controllers implement, endpoint authorization, and the frontend HAL types are all generated from it.
The Java signature is a consequence of the spec, never the driver.

Never edit generated output — `docs/openapi/klabis-full.json`, `build/generated/**`,
`frontend/src/api/klabisApi.d.ts`.

```
./gradlew openapiBundle                  # from backend/ — spec/ -> klabis-full.json
./gradlew openapiBundle -PopenapiCheck   # validate only, write nothing
npm run openapi                          # from frontend/ — regenerates klabisApi.d.ts + halTypes.ts
```

Changing the spec requires regenerating **both** the bundle and the frontend types.

`docs/openapi/spec/README.md` documents the pipeline and directory layout for anyone browsing the
repo; it is the reference for those mechanics rather than something restated here.

## Which reference to read

Load the file matching what you are changing — each is authoritative for its area, and the rules
differ enough between them that generalising from one to another produces broken spec.

| Working on | Read |
|---|---|
| Any response: media types, the derived HAL envelope, `_embedded` keys, `x-hal-entity-items`/`x-hal-embedded`, `x-hal-links`/`x-hal-templates` | `references/hypermedia.md` |
| Hiding/masking a response field, authorizing a request field, endpoint authorization (`x-klabis-authority`, `x-klabis-target-id`, `x-klabis-read-authority`) | `references/field-security.md` |
| Constraints on request fields, cross-field rules | `references/validation.md` |
| A PATCH endpoint (the `JsonNullable<T>` tri-state) | `references/patch-bodies.md` |
| Registering a new module for codegen, or migrating one to spec-first | `references/adding-a-module.md` |

How the backend then *consumes* what the spec generates — controllers implementing `*Api`,
postprocessors, `HalResponseContext` — is the `backend-patterns` skill.

## Core rule: DTOs carry wire types

API DTOs are transport records mirroring the JSON payload. `string`/`format: uuid`, never a
`MemberId` object. Conversion to domain types belongs in the mapper or the controller.

The spec describes JSON — a domain type is not derivable from it, and a generated DTO cannot invent
one.

## Core rule: declare the payload, not the envelope

A response declares its `application/json` payload and nothing else. The bundler
(`tools/openapi-bundle/lib/derive.mjs`) derives the `application/prs.hal-forms+json` content entry
and, behind it, an `allOf` composing the payload with a shared `EntityModel` / `CollectionModel` /
`PagedModel` base model (defined once in `_shared/hal.yaml`, hoisted into `klabis-full.json` by the
bundler). That bundle is what the frontend types and Swagger UI are generated from. It is the only
place in the repo encoding envelope structure; the backend codegen reads the module YAML directly
and never sees one.

**HAL is the default** — every 2xx response with an `application/json` schema gets an envelope.
`x-klabis-hal: false` on the **operation** is the sole opt-out (6 operations: the pre-auth password
endpoints, `getMySchedule`, `listOrisEvents`).

Three facts the payload cannot state get an extension:

| extension | where | states |
|---|---|---|
| `x-klabis-hal: false` | operation | this endpoint is not hypermedia |
| `x-hal-entity-items: true` | an array **property** | its items are independently addressable — each gets its own `EntityModel` wrapper, and the generated Java property becomes `List<EntityModel<Item>>` |
| `x-hal-embedded: {items, suffix}` | a **response** | a nested collection the controller assembles at runtime via `HalResponseContext.embed`, which is not derivable from the payload |

Everything else — collection vs. item, paged vs. unpaged (`x-spring-paginated`), the `_embedded` key
— is derived. `references/hypermedia.md` has the rules in full.

## Layout

```
docs/openapi/spec/
  klabis.yaml          root: info, servers, securitySchemes, $ref per path to module files
  _shared/
    hal.yaml           Link, Links, PageMetadata, HalFormsTemplate(s), HalFormsProperty, HalFormsOptions,
                       and the EntityModel / CollectionModel / PagedModel envelope base models the deriver composes
    problem.yaml       RFC 7807 ProblemDetail
    pagination.yaml    generic PageParam/SizeParam
    responses.yaml     shared error responses (BadRequest, Unauthorized, Forbidden, NotFound, …)
  <module>.yaml        one file per module: members, events, groups, finance,
                       membershipfees, calendar, common, oris
```

`klabis.yaml` references each path individually, with JSON-pointer escaping (`/` is `~1`):

```yaml
paths:
  /api/members/{id}:
    $ref: './members.yaml#/paths/~1api~1members~1{id}'
```

A module file owns the endpoints of **its own module only**. `/api/members/{memberId}/account` looks
like a members path but belongs to `finance` — it goes in `finance.yaml`. Decide by which controller
serves it, not by the URL prefix.

Reusable parameters and error responses go in the module's own `components`; only genuinely
cross-module building blocks belong in `_shared/`.

**Component names are global once bundled, even though they are defined per module.** Files are
namespaced; `components.parameters` / `components.responses` / `components.schemas` entries are not —
bundling flattens them all into one namespace. Two modules defining the same name with different
content is a hard bundle failure (the message names the same file twice, which reads as nonsense
until you know it is a cross-file collision):

```yaml
# members.yaml            # finance.yaml
MemberIdParam:            MemberIdParam:
  name: id                  name: memberId      # same name, different shape -> bundle fails
```

Prefix module-owned components rather than reaching for the generic name: `AccountMemberIdParam`,
not `MemberIdParam`. This applies to `responses` too — a shared error response whose `description`
wording differs from another module's copy of the same name collides the same way, so match the
existing wording exactly or pick a distinct name.

A name collision can also surface far from its cause: if a colliding parameter component resolves to
the *other* module's definition, a parameter-name check then fails with "not declared on
that operation" even though the operation's own file looks correct. Check for a duplicate component
name before believing the error at face value.

## Injecting the acting user into a controller method

An endpoint that needs the authenticated caller declares the parameter via `x-spring-provide-args`
on the operation — a verbatim Java parameter declaration, so annotation and type must be
fully-qualified (the template adds no imports):

```yaml
x-spring-provide-args:
  - '@com.klabis.members.ActingUser com.klabis.members.CurrentUserData currentUser'
```

Two flavours: `@ActingUser` + `CurrentUserData`
for any authenticated user, `@ActingMember` + `MemberId` to require a member profile
(fails with `MemberProfileRequiredException` otherwise).

## Refusing outdated edit forms (`ETag`, `If-Match`)

Reference the shared parts of `_shared/conditional-requests.yaml`: the `ETag` response header on the `GET`, the
`IfMatchHeader` parameter and the `PreconditionFailed` response on the update of the same path, plus
`PreconditionRequired` when the header is mandatory. The `GET` description says which kind of `ETag` it is and, for
the edit request kind, from which operation. The two kinds and their rules are in the `backend-patterns` skill
(`references/rest-controller.md`).

## Anti-patterns

Each line names the trap; the linked reference carries the reasoning.

- Adding an endpoint by writing the controller method first
- Putting a domain type in a DTO, or another module's endpoints in a module file because the URL prefix matches
- Writing a derived envelope (`EntityModelFoo`, `PagedModelEntityModelFoo`, …) or a `mappings` entry to
  unwrap one, declaring an `application/prs.hal-forms+json` entry next to an `application/json` one,
  or a payload with its own `_links`/`_embedded` — the deriver owns the envelope (`references/hypermedia.md`)
- `schemaMappings` for a `List<T>` response, keeping a `Collection<T>` return type alive with a mapping,
  or mapping anything onto `java.util.List` (`references/hypermedia.md`)
- Keying an `x-hal-templates` entry as `default`, renaming a payload schema for tidiness (changes the
  `_embedded` key), or writing `@Relation` instead of `x-klabis-relation` (`references/hypermedia.md`)
- A `201`/`204` with no `content:` block — the endpoint then answers 406 to
  `Accept: application/prs.hal-forms+json`
- A multi-word `tags:` value — the generator drops it and the `*Api` interface never appears
  (`references/adding-a-module.md`)
- `@HasAuthority`, `@Operation`, `@ApiResponse` or `@Parameter` on a controller, or a hand-written
  `x-operation-extra-annotation` for `@HasAuthority` — the generator emits all of them from the spec
  onto the `*Api` interface (`references/adding-a-module.md`)
- Inventing a new `x-klabis-*` extension ad hoc. `validate.mjs` rejects keys missing from
  `KNOWN_KLABIS_EXTENSIONS` and emission needs a branch in `pojo.mustache`. First check the generator
  cannot already do it — against *stock* templates (disable `templateDir`): `x-klabis-patch-field` was
  written and removed once `openApiNullable` turned out to do the job
- A raw `x-field-extra-annotation` on a model property — `pojo.mustache` drops unlisted extensions
  silently; use the dedicated key (`x-hal-input-type`, …) (`references/hypermedia.md`)
- A fresh top-level `enum:` schema — it generates an empty Java enum that fails to compile. Map it via
  `schemaMappings` to an existing domain enum, or use `type: string`. An enum-typed request property
  gets HAL-FORMS options automatically (ADR-007) in the Java enum's declaration order; add
  `x-hal-input-type: <EnumName>` for the frontend translation group
- PATCH nullability via `nullable: true`, `oneOf` or `allOf`, or a converter dereferencing a
  `JsonNullable` — each silently loses the tri-state or the field's `x-klabis-authority`
  (`references/patch-bodies.md`)
- A nullable response property or POST/PUT body property — there is no tri-state to express
- Constructing a generated record positionally. The bundler alphabetizes `properties`, so a spec written
  `(minAge, maxAge)` generates `AgeRangeRequest(maxAge, minAge)`; use its `RecordBuilder`
