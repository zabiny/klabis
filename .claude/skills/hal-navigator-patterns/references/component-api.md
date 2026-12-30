# Component API Reference

## HAL Type System

Core types from `frontend/src/api/types.ts`:

```typescript
interface HalResponse {
  _links?: { [rel: string]: HalResourceLinks }
  _embedded?: HalEmbeddedResources
  _templates?: { [name: string]: HalFormsTemplate }
  [key: string]: unknown  // arbitrary additional properties
}

interface HalCollectionResponse extends HalResponse {
  page: PageMetadata  // { size, totalElements, totalPages, number }
}

interface HalFormsTemplate {
  method?: 'POST' | 'PUT' | 'DELETE' | 'PATCH'
  target?: string       // URL for form data fetch + submission
  contentType?: string
  title?: string         // used as button label by HalFormTemplateButton
  properties: HalFormsProperty[]
}

interface HalFormsProperty {
  name: string
  prompt?: string        // field label
  type: string           // text, number, email, textarea, select, radioGroup, checkboxGroup, checkbox, boolean, datetime, date, url, tel, Money
  value?: string | number
  required?: boolean
  regex?: string
  readOnly?: boolean
  options?: HalFormsOption  // { inline?: OptionItem[], link?: Link }
  multiple?: boolean
}

type Link = components['schemas']['Link']
type SortDirection = 'asc' | 'desc'
```

## KlabisTable (Pure UI)

Location: `frontend/src/components/KlabisTable/KlabisTable.tsx`

Presentation-only table component. No data fetching.

**Props:**
- `data: T[]` — row data array
- `page?: TablePageData` — pagination metadata (`{ size, totalElements, totalPages, number }`)
- `error?: Error | null` — display error alert
- `onSortChange?(column: string, direction: SortDirection)` — sort callback
- `onSortReset?()` — lets the header offer a return to the default sort
- `onPageChange?(page: number)` — page change callback
- `onRowsPerPageChange?(rowsPerPage: number)` — rows per page callback
- `onRowClick?(item: T)` — row click handler
- `currentPage`, `currentSort`, `rowsPerPage` — controlled state
- `emptyMessage?`, `hideEmptyColumns?`, `rowsPerPageOptions?`
- `children` — `<TableCell column sortable? hidden? alwaysVisible? dataRender?>` column definitions; the content of `TableCell` is the header label

Accessible names: a sort button is named by its column label and a clickable row by its content (no `aria-label`); `aria-sort` sits on `<th>`.

## RowActionButton

Location: `frontend/src/components/UI/RowActionButton.tsx`

Icon-only action of a table row. Props: `icon: LucideIcon`, `label: string` (used as `aria-label` and `title`), `onClick: () => void`, `variant?` (default `ghost`), `className?`. Stops propagation, so the row does not open.

## KlabisTableWithQuery (Data-Fetching Wrapper)

Location: `frontend/src/components/KlabisTable/KlabisTableWithQuery.tsx`

Wraps KlabisTable with React Query data fetching, pagination state, and sort state management.

**Props:**
- `link: Link` — HAL Link with href to fetch from; rows come from the single `_embedded` key
- `onRowClick?`, `defaultOrderBy?`, `defaultOrderDirection?`, `emptyMessage?`, `hideEmptyColumns?`, `rowsPerPageOptions?`, `defaultRowsPerPage?`, `tableId?` — passed through
- `children` — column definitions

**Behavior:**
- Manages page/size/sort query params automatically
- Uses `useAuthorizedQuery` for OAuth2-authenticated fetch
- With `tableId` and `defaultOrderBy` the sort is persisted in the URL and localStorage (`useTableSort`)

## HalEmbeddedTable (High-Level)

Location: `frontend/src/components/HalNavigator2/HalEmbeddedTable.tsx`

Highest-level table component. Uses `useHalPageData().getResourceLink()` to get the current resource's self link, then delegates to KlabisTableWithQuery.

