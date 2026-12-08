@spec:calendar-items
Feature: Manual calendar items
  Jan administers the club and manages the calendar.

  # Not automated here: only the managing actions of the calendar item detail are covered; the remaining
  # scenarios of the capability are covered by backend and page tests.

  Rule: A calendar manager updates a manual calendar item

    Scenario: Manager updates a manual calendar item
      Given calendar item "Soustredeni" exists
      When Jan renames calendar item "Soustredeni" to "Soustredeni jaro"
      Then the calendar item "Soustredeni jaro" is shown

  Rule: A calendar manager deletes a manual calendar item

    Scenario: Manager deletes a manual calendar item
      Given calendar item "Soustredeni" exists
      And calendar item "Trenink" exists
      When Jan deletes calendar item "Soustredeni"
      Then the calendar shows the item "Trenink" but no longer "Soustredeni"
