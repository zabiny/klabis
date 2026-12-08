@spec:calendar-items
Feature: Calendar sections
  The calendar header offers the checkboxes "Můj rozvrh", "Moje skupiny" and "Ostatní"; the calendar shows
  the items of the checked sections. Eva is a club member, Tomáš is a club member who trains groups,
  Ivana is the non-member legal guardian of the minor members Adam Dlouhý and Klára Dlouhá.

  # Not automated here: the state of the checkboxes in the address, month navigation, the empty calendar
  # without any checked box and cancelled events are covered by page and backend tests.

  Rule: "Můj rozvrh" shows the events the member takes part in or coordinates

    Scenario: All sections are checked by default
      Given Eva coordinates the open event "Sprint"
      And event "Kros" is open for registration
      And calendar item "Soustredeni" exists
      When Eva views the calendar month of event "Sprint"
      Then the calendar shows the items:
        | Sprint            |
        | Přihlášky - Sprint |
        | Kros              |
        | Přihlášky - Kros  |
        | Soustredeni       |

    Scenario: "Můj rozvrh" shows the event the member coordinates and hides the rest
      Given Eva coordinates the open event "Sprint"
      And event "Kros" is open for registration
      And calendar item "Soustredeni" exists
      When Eva views the calendar month of event "Sprint" with only "Můj rozvrh" checked
      Then the calendar shows the items:
        | Sprint |
      And the calendar does not show the items:
        | Přihlášky - Sprint |
        | Kros               |
        | Přihlášky - Kros   |
        | Soustredeni        |

    Scenario: "Můj rozvrh" shows the event the member is registered for
      Given an active fee selection campaign offers type "Basic"
      And Jan has assigned Eva to type "Basic"
      And Eva is registered for the open event "Sprint"
      And event "Kros" is open for registration
      When Eva views the calendar month of event "Sprint" with only "Můj rozvrh" checked
      Then the calendar shows the items:
        | Sprint |
      And the calendar does not show the items:
        | Kros |

  Rule: "Moje skupiny" shows the items tagged for the groups of the member and of their wards

    Scenario: Trainee sees the event of their group with its registration deadline
      Given Eva is a trainee of training group "Dorost"
      And event "Sprint" is open for registration
      And event "Sprint" is tagged with "Dorost"
      When Eva views the calendar month of event "Sprint" with only "Moje skupiny" checked
      Then the calendar shows the items:
        | Sprint             |
        | Přihlášky - Sprint |

    Scenario: Trainee sees the manual item tagged for their group
      Given Eva is a trainee of training group "Dorost"
      And calendar item "Soustredeni" exists
      And calendar item "Soustredeni" is tagged with "Dorost"
      And event "Sprint" is open for registration
      When Eva views the calendar month of event "Sprint" with only "Moje skupiny" checked
      Then the calendar shows the items:
        | Soustredeni |
      And the calendar does not show the items:
        | Sprint |

    Scenario: Trainer sees the event tagged for the group they train
      Given Tomáš trains training group "Zaci"
      And event "Sprint" is open for registration
      And event "Sprint" is tagged with "Zaci"
      When Tomáš views the calendar month of event "Sprint" with only "Moje skupiny" checked
      Then the calendar shows the items:
        | Sprint             |
        | Přihlášky - Sprint |

    Scenario: Legal guardian sees the items of the group of their ward
      Given member "Adam Dlouhý" is a trainee of the example training group "Žáci"
      And event "Sprint" is open for registration
      And event "Sprint" is tagged with the tag of the example training group "Žáci"
      And calendar item "Soustredeni" exists
      And calendar item "Soustredeni" is tagged with the tag of the example training group "Žáci"
      When Ivana views the calendar month of event "Sprint" with only "Moje skupiny" checked
      Then the calendar shows the items:
        | Sprint             |
        | Přihlášky - Sprint |
        | Soustredeni        |

    Scenario: Items without a tag of the member's groups are hidden
      Given Eva is a trainee of training group "Dorost"
      And training group "Veterani" exists
      And event "Sprint" is open for registration
      And event "Sprint" is tagged with "Dorost"
      And event "Kros" is open for registration
      And event "Stafety" is open for registration
      And event "Stafety" is tagged with "Veterani"
      And calendar item "Soustredeni" exists
      When Eva views the calendar month of event "Sprint" with only "Moje skupiny" checked
      Then the calendar shows the items:
        | Sprint |
      And the calendar does not show the items:
        | Kros        |
        | Stafety     |
        | Soustredeni |

  Rule: "Ostatní" shows what the other sections do not cover

    Scenario: "Ostatní" hides the events of the member and of their groups
      Given Eva is a trainee of training group "Dorost"
      And Eva coordinates the open event "Sprint"
      And event "Stafety" is open for registration
      And event "Stafety" is tagged with "Dorost"
      And event "Kros" is open for registration
      And calendar item "Soustredeni" exists
      When Eva views the calendar month of event "Sprint" with only "Ostatní" checked
      Then the calendar shows the items:
        | Kros               |
        | Přihlášky - Kros   |
        | Soustredeni        |
        | Přihlášky - Sprint |
      And the calendar does not show the items:
        | Sprint             |
        | Stafety            |
        | Přihlášky - Stafety |

  Rule: Checked sections add up

    Scenario: "Můj rozvrh" and "Moje skupiny" together show both kinds of events
      Given Eva is a trainee of training group "Dorost"
      And Eva coordinates the open event "Sprint"
      And event "Stafety" is open for registration
      And event "Stafety" is tagged with "Dorost"
      And event "Kros" is open for registration
      When Eva views the calendar month of event "Sprint" with only "Můj rozvrh, Moje skupiny" checked
      Then the calendar shows the items:
        | Sprint  |
        | Stafety |
      And the calendar does not show the items:
        | Kros |
