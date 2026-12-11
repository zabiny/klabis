# Not automated here:
# - "Registrations manager opens the overview" is covered by the menu entry visibility test in `useRootNavigation.test` and the first step of the scenario below.
# - "Ordinary member cannot open the overview": asserted by the backend `AttendanceOverviewControllerTest`.
# - "Counts for one member", "Member without participation is listed", "Future and cancelled events do not count": asserted by the backend `AttendanceOverviewQueryTest`.
# - "Filtering by event type", "Choosing another year", "Sorting by attended events" and "Downloading the overview": asserted by `AttendanceOverviewPage.test`.
@spec:attendance-overview
Feature: Attendance overview
  The registrations manager sees how often each member took part in club events in a year.
  Jan administers the club and manages registrations of all members (EVENTS:REGISTER_MEMBER over all members);
  the example data has no dedicated registrations manager.

  Rule: The overview can be filtered by training group

    Scenario: Filtering by training group
      Given training group "Žáci" exists
      And member "Novák" is a trainee of training group "Žáci"
      And member "Svoboda" is registered
      When Jan filters the attendance overview by training group "Žáci"
      Then the attendance overview lists member "Novák"
      And the attendance overview does not list member "Svoboda"
