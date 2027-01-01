# F02: frontend: other pages

Line numbers are those of the reviewed version and may drift; the method name decides.

## F02-C1

- **test:** frontend/src/pages/GenericHalPage.test.tsx#"should render GenericItemDisplay for single items" (:169); frontend/src/pages/GenericHalPage.test.tsx#"should render GenericCollectionDisplay for collections" (:292); frontend/src/pages/GenericHalPage.test.tsx#"should detect single item HAL response" (:425); frontend/src/pages/GenericHalPage.test.tsx#"should detect collection with _embedded" (:446); frontend/src/pages/GenericHalPage.test.tsx#"should detect collection with page metadata" (:469); frontend/src/pages/GenericHalPage.test.tsx#"should display modal for viewing full JSON" (:529); frontend/src/pages/GenericHalPage.test.tsx#"should pass correct props to useHalRoute" (:550); frontend/src/pages/GenericHalPage.test.tsx#"should pass form submission handler to HAL forms" (:567); frontend/src/pages/GenericHalPage.test.tsx#"should have correct container padding" (:652); frontend/src/pages/GenericHalPage.test.tsx#"should center the spinner" (:132); frontend/src/pages/GenericHalPage.test.tsx#"should handle response with empty _embedded object" (:586)
- **asserts:** Item/collection detection, modal, data flow and styling.
- **problem:** Cannot fail or pass for the wrong reason: querySelectorAll(...) is always truthy; .p-4 wraps both branches so it cannot tell item from collection; the modal test never opens the modal; "data flow" asserts only that a mock was called; the padding test selects by .p-4 and asserts .p-4; the empty-_embedded test asserts hal-links, rendered by both views. The rest repeat "should display properties table for single item", "should display items table for collections" and "should render HAL sections for single item" (layout-class assertions otherwise).
- **target:** frontend/src/pages/GenericHalPage.test.tsx
- **action:** remove 9 (GenericItemDisplay, GenericCollectionDisplay, detect single, detect _embedded, detect page, useHalRoute, form submission handler, padding, center spinner); rewrite "display modal" (click "Zobrazit celý JSON", assert the dialog) and "empty _embedded" (assert the empty-collection message)
- **why:** Both branches are inside <div className="p-4"> (frontend/src/pages/GenericHalPage.tsx:30); detection is one expression (frontend/src/pages/GenericHalPage.tsx:26); the modal opens only from the row action.

## F02-P1