**Props:**
```typescript
interface HalEmbeddedTableProps<T> {
  onRowClick?: (item: T) => void
  defaultOrderBy?: string
  defaultOrderDirection?: SortDirection
  emptyMessage?: string
  hideEmptyColumns?: boolean       // hide columns where every value is empty
  tableId?: string                 // enables sort persistence in localStorage
  extraParams?: Record<string, string | string[]>  // replaces the whole query of the self link, even when {} — pass every parameter the list needs; string[] = multi-value
  children: ReactNode              // TableCell definitions
}
```

Row typing: see SKILL.md "Collections".

## HalFormButton

Location: `frontend/src/components/HalNavigator2/HalFormButton.tsx`

Renders a button for a HAL-FORMS template of the current resource and opens it in a modal through
`useTemplateDialog`. Returns `null` if `halResource(resourceData).template(name)` is undefined.
It has no inline mode: edit in place with `useInlineEditing`, create in place with `useInlineCreate`.

**Props:**
```typescript
interface HalFormButtonProps {
  name: string                     // template name
  label?: string                   // overrides template.title / localized label
  dialogTitle?: string
  fieldsFactory?: HalFormFieldFactory
  navigateOnSuccess?: boolean      // false suppresses navigation after POST + Location
  variant?: ButtonVariant
  icon?: ReactNode
  hideLabel?: boolean              // icon-only button
  className?: string
}
```

**Form flow:**
1. Resolves the action with `halResource(resourceData).template(name)`
2. Opens the dialog locally through `useTemplateDialog`; the dialog renders `HalFormDisplay`
3. `HalFormDisplay` fetches initial values from the action's `href` and submits to it
4. On success: invalidates all query caches, refetches current resource, closes form

## useInlineEditing

Location: `frontend/src/hooks/useInlineEditing.tsx`

Edit-in-place of a record on its detail page. Resolves the action through `halResource()`.

```typescript
const edit = useInlineEditing(resource: object, templateName: string, options?: InlineEditOptions)

interface InlineEditOptions {
  formData?: object                 // prefill source; default the resource itself (keep `_links`)
  postprocessPayload?: (payload) => Record<string, unknown>  // after the cut to editable fields
  fieldsFactory?: HalFormFieldFactory
  submitIcon?: ReactNode
  initialEditing?: boolean          // open in edit mode
  onClose?: () => void              // replaces "back to read view" after cancel and save
}

interface InlineEdit {
  action: HalTemplateAction | undefined   // undefined = no edit offered, render no trigger
  isEditing: boolean
  start(): void
  cancel(): void
  isEditable(fieldName): boolean    // while editing: field is in the template and not readOnly
  hasField(fieldName): boolean      // while editing: in the template or, with a layout, a read-only resource field
  form(layout?: InlineFormLayout): ReactElement | null   // null unless editing
}
```

Fixed for every page: submit label "Uložit změny", toast `labels.ui.savedSuccessfully`, no navigation
after save, payload cut down to the editable fields. With a `layout` the template is enriched with the
resource's other scalar fields as read-only properties.

## useInlineCreate

Location: `frontend/src/hooks/useInlineCreate.tsx`

Create-in-place on a list page. Renders the action's dialog title as `PageHeader` above the form.

```typescript
const create = useInlineCreate(resource: object, templateName: string, options: InlineCreateOptions)

interface InlineCreateOptions {
  layout: InlineFormLayout
  fieldsFactory?: HalFormFieldFactory
  submitButtonLabel?: string
}

interface InlineCreate {
  action: HalTemplateAction | undefined
  isOpen: boolean
  open(request?: {layout?: InlineFormLayout, onCancel?: () => void}): void   // no-op without action
  close(): void
  form(): ReactElement | null       // heading + form while open
}
```

`onCancel` runs after the user's cancel only, not after a successful submit.

## InlineFormLayout

Location: `frontend/src/hooks/inlineForm.tsx` (private core of both inline hooks; only the type is used
by pages). `type InlineFormLayout = (helpers: InlineFormHelpers) => ReactElement`, where
`InlineFormHelpers` = `FormRenderHelpers` (`renderField`, `renderInput`, `renderLabel`, …) plus
`hasField(name)` and `hasType(typeName)` over the template the form renders.

