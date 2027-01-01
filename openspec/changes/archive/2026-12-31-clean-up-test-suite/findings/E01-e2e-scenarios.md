# E01: E2E scenarios

Line numbers are those of the reviewed version and may drift; the method name decides.

Every removed scenario also goes into the feature's "Not automated" header (frontend/e2e/README.md, Traceability), and step definitions left unused are deleted.

## E01-P1

- **test:** frontend/e2e/features/notification-feed.feature › Scenario "User loads older notifications" (line 36)
- **asserts:** After "Načíst další" the feed shows the 40 newest notifications of at least 41.
- **problem:** E2E -> page test + WebMvc. The set-up creates up to 41 notifications by charge/deposit pairs through the API and waits up to 60 s for delivery, to prove paging arithmetic that lower tests already assert.
- **target:** existing frontend/src/pages/notifications/NotificationFeedPage.test.tsx (load more); backend/src/test/java/com/klabis/notifications/infrastructure/restapi/NotificationFeedControllerTest.java
- **action:** remove (duplicate of NotificationFeedPage.test "shows the count of shown and total notifications" (146), "raises count by 20 in the URL and requests that size" (152, 20 -> 40), "requests size from the count in the URL, keeping category" (160, size=40); NotificationFeedControllerTest "GET feed passes the requested paging to the port" (201))
- **why:** The count lives in the URL and the page only requests `size=count`; `createNotificationsForTomas` in steps/notifications.steps.ts is the cost.

## E01-P2

