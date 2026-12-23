# scheduled-jobs Specification

## Purpose

Gives the system administrator an overview of the work Klabis does on its own on a schedule: what runs and when, how the last run ended, and the possibility to run a job immediately instead of waiting for its next planned time.

## Requirements

### Requirement: Application Management Page Is For System Administrators

The system SHALL offer a "Správa aplikace" page, organised into tabs, to system administrators only. Its first tab is "Naplánované úlohy".

#### Scenario: System administrator opens the page

- **WHEN** a system administrator opens the "Správa aplikace" page
- **THEN** the "Naplánované úlohy" tab is selected and shows the scheduled jobs

#### Scenario: Other users cannot open the page

- **WHEN** a user who is not a system administrator opens the address of the "Správa aplikace" page directly
- **THEN** they are told they do not have access
- **AND** no scheduled jobs are shown

### Requirement: Overview Of Scheduled Jobs

The "Naplánované úlohy" tab SHALL list every job the running application performs on a schedule. For each job it SHALL show a Czech name, a short description of what the job does, its schedule and the time of its next planned run.

#### Scenario: Administrator sees what is scheduled

- **WHEN** a system administrator opens the "Naplánované úlohy" tab
- **THEN** each scheduled job is listed with its name, description, schedule and next planned run

#### Scenario: ORIS jobs are listed only with the ORIS integration

- **GIVEN** the application runs without the ORIS integration
- **WHEN** a system administrator opens the "Naplánované úlohy" tab
- **THEN** the jobs that bring disciplines, members and registrations from ORIS are not listed

### Requirement: Result Of The Last Run

For each job the "Naplánované úlohy" tab SHALL show its last run: when it started, how long it took and whether it succeeded or failed, with the error message of a failed run. Only the last run is kept, whether it was started by the schedule or by an administrator, and it is forgotten when the application restarts.

#### Scenario: Last run succeeded

- **GIVEN** a job has finished successfully
- **WHEN** a system administrator opens the "Naplánované úlohy" tab
- **THEN** the job shows the start and duration of that run and that it succeeded

#### Scenario: Last run failed

- **GIVEN** the last run of a job ended with an error
- **WHEN** a system administrator opens the "Naplánované úlohy" tab
- **THEN** the job shows the start and duration of that run, that it failed, and the error message

#### Scenario: A newer run replaces the previous one

- **GIVEN** the last run of a job failed
- **WHEN** the job runs again and succeeds
- **THEN** the job shows the successful run
- **AND** the failed run is no longer shown

#### Scenario: Job has not run since the application started

- **GIVEN** the application was restarted and a job has not run since
- **WHEN** a system administrator opens the "Naplánované úlohy" tab
- **THEN** the job shows that it has not run yet
- **AND** its next planned run is shown

#### Scenario: Job that is running

- **GIVEN** a job is running
- **WHEN** a system administrator opens the "Naplánované úlohy" tab
- **THEN** the job is shown as running
- **AND** the result of its previous run stays shown until the new run finishes

### Requirement: Jobs Run One After Another

The system SHALL run scheduled jobs one at a time. A job whose time comes, or that an administrator starts, while another job is running SHALL wait and run afterwards; it SHALL NOT be skipped.

#### Scenario: Two jobs are planned for the same time

- **GIVEN** two jobs are planned for the same time
- **WHEN** that time comes
- **THEN** both jobs run, one after the other

#### Scenario: Job started by hand waits for a running job

- **GIVEN** a job is running
- **WHEN** a system administrator clicks "Spustit nyní" on a different job
- **THEN** the system confirms the request
- **AND** the job is shown as waiting to start until the running job finishes

### Requirement: Running A Job On Demand

A system administrator SHALL be able to start any listed job immediately with the "Spustit nyní" action. The job does the same work as when started by its schedule, and its next planned run does not change.

#### Scenario: Administrator runs a job

- **WHEN** a system administrator clicks "Spustit nyní" on a job
- **THEN** the system confirms that the job was started, without waiting for it to finish
- **AND** the job is shown as waiting to start or running until it finishes

#### Scenario: Result of a run started by hand

- **GIVEN** a system administrator started a job with "Spustit nyní"
- **WHEN** the job finishes and the administrator views the "Naplánované úlohy" tab
- **THEN** the run is shown as the last run of the job with its result
- **AND** the next planned run is the same as before

#### Scenario: Repeating a failed job

- **GIVEN** the last run of a job failed
- **WHEN** a system administrator clicks "Spustit nyní" on that job
- **THEN** the job runs again without waiting for its next planned time

### Requirement: A Job Never Runs Twice At The Same Time

The system SHALL NOT run the same job more than once at the same time, regardless of whether a run is started by the schedule or by an administrator. While a job is running, or was started by hand and waits for its turn, it SHALL NOT be possible to start it again.

#### Scenario: Running job cannot be started again

- **GIVEN** a job is running, or was started by hand and waits to start
- **WHEN** a system administrator views the "Naplánované úlohy" tab
- **THEN** the "Spustit nyní" action is not offered for that job

#### Scenario: Job started meanwhile by someone else

- **GIVEN** a system administrator has the "Naplánované úlohy" tab open
- **AND** another administrator has started a job since the tab was loaded, and it has not finished
- **WHEN** the administrator clicks "Spustit nyní" on that job
- **THEN** they are told that the job is already running or waiting to start
- **AND** the job is not started a second time

### Requirement: Missed Runs Are Skipped

A planned run that could not take place because the application was not running SHALL be skipped. The job SHALL wait for its next planned time. The jobs that bring data from ORIS and the regular check for records due for synchronisation additionally run once shortly after every start of the application.

#### Scenario: Application was down at the planned time

- **GIVEN** the application was not running at the planned time of a daily job that does not run after the start
- **WHEN** the application starts again
- **THEN** the missed run is not made up for
- **AND** the job shows its next planned run on the following scheduled time

#### Scenario: Job that also runs after the start

- **GIVEN** the application runs with the ORIS integration
- **WHEN** the application starts
- **THEN** the job that brings members from ORIS runs shortly afterwards
- **AND** its next planned run is then shown on its regular scheduled time

### Requirement: Configurable Job Schedules

The schedule of every job SHALL be configurable without a code change and take effect after a restart. The defaults of the jobs configured here are:

- removing expired password setup links: daily at 0:00,
- processing members coming of age: daily at 0:05,
- finishing past events: daily at 2:00,
- closing the membership fee selection: daily at 3:00,
- removing old synchronisation history: daily at 3:00,
- removing old notifications: daily at 3:15.

#### Scenario: Operator changes a schedule

- **WHEN** an operator changes the schedule of a job in the configuration and restarts the application
- **THEN** the "Naplánované úlohy" tab shows the new schedule and the next planned run according to it

#### Scenario: Default schedule applies

- **WHEN** no schedule is configured for a job
- **THEN** the job runs at its documented default time

### Requirement: Jobs Follow Real Time

Job schedules and the times shown on the "Naplánované úlohy" tab SHALL follow real time, even while the application time is moved forward by time travel. Work done immediately as a result of moving the time SHALL NOT be shown as a job run.

#### Scenario: Overview while travelling in time

- **GIVEN** a system administrator moved the application time forward by one day
- **WHEN** they open the "Naplánované úlohy" tab
- **THEN** the last and next planned runs are shown in real time
- **AND** moving the time did not change the last run of any job