## useTemplateDialog

Location: `frontend/src/components/HalNavigator2/useTemplateDialog.tsx`

The way to open a HAL-FORMS template in a modal (row actions, embedded items, member pickers, confirm-style dialogs — any template not tied to a plain `HalFormButton`). Do not hand-roll `Modal` + `HalFormDisplay` for modals; inline forms go through `useInlineEditing` / `useInlineCreate`.

The caller resolves the action with `halResource(resource).template(name)` (`frontend/src/api/halResource.ts`); the hook needs no resource or template name of its own.

```typescript
const dialog = useTemplateDialog(options?: TemplateDialogOptions)
// dialog: { open(action: HalTemplateAction | null | undefined, overrides?), dialog }

interface TemplateDialogOptions {
  title?: string | ((template, name) => string)
  size?: 'sm' | 'md' | 'lg' | 'xl' | '2xl' | '4xl'
  note?: ReactNode
  submitLabel?: string
  successMessage?: string
  onSubmitSuccess?: (responseData?) => void
  onSubmitError?: (error, request) => boolean | void   // true = handled, dialog closes
  navigateOnSuccess?: boolean
  fieldsFactory?: HalFormFieldFactory
  initialData?: object                                  // prefill when it does not come from the resource
  postprocessPayload?: (payload, template) => Record<string, unknown>
}
```

