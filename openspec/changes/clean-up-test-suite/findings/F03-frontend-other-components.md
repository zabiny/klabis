# F03: frontend: other components

Line numbers are those of the reviewed version and may drift; the method name decides.

All paths are under `frontend/src/components/` unless they start with another root. `L<n>` is a line number.

## F03-P1

- **test:** frontend/src/components/HalNavigator2/HalFormDisplay.test.tsx#"should not double-prefix /api when pathname already contains /api" (L271), #"should normalize /api prefix on pathname when resourceUrl is missing" (L317), #"uses resourceUrl path when template.target is absent and resourceUrl is absolute" (L976)
- **asserts:** a template without target submits to the path derived from `resourceUrl`
- **problem:** same code path (`HalFormDisplay.tsx` `submitUrl = href ?? template.target ?? sourceUrl`) submitted three times. L317 is misnamed: it passes `resourceUrl`, so it is not the "resourceUrl is missing" case. L976 only checks that the URL contains `category-presets/abc`.
- **target:** one `it.each` over {absolute, relative} resourceUrl asserting the full submitted URL, in the same file
- **action:** rewrite
- **why:** three full render-and-submit runs for one rule with two inputs

## F03-P2

- **test:** frontend/src/components/HalNavigator2/HalFormDisplay.test.tsx#"navigates after POST+Location when navigateOnSuccess is true (default)" (L1234), #"navigates after POST+Location when navigateOnSuccess is undefined (backward compat)" (L1251), #"does NOT call onClose after POST+Location" (L455)
- **asserts:** POST with a Location header navigates there (and does not call onClose)
- **problem:** `navigateOnSuccess` defaults to `true`, so L1234 and L1251 repeat L437. L455 has the same setup as L437 and also asserts the navigation.
- **target:** #"navigates to location path after POST with Location header" (L437), with the `onClose` not called assertion merged into it
- **action:** remove (duplicate of L437)
- **why:** three redundant type-and-submit runs
- **note:** Merge the "onClose not called" assertion into L437 first.

## F03-P3

- **test:** frontend/src/components/HalNavigator2/HalFormDisplay.test.tsx#"should display error alert when form data fetch fails with HTTP 500" (L723), #"should maintain backward compatibility when no customLayout provided" (L909)
- **asserts:** HTTP 500 on prefill shows the load error; without customLayout the automatic layout shows prefilled fields
- **problem:** exact repeats with the same inputs
- **target:** #"should display error for other HTTP errors" (L702); #"should render with automatic layout by default" (L743)
- **action:** remove (duplicate of L702 and L743)
- **why:** identical behaviour and inputs in one file

## F03-P4

- **test:** frontend/src/components/KlabisTable/KlabisTableWithQuery.test.tsx#"infers the embedded collection from the single _embedded key" (L97), #"passes sort callbacks to KlabisTable" (L393)
- **asserts:** rows from `_embedded.membersList` are shown; the request carries `sort=name,asc`
- **problem:** L97 has the same mock data as L71 and a subset of its assertions. L393 never clicks a header (the header lookup is unused), so it only repeats the `sort=name%2Casc` check of #"includes sort parameters in URL".
- **target:** #"fetches data from link href on mount" (L71); #"includes sort parameters in URL" in the same file
- **action:** remove (duplicate of those)
- **why:** redundant fetch-and-render tests; L393 does not test what its name says

## F03-P5

- **test:** frontend/src/components/KlabisTable/KlabisTable.test.tsx#"calls onRowClick when row is clicked" (L105)
- **asserts:** clicking a row calls `onRowClick` with the item
- **problem:** covered by the keyboard test file; this copy also asserts only inside `if (firstRow)`
- **target:** frontend/src/components/KlabisTable/KlabisTableKeyboard.test.tsx#"opens the row on click of its content" (L64)
- **action:** remove (duplicate of KlabisTableKeyboard L64)
- **why:** same click, same assertion

## F03-P6

