@spec:scheduled-jobs
Feature: Scheduled jobs
  A system administrator sees on "Správa aplikace" what Klabis does on its own on a schedule and can run a job
  immediately. Jan is a system administrator.

  # Not automated: running and waiting states (a run may finish within milliseconds), failed runs (no job can be
  # made to fail from outside) and the behaviour under time travel (needs the "time-travel" profile); they are
  # covered by the backend and frontend tests.
  # - "Following the entry opens the scheduled jobs tab": the Given of "Result of a run started by hand" opens the page from
  #   the menu and checks the selected tab; also `ApplicationManagementPage.test` "opens with the scheduled jobs tab selected".
  # - "Club member does not see the entry": `useRootNavigation.test` "offers no entry to a root without the scheduled jobs
  #   link" and backend `ScheduledJobControllerTest.RootLink.shouldNotLinkScheduledJobs`.

  Rule: A system administrator can run a job on demand

    Scenario: Result of a run started by hand
      Given Jan has opened application management
      When Jan runs the job "Promazání starých notifikací"
      Then the job "Promazání starých notifikací" shows a new successful run
