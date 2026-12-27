@spec:application-navigation
Feature: Application navigation
  The main menu is derived from the destinations the signed-in user is authorized for.
  Jan administers the club, Eva is a club member without administration permissions,
  Ivana is a legal guardian who is not a club member, Tomáš is a club member who coordinates events.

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

    # Not automated: "Štítky entry is not in the mobile bottom navigation" (viewport specific, asserted by the
    # frontend unit tests of useRootNavigation).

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
