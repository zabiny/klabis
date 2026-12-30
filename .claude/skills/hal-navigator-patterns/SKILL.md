---
name: hal-navigator-patterns
description: This skill should be used when implementing or changing a frontend page or component in Klabis that reads or acts on HAL+FORMS data — e.g. "implement frontend page", "create HAL page component", "display HAL table", "add form modal", "add a row action", "open a HAL-FORMS template in a dialog", "show a button only when the action is allowed", "work with HalRouteContext", "use HalPageGate", "fetch a linked collection", "render HAL+FORMS data" or "navigate HAL resources".
version: 0.3.0
---

# Klabis Frontend Patterns for HAL+FORMS API

Patterns for building React pages in Klabis that display and act on HAL+FORMS API data. The server
decides what is allowed: a missing `_links` relation or `_templates` entry means "not available", so
the UI gates on presence instead of on roles or its own rules.

## Building blocks

```
Page
  └── HalPageGate                 — loading / error / idle policy for the current route resource
        └── page content
              ├── useHalPageData<T>()      — the current resource, navigation, refetch
              ├── HalEmbeddedTable         — the resource's own _embedded collection as a table
              ├── HalFormButton            — button for a template of the current resource
              ├── halResource(x)           — resolve a template/link action on any resource (rows, embedded items)
              │     └── useTemplateDialog  — open such an action in a modal
              ├── useHalCollection(href)   — rows of another (linked) collection
              └── HalSubresourceProvider   — a linked resource as a nested HAL route context
```

Full props and internals: `references/component-api.md`.

## Page gate: HalPageGate

Every route page wraps its content in `HalPageGate` (`frontend/src/pages/HalPageGate.tsx`). It owns
the single loading/error policy — `Skeleton` while loading, `ErrorPage` on error, nothing while the
query is idle — so pages never write their own `if (isLoading)` / `if (error)` branches.

```tsx
export const GroupsPage = (): ReactElement => (
    <HalPageGate>
        {() => <GroupsPageContent/>}
    </HalPageGate>
);
```

The render prop receives the loaded resource (`<HalPageGate<GetMemberResource>>{(member) => …}`);
pass `loading={…}` for a custom placeholder. Sections inside the page that fetch their own data keep
their own loading state.

## Current resource: useHalPageData

```tsx
import type { GetMemberResource } from '@/api';

const { resourceData, navigateToResource, getResourceLink, refetch } = useHalPageData<GetMemberResource>();
```

**Type the response with the generated `*Resource` type.** `npm run openapi` emits one per HAL
operation into `frontend/src/api/halTypes.ts`, re-exported from `@/api` (`GetMemberResource`,
`ListEventsResource`, …). Each is `<payload schema> & <typed _links/_templates>`, so
`resourceData.<field>`, `resourceData._embedded?.<list>` and `resourceData._templates?.<rel>` are typed.

- Do **not** write `useHalPageData<GetMemberResource & HalResponse>()` — `& HalResponse` collapses
  every payload field to `unknown`. Pass the bare `*Resource`.
- Legacy pages still use hand-written `EntityModel<{...}>` shapes and `resourceData as any`; new code
  uses `*Resource` / `components['schemas'][...]`.
- Generated payload fields are all optional (field-level authority) — expect `?.` / `?? ''`.
- There are no `hasLink` / `hasTemplate` helpers: read `resourceData._links?.<rel>` and
  `resourceData._templates?.<name>` directly, or go through `halResource()`. Admin state comes from
  `useIsAdmin()`.
- `refetch()` is needed only outside mutations; form submits refresh data on their own.

## Collections

**The current resource's own collection** — `HalEmbeddedTable` fetches the self link and infers the
collection from the single `_embedded` key (there is no `collectionName` prop):

```tsx
<HalEmbeddedTable<ListMembersItemResource>
    tableId="members"            // persists sort in localStorage
    defaultOrderBy="lastName"
    onRowClick={navigateToResource}
>
    <TableCell sortable column="lastName">{labels.fields.lastName}</TableCell>
    <TableCell column="_actions" dataRender={renderActionsCell}>{labels.tables.actions}</TableCell>
</HalEmbeddedTable>
```

Type rows with the generated `<Op>ItemResource` / `<Op><Prop>ItemResource`, generated from
`x-hal-item-links` / `x-hal-item-templates`. A missing row relation is fixed in the spec (the
`klabis-api-spec` skill), never by extending the type by hand.

**Another collection reached through a link** — `useHalCollection(href)` returns `{items, pageMetadata,
isLoading, error, refetch}`. It infers the `_embedded` key too and throws `HalCollectionError` on a
malformed envelope instead of rendering nothing:

```tsx
const {items: invitations} = useHalCollection<GetPendingInvitationsItemResource>(href);
```

## Actions

**Template of the current resource** — `HalFormButton` renders nothing when the template is absent;
the label comes from the template/localization:

```tsx
<HalFormButton name="createGroup" modal fieldsFactory={groupFormFieldsFactory}/>
<HalFormButton name="createEvent" modal={false}>{({renderInput, renderField}) => …}</HalFormButton>
```