- **test:** frontend/src/components/finance/TransactionsTable.test.tsx#"should render dash when recordedBy link is missing" (L134), #"should render dash when recordedBy lookup fails with 404" (L150)
- **asserts:** the "Zaznamenal" cell shows "—"
- **problem:** the cell is just `<MemberDisplay link={tx._links?.recordedBy}/>` (`TransactionsTable.tsx` renderRecordedByCell). The 404 test also cannot prove its point: "—" is shown while the member is still loading, so `waitFor` passes before the 404 is handled.
- **target:** frontend/src/components/members/MemberDisplay.test.tsx#"shows — without a detail link when the member cannot be loaded" (L67, 403/404), #"shows — without any request when it has neither data nor link" (L77); wiring stays in TransactionsTable#"should render member name when recordedBy link is present" (L115)
- **action:** remove (duplicate of MemberDisplay L67 and L77)
- **why:** child component states retested through a table with fetches

## F03-P7

- **test:** frontend/src/components/HalNavigator2/HalFormButton.test.tsx#"should open the form when button is clicked" (L233), #"should open form when button clicked" (L312), #"should not use custom layout by default" (L490), #"should render button when template with given name exists" (L143), #"should fall back to template title when label is not provided" (L380), #"should fall back to template name when neither label nor title is provided" (L394), #"should have proper button role" (L334)
- **asserts:** click opens the modal; the button text is label, else title, else name
- **problem:** four tests click and check the modal; the title and name fallbacks are each written twice or three times; "has role button" is implied by every `getByRole('button')`
- **target:** #"should render modal overlay when form is requested" (L260), #"should display template title as button text" (L160), #"should display template name when title is not provided" (L174)
- **action:** remove (duplicate of L260, L160, L174)
- **why:** in-file duplicates with the same inputs

## F03-P8

- **test:** frontend/src/components/HalNavigator2/HalFormButton.test.tsx#"should auto-derive dialogTitle from labels.dialogTitles when available" (L429), #"should auto-derive dialogTitle from labels.templates when no dialogTitles entry" (L448), #"should fall back to template title when dialogTitle is not provided" (L467)
- **asserts:** the dialog title is derived from labels, else the template title
- **problem:** `HalFormButton` only passes `dialogTitle` to `useTemplateDialog`; derivation belongs to `halResource`. L467 reads the `h3` rendered by the mocked `HalFormDisplay`, so it asserts the mock's own output.
- **target:** frontend/src/api/halResource.test.ts#"takes the dialog title from labels.dialogTitles" (L78), #"falls back to the label when the name has no dialog title" (L83); frontend/src/components/HalNavigator2/useTemplateDialog.test.tsx#"defaults to the action dialog title" (L171). Keep L410 (explicit dialogTitle prop).
- **action:** remove (duplicate of halResource.test L78/L83 and useTemplateDialog L171)
- **why:** already covered lower; one of them passes for the wrong reason

## F03-P9

- **test:** frontend/src/components/HalNavigator2/HalFormsSection.test.tsx#"should render when resourceData._templates is provided automatically" (L51, keep) vs #"should render section when a resource with templates is provided" (L72, keep: explicit prop), #"should handle single template" (L119), #"should handle multiple templates" (L129), #"should render section with proper structure and styling" (L96), #"should render buttons in a flex wrap gap layout" (L106), #"should have proper heading structure" (L144)
- **asserts:** one button per template; section CSS classes
- **problem:** single and multiple template cases repeat #"should render HalFormButton for each template" (L83); the other three query or assert layout classes (rule: no querying by class)
- **target:** #"should render HalFormButton for each template" (L83)
- **action:** remove (duplicate of L83; class tests: no replacement, styling only)
- **why:** redundant and brittle

## F03-P10

- **test:** frontend/src/components/HalNavigator2/HalLinksSection.test.tsx#"should render section when links are provided" (L77), #"should render heading with available actions text" (L89), #"should filter out self links" (L102), #"should render button for each link" (L146), #"should handle array of links" (L181), #"should call onNavigate with href when link is clicked" (L198), #"should handle multiple navigations" (L229), #"should handle links with complex hrefs" (L315), #"should have title attribute on buttons" (L249), #"should have proper button styling" (L264), #"should have container styling" (L278), #"should have button hover effects" (L290)
- **asserts:** section renders, self is filtered, one button per link, click passes the href, CSS classes
- **problem:** the same few behaviours repeated with cosmetic input changes; four tests assert classes or the title attribute only
- **target:** keep L46, L53, L69, L118 (self filtered, one button per link), L132, L159, L170, L212 (array links and href passed to onNavigate), L304, L335
- **action:** remove (duplicate of L53, L118, L212; class tests: no replacement, styling only)
- **why:** 22 tests for about 7 behaviours