- **test:** frontend/src/pages/calendar/CalendarPage.test.tsx#"should use current date when no referenceDate" (:139); frontend/src/pages/calendar/CalendarPage.test.tsx#"should use referenceDate when provided" (:166); frontend/src/pages/calendar/CalendarPage.test.tsx#"should display correct month for different reference dates" (:187); frontend/src/pages/calendar/CalendarPage.test.tsx#"should update calendar when referenceDate changes" (:343); frontend/src/pages/calendar/CalendarPage.test.tsx#"should correctly display November" (:355); frontend/src/pages/calendar/CalendarPage.test.tsx#"should display different months" (:365); frontend/src/pages/calendar/CalendarPage.test.tsx#"fall back to current date for invalid referenceDate format" (:196); frontend/src/pages/calendar/CalendarPage.test.tsx#"fall back to current date for malformed dates" (:211)
- **asserts:** Month shown for a referenceDate value.
- **problem:** Six repeat one another ("changes via URL navigation" never navigates); the two invalid-input cases are parser matrix, page → unit (parseDate has no test).
- **target:** new frontend/src/pages/calendar/calendarDate.test.ts
- **action:** remove six (duplicate of frontend/src/pages/calendar/CalendarPage.test.tsx#"should default to the month of the application time" (:154); frontend/src/pages/calendar/CalendarPage.test.tsx#"should display November 2025 when referenceDate=2025-11-26" (:175)); move "invalid-date" and "2025-13-01" to parseDate it.each, then remove
- **why:** Parsing is frontend/src/pages/calendar/calendarDate.ts:14; the page only does parseDate(referenceDate) ?? now (frontend/src/pages/calendar/CalendarPage.tsx:50).

## F02-P2

- **test:** frontend/src/pages/Layout.test.tsx#"should display loading state when menu is loading" (:278); frontend/src/pages/Layout.test.tsx#"should display error state when menu fails to load" (:290); frontend/src/pages/Layout.test.tsx#"should display no menu items message when list is empty" (:303); frontend/src/pages/Layout.test.tsx#"renders both main heading and Administrace heading when both" (:391); frontend/src/pages/Layout.test.tsx#"renders only the main heading and no Administrace" (:414); frontend/src/pages/Layout.test.tsx#"renders both main heading (empty) and Administrace" (:431); frontend/src/pages/Layout.test.tsx#"renders items within each section in the order" (:447)
- **asserts:** Sidebar loading/error/empty states and its two sections.
- **problem:** page → component: Layout only forwards menuItems/isLoading/error to <Sidebar>, which has no test of its own.
- **target:** new frontend/src/components/navigation/Sidebar.test.tsx
- **action:** move (all seven, same menu inputs)
- **why:** frontend/src/pages/Layout.tsx:137 passes the props straight through.

## F02-C2

- **test:** frontend/src/pages/HomePage.test.tsx#"does not render the admin dashboard welcome heading on home page" (:139); frontend/src/pages/HomePage.test.tsx#"does not render admin statistics on home page" (:144); frontend/src/pages/HomePage.test.tsx#"should not display welcome message heading" (:179); frontend/src/pages/HomePage.test.tsx#"should not display subtitle" (:184); frontend/src/pages/HomePage.test.tsx#"should not show admin statistics" (:219); frontend/src/pages/HomePage.test.tsx#"renders the standard user dashboard (my profile quick link)" (:149)
- **asserts:** Removed welcome heading, subtitle and admin statistics are absent; "Můj profil" shown.
- **problem:** Five tests assert removed features (forbidden by frontend-tests.md); the "42" ones cannot fail because no mock ever supplies 42. The sixth duplicates "should display my profile quick link".
- **target:** frontend/src/pages/HomePage.test.tsx
- **action:** remove (no replacement: asserts absence of removed features) for five; remove (duplicate of frontend/src/pages/HomePage.test.tsx#"should display my profile quick link" (:189)) for the sixth
- **why:** HomePage.tsx renders no welcome/subtitle/statistics; the labels survive only in localization/labels.ts.

## F02-P3

- **test:** frontend/src/pages/Layout.test.tsx#"should render sidebar with menu items" (:168); frontend/src/pages/Layout.test.tsx#"should render menu items in bottom navigation" (:254); frontend/src/pages/Layout.test.tsx#"leaves administration entries out of the bottom navigation" (:227); frontend/src/pages/Layout.test.tsx#"does not render admin items in the bottom nav when admin items are present" (:516); frontend/src/pages/Layout.test.tsx#"renders main items exactly in the bottom nav" (:536); frontend/src/pages/Layout.test.tsx#"is not shown in the mobile bottom navigation" (:501)
- **asserts:** Menu entries in the sidebar / bottom bar and admin entries left out of the bar.
- **problem:** First repeats "should render menu items from useRootNavigation" line for line; "menu items in bottom navigation" repeats "should render bottom navigation"; the other four re-test BottomNavigation filtering through Layout.
- **target:** frontend/src/components/navigation/BottomNavigation.test.tsx
- **action:** remove (duplicate of frontend/src/pages/Layout.test.tsx#"should render menu items from useRootNavigation" (:269); frontend/src/pages/Layout.test.tsx#"should render bottom navigation on small screens" (:205); frontend/src/components/navigation/BottomNavigation.test.tsx#"shows the everyday destinations in a fixed order" (:56); frontend/src/components/navigation/BottomNavigation.test.tsx#"leaves the open administrative page to the bar" (:243); frontend/src/components/navigation/BottomNavigation.test.tsx#"lists the administrative destinations" (:216))
- **why:** Filtering is BOTTOM_NAV_RELS in frontend/src/components/navigation/BottomNavigation.tsx:14; Layout passes all menuItems. Bar/panel split of admin and settings entries is asserted there and in "BottomNavigation on the current page".

## F02-C3

- **test:** frontend/src/pages/finances/MemberAccountManagePage.test.tsx#"should render a single "Vklad / Platba" action button" (:286); frontend/src/pages/finances/MemberAccountManagePage.test.tsx#"should render action button with visible label text" (:293); frontend/src/pages/finances/MemberAccountManagePage.test.tsx#"should render action button with correct aria-label" (:300); frontend/src/pages/finances/MemberAccountManagePage.test.tsx#"should NOT render separate Deposit or Charge buttons" (:308); frontend/src/pages/finances/MemberAccountManagePage.test.tsx#"should display account owner name and registration number" (:330); frontend/src/pages/finances/MemberAccountManagePage.test.tsx#"should NOT render "Vklad / Platba" button when no manager" (:397)
- **asserts:** Presence/absence of the transaction button and owner name.
- **problem:** Three presence tests are implied by "should open FinanceTransactionDialog ..." (it finds the same button by name); the two absence tests wrap queryBy...not in waitFor, which passes on the first (loading) render and cannot fail; the owner-name test repeats the header test.
- **target:** frontend/src/pages/finances/MemberAccountManagePage.test.tsx
- **action:** remove (duplicate of frontend/src/pages/finances/MemberAccountManagePage.test.tsx#"should open FinanceTransactionDialog with account self link" (:316); frontend/src/pages/finances/MemberAccountManagePage.test.tsx#"offers no transaction dialog button and no reverse action" (:469); frontend/src/pages/finances/MemberAccountManagePage.test.tsx#"shows the owner name with the registration number as plain text" (:169)); add the visible "Vklad / Platba" text assertion to the open-dialog test
- **why:** Button is one conditional Button (frontend/src/pages/finances/MemberAccountManagePage.tsx:60); separate Deposit/Charge buttons do not exist.

## F02-P4

- **test:** frontend/src/pages/members/MembersPage.test.tsx#"reopening the permissions dialog does not show the error" (:354); frontend/src/pages/members/MembersPage.test.tsx#"shows why the permissions failed to load" (:408); frontend/src/pages/members/MembersPage.test.tsx#"a save still running for a closed dialog" (:421); frontend/src/pages/members/MemberDetailPage.test.tsx#"reopening the permissions dialog does not show the error" (:570)
- **asserts:** State of MemberPermissionsDialog: error reset between openings, load failure, no cross-talk between dialogs.
- **problem:** page → component: all four are behaviour of MemberPermissionsDialog, which has no test; the MemberDetailPage one repeats the MembersPage one.
- **target:** new frontend/src/components/members/MemberPermissionsDialog.test.tsx
- **action:** move the three MembersPage tests (same inputs); remove the MemberDetailPage one (duplicate of the moved MembersPage test). Pages keep open + save wiring
- **why:** State lives in frontend/src/components/members/MemberPermissionsDialog.tsx:12 (usePermissionsEditor per opening); both pages only mount it.

## F02-C4

- **test:** frontend/src/pages/members/BirthNumberConditionalField.test.tsx#"describe('isCzNationality'" (:24)
- **asserts:** isCzNationality truth table.
- **problem:** Dedicated test of an internal helper next to four component tests with the same CZ/CZE/SK/"" inputs, written one by one.
- **target:** frontend/src/pages/members/BirthNumberConditionalField.test.tsx
- **action:** rewrite: one component it.each over CZ, CZE, SK, "", null, undefined; remove the helper it.each and the four single tests
- **why:** Component renders solely on isCzNationality (frontend/src/pages/members/BirthNumberConditionalField.tsx:16).

## F02-P5

- **test:** frontend/src/pages/groups/GroupDetailPage.test.tsx#"states that owners gain nothing when no permission is delegated" (:193); frontend/src/pages/groups/GroupDetailPage.test.tsx#"renders the delegated-authorities notice when the group delegates GROUPS:INVITATIONS" (:213); frontend/src/pages/groups/GroupsPage.test.tsx#"tells the invitee that owners gain nothing" (:197)
- **asserts:** Texts of DelegatedAuthoritiesNotice.
- **problem:** Pages re-test the child component matrix; one wiring test per page is enough.
- **target:** frontend/src/components/groups/DelegatedAuthorities.test.tsx
- **action:** remove (duplicate of frontend/src/components/groups/DelegatedAuthorities.test.tsx#"states that owners gain nothing" (:12); frontend/src/components/groups/DelegatedAuthorities.test.tsx#"tells the invitee that owners gain nothing" (:26); frontend/src/components/groups/DelegatedAuthorities.test.tsx#"names inviting as a right of members" (:32)); pages keep the MEMBERS:EDIT_PROFILE wiring test
- **why:** Same inputs ([] for owners and invitee; GROUPS:INVITATIONS is covered by the component test together with EDIT_PROFILE, and the page test only asserts the notice test id).

## F02-P6

- **test:** frontend/src/pages/legal-guardian-groups/LegalGuardianGroupDetailPage.test.tsx#"links the guardian name to the guardian member" (:109); frontend/src/pages/legal-guardian-groups/LegalGuardianGroupDetailPage.test.tsx#"links a non-member guardian to the profile" (:114); frontend/src/pages/legal-guardian-groups/LegalGuardianGroupDetailPage.test.tsx#"shows an empty state without guardians" (:123)
- **asserts:** Guardian link targets and empty state of LegalGuardiansSection.
- **problem:** page → component.
- **target:** frontend/src/components/legal-guardians/LegalGuardiansSection.test.tsx
- **action:** remove the first (duplicate of frontend/src/components/legal-guardians/LegalGuardiansSection.test.tsx#"links the guardian name to the guardian resource" (:121)); move the legalGuardian-link and empty-guardians cases to the component test
- **why:** All rendering is in frontend/src/components/legal-guardians/LegalGuardiansSection.tsx:19; the page only passes guardiansLink/resource.

## F02-C5

- **test:** frontend/src/pages/calendar/CalendarFeedSection.test.tsx#"does not show masked URL when no token exists" (:82); frontend/src/pages/calendar/CalendarFeedSection.test.tsx#"shows full URL after successful POST" (:215); frontend/src/pages/calendar/CalendarFeedSection.test.tsx#"shows "Kopírovat" button after POST success" (:250)
- **asserts:** No URL without a token; full URL and copy button after POST.
- **problem:** First cannot fail (mocked data has no URL to show); the other two are steps of the copy and remount tests with the same response.
- **target:** frontend/src/pages/calendar/CalendarFeedSection.test.tsx
- **action:** remove (duplicate of frontend/src/pages/calendar/CalendarFeedSection.test.tsx#"shows "Vytvořit odkaz pro kalendář" button when no token exists" (:77); frontend/src/pages/calendar/CalendarFeedSection.test.tsx#"copies the full URL to the clipboard" (:308); frontend/src/pages/calendar/CalendarFeedSection.test.tsx#"does not show the full URL again after the section is unmounted" (:328))
- **why:** renderAndReveal drives the same onSuccess payload.

## F02-P7

- **test:** frontend/src/pages/finances/MemberAccountManagePage.test.tsx#"should render reverse action button when transaction exposes" (:338); frontend/src/pages/finances/MemberAccountManagePage.test.tsx#"should NOT render reverse action button when transaction lacks" (:358)
- **asserts:** Row reverse button follows the transaction reverse affordance.
- **problem:** page → component: decided inside TransactionsTable; its test has no reverse-action case.
- **target:** frontend/src/components/finance/TransactionsTable.test.tsx
- **action:** move (render TransactionsTable with onReverseRequest, same two rows). Page keeps "open reverse confirm modal" and the non-manager case
- **why:** frontend/src/components/finance/TransactionsTable.tsx:146 reads the row template.

## F02-C6

- **test:** frontend/src/pages/groups/GroupsPage.test.tsx#"shows "Přijmout" button for each pending invitation" (:208); frontend/src/pages/groups/GroupsPage.test.tsx#"shows pending invitations section heading when invitations exist" (:175)
- **asserts:** Accept button and invitations heading exist.
- **problem:** Implied by stronger tests with identical data (the click test needs the button; the group-name/row tests need the section).
- **target:** frontend/src/pages/groups/GroupsPage.test.tsx
- **action:** remove (duplicate of frontend/src/pages/groups/GroupsPage.test.tsx#"calls mutate with accept URL" (:218); frontend/src/pages/groups/GroupsPage.test.tsx#"shows group name for each pending invitation" (:185)); move the heading assertion into "shows group name for each pending invitation"
- **why:** Same buildPendingInvitation() input.

## F02-C7

- **test:** frontend/src/pages/groups/GroupDetailPage.leaveGroup.test.tsx#"explains that the returned owner stays in the group" (:115); frontend/src/pages/groups/GroupDetailPage.leaveGroup.test.tsx#"offers "Opustit skupinu" once the refetched group" (:156)
- **asserts:** Returning an owner to members; leave button for a member.
- **problem:** First repeats the owners-test confirm flow and "stays on the group page after stepping back". Second never refetches: it unmounts and renders other data, i.e. the plain "removeGroupMember -> button" test.
- **target:** frontend/src/pages/groups/GroupDetailPage.leaveGroup.test.tsx
- **action:** remove (duplicate of frontend/src/pages/groups/GroupDetailPage.owners.test.tsx#"opens a confirmation dialog that submits to the owner self link" (:134); frontend/src/pages/groups/GroupDetailPage.leaveGroup.test.tsx#"stays on the group page after stepping back" (:144); frontend/src/pages/groups/GroupDetailPage.leaveGroup.test.tsx#"when the backend sends removeGroupMember on the self link" (:184); frontend/src/pages/groups/GroupDetailPage.leaveGroup.test.tsx#"offers nothing to leave with" (:190))
- **why:** Button depends only on the self-link removeGroupMember template; dialog note is defined in frontend/src/pages/groups/GroupDetailPage.tsx:58.

## F02-C8

- **test:** frontend/src/pages/members/MemberDetailPage.groups.test.tsx#"renders "Tréninková skupina" button when trainingGroup link" (:139); frontend/src/pages/members/MemberDetailPage.groups.test.tsx#"renders "Zákonní zástupci" button when legalGuardianGroup link" (:176)
- **asserts:** Group button present for its link.
- **problem:** Subsumed by the click test with identical data.
- **target:** frontend/src/pages/members/MemberDetailPage.groups.test.tsx
- **action:** remove (duplicate of frontend/src/pages/members/MemberDetailPage.groups.test.tsx#"clicking "Tréninková skupina" button" (:151); frontend/src/pages/members/MemberDetailPage.groups.test.tsx#"clicking "Zákonní zástupci" button" (:188))
- **why:** The click test queries the same button by the same name.

## F02-C9

- **test:** frontend/src/pages/notifications/NotificationFeedPage.test.tsx#"renders a capacity-reached notification with its event detail target" (:110); frontend/src/pages/notifications/NotificationFeedPage.test.tsx#"is on by default and requests only unread" (:288)
- **asserts:** Title/text of a capacity notification; default request has unread=true.
- **problem:** First never asserts the target it names (passes for any targetPath) and repeats the title/text test; second is the it.each row ["/notifications", 20].
- **target:** frontend/src/pages/notifications/NotificationFeedPage.test.tsx
- **action:** remove (duplicate of frontend/src/pages/notifications/NotificationFeedPage.test.tsx#"shows title, text and time of each notification" (:98); frontend/src/pages/notifications/NotificationFeedPage.test.tsx#"marks an unread notification read and then opens its target" (:388); frontend/src/pages/notifications/NotificationFeedPage.test.tsx#"requests the size for %s as %i" (:191))
- **why:** The component has no type-specific branch for capacity-reached; both request tests assert the same href.

## F02-C10

- **test:** frontend/src/pages/calendar/CalendarPage.test.tsx#"should display calendar grid" (:228)
- **asserts:** A .grid-cols-7 element exists.
- **problem:** Layout-class query, forbidden by frontend-tests.md; no behaviour beyond the weekday headers test.
- **target:** frontend/src/pages/calendar/CalendarPage.test.tsx
- **action:** remove (duplicate of frontend/src/pages/calendar/CalendarPage.test.tsx#"should display weekday headers" (:238))
- **why:** CalendarMonthGrid renders headers and grid together.

## F02-P8

- **test:** frontend/src/pages/members/MemberDetailPage.test.tsx#"reveals birth number as 900515/0123" (:421)
- **asserts:** Reveal formats the number with one slash (with/without slash input).
- **problem:** page → component: MaskedBirthNumber formatting matrix tested through the page; no component test.
- **target:** new frontend/src/pages/members/MaskedBirthNumber.test.tsx
- **action:** move (both rows "900515/0123" and "9005150123"); page keeps "shows birth number masked"
- **why:** frontend/src/pages/members/MaskedBirthNumber.tsx:6 does the formatting.

## F02-C11

- **test:** frontend/src/pages/members/MemberDetailPage.test.tsx#"hides birth number field and clears value when nationality changes" (:915); frontend/src/pages/members/BirthNumberConditionalField.test.tsx#"clears birth number value and hides field" (:57)
- **asserts:** CZ → SK hides the birth number and "clears" it.
- **problem:** Page test duplicates the component test (missed by slim-members task 3.12). Neither can detect a lost clear: both only assert the field/input is gone, which hiding alone satisfies.
- **target:** frontend/src/pages/members/BirthNumberConditionalField.test.tsx
- **action:** remove the page test (duplicate of the component test); rewrite the component test to assert the cleared value (switch back to CZ and expect an empty input)
- **why:** Clearing is the useEffect at frontend/src/pages/members/BirthNumberConditionalField.tsx:18; hiding is the separate "return null".

## F02-P9

- **test:** frontend/src/pages/application-management/ApplicationManagementPage.test.tsx#"has Czech texts for the job %s" (:113)
- **asserts:** Each of 11 job ids has a Czech name (11 page renders).
- **problem:** page → unit: a check of the labels table.
- **target:** frontend/src/localization/labels.test.ts
- **action:** move (it.each of the 11 ids over labels.scheduledJobs.jobs[id].name)
- **why:** ScheduledJobsTable looks the id up and falls back to it (frontend/src/pages/application-management/ScheduledJobsTable.tsx:19); the lookup itself stays covered by the other page tests using jobName().

## F02-P10

- **test:** frontend/src/pages/sync/SyncOverviewPage.test.tsx#"ignores invalid dates from a hand-edited URL" (:132)
- **asserts:** Invalid URL dates are not sent.
- **problem:** page → unit: toQuery decides it.
- **target:** frontend/src/pages/sync/syncAttemptsQuery.test.ts
- **action:** move: add "abc" / "2026-13-45x" to "ignores invalid dates", then remove the page test
- **why:** Existing unit test uses other inputs ("garbage"/"nope"), so add these first (frontend/src/pages/sync/syncAttemptsQuery.test.ts:23).

## F02-C12

- **test:** frontend/src/pages/training-groups/TrainingGroupDetailPage.trainers.test.tsx#"does NOT show separate "Změnit věkové rozmezí" button" (:194)
- **asserts:** A removed button is absent.
- **problem:** Asserts a removed feature (forbidden by frontend-tests.md).
- **target:** frontend/src/pages/training-groups/TrainingGroupDetailPage.trainers.test.tsx
- **action:** remove (no replacement: removed feature)
- **why:** No such button or template exists; "shows single edit button" covers editing.

## F02-C13

- **test:** frontend/src/pages/finances/MemberAccountManagePage.test.tsx#"should NOT render account owner section when accountOwner link is missing" (:390)
- **asserts:** No owner header without accountOwner link.
- **problem:** waitFor on absence passes while the page is still loading: cannot fail.
- **target:** frontend/src/pages/finances/MemberAccountManagePage.test.tsx
- **action:** rewrite: await the balance, then assert absence
- **why:** Header is rendered by AccountOwnerHeader only after data loads.

## F02-C14

- **test:** frontend/src/pages/finances/MemberAccountManagePage.test.tsx:13 vi.mock('../api/klabisUserManager')
- **asserts:** (module mock)
- **problem:** Path resolves to the non-existent pages/api, so the auth boundary is not mocked.
- **target:** frontend/src/pages/finances/MemberAccountManagePage.test.tsx
- **action:** rewrite to '../../api/klabisUserManager'
- **why:** The module is src/api/klabisUserManager.

## F02-C15

- **test:** frontend/src/pages/notifications/SettingsPage.test.tsx#"while the root %s" (:180)
- **asserts:** "is loading" row: container is not empty.
- **problem:** Passes for any output, including the "unavailable" alert.
- **target:** frontend/src/pages/notifications/SettingsPage.test.tsx
- **action:** rewrite: assert the alert is absent in the loading row
- **why:** SettingsPage returns <Skeleton/> while loading (frontend/src/pages/notifications/SettingsPage.tsx:76).

## F02-C16

- **test:** frontend/src/pages/members/MembersPage.groups.test.tsx:45,49 vi.mock PermissionsDialog / usePermissionsEditor
- **asserts:** (unused stubs)
- **problem:** Stubs an own child and hook that this file never exercises (slim-members 9.2 removed the same stubs only from MembersPage.test).
- **target:** frontend/src/pages/members/MembersPage.groups.test.tsx
- **action:** rewrite: delete both mocks
- **why:** The row offers only suspendMember; MemberPermissionsDialog mounts only after the permissions button.

## F02-C17

- **test:** frontend/src/pages/members/SuspensionWarningDialog.test.tsx:25; frontend/src/pages/members/SuspensionWarningDialog.test.tsx:34; frontend/src/pages/members/useMembershipSuspension.test.tsx:19; frontend/src/pages/members/useMembershipSuspension.test.tsx:32; frontend/src/pages/members/MembersPage.groups.test.tsx:27; frontend/src/pages/members/MembersPage.groups.test.tsx:53; frontend/src/pages/members/MemberDetailPage.groups.test.tsx:72; frontend/src/pages/event-settings/DisciplinesPage.test.tsx:19
- **asserts:** (module mocks)
- **problem:** Mock the own Modal component and useHalFormData hook (frontend-tests.md forbids).
- **target:** the same five files
- **action:** rewrite: render the real Modal/useHalFormData, mocking only authorizedFetch/useAuthorizedQuery
- **why:** Both are internal, not data/auth/router boundaries.

## F02-C18

- **test:** frontend/src/pages/GenericHalPage.test.tsx:25; frontend/src/pages/calendar/CalendarPage.test.tsx:23; frontend/src/pages/HomePage.test.tsx:43; frontend/src/pages/Layout.test.tsx:39; frontend/src/pages/ErrorPage.test.tsx:7; frontend/src/pages/members/RegistrationForm.test.tsx:15; frontend/src/pages/finances/MemberAccountManagePage.test.tsx:22; frontend/src/pages/sync/SyncOverviewPage.test.tsx:21; frontend/src/pages/legal-guardian-groups/LegalGuardianGroupsPage.test.tsx:13; frontend/src/pages/legal-guardians/LegalGuardianDetailPage.test.tsx:14
- **asserts:** Several tests assert the stub's own test ids or the props a mock received (e.g. HomePage "passes upcomingDeadlinesHref ...").
- **problem:** Own child components are mocked (GenericHalPage, CalendarPage also mock JsonPreview, HalLinksSection, HalFormsSection/HalFormButton, CalendarFeedSection).
- **target:** the same files
- **action:** rewrite: render the real children with mocked data boundaries (decide per file during implementation)
- **why:** frontend-tests.md: "Never mock the component's own child components, hooks or utils".

## F02-C19

- **test:** frontend/src/pages/members/MemberRegistration.integration.test.tsx:55 (helper `input`) used by the whole file
- **asserts:** Fields selected by document.querySelector(input[name=...]).
- **problem:** querySelector by name is forbidden.
- **target:** frontend/src/pages/members/MemberRegistration.integration.test.tsx
- **action:** rewrite with getByRole/getByLabelText
- **why:** frontend-tests.md query rule.