**Template or link of any other resource** (table rows, embedded items) — resolve it with
`halResource(resource)` and open templates with `useTemplateDialog`. An `undefined` action means the
server did not offer it; render the trigger only when it is defined. `halResource` is a pure factory,
safe inside a row renderer.

```tsx
const actionDialog = useTemplateDialog({size: 'md'});

const renderActionsCell = ({item}: TableCellRenderProps<Row>) => {
    const editAction = halResource(item).template('updateDiscipline');
    return editAction && (
        <RowActionButton icon={Pencil} label={editAction.label} onClick={() => actionDialog.open(editAction)}/>
    );
};

// render once, anywhere in the page
{actionDialog.dialog}
```

`RowActionButton` (`components/UI`) is the icon button of a row action; it stops click propagation itself.
Do not hand-roll `Modal` + `HalFormDisplay` for modals; `HalFormDisplay` is rendered directly only for
inline editing and inside dialogs with their own content (registration dialog).

A custom dialog has no `isOpen` prop: render it only while open (`{target && <Dialog key={target.href} …/>}`),
initialise its state in `useState`, and start requests in the click handler, not in an effect.

## Template properties: render and send only what is present

The backend tailors each template to the instance and the acting user (`HalFormsCustomization`, ADR-024):
a property the user may not or need not write is absent, one they may see but not change is `readOnly`.
A property missing from a template is neither rendered nor sent.

- `HalFormsForm` submits only the keys of `template.properties`; a read-only property is shown and sent
  back unchanged.
- Custom layouts check presence with `helpers.hasField(name)` — `{hasField('categoryId') && renderField('categoryId')}`.
  `renderField` on a missing name renders an error `Alert` (it catches typos), so never call it unguarded
  for an optional property.
- Hand-rolled tables and payload builders show a column iff some row's template has the property and put
  into the body only the properties that row's template has.
- Never re-derive the backend's rule from resource data (event settings, actor, mode) to decide whether to
  show or send a field. Only a rule that depends on another value typed in the same form (e.g. "SI card
  required unless renting") stays on the client.

## Linked resources and navigation

- `HalSubresourceProvider subresourceLinkName="accountOwner"` fetches a linked resource and gives its
  children a nested HAL route context (`useHalPageData()` there returns the linked resource).
- Row click / link navigation: `navigateToResource(resourceOrLink)`; for a raw href use
  `navigate(toRoutePath(toHref(link)))`.
- Pages below an event (`/events/:id/…`) have no API resource of their own route: use
  `useEventSubresource(eventId, linkName)` with `EventSubresourceGate`.
- Never build API URLs by hand — follow `_links`. Fetch callers pass raw HAL hrefs to
  `useAuthorizedQuery` / `authorizedFetch`, which normalise them.

## Page title and back link

Every page announces its title, so that pages opened from it can name their back link:

```tsx
usePageTitle(labels.nav.calendar);   // a list or overview: its label
usePageTitle(event.name);            // a detail: the name of the record; undefined is ignored
```

Call it in the component rendered once the data is there (the `HalPageGate` child). A page that
announced no title (loading, error, redirect, forgotten call) is skipped as an origin.

A page with a back link renders `BackLink` (`components/navigation/BackLink.tsx`) with its parent,
the target used when the origin is unknown (direct link, new tab, reload):

```tsx
<BackLink parent={{path: '/events', title: labels.nav.events}}/>
```

The link leads to the page the user came from, with its query (filters, tab, month), and is named
"← <title>"; callers pass nothing when navigating. Never hard-code a back link with `<Link>`.
`NavigationOriginProvider` in `Layout` keeps the origins in memory; outside it (isolated page tests)
`BackLink` shows the parent. The transition rules are in `contexts/navigationOrigin.ts`.

Opening a page from the main menu forgets the origin: every link of the main menu (`SidebarLink`,
`BottomNavigation`) passes `state={MENU_NAVIGATION_STATE}`, and so must a new menu component. The user
name in the header (`Layout`) passes it too. The logo and the notification bell pass nothing and keep
the origin.

## Canonical pages

Read the real page for the pattern being implemented instead of reconstructing it:

| Pattern | Page |
|---|---|
| Gate + list table + create button + linked collection | `frontend/src/pages/groups/GroupsPage.tsx` |
| Row actions via `halResource` + `useTemplateDialog` | `frontend/src/pages/event-settings/DisciplinesPage.tsx` |
| Detail page with sections and embedded actions | `frontend/src/pages/groups/GroupDetailPage.tsx`, `frontend/src/pages/events/EventDetailPage.tsx` |
| Linked resource via `HalSubresourceProvider` | `frontend/src/pages/finances/AccountOwnerHeader.tsx` |
| Custom (non-table) view over HAL navigation | `frontend/src/pages/calendar/CalendarPage.tsx` |

## Additional Resources

- **`references/component-api.md`** — props and behaviour of `KlabisTable`, `KlabisTableWithQuery`,
  `HalEmbeddedTable`, `HalFormButton`, `useTemplateDialog`, `HalFormsForm`, `HalSubresourceProvider`,
  the field factory, and HATEOAS utility functions
- Generated types: `frontend/src/api/halTypes.ts` (do not edit; `npm run openapi`),
  `frontend/src/api/klabisApi.d.ts`; hand-written media-type types: `frontend/src/api/types.ts`