- `open(action, overrides?)` is a no-op for an `undefined` action — that is how the server says the action is unavailable, so render the trigger only when the action is defined.
- `overrides` (`title`, `note`, `onSubmitSuccess`, `successMessage`, `navigateOnSuccess`, `initialData`, `fieldsFactory`) apply to this opening only — one hook serves all actions of a page.
- `HalTemplateAction` carries the resource it was resolved from (what the form edits and prefills from) and `href` (template target, falling back to the resource's self link).
- Render `{dialog.dialog}` once; it is a portal of `Modal` + `HalFormDisplay`.
- A factory passed to `open()` is kept for that opening; one passed as the hook option is read on every render, so memoize it there.
- The template the client receives is the form it renders; the client adds no property and removes no option:
  - Member pickers (`HalFormsMemberId`) get their candidates from the server through the template's `options` link. The server leaves out members who cannot be chosen (already in the group, pending invitation, trainer…); the client does not filter the list.
  - A DELETE template's optional reason (remove member, leave group, cancel invitation) comes from the server as the template's `reason` property. The client only fills its prompt from `templateFieldPrompts` when the property has none.

```tsx
const actionDialog = useTemplateDialog();
const inviteAction = halResource(group).template('inviteMember');

{inviteAction && (
  <Button onClick={() => actionDialog.open(inviteAction, {title: labels.templates.inviteMember})}>
    {inviteAction.label}
  </Button>
)}
{actionDialog.dialog}
```

## HalFormDisplay

Location: `frontend/src/components/HalNavigator2/HalFormDisplay.tsx`

Loads prefill data, submits and shows errors; no modal around it. Required: `template`, `templateName`, `resourceData: object` (pass the typed resource as is, no cast), `onClose`. Optional: `href`, `resourceUrl`, `onSubmitSuccess`, `onSubmitError`, `customLayout`, `fieldsFactory`, `postprocessPayload`, `successMessage`, `submitButtonLabel`, `submitIcon`, `navigateOnSuccess`, `refineValidationSchema`, `reportSuccessAfterClose` (toast and `onSubmitSuccess` even when the form is closed before the response arrives).

## HalFormsForm

Location: `frontend/src/components/HalNavigator2/halforms/HalFormsForm.tsx`

Formik-based form renderer from a HAL-FORMS template. In the same folder: `validationSchema.ts`, `useApplyServerError.ts`, `ReadOnlyDisplay.tsx`.

**Props:**
```typescript
interface HalFormsFormProps {
  data: Record<string, unknown>           // initial form values
  template: HalFormsTemplate
  onSubmit?: (values: Record<string, unknown>) => Promise<void>
  onCancel?: () => void
  submitButtonLabel?: string
  submitIcon?: ReactNode
  fieldsFactory?: HalFormFieldFactory
  isSubmitting?: boolean
  renderForm?: RenderFormCallback         // custom layout (render prop)
  serverError?: ApiError | null
  refineValidationSchema?: (schema) => schema
}
```

Without `renderForm` (and without `children`) all template properties render sequentially. `renderForm` receives `renderField(name)` / `renderInput(name)` / `renderLabel(name)`; the special field names `'submit'` and `'cancel'` render the buttons.

## HalSubresourceProvider

Location: `frontend/src/contexts/HalRouteContext.tsx`

Fetches a linked resource and provides it as new HAL context for children.

**Props:** `subresourceLinkName: string` — link relation name in parent's `_links`

**Behavior:** Extracts link from parent's `_links[subresourceLinkName]`, creates new `HalRouteProvider` with that link. Children using `useHalRoute()` or `useHalPageData()` get the subresource data.

## HalFormsFieldFactory

Location: `frontend/src/components/HalNavigator2/halforms/HalFormsFieldFactory.tsx`

Maps HAL-FORMS property types to React components:

| HAL type | Component |
|----------|-----------|
| text, email, number, date, url, tel | HalFormsInput |
| textarea | HalFormsTextArea |
| checkbox | HalFormsCheckbox |
| checkboxGroup | HalFormsCheckboxGroup |
| radioGroup | HalFormsRadio |
| select | HalFormsSelect |
| boolean | HalFormsBoolean |
| datetime | HalFormsDateTime |
| Money | HalFormsMoney (one field for amount and currency, value is text such as `250 CZK`; the template does not say what the field admits, so a `CustomFieldFactory` passes `czkOnly` / `positive`) |

**Signature:** `halFormsFieldsFactory(fieldType: string, conf: HalFormsInputProps, customFactory?: CustomFieldFactory): ReactElement | null`

Dispatch order for every call:
1. **`multi` always wins first** — if `conf.prop` is multi-valued (and has no `options`/`suggest`), the property routes to `HalFormsCollectionField` unconditionally, before `customFactory` ever runs. `HalFormsCollectionField` then recurses per row (`multiple: false`) back through the same custom-aware factory.
2. **`customFactory`** is consulted next — a custom type wins over any built-in default.
3. **Built-in `switch`** on `fieldType` (the table above) as the final fallback.

Because of step 1, a `CustomFieldFactory` only ever receives a **single-row** call for a multi-valued property — it never sees the array itself and does not need to special-case `isMultipleProperty` to avoid being called at the array level.

**Important:** a custom type must never try to render its own multi-value UI by checking `isMultipleProperty` inside the `CustomFieldFactory` — step 1 already claimed the array before the factory runs, so that check will only ever see single-row calls and is dead code for the array case. If a custom type needs different behavior for the multi-valued case (e.g. `MemberId`/`UUID`, which used to render one combined checkbox-group for a multi-select), re-express it as a plain single-field component and let the standard `multi` → `HalFormsCollectionField` mechanism iterate it instead: the base `multi` branch routes the array to `HalFormsCollectionField`, which recurses per row (`multiple: false`) back into the same custom factory, landing on the same single-field component once per item — with add/remove handled generically. This trades one combined widget for N per-row rows, but requires no special exemption in the framework.

**`fieldFactory` is not part of `HalFormsInputProps`.** It used to be threaded through `conf.fieldFactory` solely so `HalFormsCollectionField` could recurse into it; it is now an explicit component prop on `HalFormsCollectionField` (`<HalFormsCollectionField {...conf} fieldFactory={boundFactory(customFactory)} />`, an internal helper in `HalFormsFieldFactory.tsx`), set only in the `multi` branch above. Don't read or set `fieldFactory` off `HalFormsInputProps`/`conf` anywhere else — `HalFormsForm`'s `subElementProps` no longer carries it either.

**Extending with custom field types:** use `expandHalFormsFieldFactory(customFactory: CustomFieldFactory): HalFormFieldFactory` — it binds your custom logic into `halFormsFieldsFactory`'s 3rd parameter and returns a normal `HalFormFieldFactory` (the shape `HalFormButton`/`HalFormDisplay`/`HalFormsForm` consumers expect, so call-sites don't change).