- **test:** frontend/e2e/features/event-participation.feature › Scenario "Member sees an excused registration" (line 21)
- **asserts:** Another member sees the registration flagged "omluven" without the reason.
- **problem:** E2E -> WebMvc + page test. The reason is omitted by the backend and the flag is rendered by the list; both are asserted. Set-up needs a campaign, assignment, event, registration, deadline change and a UI excuse.
- **target:** existing backend/src/test/java/com/klabis/events/infrastructure/restapi/EventRegistrationControllerTest.java; frontend/src/pages/events/EventDetailPage.test.tsx
- **action:** remove (duplicate of EventRegistrationControllerTest#ordinaryMemberSeesFlagWithoutReasonInList (line 1977) and EventDetailPage.test "flags only excused registrations in the list, with the reason when present" (line 955); the excuse journey stays in "Member excuses themself after the deadline")
- **why:** excused=true with no excuseReason for an ordinary member is exactly the controller test input; member-2 in the page test is that shape.

## E01-P3

- **test:** frontend/e2e/features/training-groups.feature › Scenario "Training group \"add trainee\" dialog excludes trainees of other training groups" (line 30); › "Trainer sees only the groups they train" (line 49); › "Trainer sees a member who is outside the age range of the group" (line 41)
- **asserts:** Trainee candidates leave out other groups' trainees; a trainer lists only trained groups; an out-of-range trainee carries "Mimo věk".
- **problem:** E2E -> application service + WebMvc + page test. All three are backend selection/flag rules rendered as they arrive; each set-up creates groups and members.
- **target:** existing backend/src/test/java/com/klabis/groups/traininggroup/application/TrainingGroupViewServiceTest.java; TrainingGroupControllerTest; frontend/src/pages/training-groups/*.test.tsx
- **action:** remove (duplicate of TrainingGroupViewServiceTest#traineeCandidates (342) + TrainingGroupDetailPage.trainers.test "\"Přidat člena\" dialog uses the template's options link" (214); TrainingGroupViewServiceTest "a trainer lists only the groups they train" (134) + TrainingGroupControllerTest "a trainer gets the trained groups without the create template" (215) + TrainingGroupsPage.test (64); TrainingGroupViewServiceTest#traineeOutsideAgeRangeIsMarked (203) + TrainingGroupControllerTest#shouldMarkTraineeOutsideAgeRange (369) + TrainingGroupDetailPage.outsideAge.test "$title the \"Mimo věk\" badge when outsideAgeRange is $outsideAgeRange" (47))
- **why:** TrainingGroupViewService decides all three; the trainer move journeys remain as the UI+API smoke of the module.

## E01-P4

- **test:** frontend/e2e/features/event-registrations.feature › Scenario "Category column is not shown when the event has no categories" (line 103); › "SI card number column is not shown when the event does not use SI cards" (line 110)
- **asserts:** The registration management table has no Kategorie / SI čip column when the event offers none, and registering still works.
- **problem:** E2E -> page test + template/domain tests (column shown iff the row template has the property).
- **target:** existing frontend/src/pages/events/RegistrationManagementPage.test.tsx; backend/src/test/java/com/klabis/events/infrastructure/restapi/RegistrationTemplatesTest.java
- **action:** remove (duplicate of RegistrationManagementPage.test "shows the %s column only when a row template has %s" (352, rows Kategorie and SI čip) and "registers a member on an event without categories and SI cards, sending neither" (360); RegistrationTemplatesTest "is hidden when the event has no categories" (253), "number and rental are hidden when the event does not use SI cards" (208); EventTest "should register without category when event has no categories" (1837))
- **why:** Columns follow template properties only; which properties are hidden is decided by the registration templates. Registration through management stays covered by the guardian and coordinator journeys.

## E01-P5

- **test:** frontend/e2e/features/event-coordinators.feature › Scenario "Coordinator edits their own DRAFT event" (line 17); › "Coordinator publishes their own DRAFT event" (line 22)
- **asserts:** A coordinator without EVENTS:MANAGE can edit and publish the coordinated draft.
- **problem:** E2E -> WebMvc + relationship source. Edit/publish UI is the same journey as in events.feature (manager); only the grant differs.
- **target:** existing backend/src/test/java/com/klabis/events/infrastructure/restapi/EventControllerTest.java; events/infrastructure/EventCoordinatorRelationshipSourceTest.java
- **action:** remove (duplicate of EventControllerTest#coordinatorCanUpdateEventWithoutEventsManage (1421), #updateAffordancePresentForCoordinator (2872), #publishAndCancelOfferedToCoordinator (2910), #coordinatorCanPublish (3265); EventCoordinatorRelationshipSourceTest#shouldGrantBothAuthoritiesOverCoordinatedEvents (34); UI journeys events.feature "Manager updates a DRAFT event" / "Manager publishes a DRAFT event")
- **why:** The grant comes from EventCoordinatorRelationshipSource (tested as unit) and is consumed by EventController (slice). "Coordinator sees their own DRAFT event in the list" remains as the real-wiring journey.

## E01-P6

- **test:** frontend/e2e/features/members.feature › Scenario "Cancelling a member edit opened from the member list keeps the previous data" (line 47)
- **asserts:** "Zrušit" after editing from the list row saves nothing and returns to the list.
- **problem:** E2E -> page tests; pure frontend behaviour.
- **target:** existing frontend/src/pages/members/MembersPage.test.tsx; MemberDetailPage.test.tsx
- **action:** remove (duplicate of MembersPage.test row "Upravit" navigating with state {editing: true} (line 279-285) and MemberDetailPage.test "opened from the list in edit mode": "returns to the list after \"Zrušit\"" and "saves nothing on \"Zrušit\"" (lines 219-240))
- **why:** No request is sent, so the backend takes no part. Not listed among the decisions of slim-members-test-suite.

## E01-P7

- **test:** frontend/e2e/features/event-coordinators.feature › Scenario "Clearing the coordinator filter shows all events again" (line 56)
- **asserts:** Clearing the coordinator select shows all events again.
- **problem:** E2E -> component/hook test; clearing only drops the query parameter.
- **target:** existing frontend/src/pages/events/useEventsFilterState.test.ts; components/events/EventsFilterBar.test.tsx
- **action:** remove (duplicate of useEventsFilterState.test "round-trips coordinator through handleFilterChange and clears it" (429) and EventsFilterBar.test "emits an empty coordinator when cleared" (582); "Member filters the event list by coordinator" remains)
- **why:** An empty value removes `coordinator` from the request; the unfiltered list is the default.

## E01-P8

- **test:** frontend/e2e/features/member-accounts.feature › Scenario "Member without minor children sees no account switcher" (line 53)
- **asserts:** A member with only their own account has no account switcher.
- **problem:** E2E -> service + component test.
- **target:** existing backend/src/test/java/com/klabis/finance/application/ViewableAccountsServiceTest.java; frontend/src/pages/finances/MemberAccountManagePage.test.tsx
- **action:** remove (duplicate of ViewableAccountsServiceTest#noSwitcherForSingleAccount (133); MemberAccountControllerTest.ViewableAccountLinks "adds no links when it is empty"; MemberAccountManagePage.test "is absent without viewableAccount links" (241))
- **why:** Missed earlier: slim-members-test-suite tasks.md 9.5 says this scenario is moved down and listed under "Not automated" and is ticked, but the scenario is still in the feature and not in the header.

## E01-P9

- **test:** frontend/e2e/features/notification-feed.feature › Scenario "User opens settings from the feed" (line 79)
- **asserts:** The settings button of the feed leads to the settings page with the notification tab selected.
- **problem:** E2E -> page tests + WebMvc link assertion.
- **target:** existing NotificationFeedPage.test.tsx, SettingsPage.test.tsx, NotificationFeedControllerTest.java
- **action:** remove (duplicate of NotificationFeedControllerTest#listsOwnNotificationsNewestFirst (line 100, notificationSettings link), NotificationFeedPage.test "opens the notification settings from the toolbar button" (123), SettingsPage.test "shows the notification settings tab with the preferences table and the device part" (49))
- **why:** Link-driven button plus route; every hop is asserted.

## E01-P10

- **test:** frontend/e2e/features/notification-feed.feature › Scenario "Feed opens with unread notifications only" (line 55)
- **asserts:** The feed opens with "Jen nepřečtené" on and lists only unread notifications.
- **problem:** Repeats lower tests and the precondition/outcome of the same-level journey "Opened notification leaves the unread list" (same Given, asserts the checkbox checked and only unread items).
- **target:** existing NotificationFeedPage.test.tsx, NotificationFeedControllerTest.java, NotificationFeedServiceTest.java
- **action:** remove (duplicate of NotificationFeedPage.test "is on by default and requests only unread" (288) and "is checked without a URL parameter" (294); NotificationFeedControllerTest "GET feed with unread=true lists only unread, ..." (123); NotificationFeedServiceTest "listFeed with unread restricts to unread notifications, combined with the category" (77); feature "Opened notification leaves the unread list")
- **why:** NotificationFeedPage sends unread=true by default; filtering is in the service/repository.
- **note:** Use the row "/notifications" of "requests the size for %s as %i" as the replacement; the cited "is on by default..." is removed by F02-C9.

## E01-P11

- **test:** frontend/e2e/features/event-settings.feature › Scenario "Manager switches between tabs" (19); "Selected tab survives page reload" (25); "User without EVENTS:MANAGE has no event settings" (37); "Event settings address is denied to a user without EVENTS:MANAGE" (42); Scenario Outline "Old bookmark opens the matching tab" (48, 3 rows)
- **asserts:** Tab selection follows the address, legacy addresses redirect, and users without the three root links get neither menu entry nor page.
- **problem:** E2E -> page/route/hook tests + WebMvc root-link tests (routing and permission matrix; 7 executed tests).
- **target:** existing frontend/src/pages/event-settings/EventSettingsPage.test.tsx, eventSettingsRoutes.test.tsx, hooks/useRootNavigation.test.ts; DisciplineControllerTest, EventTypeControllerTest, CategoryPresetControllerTest
- **action:** remove (duplicate of EventSettingsPage.test "navigates to another tab address on click" (89), "marks the tab from the URL as selected and renders its content" (57, category-presets), "shows ForbiddenPage and no tabs when no tab is available" (112); eventSettingsRoutes.test "redirects legacy address %s to %s" (53-57, all three addresses); useRootNavigation.test "creates no event settings item when none of the three links exist" (305); DisciplineControllerTest#shouldOmitLinkForEventsReadOnly (75), EventTypeControllerTest#shouldNotExposeLinkForEventsReadOnlyUser (442), CategoryPresetControllerTest#shouldNotExposeLinkForEventsReadOnly (328). "Manager opens event settings" and "Tab content works as before" stay)
- **why:** Everything is decided by eventSettingsRoutes, EventSettingsPage, useRootNavigation and the three root postprocessors.

## E01-P12

- **test:** frontend/e2e/features/application-navigation.feature › Scenario "Administrator also sees the administration destinations" (47); "Event manager sees one event settings entry" (64); "Non-member guardian sees the entry" (89)
- **asserts:** The menu shows Synchronizace to the admin, one merged "Nastavení akcí" entry, and "Nastavení" to a non-member guardian.
- **problem:** E2E -> root-link WebMvc tests + useRootNavigation/Layout tests (menu = root links).
- **target:** existing frontend/src/hooks/useRootNavigation.test.ts, pages/Layout.test.tsx; SyncAttemptsControllerTest, NotificationsRootLinkTest
- **action:** remove (duplicate of useRootNavigation.test "assigns admin section and label \"Synchronizace\" to syncOverview rel" (236), "merges disciplines, event-types and category-presets into one admin item" (287), "keeps the three links out of the menu items" (311), "lists the settings link in the main section..." (139); SyncAttemptsControllerTest "root exposes syncOverview to SYNC:MANAGE" (304); NotificationsRootLinkTest#linksSettings (44, any user); Layout.test "is shown in the desktop menu" (484). Keep "User sees only menu items they are authorized for": the members/events/calendar/groups root links have no backend test)
- **why:** useRootNavigation derives the menu from GET /api links only.
- **note:** NotificationsRootLinkTest#linksSettings moves to NotificationFeedControllerTest#rootLinksFeed (B10-P1); reference that one.

## E01-P13

- **test:** frontend/e2e/features/application-navigation.feature › Scenario "Entry opens the event settings page" (73); "User sees the Nastavení entry" (79); "Non-member guardian sees the Finance entry" (57)
- **asserts:** A menu entry exists / opens its page.
- **problem:** Same-level duplicates: another scenario clicks the same entry as the same persona and asserts more.
- **target:** existing E2E scenarios
- **action:** remove (duplicate of event-settings "Manager opens event settings"; application-navigation "Following the entry opens the notification settings tab"; member-accounts "Non-member guardian opens Finance")
- **why:** openFromMenu cannot succeed unless the entry is offered.

## E01-P14

- **test:** frontend/e2e/features/scheduled-jobs.feature › Scenario "Following the entry opens the scheduled jobs tab" (12); "Club member does not see the entry" (16)
- **asserts:** The entry opens the scheduled jobs tab; a club member is not offered the entry.
- **problem:** The first repeats the Given of "Result of a run started by hand"; the second is a permission check (E2E -> WebMvc + hook).
- **target:** existing E2E scenario; ScheduledJobControllerTest; useRootNavigation.test.ts
- **action:** remove (duplicate of steps/scheduled-jobs.steps.ts "has opened application management" (opens from menu, asserts tab aria-selected) + ApplicationManagementPage.test "opens with the scheduled jobs tab selected" (72); ScheduledJobControllerTest.RootLink#shouldNotLinkScheduledJobs (245) + useRootNavigation.test "offers no entry to a root without the scheduled jobs link" (388))
- **why:** The entry exists iff the scheduledJobs root link does.

## E01-P15

- **test:** frontend/e2e/features/notification-settings.feature › Scenario "Setting persists" (line 19)
- **asserts:** A switched-off push channel is still shown off when settings are opened.
- **problem:** Same save-and-show-again behaviour as "User switches off e-mail for a category" (which also reloads), with the other channel.
- **target:** that scenario; NotificationPreferencesRepositoryTest, NotificationPreferencesTable.test.tsx
- **action:** first assert expect(Skupiny: Push).not.toBeChecked() in NotificationPreferencesTable.test, then remove the scenario (duplicate of "User switches off e-mail for a category"; the backend round-trip of push=false is in NotificationPreferencesRepositoryTest#update)
- **why:** Both channels go through one update and one table.

## E01-C1

- **test:** frontend/e2e/features/event-coordinators.feature › Scenario "Coordinator cannot publish an event they do not coordinate" (line 27)
- **asserts:** Eva is offered neither publish nor cancel on a foreign event.
- **problem:** The foreign event is created open (ACTIVE). Publish is offered only for DRAFT (EventController lines 530-541), so "not offered Publikovat" holds for everybody, including its coordinator and managers; the title's claim cannot fail.
- **target:** the same scenario, or EventControllerTest
- **action:** first add to EventDetailPage.test an it.each "Publikovat / Zrušit akci is not shown without its template", then remove the scenario (backend half: EventControllerTest#coordinatorOfAnotherEventCannotPublish (3276); confirm a slice test for "no cancelEvent for a non-coordinator on ACTIVE" and add it when missing)
- **why:** `case ACTIVE` adds only updateEvent and cancelEvent.

## E01-C2

- **test:** frontend/e2e/features/event-coordinators.feature › Scenario "Coordinator opens the event form and the category presets without forbidden requests" (line 41)
- **asserts:** No request answered 403 while opening the edit form and the preset dialog.
- **problem:** The Then reads the collected array once, as soon as the dialog is visible; option requests of the edit form still in flight are not waited for, so a late 403 passes.
- **target:** steps/event-coordinators.steps.ts "opens the category presets of the edit form of event"
- **action:** rewrite (wait for the form option requests to finish before asserting there was no 403)
- **why:** Only the preset list is implicitly awaited (CategoryPresetPickerButton renders after presets load); nothing else is.

## E01-C3

- **test:** frontend/e2e/features/users.feature › Scenario "Member opens a shared link while still signed in at the login service" (line 18)
- **asserts:** "the sign-in completed without the login page".
- **problem:** The step runs after the catalog heading is already asserted and only checks that the login input is absent on that page - always true then; it does not observe whether the login page appeared on the way.
- **target:** steps/users.steps.ts
- **action:** rewrite (record main-frame navigations and assert none went to /login)
- **why:** Heading and login form cannot be on screen together.