## F03-P11

- **test:** frontend/src/components/HalNavigator2/HalEmbeddedTable.test.tsx#"fetches with pagination parameters" (L131), #"displays custom empty message" (L89)
- **asserts:** the self link and `emptyMessage` reach the table
- **problem:** L131 is identical to L49 (nothing about pagination); L89 is L76 with another string
- **target:** #"renders the table for the resource self link" (L49), #"displays empty message when collection has no data" (L76)
- **action:** remove (duplicate of L49 and L76)
- **why:** same assertions, same inputs

## F03-P12

- **test:** frontend/src/components/HalNavigator2/halforms/HalFormsFieldFactory.test.tsx#"renders select when options.inline has items" (L92), #"branch 1" (L328), #"branch 2" (L341), #"branch 3" (L353)
- **asserts:** type text with inline options renders a select; the three `multi` dispatch branches
- **problem:** L92 has the same property as L49; L353 matches L307 (multi text, value ['x'], textbox); L341 matches L141 (multi text, inline ['A','B'], combobox); L328 matches the custom-widget-per-row tests L201/L261
- **target:** L49, L307, L141, L201 in the same file
- **action:** remove (duplicate of L49, L201, L141, L307)
- **why:** the "three branches" block re-runs cases already above it

## F03-P13

- **test:** frontend/src/components/KlabisFieldsFactory.test.tsx#"should populate eventTypeId select with options from event types API" (L553), #"should pass through other HalFormsInputProps to HalFormsMemberId" (L146), #"should be registered under IdentityCardDto type name" (L296), #"should not be registered under old IdentityCardApiDto type name" (L305)
- **asserts:** eventTypeId select exists; field name passed on; IdentityCardDto registered; removed name not registered
- **problem:** L553 repeats L509 and never checks options; L146 asserts only the name, as the prompt/options tests already do; L296 is implied by L314; L305 asserts a removed name is absent (rule: no such tests)
- **target:** L509, L123, L314 in the same file
- **action:** remove (duplicate of L509, L123, L314; L305 no replacement: removed feature)
- **why:** redundant, one misleading name

## F03-P14

- **test:** frontend/src/components/JsonPreview.test.tsx#all from L26 to L183 except #"should render custom label" (L161)
- **asserts:** `JSON.stringify(data, null, 2)` output for objects, arrays, null, numbers and so on; `<pre>` usage
- **problem:** `JsonPreview.tsx` is a heading plus `<pre>{JSON.stringify(...)}</pre>`; the tests exercise the language, not the component
- **target:** keep #"should render label as heading" (L6), #"should use default label when not provided" (L12), #"should render data as formatted JSON" (L17)
- **action:** remove (no replacement: tests JSON.stringify; the three kept tests cover the component)
- **why:** 22 tests for a three-line debug component

## F03-P15

- **test:** frontend/src/components/UI/Modal.test.tsx#"should not call onClose when the backdrop is clicked" (L183), #"should render dialog role when open" (L29), #"should render the title element" (L100), #"should render footer content correctly" (L265)
- **asserts:** click on the dialog does not close; a dialog is rendered; title shown; footer shown
- **problem:** L183 is the same render and click as "keeps the dialog open by default" (L52); the others repeat L19/L79/L254 and native-dialog tests
- **target:** L52, L19, L79, L254 in the same file
- **action:** remove (duplicate of L52, L19, L79, L254)
- **why:** same input, same assertion

## F03-P16

- **test:** frontend/src/components/sync/SyncStatusOverlay.test.tsx#"keeps the overlay open when the backdrop is clicked" (L485), #"opens the inner HalFormDisplay modal when synchronizeNow button is clicked" (L508)
- **asserts:** Modal default close behaviour; clicking synchronizeNow opens the form modal
- **problem:** L485 retests the Modal default through the overlay. L508 and L534 have the same data and assertions; L534 claims a page-level resource without templates but sets none up, so neither differs.
- **target:** UI/Modal.test.tsx#"keeps the dialog open by default" (L52); SyncStatusOverlay#"resolves the template name from the sync resource, not from the page-level resource" (L534)
- **action:** remove (duplicate of Modal L52 and SyncStatusOverlay L534)
- **why:** two redundant multi-click tests

