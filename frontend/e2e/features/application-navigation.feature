@spec:application-navigation
Feature: Application navigation
  The main menu is derived from the destinations the signed-in user is authorized for.
  Jan administers the club, Eva is a club member without administration permissions,
  Ivana is a legal guardian who is not a club member, Tomáš is a club member who coordinates events.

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

    Scenario: Administrator also sees the administration destinations
      When Jan opens the application
      Then the main menu offers:
        | Kalendář      |
        | Akce          |
        | Finance       |
        | Skupiny       |
        | Členové       |
        | Synchronizace |

    Scenario: Non-member guardian sees the Finance entry
      When Ivana opens the application
      Then the main menu offers:
        | Finance |

  Rule: Event settings are offered as one menu entry for event managers

    Scenario: Event manager sees one event settings entry
      When Jan opens the application
      Then the main menu offers:
        | Nastavení akcí |
      And the main menu does not offer:
        | Disciplíny        |
        | Typy akcí         |
        | Šablony kategorií |

    Scenario: Entry opens the event settings page
      When Jan opens "Nastavení akcí" from the main menu
      Then the event settings page is shown

  Rule: The main menu offers the personal settings to every logged-in user

    Scenario: User sees the Nastavení entry
      When Eva opens the application
      Then the main menu offers:
        | Nastavení |

    Scenario: Following the entry opens the notification settings tab
      When Eva opens "Nastavení" from the main menu
      Then the settings page is shown
      And the tab "Nastavení notifikací" is selected

    Scenario: Non-member guardian sees the entry
      When Ivana opens the application
      Then the main menu offers:
        | Nastavení |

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
