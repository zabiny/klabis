---
name: hal-navigator-patterns
description: This skill should be used when implementing or changing a frontend page or component in Klabis that reads or acts on HAL+FORMS data — e.g. "implement frontend page", "create HAL page component", "display HAL table", "add form modal", "add a row action", "open a HAL-FORMS template in a dialog", "show a button only when the action is allowed", "work with HalRouteContext", "use HalPageGate", "fetch a linked collection", "render HAL+FORMS data" or "navigate HAL resources".
version: 0.4.0
---

# Klabis Frontend Patterns for HAL+FORMS API

Patterns for building React pages in Klabis that display and act on HAL+FORMS API data. The server
decides what is allowed: a missing `_links` relation or `_templates` entry means "not available", so
the UI gates on presence instead of on roles or its own rules.

**Every template read and every submission goes through `halResource()`, presence checks included.**
`halResource(x).template(name)` answers whether the action exists (`undefined` = not offered) and
gives the `href` it submits to (`template.target`, falling back to the resource's self link);
`halResource(x).templates()` lists all of them. Code outside `frontend/src/api/` never reads
`_templates` — not even `!!resource._templates?.x` — and never submits to `template.target` itself.
An ESLint `no-restricted-syntax` rule rejects any `._templates` member access outside `src/api/`,
tests and `__mocks__` (object literals with a `_templates` key, e.g. fixtures, stay allowed).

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
              ├── useInlineEditing         — edit the record in place (detail pages)
              ├── useInlineCreate          — create in place on a list page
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
`resourceData.<field>`, `resourceData._embedded?.<list>` and the links are typed.

- Do **not** write `useHalPageData<GetMemberResource & HalResponse>()` — `& HalResponse` collapses
  every payload field to `unknown`. Pass the bare `*Resource`.
- Legacy pages still use hand-written `EntityModel<{...}>` shapes and `resourceData as any`; new code
  uses `*Resource` / `components['schemas'][...]`.
- Generated payload fields are all optional (field-level authority) — expect `?.` / `?? ''`.
- There are no `hasLink` / `hasTemplate` helpers. Links may be read as `resourceData._links?.<rel>`
  or through `halResource().link(rel)`; templates only through `halResource()` (see the rule above).
  Admin state comes from `useIsAdmin()`.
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

Pick the mechanism by where the form appears:

| Form appears | Use | Returns / renders |
|---|---|---|
| In a modal, template of the current resource | `<HalFormButton name="…"/>` | the trigger button and its dialog; nothing when the template is absent |
| In a modal, template of any other resource (rows, embedded items) | `useTemplateDialog()` + `halResource(item).template(name)` | `{open(action, overrides?), dialog}` |
| In place of the record's read view (edit) | `useInlineEditing(resource, templateName, options?)` | `{action, isEditing, start, cancel, isEditable, form(layout?)}` |
| In place of the list page content (create) | `useInlineCreate(resource, templateName, {layout, …})` | `{action, isOpen, open(request?), close, form()}` |

In every row an `undefined` action means the server did not offer it: render the trigger only when
it is defined. All four resolve the action through `halResource()`, so they submit to its `href`.

**Modal, current resource** — `HalFormButton` takes the label from the template/localization; it has
no inline mode (no `modal`, `children` or `submitButtonLabel` props):

```tsx
<HalFormButton name="createGroup" fieldsFactory={groupFormFieldsFactory}/>
```

**Modal, any other resource** — `halResource` is a pure factory, safe inside a row renderer:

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

**Edit in place** — `useInlineEditing` (`hooks/useInlineEditing.tsx`) owns the editing state, the
"Uložit změny" submit label, the success toast, cutting the payload down to the template's editable
fields and the rule that an edit never navigates. The page renders the trigger and swaps the read view
for `edit.form()`:

```tsx
const edit = useInlineEditing(resourceData, 'editFeeType', {submitIcon: <Save className="w-4 h-4"/>});

{edit.action && !edit.isEditing && <Button onClick={edit.start}>{labels.buttons.edit}</Button>}
<SectionCard title={labels.sections.basicInfo}>
    {edit.isEditing ? edit.form() : <ReadView/>}
</SectionCard>
```

Options: `formData` (what the form prefills from when it differs from the resource; keep its `_links`),
`postprocessPayload` (runs after the payload is cut down to editable fields), `fieldsFactory`,
`submitIcon`, `initialEditing` (open in edit mode, e.g. from a list row "Upravit"), `onClose`
(replaces "back to read view" after cancel and save). `form(layout)` takes a custom layout; with one
the template is enriched with the resource's other scalar fields as read-only properties (a layout
can show fields the user may see but not edit), and the layout's `hasField` also answers for them.
`isEditable(name)` tells whether a field is an input in the server's template.

