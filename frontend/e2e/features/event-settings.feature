@spec:event-settings
Feature: Event settings
  Disciplines, event types and category presets are administered on one page with a tab for each.
  Jan administers the club.

  # Not automated: "Tab the user cannot access is hidden" needs a user authorized for only some of the tabs,
  # which the seeded users are not.
  # - "Manager switches between tabs" and "Selected tab survives page reload": `EventSettingsPage.test` "navigates to another
  #   tab address on click" and "marks the tab from the URL as selected and renders its content".
  # - "User without EVENTS:MANAGE has no event settings" and "Event settings address is denied to a user without
  #   EVENTS:MANAGE": `useRootNavigation.test` "creates no event settings item when none of the three links exist",
  #   `EventSettingsPage.test` "shows ForbiddenPage and no tabs when no tab is available"; backend
  #   `DisciplineControllerTest.shouldOmitLinkForEventsReadOnly`,
  #   `EventTypeControllerTest.shouldNotExposeLinkForEventsReadOnlyUser` and
  #   `CategoryPresetControllerTest.shouldNotExposeLinkForEventsReadOnly`.
  # - "Old bookmark opens the matching tab": `eventSettingsRoutes.test` "redirects legacy address %s to %s".

  Rule: The page shows the tabs of event settings

    Scenario: Manager opens event settings
      When Jan opens "Nastavení akcí" from the main menu
      Then the event settings page shows the tabs:
        | Disciplíny        |
        | Typy akcí         |
        | Šablony kategorií |
      And the tab "Disciplíny" is selected

    Scenario: Tab content works as before
      Given Jan has opened the tab "Typy akcí" of event settings
      When Jan creates event type "Sprint" on the tab
      Then the tab "Typy akcí" lists event type "Sprint"
