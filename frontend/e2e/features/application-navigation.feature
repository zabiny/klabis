@spec:application-navigation
Feature: Application navigation
  The main menu is derived from the destinations the signed-in user is authorized for.
  Jan administers the club, Eva is a club member without administration permissions,
  Tomáš is a club member who coordinates events.

  # Not automated in E2E, covered by frontend tests.
  # Mobile bottom navigation and "Více" (src/components/navigation/BottomNavigation.test.tsx,
  # src/pages/Layout.test.tsx, src/components/UI/Modal.test.tsx):
  #   - Manager on a mobile device sees only everyday destinations in the bottom nav
  #   - Regular member on a mobile device sees the same bottom nav as a manager
  #   - Member reaches groups on a mobile device
  #   - Destinations of the bar are not repeated
  #   - Closing the panel without choosing
  #   - Page opened from "Více" takes the place of the calendar in the bar
  #   - Leaving the page returns the bar to its default
  #   - Home page takes the place of the calendar in the bar
  #   - Detail page keeps its destination in the bar
  #   - Page without a menu destination
  #   - Manager reaches an administrative page on a mobile device
  #   - Regular member sees no administrative part
  #   - User logs out on a mobile device
  #   - User changes the theme on a mobile device
  #   - Logout is available when the menu cannot be loaded
  #   - Top bar on desktop keeps the theme and logout
  #   - Nastavení is reached through the feed on mobile
  #   - Nastavení is reached through "Více" on mobile
  #   - Synchronizace, Štítky and Správa aplikace entry is not in the mobile bottom navigation
  # Active entry of the main menu (src/components/navigation/activeMenuItem.test.tsx):
  #   - Other tab of event settings
  #   - Fee selection campaign
  # Offer of the menu entries (menu = links of the API root, src/hooks/useRootNavigation.test.ts):
  #   - Administrator also sees the administration destinations: "assigns admin section and label "Synchronizace" to
  #     syncOverview rel"; backend `SyncAttemptsControllerTest` "root exposes syncOverview to SYNC:MANAGE". The other
  #     entries are asserted against the backend by "User sees only menu items they are authorized for".
  #   - Event manager sees one event settings entry: "merges disciplines, event-types and category-presets into one admin
  #     item "Nastavení akcí"" and "keeps the three links out of the menu items"; backend root link tests of
  #     `DisciplineControllerTest`, `EventTypeControllerTest` and `CategoryPresetControllerTest`.
  #   - Non-member guardian sees the entry (Nastavení): "lists the settings link in the main section and routes it to the
  #     settings page", src/pages/Layout.test.tsx "is shown in the desktop menu"; backend
  #     `NotificationsRootLinkTest.linksSettings` (the link is offered to every signed-in user; B10-P1 of the change
  #     clean-up-test-suite moves the assertion to `NotificationFeedControllerTest.rootLinksFeed`).
  # Covered by another scenario:
  #   - Non-member guardian sees the Finance entry: member-accounts "Non-member guardian opens Finance"
  #   - Entry opens the event settings page: event-settings "Manager opens event settings"
  #   - User sees the Nastavení entry: "Following the entry opens the notification settings tab"

  Rule: The main menu offers exactly the destinations the user is authorized for

    Scenario: User sees only menu items they are authorized for
      When Eva opens the application
      Then the main menu offers:
        | Kalendář |
        | Akce     |
        | Finance  |
        | Skupiny  |
        | Členové  |
      And the main menu does not offer:
        | Synchronizace  |
        | Nastavení akcí |

  Rule: The main menu offers the personal settings to every logged-in user

    Scenario: Following the entry opens the notification settings tab
      When Eva opens "Nastavení" from the main menu
      Then the settings page is shown
      And the tab "Nastavení notifikací" is selected

  Rule: Tag administrators see the tag list in the administration

    Scenario: Following the entry opens the tag list
      When Jan opens "Štítky" from the main menu
      Then the tag list is shown

  Rule: Returning does not change where the back link leads

    # Not automated here: the remaining scenarios of the back link requirements (other pages, tabs, error pages, the
    # browser's back button, parent pages and the main menu) are covered by frontend tests.

    Scenario: User returns step by step
      Given Tomáš coordinates the open event "Spring race"
      And Eva has opened event "Spring race" from its month in the calendar
      And Eva has opened coordinator Tomáš from event "Spring race"
      When Eva returns by the back links "Spring race" and then "Kalendář"
      Then Eva sees the month of event "Spring race" in the calendar