## F03-P17

- **test:** frontend/src/components/HalNavigator2/halforms/HalFormsForm.test.tsx#"submits null instead of empty string for object-type field" (L279), #"preserves non-empty string values on submit" (L293)
- **asserts:** '' becomes null on submit; other strings are kept
- **problem:** `sanitizeFormValues` ignores field type; L279 is L265 with another type name, L293 is covered by the util tests
- **target:** HalNavigator2/halforms/utils.test.ts#"converts empty string to null ..." (L34-58), #"preserves non-empty string values unchanged" (L59); wiring stays in HalFormsForm L265
- **action:** remove (duplicate of utils.test L44 and L59)
- **why:** util behaviour retested through a form submit

## F03-P18

- **test:** frontend/src/components/HalNavigator2/halforms/utils.test.ts#"converts empty string to null ..." (L34, L39, L44, L49, L54, L100), #"preserves null/object/boolean/array values unchanged" (L64-86)
- **asserts:** '' becomes null, everything else is unchanged
- **problem:** a value matrix written as separate tests; the six '' cases differ only in the key name
- **target:** one `it.each` of input to output in the same file
- **action:** rewrite
- **why:** rule "Matrices are one it.each"; key name is not an input the function looks at

## F03-P19

- **test:** frontend/src/components/dashboard/UpcomingDeadlinesWidget.test.tsx#"renders deadline with prefix for each event" (L94), #"renders widget with 2 events" (L130), #"renders 2 Přihlásit se buttons" (L137)
- **asserts:** items, buttons and the deadline prefix are rendered
- **problem:** the five-item tests already check all names and one button per item; L94 asserts only "at least one", which the "deadline format" test covers with values
- **target:** #"renders all 5 event names", #"renders Přihlásit se buttons for each event with a new-registration link", #"formats deadline ..." (L191)
- **action:** remove (duplicate of the five-item tests and L191)
- **why:** no new input class

## F03-P20

- **test:** frontend/src/components/UI/Spinner.test.tsx#"should have status role for accessibility" (L46), #"should have correct displayName" (L79); UI/Alert.test.tsx#"should have alert role for semantics" (L91), #"should have accessible close button label" (L96); UI/ErrorDisplay.test.tsx#"should have alert role for semantic meaning" (L222), #"should have proper button text for screen readers" (L228); UI/TokenRenewalOverlay.test.tsx#"should block user interaction via pointer-events overlay" (L30)
- **asserts:** role, label, button text, displayName
- **problem:** each repeats another test in its file (Spinner L6; Alert L13 and L48; ErrorDisplay "should use custom button texts" L185 and class-name test by role; TokenRenewalOverlay L41). L30 checks nothing about pointer events. `displayName` is not behaviour.
- **target:** Spinner L6, Alert L13/L48, ErrorDisplay L185, TokenRenewalOverlay L41
- **action:** remove (duplicate of those; displayName: no replacement, not behaviour)
- **why:** redundant

## F03-P21