```ts
type CustomFieldFactory = (fieldType: string, conf: HalFormsInputProps) => ReactElement | null;

const myCustomFactory: CustomFieldFactory = (fieldType, conf) => {
    if (fieldType === 'MyCustomType') return <MyCustomField {...conf} />;
    return null; // falls through to the next factory / built-ins
};

export const myFieldsFactory = expandHalFormsFieldFactory(myCustomFactory);
```

To compose several custom factories (e.g. a base factory plus feature-specific extras), chain them by falling through to the previous one instead of nesting `expandHalFormsFieldFactory` calls:

```ts
const combinedCustomFactory: CustomFieldFactory = (fieldType, conf) =>
    myExtraCaseOrNull(fieldType, conf) ?? baseCustomFactory(fieldType, conf);

export const combinedFieldsFactory = expandHalFormsFieldFactory(combinedCustomFactory);
```

## halResource

Location: `frontend/src/api/halResource.ts`

No code outside `src/api/` reads `_templates`, presence checks included: every template read goes
through `halResource()` (enforced by an ESLint `no-restricted-syntax` rule). `halResource(resource)` is a pure factory:

- `template(name): HalTemplateAction | undefined` — `{name, template, resource, href, label, dialogTitle, successMessage}`;
  `href` is `template.target`, falling back to the resource's self link. Presence check: `template(name) !== undefined`.
- `templates(): HalTemplateAction[]` — every template of the resource, in server order (generic pages, "is any action offered").
- `link(rel): HalLinkAction | undefined` — `{rel, link, href, label}`.

Submit to `action.href`, never to `template.target` directly.

## HATEOAS Utility Functions

Location: `frontend/src/api/hateoas.ts`

- `toHref(source: HalResourceLinks): string` — extract href from Link/array/string
- `selfHref(resource): string | undefined`
- `isLink(item): item is Link` — type guard
- `expandHref(href, params)`, `parseHalHref(href)`, `serializeHalHref(url)` — query parameters of a HAL href

Location: `frontend/src/api/apiPath.ts`

- `toApiHref(href: string): string` — canonical `/api/...` request URL (strips origin, URI templates and fragment, adds the `/api` prefix once)
- `toRoutePath(href: string): string` — router-compatible path without the `/api` prefix (for `navigate()`)

Fetch callers pass raw HAL hrefs to `authorizedFetch` / `useAuthorizedQuery`; both normalise through `toApiHref`, so one resource has one cache entry. Do not normalise hrefs yourself before fetching.

## Error Handling

**Form submission errors:**
1. A non-ok response throws `ApiError` (`frontend/src/api/apiError.ts`)
2. `serverFieldErrors(error)` (exported from `halforms`) returns messages by field path; `HalFormsForm` applies them to its fields, a form with its own field components reuses the function
3. `HalFormDisplay` also shows the error below the form

**Data fetch errors:**
- Page-level: `HalPageGate` renders `ErrorPage`
- `HalEmbeddedTable` shows `ErrorDisplay`; `useHalCollection` returns `error` (including `HalCollectionError` for a malformed envelope)

## useEventSubresource

Location: `frontend/src/hooks/useEventSubresource.ts`, gate `frontend/src/pages/events/EventSubresourceGate.tsx`

`useEventSubresource(eventId, linkName)` returns `{event, url, isLoading, error}`; the page loads `url` itself. The gate renders the skeleton and error page, 403 when the event lacks the link: `<EventSubresourceGate subresource={…} isLoading={…} error={…}>{() => …}</EventSubresourceGate>` (`isLoading`/`error` of the page's own request). Print pages use `PrintTable` (`headers`, `rows: {key, cells}[]`).
