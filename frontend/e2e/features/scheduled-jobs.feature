@spec:scheduled-jobs
Feature: Scheduled jobs
  A system administrator sees on "Správa aplikace" what Klabis does on its own on a schedule and can run a job
  immediately. Jan is a system administrator, Eva is a club member without administration permissions.

  # Not automated: running and waiting states (a run may finish within milliseconds), failed runs (no job can be
  # made to fail from outside) and the behaviour under time travel (needs the "time-travel" profile); they are
  # covered by the backend and frontend tests.

  Rule: Application management is for system administrators

    Scenario: Following the entry opens the scheduled jobs tab
      When Jan opens "Správa aplikace" from the main menu
      Then the tab "Naplánované úlohy" is selected

    Scenario: Club member does not see the entry
      When Eva opens the application
      Then the main menu offers:
        | Akce |
      And the main menu does not offer:
        | Správa aplikace |

  Rule: A system administrator can run a job on demand

    Scenario: Result of a run started by hand
      Given Jan has opened application management
      When Jan runs the job "Promazání starých notifikací"
      Then the job "Promazání starých notifikací" shows a new successful run