- **test:** frontend/src/components/HalNavigator2/halforms/fields/HalFormsCheckboxGroup.disciplineLinkOptions.test.tsx#"fetches options from the absolute link href and renders them as checkboxes" (L56)
- **asserts:** absolute options link is fetched as `/api/disciplines/options` and rendered as checkboxes
- **problem:** the factory now sends a multi discipline field to the multi-select, so this path no longer exists for disciplines
- **target:** frontend/src/components/eventTypeDisciplinesMultiPicker.test.tsx (same link, real factory and hook) plus HalFormsCheckboxGroup.test.tsx for checkbox rendering
- **action:** remove (duplicate of eventTypeDisciplinesMultiPicker.test.tsx#"renders the searchable multi-select fetched from the link..." L79)
- **why:** stale regression test

## F03-C1

- **test:** frontend/src/components/HalNavigator2/HalFormDisplay.test.tsx#"should display validation errors when submission fails with 400" (L228), #"should display generic error when submission fails with 500" (L257)
- **asserts:** nothing about errors; only that `hal-forms-display` exists
- **problem:** neither test submits the form; the wrapper is always rendered
- **target:** server errors are covered by halforms/HalFormsForm.test.tsx#"HalFormsForm server errors" (L360) and UI/ErrorDisplay.test.tsx
- **action:** remove (duplicate of the HalFormsForm server-error tests)
- **why:** cannot fail

## F03-C2

- **test:** frontend/src/components/HalNavigator2/HalFormDisplay.test.tsx#"should display form with empty data when target returns HTTP 404" (L664), #"... HTTP 405" (L683)
- **asserts:** the wrapper exists and the load error is absent
- **problem:** both conditions are true on the first render, before the fetch resolves, so `waitFor` returns immediately
- **target:** one `it.each([404, 405])` that waits for the submit button (the form), then checks no error
- **action:** rewrite
- **why:** would stay green if 404/405 showed the load error

## F03-C3

- **test:** frontend/src/components/HalNavigator2/HalFormDisplay.test.tsx#"should display the form" (L121), #"should not render a title header" (L126), #"should not render a close button" (L132)
- **asserts:** wrapper exists; removed header and close button are absent
- **problem:** rule forbids tests that a removed feature is absent; "displays the form" asserts the unconditional wrapper
- **target:** n/a
- **action:** remove (no replacement: removed feature / always true; every submit test renders the form)
- **why:** no behaviour verified

## F03-C4

- **test:** frontend/src/components/HalNavigator2/halforms/HalFormsForm.test.tsx#"applies a nested key under its first-segment template property without showing a duplicate" (L491)
- **asserts:** the message appears at most once
- **problem:** `toBeLessThanOrEqual(1)` passes when the error is not shown at all
- **target:** n/a
- **action:** rewrite (`findByText` / length exactly 1)
- **why:** the "applies" half of the name is untested

## F03-C5

- **test:** frontend/src/components/KlabisTable/KlabisTableWithQuery.test.tsx#"displays error when fetch fails" (L319)
- **asserts:** fetch was called
- **problem:** no error is asserted
- **target:** n/a
- **action:** rewrite (assert the error text, as the "embedded collection is not an array" test does)
- **why:** passes when no error is shown

## F03-C6

- **test:** frontend/src/components/UI/TokenRenewalOverlay.test.tsx#"should remove event listeners on unmount" (L106)
- **asserts:** nothing
- **problem:** no assertion; a leaked listener on an unmounted component would not throw either
- **target:** n/a
- **action:** remove (no replacement: unsubscribe is a useEffect cleanup with no observable effect here)
- **why:** cannot fail in practice

## F03-C7

- **test:** frontend/src/components/sync/SyncStatusOverlay.test.tsx#"omits manager-only details when those fields are absent (non-manage caller)" (L271)
- **asserts:** the overlay is not rendered
- **problem:** `_templates` is undefined, so the badge is not clickable and the overlay never opens; the manager-details block (`SyncStatusOverlay.tsx`, `hasManagerFields`) is never evaluated. It repeats the no-affordance test at L125.
- **target:** n/a
- **action:** rewrite (give a template, omit the manager fields, open, assert `sync-overlay-manager-details` absent)
- **why:** passes for the wrong reason

## F03-C8

- **test:** frontend/src/components/members/PermissionsDialog.test.tsx#"does not offer MEMBERS:EDIT_PROFILE ..." (L64), #"does not show TAGS:ASSIGN as enabled for a member holding it only over the tag of their own group" (L92), #"does not render a toggle for an authority missing from the backend catalogue" (L109), #"shows all available permissions as toggle switches" (L57)
- **asserts:** switches follow the `assignableAuthorities` and `permissions` props
- **problem:** the dialog renders exactly `assignableAuthorities.map(...)`. L64 passes a fixture without EDIT_PROFILE, so it cannot fail; the backend rule in its name is not exercised. L92 is the TAGS:ASSIGN unassigned case of the it.each (L70). L57 only asserts more than zero switches.
- **target:** #it.each "shows %s as ..." (L70), #"renders authorities in the order provided by the backend" (L98, asserts the exact list, which covers L109)
- **action:** remove (duplicate of L70 and L98)
- **why:** backend behaviour cannot be tested from props

## F03-C9

- **test:** frontend/src/components/dashboard/UpcomingDeadlinesWidget.test.tsx#"when href is undefined: does not render the widget" (L164), #"does not navigate away from the dashboard when the dialog opens" (L232)
- **asserts:** widget absent with href undefined; title still present after clicking the button
- **problem:** L164 mocks the hook to return no items, so the empty-list branch hides the widget whatever the href is. L232 renders in a MemoryRouter without routes, so navigation would not remove the title.
- **target:** n/a
- **action:** rewrite (L164 with items returned; L232 assert the router location)
- **why:** both stay green if the behaviour breaks

## F03-C10

- **test:** frontend/src/components/KlabisFieldsFactory.test.tsx#"should render HalFormsMemberId for MemberId type" (L93), #"should delegate the multi property to HalFormsCollectionField" (L465), #"should delegate to HalFormsCollectionField ... PaymentRuleRequest" (L495), #"eventTypeId as a select with event type options" (L509), #"ruleType as a select with PERCENTAGE and FIXED_AMOUNT options" (L525), whole file mock of `./HalNavigator2/halforms/fields`
- **asserts:** component identity, testids of mocked field components, `subElementProps` call arguments
- **problem:** mocks the factory's own child components (not an allowed boundary). L93's only name check sits inside `if (typeof componentType === 'object')`, never true for a function component, so it asserts only not-null. L509/L525 claim options and check only that the mocked select exists. L465/L495 compare component names.
- **target:** render the real fields and query by role/label; mock only the data hooks
- **action:** rewrite
- **why:** the option lists named in the tests can be wrong while all pass

## F03-C11

- **test:** frontend/src/components/HalNavigator2/HalFormButton.test.tsx#whole file; HalNavigator2/HalFormsSection.test.tsx#whole file; HalNavigator2/HalEmbeddedTable.test.tsx#whole file
- **asserts:** output of mocked `HalFormDisplay` and `Modal`; of mocked `HalFormButton`; data-attributes of mocked `KlabisTableWithQuery`
- **problem:** each mocks the component's own children, which the frontend test rules forbid
- **target:** render real children; mock the data layer (`useHalPageData`, `fetch`)
- **action:** rewrite
- **why:** asserts prop forwarding to stubs, not behaviour

## F03-C12

- **test:** frontend/src/components/dashboard/UpcomingDeadlinesWidget.test.tsx#whole file; legal-guardians/LegalGuardiansSection.test.tsx#whole file
- **asserts:** widget and section rendering
- **problem:** mock the component's own hooks (`useUpcomingDeadlines`, `useLegalGuardians`) and, in the widget, the child `EventRegistrationDialog`
- **target:** mock the API boundary instead (hooks have their own tests)
- **action:** rewrite
- **why:** rule "never mock the component's own child components, hooks or utils"

## F03-C13

- **test:** frontend/src/components/HalNavigator2/halforms/HalFormsFieldFactory.test.tsx and halforms/fields/HalForms{CheckboxGroup,MemberId,MultiSelect,Radio,Select}.test.tsx#whole files
- **asserts:** field rendering with options
- **problem:** all mock the own hook `useHalFormOptions` instead of the data boundary
- **target:** real hook with a QueryClient; inline options need no fetch, link options stub `authorizedFetch`
- **action:** rewrite
- **why:** hook and field integration (option mapping, loading) is replaced by the test's idea of it

## F03-C14

- **test:** frontend/src/components/auth/ChangePasswordDialog.test.tsx#helper getInput (L44); legal-guardians/LegalGuardianInputField.integration.test.tsx#helper input (L40)
- **asserts:** form values of named inputs
- **problem:** `querySelector('input[name=...]')`, forbidden by the rules
- **target:** `getByLabelText` / `getByRole`
- **action:** rewrite
- **why:** breaks on rename, ignores accessibility

## F03-C15

- **test:** frontend/src/components/UI/Modal.test.tsx#size tests (L197-241, L369-388); halforms/fields/HalFormsDateTime.test.tsx#ISO conversion tests (L114-170); HalNavigator2/HalFormDisplay.test.tsx#PUT/DELETE/null Location (L526, L543, L557); HalNavigator2/HalFormButton.test.tsx#renders nothing (L105, L114, L127); UI/Spinner.test.tsx#size variants (L26-44)
- **asserts:** one value per test of a single rule
- **problem:** matrices written as separate tests
- **target:** one `it.each` per group
- **action:** rewrite
- **why:** rule "Matrices are one it.each"