**Create in place** — `useInlineCreate` (`hooks/useInlineCreate.tsx`) renders the template's dialog
title as the page heading above the form and navigates to the created resource as usual:

```tsx
const create = useInlineCreate(resourceData, 'createEvent', {
    layout: renderEventForm,
    fieldsFactory: eventFormFieldsFactory,
    submitButtonLabel: labels.eventForm.createSubmit,
});

if (create.isOpen) {
    return create.form();
}
// …in the list view:
{create.action && <Button onClick={() => create.open()}>{create.action.label}</Button>}
```

`open({layout, onCancel})` replaces the layout for one opening and runs `onCancel` only when the user
cancels, not after success (the guardian takeover in `pages/members/useTakeOverRegistration.ts`).

Both hooks share the private core `hooks/inlineForm.tsx`; its layout type `InlineFormLayout` receives
the form helpers plus `hasField(name)` / `hasType(type)`. Do not hand-roll `useState` +
`HalFormDisplay` for an inline form, nor `Modal` + `HalFormDisplay` for a modal. `HalFormDisplay` is
rendered directly only inside dialogs with their own content (registration dialog).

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

## Outdated forms: ETag and If-Match

A response with an `ETag` header is loaded with an extra `_etag` property (`api/etag.ts`). The form
remembers the data it was initialised with and sends their ETag in `If-Match`, so a background refetch
never updates it.

**Opening.** A form which edits the route's data and saves to their address loads the current data and
waits for them (`useCurrentRouteData`). It joins a running fetch and takes data loaded a moment ago as
current; a failed fetch ends the waiting and `HalPageGate` shows the error. A form also does not open on
a cached target or registration which is being fetched again.

**Refusal** (412, or `/errors/concurrent-update`). A `HalFormDisplay` form keeps the message and the
typed values and the authorized queries are reloaded when it closes (`useReloadOnFormClose`), because
the current data may no longer offer the edit. Opened again, it shows the current data. Mutations
outside a form reload at once. So must a form which is part of the page and never closes: pass
`isAlwaysShown` to `HalFormDisplay` (`MemberFeeSection`), otherwise the reload never comes.

**What a new form gets for free:** an inline edit (`useInlineEditing`) of a resource loaded by
`useAuthorizedQuery` from the address it saves to has all of the above; protecting it is a backend
change only. A dialog of `useTemplateDialog` (also behind `HalFormButton` and row actions) is **not**
covered on opening: it keeps the resource as it was at the click, so one opened during a reload uses the
old values and ETag. No such dialog edits data with an ETag today; adding the header to such an endpoint
needs a frontend change too.

**No `If-Match` is sent** when the data had no `ETag` (rows of a list or collection, `resourceData={{}}`),
when the form saves to another path, and by requests outside the form (`authorizedFetch`, or a mutation
without `ifMatch`), such as "Správa přihlášek" and "Prezenčka".

Keep `_etag` when deriving form data (spread the resource), and never put it into a request body. A new
custom dialog which fetches its own data must show the form only after the fetch made on opening
(`!isFetchedAfterMount && isFetching` means wait), as `useRegistrationDialogData` does.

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
| Edit in place via `useInlineEditing` (default layout) | `frontend/src/pages/membership-fees/MembershipFeeTypeDetailPage.tsx` |
| Edit in place with a custom layout, `formData`, `initialEditing` | `frontend/src/pages/events/EventDetailPage.tsx` (layout in `EventDetailEditForm.tsx`), `frontend/src/pages/members/MemberDetailPage.tsx` |
| Create in place via `useInlineCreate` | `frontend/src/pages/events/EventsPage.tsx`, `frontend/src/pages/members/MembersPage.tsx` (+ `useTakeOverRegistration.ts`) |
| Linked resource via `HalSubresourceProvider` | `frontend/src/pages/finances/AccountOwnerHeader.tsx` |
| Custom (non-table) view over HAL navigation | `frontend/src/pages/calendar/CalendarPage.tsx` |

## Additional Resources

- **`references/component-api.md`** — props and behaviour of `KlabisTable`, `KlabisTableWithQuery`,
  `HalEmbeddedTable`, `HalFormButton`, `useTemplateDialog`, `useInlineEditing`, `useInlineCreate`, `HalFormsForm`, `HalSubresourceProvider`,
  the field factory, and HATEOAS utility functions
- Generated types: `frontend/src/api/halTypes.ts` (do not edit; `npm run openapi`),
  `frontend/src/api/klabisApi.d.ts`; hand-written media-type types: `frontend/src/api/types.ts`
